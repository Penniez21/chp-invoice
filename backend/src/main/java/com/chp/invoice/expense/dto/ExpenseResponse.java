package com.chp.invoice.expense.dto;

import com.chp.invoice.expense.Expense;
import com.chp.invoice.expense.ExpenseCategory;
import com.chp.invoice.quotation.VatMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ExpenseResponse(
        Long id,
        LocalDate expenseDate,
        String project,
        ExpenseCategory category,
        String description,
        BigDecimal amount,
        VatMode vatMode,
        BigDecimal vatRate,
        BigDecimal beforeVat,
        BigDecimal vatAmount,
        BigDecimal total,
        String note,
        LocalDateTime createdAt
) {
    public static ExpenseResponse from(Expense e) {
        return new ExpenseResponse(e.getId(), e.getExpenseDate(), e.getProject(), e.getCategory(),
                e.getDescription(), e.getAmount(), e.getVatMode(), e.getVatRate(), e.getBeforeVat(),
                e.getVatAmount(), e.getTotal(), e.getNote(), e.getCreatedAt());
    }
}
