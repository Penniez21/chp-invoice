package com.chp.invoice.quoter.dto;

import com.chp.invoice.web.ImageDataUrl;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record QuoterRequest(
        @NotBlank(message = "กรุณากรอกชื่อบริษัท / ร้าน / บุคคล")
        @Size(max = 200, message = "ชื่อผู้เสนอราคายาวเกินไป")
        String name,

        @Pattern(regexp = "^$|^\\d{13}$", message = "เลขประจำตัวผู้เสียภาษีต้องเป็นตัวเลข 13 หลัก")
        String taxId,

        String address,

        @Pattern(regexp = "^$|^\\d{10}$", message = "เบอร์โทรต้องเป็นตัวเลข 10 หลัก")
        String phone,

        @Email(message = "อีเมลไม่ถูกต้อง")
        @Size(max = 120, message = "อีเมลยาวเกินไป")
        String email,

        @ImageDataUrl
        String logo,

        @Size(max = 200, message = "ชื่อผู้เสนอราคา (บุคคล) ยาวเกินไป")
        String contactName,

        @Pattern(regexp = "^$|^\\d{10}$", message = "เบอร์โทรผู้เสนอราคา (บุคคล) ต้องเป็นตัวเลข 10 หลัก")
        String contactPhone,

        @Email(message = "อีเมลผู้เสนอราคา (บุคคล) ไม่ถูกต้อง")
        @Size(max = 120, message = "อีเมลผู้เสนอราคา (บุคคล) ยาวเกินไป")
        String contactEmail,

        // เลขที่ใบเสนอราคาของรายนี้ — ไม่ส่งมา (null) = สร้างใหม่ใช้ค่าเริ่มต้น / แก้ไขคงค่าเดิม
        @Pattern(regexp = "^[\\p{L}\\p{M}\\p{N}._/-]{0,20}$", message = "คำนำหน้าเลขที่ใช้ได้แค่ตัวอักษร ตัวเลข และ - / . _ ไม่เกิน 20 ตัว")
        String quotationPrefix,

        @Min(value = 1, message = "เลขเริ่มต้นใบเสนอราคาต้องตั้งแต่ 1 ขึ้นไป") @Max(value = 999999, message = "เลขเริ่มต้นใบเสนอราคามากเกินไป")
        Integer quotationStart
) {
}
