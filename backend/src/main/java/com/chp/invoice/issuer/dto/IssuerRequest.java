package com.chp.invoice.issuer.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record IssuerRequest(
        @NotBlank(message = "กรุณากรอกชื่อผู้ออก")
        @Size(max = 200, message = "ชื่อผู้ออกยาวเกินไป")
        String name,

        @Pattern(regexp = "^$|^\\d{13}$", message = "เลขประจำตัวผู้เสียภาษีต้องเป็นตัวเลข 13 หลัก")
        String taxId,

        @Pattern(regexp = "^$|^\\d{5}$", message = "รหัสสาขาต้องเป็นตัวเลข 5 หลัก (สำนักงานใหญ่ = 00000)")
        String branch,

        String address,

        @Email(message = "อีเมลไม่ถูกต้อง")
        @Size(max = 120, message = "อีเมลยาวเกินไป")
        String email,

        @Pattern(regexp = "^$|^\\d{10}$", message = "เบอร์โทรต้องเป็นตัวเลข 10 หลัก")
        String phone,

        // เลขที่เอกสารของผู้ออกรายนี้ — ไม่ส่งมา (null) = สร้างใหม่ใช้ค่าเริ่มต้น / แก้ไขคงค่าเดิม
        @Pattern(regexp = "^[\\p{L}\\p{M}\\p{N}._/-]{0,20}$", message = "คำนำหน้าเลขที่ใช้ได้แค่ตัวอักษร ตัวเลข และ - / . _ ไม่เกิน 20 ตัว")
        String invoicePrefix,

        @Min(value = 1, message = "เลขเริ่มต้นใบแจ้งหนี้ต้องตั้งแต่ 1 ขึ้นไป") @Max(value = 999999, message = "เลขเริ่มต้นใบแจ้งหนี้มากเกินไป")
        Integer invoiceStart,

        @Pattern(regexp = "^[\\p{L}\\p{M}\\p{N}._/-]{0,20}$", message = "คำนำหน้าเลขที่ใช้ได้แค่ตัวอักษร ตัวเลข และ - / . _ ไม่เกิน 20 ตัว")
        String receiptPrefix,

        @Min(value = 1, message = "เลขเริ่มต้นใบเสร็จต้องตั้งแต่ 1 ขึ้นไป") @Max(value = 999999, message = "เลขเริ่มต้นใบเสร็จมากเกินไป")
        Integer receiptStart
) {
}
