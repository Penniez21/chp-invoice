package com.chp.invoice.expense.dto;

import com.chp.invoice.expense.ExpenseCategory;
import com.chp.invoice.quotation.VatMode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseRequest(
        @NotNull(message = "กรุณาระบุวันที่จ่าย") LocalDate expenseDate,
        @NotBlank(message = "กรุณาระบุโครงการ")
        @Size(max = 255, message = "ชื่อโครงการยาวเกินไป") String project,
        ExpenseCategory category,
        @NotBlank(message = "กรุณากรอกรายการที่จ่าย")
        @Size(max = 255, message = "รายการยาวเกินไป") String description,
        @NotNull(message = "กรุณากรอกจำนวนเงิน")
        @DecimalMin(value = "0.01", message = "จำนวนเงินต้องมากกว่า 0")
        @DecimalMax(value = "999999999999.99", message = "จำนวนเงินมากเกินไป") BigDecimal amount,
        /** INCLUDED = ยอดที่กรอกรวม VAT 7% แล้ว · NONE = ไม่มี VAT (ไม่ส่งมา = NONE) · EXCLUDED ใช้กับรายจ่ายไม่ได้ */
        VatMode vatMode,
        @Size(max = 1000, message = "หมายเหตุยาวเกินไป") String note
) {
}
