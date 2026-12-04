# MiSound calibration worker

The factory worker can miss condition notifications. The patched idle check
keeps the queue and shutdown predicates synchronized. Headphone moves also
replay the latest saved factory ear preset and enable state. Deferred work
has its own slots and always yields to the factory queue. It uses the
original formatter and socket transport.

Build `worker.c` for `armv7a-linux-androideabi30` in Thumb mode with
`-ffreestanding -fno-stack-protector -fPIC -O2`. Assemble `bridge.S`
for the same target. Link both with LLD using these options.

```text
--image-base=0 -e route_command
--section-start=.text=0xc040
--section-start=.route_command=0x7ef0 --section-start=.alloc_queue=0x7bce
--section-start=.scan_available=0x5fec --section-start=.select_slot=0xa28a
--section-start=.wait_for_work=0x6286 --defsym=factory_continue=0x7ef5
--defsym=scanner_payload=0x602f --defsym=scanner_next=0x5ff1
--defsym=slot_found=0xa2a7 --defsym=slot_full=0xa2dd
```

The linked ELF has no relocations. Extract `.text` with
`llvm-objcopy -O binary --only-section=.text` and save it as `helper.bin`.
The five hook sections contain the Thumb branches recorded in
`misound_worker_fixup.py`. Extraction pins both blob versions.
