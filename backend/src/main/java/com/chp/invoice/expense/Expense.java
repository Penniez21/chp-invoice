package com.chp.invoice.expense;

import com.chp.invoice.quotation.VatMode;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** รายจ่าย 1 รายการของโครงการหนึ่ง — สรุปยอดรายวัน / รายเดือน / รายปีจากตารางนี้ */
@Entity
@Table(name = "expenses")
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    /** ชื่อโครงการ — ข้อความอิสระ (ชื่อเดียวกับช่อง "ชื่อโครงการ" ในใบแจ้งหนี้/ใบเสร็จ/ใบเสนอราคา) */
    @Column(nullable = false)
    private String project;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExpenseCategory category = ExpenseCategory.OTHER;

    @Column(nullable = false)
    private String description;

    /** ยอดที่ผู้ใช้กรอก — รวม VAT แล้วหรือยัง ดูที่ vatMode */
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "vat_mode", nullable = false, length = 10)
    private VatMode vatMode = VatMode.NONE;

    @Column(name = "vat_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate = new BigDecimal("7.00");

    /** ยอดก่อน VAT · VAT · ยอดจ่ายจริง — คิดจาก amount + vatMode (ดู document.DocumentTotals) */
    @Column(name = "before_vat", nullable = false, precision = 14, scale = 2)
    private BigDecimal beforeVat = BigDecimal.ZERO;

    @Column(name = "vat_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal vatAmount = BigDecimal.ZERO;

    @Column(name = "total", nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(length = 1000)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getExpenseDate() { return expenseDate; }
    public void setExpenseDate(LocalDate expenseDate) { this.expenseDate = expenseDate; }
    public String getProject() { return project; }
    public void setProject(String project) { this.project = project; }
    public ExpenseCategory getCategory() { return category; }
    public void setCategory(ExpenseCategory category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public VatMode getVatMode() { return vatMode; }
    public void setVatMode(VatMode vatMode) { this.vatMode = vatMode; }
    public BigDecimal getVatRate() { return vatRate; }
    public void setVatRate(BigDecimal vatRate) { this.vatRate = vatRate; }
    public BigDecimal getBeforeVat() { return beforeVat; }
    public void setBeforeVat(BigDecimal beforeVat) { this.beforeVat = beforeVat; }
    public BigDecimal getVatAmount() { return vatAmount; }
    public void setVatAmount(BigDecimal vatAmount) { this.vatAmount = vatAmount; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
