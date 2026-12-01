.text
.global fixed25_output
fixed25_output:
    // Only full-resolution streams can supply this output.
    cmp w24, #8192
    b.ne original
    sub sp, sp, #48
    str x0, [sp, #32]
    adr x1, requested_size
    mov x8, sp
    bl find_entry
    ldr x0, [sp, #32]
    ldr x9, [sp, #16]
    cmp x9, #2
    b.ne restore
    ldr x9, [sp, #24]
    ldp w10, w11, [x9]
    mov w12, #5888
    cmp w10, w12
    b.ne restore
    mov w12, #4416
    cmp w11, w12
    b.ne restore
    // Preserve the stock stream's aspect ratio, including later square cropping.
    mov w12, #23
    mul w11, w25, w12
    lsr w11, w11, #5
    orr x2, x10, x11, lsl #32
    add sp, sp, #48
    b after_size
restore:
    add sp, sp, #48
original:
    mov w8, w24
    orr x2, x8, x25, lsl #32
    b after_size
requested_size:
    .asciz "com.xiaomi.mivi2.outputSize"
