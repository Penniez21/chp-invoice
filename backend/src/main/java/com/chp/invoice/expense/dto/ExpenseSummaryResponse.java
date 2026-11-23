package com.chp.invoice.expense.dto;

import com.chp.invoice.expense.ExpenseCategory;

import java.math.BigDecimal;
import java.util.List;

/**
 * สรุปรายจ่ายของช่วงที่เลือก
 * group = DAY → buckets รายวันของเดือนนั้น (เฉพาะวันที่มีรายจ่าย) key = yyyy-MM-dd
 * group = MONTH → buckets ครบ 12 เดือนของปีนั้น (เดือนที่ไม่มีรายจ่าย = 0) key = yyyy-MM
 * group = YEAR → buckets รายปี (เฉพาะปีที่มีรายจ่าย) key = yyyy (ค.ศ.)
 */
public record ExpenseSummaryResponse(
        String group,
        Integer year,
        Integer month,
        String project,
        BigDecimal total,
        /** VAT รวมของช่วงนี้ (ภาษีซื้อ) — รวมจากรายจ่ายที่ระบุว่ามี VAT เท่านั้น */
        BigDecimal vat,
        long count,
        List<Bucket> buckets,
        List<CategoryTotal> byCategory,
        List<ProjectTotal> byProject
) {
    public record Bucket(String key, BigDecimal total, long count) {
    }

    public record CategoryTotal(ExpenseCategory category, BigDecimal total, long count) {
    }

    public record ProjectTotal(String project, BigDecimal total, long count) {
    }
}
