package com.chp.invoice.quoter;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * ผู้เสนอราคาที่บันทึกไว้ล่วงหน้า (บริษัท / ร้าน / บุคคล) — ใช้เลือกจาก dropdown ตอนสร้างใบเสนอราคา
 * แยกจาก "ผู้ออก" ของใบแจ้งหนี้โดยตั้งใจ (ผู้ใช้เลือกให้ข้อมูลสองฝั่งไม่ปนกัน)
 *
 * ใบเสนอราคายัง "คัดลอก" ข้อมูลไปเก็บในตัวเอง — แก้ที่นี่ทีหลังไม่กระทบใบที่ออกไปแล้ว
 */
@Entity
@Table(name = "quoters")
public class Quoter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "tax_id", length = 13)
    private String taxId;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(length = 30)
    private String phone;

    @Column(length = 120)
    private String email;

    /** โลโก้แบบ data URL (data:image/png;base64,...) — ไม่บังคับ แสดงที่หัวใบเสนอราคา */
    @Column(columnDefinition = "TEXT")
    private String logo;

    // ----- บุคคลผู้เสนอราคา (คนที่ดูแลใบเสนอราคา) — ไม่บังคับ แสดงในกรอบเหลืองของใบเสนอราคา -----
    @Column(name = "contact_name", length = 200)
    private String contactName;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Column(name = "contact_email", length = 120)
    private String contactEmail;

    // ----- เลขที่ใบเสนอราคาของผู้เสนอราคารายนี้ (แต่ละรายรันเลขของตัวเอง — ดู document.DocumentOwner) -----
    /** ค่าเริ่มต้น = แบบที่ใช้มาตลอด: PSPO-001… · ผู้เสนอราคารายอื่นตั้งของตัวเองได้ในหน้าตั้งค่า */
    public static final String DEFAULT_QUOTATION_PREFIX = "PSPO-";
    public static final int DEFAULT_QUOTATION_START = 1;

    @Column(name = "quotation_prefix", nullable = false, length = 20)
    private String quotationPrefix = DEFAULT_QUOTATION_PREFIX;

    /** เลขรันของใบแรก — ถ้ามีใบในระบบแล้วรันต่อจากเลขมากสุดที่มีอยู่ */
    @Column(name = "quotation_start", nullable = false)
    private int quotationStart = DEFAULT_QUOTATION_START;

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
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getLogo() { return logo; }
    public void setLogo(String logo) { this.logo = logo; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public String getQuotationPrefix() { return quotationPrefix; }
    public void setQuotationPrefix(String quotationPrefix) { this.quotationPrefix = quotationPrefix; }
    public int getQuotationStart() { return quotationStart; }
    public void setQuotationStart(int quotationStart) { this.quotationStart = quotationStart; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
