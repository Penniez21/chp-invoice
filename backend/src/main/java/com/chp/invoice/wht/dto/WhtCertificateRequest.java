package com.chp.invoice.wht.dto;

import com.chp.invoice.wht.WhtCondition;
import com.chp.invoice.wht.WhtFormType;
import com.chp.invoice.wht.WhtIncomeType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * ข้อมูลหนังสือรับรองการหักภาษี ณ ที่จ่าย จาก frontend
 * ภาษีที่หักคำนวณฝั่งเซิร์ฟเวอร์จากอัตรา — ยกเว้นอัตรา "ก้าวหน้า" ที่ผู้ใช้กรอกยอดภาษีเอง
 */
public record WhtCertificateRequest(
        @Size(max = 20, message = "เล่มที่ยาวเกินไป") String bookNo,
        @Size(max = 20, message = "เลขที่ยาวเกินไป") String certNo,
        @Size(max = 10, message = "ลำดับที่ยาวเกินไป") String sequenceNo,
        WhtFormType formType,
        @NotNull(message = "กรุณาระบุวันที่ออกหนังสือรับรอง") LocalDate issueDate,

        @NotBlank(message = "กรุณากรอกชื่อผู้มีหน้าที่หักภาษี ณ ที่จ่าย")
        @Size(max = 255, message = "ชื่อผู้มีหน้าที่หักภาษียาวเกินไป") String payerName,
        @Pattern(regexp = "^$|^\\d{13}$", message = "เลขประจำตัวผู้เสียภาษีของผู้หักภาษีต้องเป็นตัวเลข 13 หลัก")
        String payerTaxId,
        String payerAddress,

        @NotBlank(message = "กรุณากรอกเลขประจำตัวผู้เสียภาษีอากรของผู้ถูกหักภาษี")
        @Pattern(regexp = "^\\d{13}$", message = "เลขประจำตัวผู้เสียภาษีอากรของผู้ถูกหักภาษีต้องเป็นตัวเลข 13 หลัก")
        String payeeTaxId,
        @Size(max = 50, message = "คำนำหน้าชื่อยาวเกินไป") String payeeTitle,
        @NotBlank(message = "กรุณากรอกชื่อผู้ถูกหักภาษี")
        @Size(max = 150, message = "ชื่อยาวเกินไป") String payeeFirstName,
        @Size(max = 100, message = "ชื่อกลางยาวเกินไป") String payeeMiddleName,
        @Size(max = 150, message = "ชื่อสกุลยาวเกินไป") String payeeLastName,

        @Size(max = 100, message = "ชื่ออาคารยาวเกินไป") String addrBuilding,
        @Size(max = 20, message = "ห้องที่ยาวเกินไป") String addrRoom,
        @Size(max = 20, message = "ชั้นที่ยาวเกินไป") String addrFloor,
        @Size(max = 100, message = "หมู่บ้านยาวเกินไป") String addrVillage,
        @Size(max = 30, message = "เลขที่ยาวเกินไป") String addrNo,
        @Size(max = 10, message = "หมู่ที่ยาวเกินไป") String addrMoo,
        @Size(max = 100, message = "ตรอก/ซอยยาวเกินไป") String addrSoi,
        @Size(max = 100, message = "แยกยาวเกินไป") String addrYaek,
        @Size(max = 100, message = "ถนนยาวเกินไป") String addrRoad,
        @Size(max = 100) String addrProvince,
        @Size(max = 100) String addrDistrict,
        @Size(max = 100) String addrSubdistrict,
        @Pattern(regexp = "^$|^\\d{5}$", message = "รหัสไปรษณีย์ต้องเป็นตัวเลข 5 หลัก") String addrPostcode,

        // ช่องตารางบนหนังสือรับรองมีที่จำกัด — 10 รายการต่อใบก็เกินที่ใช้จริงไปมากแล้ว
        @NotEmpty(message = "กรุณาเพิ่มรายการเงินได้อย่างน้อย 1 รายการ")
        @Size(max = 10, message = "ใส่รายการเงินได้ได้ไม่เกิน 10 รายการต่อหนังสือรับรอง 1 ฉบับ")
        @Valid List<Item> items
) {
    public record Item(
            @NotNull(message = "กรุณาระบุวันเดือนปีที่จ่าย") LocalDate payDate,
            @NotNull(message = "กรุณาเลือกประเภทเงินได้") WhtIncomeType incomeType,
            @Size(max = 255, message = "ประเภทเงินได้ (อื่น ๆ) ยาวเกินไป") String incomeNote,
            @NotNull(message = "กรุณากรอกจำนวนเงินได้ที่จ่าย")
            @DecimalMin(value = "0.01", message = "จำนวนเงินได้ที่จ่ายต้องมากกว่า 0") BigDecimal amount,
            @NotBlank(message = "กรุณาเลือกอัตราภาษี") String taxRate,
            /** ใช้เฉพาะอัตรา "ก้าวหน้า" — อัตราอื่นเซิร์ฟเวอร์คำนวณเองและไม่สนค่านี้ */
            BigDecimal tax,
            WhtCondition condition
    ) {
    }
}
