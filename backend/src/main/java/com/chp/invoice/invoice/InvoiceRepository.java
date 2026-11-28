package com.chp.invoice.invoice;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @EntityGraph(attributePaths = "items")
    List<Invoice> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "items")
    Optional<Invoice> findWithItemsById(Long id);

    // สำหรับออกเลขรันไม่ให้ซ้ำ — ดึงเฉพาะเลขที่กับผู้ออกมาคำนวณในหน่วยความจำ (แยกตามผู้ออกด้วย DocumentOwner)
    // แถวละ [เลขที่ใบแจ้งหนี้, หมายเลขสั่งซื้อ, เลขผู้เสียภาษีผู้ออก, ชื่อผู้ออก]
    @Query("select i.invoiceNo, i.poNo, i.issuerTaxId, i.issuerName from Invoice i")
    List<Object[]> findNumbersWithIssuer();
}
