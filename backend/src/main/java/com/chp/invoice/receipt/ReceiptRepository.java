package com.chp.invoice.receipt;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {

    @EntityGraph(attributePaths = "items")
    List<Receipt> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "items")
    Optional<Receipt> findWithItemsById(Long id);

    // สำหรับออกเลขรันไม่ให้ซ้ำ — ดึงเฉพาะเลขที่กับผู้ออกมาคำนวณในหน่วยความจำ (แยกตามผู้ออกด้วย DocumentOwner)
    // แถวละ [เลขที่ใบเสร็จ, หมายเลขสั่งซื้อ, เลขผู้เสียภาษีผู้ออก, ชื่อผู้ออก]
    @Query("select r.receiptNo, r.poNo, r.issuerTaxId, r.issuerName from Receipt r")
    List<Object[]> findNumbersWithIssuer();
}
