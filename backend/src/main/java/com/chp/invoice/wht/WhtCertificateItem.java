package com.chp.invoice.wht;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** รายการเงินได้ 1 ครั้งที่จ่าย — ช่องเดียวกับหน้ากรอก ภ.ง.ด.3 (วันที่จ่าย ประเภท จำนวนเงิน อัตรา ภาษี เงื่อนไข) */
@Entity
@Table(name = "wht_certificate_items")
public class WhtCertificateItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "certificate_id", nullable = false)
    private WhtCertificate certificate;

    @Column(name = "pay_date", nullable = false)
    private LocalDate payDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "income_type", nullable = false, length = 30)
    private WhtIncomeType incomeType;

    /** ข้อความ "อื่น ๆ (ระบุ)" — มีค่าเฉพาะเมื่อ incomeType = OTHER */
    @Column(name = "income_note", length = 255)
    private String incomeNote;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    /** อัตราภาษี (ร้อยละ) แบบที่หน้ากรอกให้เลือก: 0.5 0.75 1 2 3 5 10 15 / NONE (ไม่หัก) / PROGRESSIVE (ก้าวหน้า) */
    @Column(name = "tax_rate", nullable = false, length = 12)
    private String taxRate;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal tax = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payer_condition", nullable = false, length = 10)
    private WhtCondition condition = WhtCondition.WITHHOLD;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public WhtCertificate getCertificate() { return certificate; }
    public void setCertificate(WhtCertificate certificate) { this.certificate = certificate; }
    public LocalDate getPayDate() { return payDate; }
    public void setPayDate(LocalDate payDate) { this.payDate = payDate; }
    public WhtIncomeType getIncomeType() { return incomeType; }
    public void setIncomeType(WhtIncomeType incomeType) { this.incomeType = incomeType; }
    public String getIncomeNote() { return incomeNote; }
    public void setIncomeNote(String incomeNote) { this.incomeNote = incomeNote; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getTaxRate() { return taxRate; }
    public void setTaxRate(String taxRate) { this.taxRate = taxRate; }
    public BigDecimal getTax() { return tax; }
    public void setTax(BigDecimal tax) { this.tax = tax; }
    public WhtCondition getCondition() { return condition; }
    public void setCondition(WhtCondition condition) { this.condition = condition; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
