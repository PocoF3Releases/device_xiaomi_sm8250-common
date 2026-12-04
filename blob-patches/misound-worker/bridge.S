// SPDX-License-Identifier: Apache-2.0
/* Integration points for the ARM32 stock effect. */
.syntax unified
.thumb

.macro jump_section name, target
.section .\name,"ax",%progbits
.globl \name
.thumb_func
\name:
    b.w \target
.endm

.macro call_section name, target
.section .\name,"ax",%progbits
.globl \name
.thumb_func
\name:
    bl \target
.endm

jump_section route_command, replay_command
call_section alloc_queue, allocate_queue
jump_section scan_available, scanner_bridge
jump_section select_slot, slot_bridge
call_section wait_for_work, wait_bridge

.text
.balign 4
.globl blob_base
.hidden blob_base
.type blob_base,%function
.thumb_func
blob_base:
.Lanchor:
    adr.w r0, .Lanchor
    ldr r1, .Lanchor_address
    subs r0, r0, r1
    bx lr
.balign 4
.Lanchor_address:
    .word .Lanchor

.globl factory_command
.hidden factory_command
.type factory_command,%function
.thumb_func
factory_command:
    push.w {r4-r11,lr}
    b.w factory_continue

.type wait_bridge,%function
.thumb_func
wait_bridge:
    ldr.w r0, [r10, #0x24]
    b.w wait_if_idle

.type scanner_bridge,%function
.thumb_func
scanner_bridge:
    cmp.w r11, #0
    bne .Lnormal
    push.w {r0-r3,r12,lr}
    ldr.w r0, [r10, #0x24]
    mov r1, r6
    bl pull_replay
    cmp r0, #0
    pop.w {r0-r3,r12,lr}
    bne scanner_payload
.Lnormal:
    ldr.w r1, [r10, #0x24]
    b.w scanner_next

.type slot_bridge,%function
.thumb_func
slot_bridge:
    bl find_empty_slot
    cmp r0, #0
    bmi .Lfull
    uxtb r7, r0
    movw r1, #260
    mul r0, r1, r0
    adds r0, #16
    ldr.w r1, [r4, #0x1f0]
    b.w slot_found
.Lfull:
    mov.w r7, #256
    b.w slot_full
