// SPDX-License-Identifier: Apache-2.0
/* Position-independent bridge using the validated stock ARM32 PLT offsets. */
.syntax unified
.thumb
.section .waitjump,"ax",%progbits
.globl fixture_wait_jump
.thumb_func
fixture_wait_jump:
    bl wait_trampoline

.text
.balign 4
.type wait_trampoline,%function
.thumb_func
wait_trampoline:
.Lbase:
    ldr.w r0, [r10, #0x24]
    adr.w r12, .Lbase
    ldr r1, .Llock_delta
    ldr r2, .Lunlock_delta
    ldr r3, .Lwait_delta
    add r1, r12
    add r2, r12
    add r3, r12
    b.w wait_if_idle
.balign 4
.Llock_delta:
    .word stock_lock_plt - .Lbase
.Lunlock_delta:
    .word stock_unlock_plt - .Lbase
.Lwait_delta:
    .word stock_wait_plt - .Lbase
