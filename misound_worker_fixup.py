# SPDX-License-Identifier: Apache-2.0
"""Repair missed wakeups in the pinned 32-bit MiSound calibration worker."""

from hashlib import sha256
from pathlib import Path
from struct import pack_into, unpack_from

STOCK_SHA256 = "8a8cb2b953d296697db7ff3024661126e0c4932920b0e13778fbd016aa9c00d6"
FIXED_SHA256 = "81e0f892f11dfdf73a46d92cf57bb23fb93d0e3488c512b0890951d2d21d0f48"

# Generated from blob-patches/misound-worker. The helper is position-independent.
WAIT_CALL = bytes.fromhex("05 f0 db fe")
WAIT_HELPER = bytes.fromhex(
    "da f8 24 00 af f2 08 0c 03 49 04 4a 04 4b 61 44 "
    "62 44 63 44 00 f0 06 b8 20 f8 ff ff 40 f8 ff ff "
    "20 f9 ff ff f0 b5 03 af 4d f8 04 8d 00 f1 0c 05 "
    "04 46 1e 46 90 46 28 46 88 47 10 b1 5d f8 04 8b "
    "f0 bd 20 88 43 46 c0 b9 40 f2 10 41 10 20 c0 f2 "
    "01 01 22 58 7a b9 00 f5 82 70 88 42 f9 d1 28 46 "
    "98 47 00 28 ea d1 d4 e9 01 01 32 46 5d f8 04 8b "
    "bd e8 f0 40 10 47 01 20 20 80 28 46 5d f8 04 8b "
    "bd e8 f0 40 18 47"
)


def _patch_stock(data: bytes) -> bytes:
    phoff, shoff = unpack_from("<II", data, 28)
    phentsize, phnum, shentsize, shnum = unpack_from("<HHHH", data, 42)
    # The helper fits in the unused tail of the existing RX mapping.
    # Shift later file offsets by a page to preserve their load alignment.
    rx_end = 0xB030
    page_size = 4096
    payload = bytes(16) + WAIT_HELPER
    fixed = bytearray(data[:rx_end] + payload + bytes(page_size - len(payload)) + data[rx_end:])
    fixed[0x5286:0x528A] = WAIT_CALL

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
