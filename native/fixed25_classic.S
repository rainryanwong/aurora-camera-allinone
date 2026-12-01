.text
.global classic25_request
classic25_request:
    // x8 holds the style just read by the existing GS adapter.
    cmp w8, #1
    b.ne leave
    ldr x8, [sp, #0x10]
    ldr w9, [x8, #0x10]
    cmp w9, #52                 // LYT900 full-resolution readout
    b.ne leave
    ldr w9, [x8, #0x18]
    cmp w9, #1                  // Still capture
    b.ne leave
    ldr w9, [x8, #0x20]
    cmp w9, #10                 // SuperHD
    b.ne leave
    ldr w9, [x8, #0x28]
    cmp w9, #13                 // Final color processing after high-pixel denoising
    b.ne leave
    ldr w9, [x8, #0x38]
    cbnz w9, leave              // Preserve an explicitly selected effect.

    // FixedPhoto25 marks the still request with com.xiaomi.mivi2.outputSize.
    ldr x9, [x21, #0x28]
    ldr x0, [x21]
    mov w1, #0x81a60000
    mov w2, #0
    add x3, sp, #0x300
    str xzr, [x3]
    blr x9
    ldr x8, [sp, #0x300]
    cbz x8, leave
    ldr w9, [x8]
    mov w10, #5888
    cmp w9, w10
    b.ne leave
    ldr x8, [sp, #0x10]
    mov w9, #CLASSIC_EFFECT
    b store_effect
