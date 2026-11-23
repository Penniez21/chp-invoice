package com.chp.invoice.wht;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * หนังสือรับรองการหักภาษี ณ ที่จ่าย ตามมาตรา 50 ทวิ
 * ผู้จ่าย (ผู้มีหน้าที่หักภาษี) = บริษัทของผู้ใช้ · ผู้รับ (ผู้ถูกหักภาษี) = ผู้มีเงินได้
 * ข้อมูลผู้ถูกหักภาษีแยกช่องตามหน้ากรอก ภ.ง.ด.3 ของกรมสรรพากร (คำนำหน้า / ชื่อ / ชื่อกลาง / สกุล / ที่อยู่ทีละช่อง)
 */
@Entity
@Table(name = "wht_certificates")
public class WhtCertificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** เล่มที่ / เลขที่ มุมขวาบนของหนังสือรับรอง — ไม่บังคับ */
    @Column(name = "book_no", length = 20)
    private String bookNo;

    @Column(name = "cert_no", length = 20)
    private String certNo;

    /** "ลำดับที่ ... ในแบบ" — ลำดับของรายนี้ในแบบ ภ.ง.ด. ที่ยื่น (ไม่บังคับ) */
    @Column(name = "sequence_no", length = 10)
    private String sequenceNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "form_type", nullable = false, length = 15)
    private WhtFormType formType = WhtFormType.PND3;

    /** วัน เดือน ปี ที่ออกหนังสือรับรอง */
    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    // ----- ผู้มีหน้าที่หักภาษี ณ ที่จ่าย (ผู้จ่ายเงิน) -----
    @Column(name = "payer_name", nullable = false)
    private String payerName;

    @Column(name = "payer_tax_id", length = 13)
    private String payerTaxId;

    @Column(name = "payer_address", columnDefinition = "TEXT")
    private String payerAddress;

    // ----- ผู้ถูกหักภาษี ณ ที่จ่าย (ผู้มีเงินได้) -----
    @Column(name = "payee_tax_id", nullable = false, length = 13)
    private String payeeTaxId;

    @Column(name = "payee_title", length = 50)
    private String payeeTitle;

    @Column(name = "payee_first_name", nullable = false, length = 150)
    private String payeeFirstName;

    @Column(name = "payee_middle_name", length = 100)
    private String payeeMiddleName;

    @Column(name = "payee_last_name", length = 150)
    private String payeeLastName;

    @Column(name = "addr_building", length = 100)
    private String addrBuilding;

    @Column(name = "addr_room", length = 20)
    private String addrRoom;

    @Column(name = "addr_floor", length = 20)
    private String addrFloor;

    @Column(name = "addr_village", length = 100)
    private String addrVillage;

    @Column(name = "addr_no", length = 30)
    private String addrNo;

    @Column(name = "addr_moo", length = 10)
    private String addrMoo;

    @Column(name = "addr_soi", length = 100)
    private String addrSoi;

    @Column(name = "addr_yaek", length = 100)
    private String addrYaek;

    @Column(name = "addr_road", length = 100)
    private String addrRoad;

    @Column(name = "addr_province", length = 100)
    private String addrProvince;

    @Column(name = "addr_district", length = 100)
    private String addrDistrict;

    @Column(name = "addr_subdistrict", length = 100)
    private String addrSubdistrict;

    @Column(name = "addr_postcode", length = 5)
    private String addrPostcode;

    // ----- ยอดรวม (คำนวณฝั่งเซิร์ฟเวอร์) -----
    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "total_tax", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalTax = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "certificate", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<WhtCertificateItem> items = new ArrayList<>();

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

    public void addItem(WhtCertificateItem item) {
        item.setCertificate(this);
        this.items.add(item);
    }

    // ----- getters / setters -----
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBookNo() { return bookNo; }
    public void setBookNo(String bookNo) { this.bookNo = bookNo; }
    public String getCertNo() { return certNo; }
    public void setCertNo(String certNo) { this.certNo = certNo; }
    public String getSequenceNo() { return sequenceNo; }
    public void setSequenceNo(String sequenceNo) { this.sequenceNo = sequenceNo; }
    public WhtFormType getFormType() { return formType; }
    public void setFormType(WhtFormType formType) { this.formType = formType; }
    public LocalDate getIssueDate() { return issueDate; }
    public void setIssueDate(LocalDate issueDate) { this.issueDate = issueDate; }
    public String getPayerName() { return payerName; }
    public void setPayerName(String payerName) { this.payerName = payerName; }
    public String getPayerTaxId() { return payerTaxId; }
    public void setPayerTaxId(String payerTaxId) { this.payerTaxId = payerTaxId; }
    public String getPayerAddress() { return payerAddress; }
    public void setPayerAddress(String payerAddress) { this.payerAddress = payerAddress; }
    public String getPayeeTaxId() { return payeeTaxId; }
    public void setPayeeTaxId(String payeeTaxId) { this.payeeTaxId = payeeTaxId; }
    public String getPayeeTitle() { return payeeTitle; }
    public void setPayeeTitle(String payeeTitle) { this.payeeTitle = payeeTitle; }
    public String getPayeeFirstName() { return payeeFirstName; }
    public void setPayeeFirstName(String payeeFirstName) { this.payeeFirstName = payeeFirstName; }
    public String getPayeeMiddleName() { return payeeMiddleName; }
    public void setPayeeMiddleName(String payeeMiddleName) { this.payeeMiddleName = payeeMiddleName; }
    public String getPayeeLastName() { return payeeLastName; }
    public void setPayeeLastName(String payeeLastName) { this.payeeLastName = payeeLastName; }
    public String getAddrBuilding() { return addrBuilding; }
    public void setAddrBuilding(String addrBuilding) { this.addrBuilding = addrBuilding; }
    public String getAddrRoom() { return addrRoom; }
    public void setAddrRoom(String addrRoom) { this.addrRoom = addrRoom; }
    public String getAddrFloor() { return addrFloor; }
    public void setAddrFloor(String addrFloor) { this.addrFloor = addrFloor; }
    public String getAddrVillage() { return addrVillage; }
    public void setAddrVillage(String addrVillage) { this.addrVillage = addrVillage; }
    public String getAddrNo() { return addrNo; }
    public void setAddrNo(String addrNo) { this.addrNo = addrNo; }
    public String getAddrMoo() { return addrMoo; }
    public void setAddrMoo(String addrMoo) { this.addrMoo = addrMoo; }
    public String getAddrSoi() { return addrSoi; }
    public void setAddrSoi(String addrSoi) { this.addrSoi = addrSoi; }
    public String getAddrYaek() { return addrYaek; }
    public void setAddrYaek(String addrYaek) { this.addrYaek = addrYaek; }
    public String getAddrRoad() { return addrRoad; }
    public void setAddrRoad(String addrRoad) { this.addrRoad = addrRoad; }
    public String getAddrProvince() { return addrProvince; }
    public void setAddrProvince(String addrProvince) { this.addrProvince = addrProvince; }
    public String getAddrDistrict() { return addrDistrict; }
    public void setAddrDistrict(String addrDistrict) { this.addrDistrict = addrDistrict; }
    public String getAddrSubdistrict() { return addrSubdistrict; }
    public void setAddrSubdistrict(String addrSubdistrict) { this.addrSubdistrict = addrSubdistrict; }
    public String getAddrPostcode() { return addrPostcode; }
    public void setAddrPostcode(String addrPostcode) { this.addrPostcode = addrPostcode; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public BigDecimal getTotalTax() { return totalTax; }
    public void setTotalTax(BigDecimal totalTax) { this.totalTax = totalTax; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public List<WhtCertificateItem> getItems() { return items; }
    public void setItems(List<WhtCertificateItem> items) { this.items = items; }
}
