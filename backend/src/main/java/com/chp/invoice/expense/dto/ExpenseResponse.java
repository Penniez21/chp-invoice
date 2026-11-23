package com.chp.invoice.expense.dto;

import com.chp.invoice.expense.Expense;
import com.chp.invoice.expense.ExpenseCategory;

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
        String note,
        LocalDateTime createdAt
) {
    public static ExpenseResponse from(Expense e) {
        return new ExpenseResponse(e.getId(), e.getExpenseDate(), e.getProject(), e.getCategory(),
                e.getDescription(), e.getAmount(), e.getNote(), e.getCreatedAt());
    }
}
