package com.chp.invoice.issuer;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * ผู้ออกที่บันทึกไว้ล่วงหน้า — ใช้เลือกจาก dropdown ตอนสร้างใบแจ้งหนี้
 * แล้วเติมข้อมูลให้อัตโนมัติ (ยังพิมพ์เองได้ถ้าไม่มีในรายการ)
 *
 * หมายเหตุ: ใบแจ้งหนี้ยัง "คัดลอก" ข้อมูลผู้ออกไปเก็บในตัวเองเหมือนเดิม
 * ไม่ได้อ้างอิงด้วย FK — แก้ข้อมูลผู้ออกทีหลังจึงไม่กระทบใบเก่าที่ออกไปแล้ว
 *
 * ต่างจากผู้รับตรงที่มี "อีเมล" เพิ่มมา (ผู้ออกมักต้องแสดงอีเมลติดต่อบนเอกสาร)
 */
@Entity
@Table(name = "issuers")
public class Issuer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "tax_id", length = 13)
    private String taxId;

    /** รหัสสาขา 5 หลักแบบกรมสรรพากร: 00000 = สำนักงานใหญ่ · null = ไม่ระบุ (ใช้บนใบกำกับภาษี) */
    @Column(length = 5)
    private String branch;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(length = 120)
    private String email;

    @Column(length = 30)
    private String phone;

    // ----- เลขที่เอกสารของผู้ออกรายนี้ (แต่ละรายรันเลขของตัวเอง — ดู document.DocumentOwner / DocumentNumbers) -----
    // ค่าเริ่มต้น = แบบที่ใช้มาตลอด: ใบแจ้งหนี้ 001… · ใบเสร็จ/ใบกำกับภาษี PS-032… (ต่อจาก PS-031 ของระบบเดิม)
    // ผู้ออกรายอื่นตั้งคำนำหน้า/เลขเริ่มของตัวเองได้ในหน้าตั้งค่า
    public static final String DEFAULT_INVOICE_PREFIX = "";
    public static final int DEFAULT_INVOICE_START = 1;
    public static final String DEFAULT_RECEIPT_PREFIX = "PS-";
    public static final int DEFAULT_RECEIPT_START = 32;

    @Column(name = "invoice_prefix", nullable = false, length = 20)
    private String invoicePrefix = DEFAULT_INVOICE_PREFIX;

    /** เลขรันของใบแรก — ถ้ามีใบในระบบแล้วรันต่อจากเลขมากสุดที่มีอยู่ (ใช้ข้ามเลขที่เคยออกไปนอกระบบ) */
    @Column(name = "invoice_start", nullable = false)
    private int invoiceStart = DEFAULT_INVOICE_START;

    @Column(name = "receipt_prefix", nullable = false, length = 20)
    private String receiptPrefix = DEFAULT_RECEIPT_PREFIX;

    @Column(name = "receipt_start", nullable = false)
    private int receiptStart = DEFAULT_RECEIPT_START;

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
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTaxId() { return taxId; }
    public void setTaxId(String taxId) { this.taxId = taxId; }
    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getInvoicePrefix() { return invoicePrefix; }
    public void setInvoicePrefix(String invoicePrefix) { this.invoicePrefix = invoicePrefix; }
    public int getInvoiceStart() { return invoiceStart; }
    public void setInvoiceStart(int invoiceStart) { this.invoiceStart = invoiceStart; }
    public String getReceiptPrefix() { return receiptPrefix; }
    public void setReceiptPrefix(String receiptPrefix) { this.receiptPrefix = receiptPrefix; }
    public int getReceiptStart() { return receiptStart; }
    public void setReceiptStart(int receiptStart) { this.receiptStart = receiptStart; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
