# SPDX-License-Identifier: Apache-2.0
"""Repair wakeups and restore ear compensation in the pinned MiSound worker."""

from hashlib import sha256
from pathlib import Path
from struct import pack_into, unpack_from

STOCK_SHA256 = "8a8cb2b953d296697db7ff3024661126e0c4932920b0e13778fbd016aa9c00d6"
FIXED_SHA256 = "75c82fd5be418659663bfe0b7a13ce25675e35322a5aacf5d2084d647053d163"
HELPER_PATH = Path(__file__).parent / "blob-patches/misound-worker/helper.bin"

# File offsets in the pinned ELF for the Thumb branches built from bridge.S.
HOOKS = {
    0x4FEC: bytes.fromhex("06 f0 38 b8"),  # Scan ordinary work before deferred replay.
    0x5286: bytes.fromhex("05 f0 e7 fe"),  # Check queue and shutdown before sleeping.
    0x6BCE: bytes.fromhex("04 f0 6d fa"),  # Allocate the separate replay slots.
    0x6EF0: bytes.fromhex("04 f0 45 b9"),  # Capture the latest native route and gates.
    0x928A: bytes.fromhex("01 f0 fc be"),  # Enqueue stock and replay packets separately.
}


def _patch_stock(data: bytes) -> bytes:
    phoff, shoff = unpack_from("<II", data, 28)
    phentsize, phnum, shentsize, shnum = unpack_from("<HHHH", data, 42)
    # The helper fits in the unused tail of the existing RX mapping.
    # Shift later file offsets by a page to preserve their load alignment.
    rx_end = 0xB030
    page_size = 4096
    payload = bytes(16) + HELPER_PATH.read_bytes()
    fixed = bytearray(data[:rx_end] + payload + bytes(page_size - len(payload)) + data[rx_end:])
    for offset, branch in HOOKS.items():
        fixed[offset:offset + len(branch)] = branch

    for entry in range(phnum):
        header = phoff + entry * phentsize
        kind, offset, address, _, size, mem_size = unpack_from("<6I", data, header)
        if (kind, address) == (1, 0x5DC8):
            pack_into("<II", fixed, header + 16, size + len(payload), mem_size + len(payload))
        elif offset >= rx_end:
            pack_into("<I", fixed, header + 4, offset + page_size)
    pack_into("<I", fixed, 32, shoff + page_size)
    for entry in range(shnum):
        header = shoff + entry * shentsize
        offset = unpack_from("<I", data, header + 16)[0]
        if offset >= rx_end:
            pack_into("<I", fixed, header + page_size + 16, offset + page_size)

    # Give the patched ELF its own build ID for loader and crash diagnostics.
    fixed[0x19C:0x1AC] = bytes(16)
    fixed[0x19C:0x1AC] = sha256(fixed).digest()[:16]
    return bytes(fixed)


def fixup_misound_worker(ctx, file, file_path, *args, **kwargs):
    path = Path(file_path)
    data = path.read_bytes()
    digest = sha256(data).hexdigest()
    if digest == FIXED_SHA256:
        return
    if digest != STOCK_SHA256:
        raise ValueError(f"Unsupported MiSound effect blob: {digest}")
    fixed = _patch_stock(data)
    if sha256(fixed).hexdigest() != FIXED_SHA256:
        raise ValueError("Unexpected MiSound worker fixup result")
    path.write_bytes(fixed)
