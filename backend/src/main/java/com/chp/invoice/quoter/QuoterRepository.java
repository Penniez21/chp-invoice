package com.chp.invoice.quoter;

import com.chp.invoice.document.DocumentOwner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuoterRepository extends JpaRepository<Quoter, Long> {
    List<Quoter> findAllByOrderByNameAsc();

    // ผู้เสนอราคาที่มีโลโก้ ตามชื่อ + เลขภาษี — แยกเคสไม่มีเลขภาษี เพราะ "= null" ใน SQL ไม่เคยเป็นจริง
    Optional<Quoter> findFirstByNameAndTaxIdAndLogoIsNotNull(String name, String taxId);

    Optional<Quoter> findFirstByNameAndTaxIdIsNullAndLogoIsNotNull(String name);

    /**
     * ผู้เสนอราคาที่บันทึกไว้ซึ่งตรงกับเจ้าของเลขรัน (ใช้คำนำหน้า/เลขเริ่มของรายนั้น) — ไม่มี = null
     * เลขผู้เสียภาษีตรงกันหลายราย → เลือกรายที่ชื่อตรงกันด้วยก่อน · ดู DocumentOwner
     */
    default Quoter findOwner(DocumentOwner owner) {
        if (owner.isAnyone()) return null;
        Quoter first = null;
        for (Quoter q : findAllByOrderByNameAsc()) {
            if (!owner.owns(q.getTaxId(), q.getName())) continue;
            if (new DocumentOwner(null, q.getName()).name().equals(owner.name())) return q;
            if (first == null) first = q;
        }
        return first;
    }
}
