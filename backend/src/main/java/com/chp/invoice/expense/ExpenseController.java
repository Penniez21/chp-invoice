package com.chp.invoice.expense;

import com.chp.invoice.expense.dto.ExpenseRequest;
import com.chp.invoice.expense.dto.ExpenseResponse;
import com.chp.invoice.expense.dto.ExpenseSummaryResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService service;

    public ExpenseController(ExpenseService service) {
        this.service = service;
    }

    /** รายจ่ายตามช่วงวันที่ (ไม่ระบุ = ทั้งหมด) และโครงการ (ไม่ระบุ = ทุกโครงการ) — ใหม่สุดก่อน */
    @GetMapping
    public List<ExpenseResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String project) {
        return service.search(from, to, project).stream().map(ExpenseResponse::from).toList();
    }

    @GetMapping("/projects")
    public List<String> projects() {
        return service.projects();
    }

    /** group = DAY (ต้องมี year + month) · MONTH (ต้องมี year) · YEAR */
    @GetMapping("/summary")
    public ExpenseSummaryResponse summary(
            @RequestParam ExpenseService.Group group,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) String project) {
        return service.summary(group, year, month, project);
    }

    @GetMapping("/{id}")
    public ExpenseResponse get(@PathVariable Long id) {
        return ExpenseResponse.from(service.findById(id));
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> create(@Valid @RequestBody ExpenseRequest req) {
        Expense saved = service.create(req);
        return ResponseEntity.created(URI.create("/api/expenses/" + saved.getId())).body(ExpenseResponse.from(saved));
    }

    @PutMapping("/{id}")
    public ExpenseResponse update(@PathVariable Long id, @Valid @RequestBody ExpenseRequest req) {
        return ExpenseResponse.from(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
