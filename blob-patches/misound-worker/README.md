# MiSound worker wakeup fix

The factory ARM32 worker can sleep with a queued calibration request or
a pending shutdown. The helper checks the predicate under the condition
and queue mutexes before the original wait. It leaves normal PCM and
calibration transport on the stock path.

Build `wait.c` for `armv7a-linux-androideabi30` in Thumb mode with
`-ffreestanding -fno-stack-protector -fPIC -O2`. Assemble `bridge.S`
for the same target. Link both with LLD using these options.

```text
--image-base=0 -e fixture_wait_jump
--section-start=.text=0xc040 --section-start=.waitjump=0x6286
--defsym=stock_lock_plt=0xb860 --defsym=stock_unlock_plt=0xb880
--defsym=stock_wait_plt=0xb960
```

The linked objects have no dynamic fixups. Extract `.text` and
`.waitjump` with `llvm-objcopy -O binary --only-section` and compare
the bytes with `misound_worker_fixup.py`. The blobs are pinned to their
factory and patched hashes.
