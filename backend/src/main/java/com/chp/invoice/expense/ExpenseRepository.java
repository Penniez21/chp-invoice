package com.chp.invoice.expense;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

/**
 * ค้นหาตามช่วงวันที่ (+ โครงการ) — แยก 2 เมธอดแทนการส่งพารามิเตอร์ null ใน query เดียว
 * เพราะ PostgreSQL เดาชนิดของพารามิเตอร์ที่เป็น null ไม่ได้ ("could not determine data type")
 */
public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findByExpenseDateBetweenOrderByExpenseDateDescIdDesc(LocalDate from, LocalDate to);

    List<Expense> findByProjectAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(String project, LocalDate from, LocalDate to);

    @Query("select distinct e.project from Expense e")
    List<String> findDistinctProjects();
}
