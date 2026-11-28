package com.chp.invoice.issuer;

import com.chp.invoice.document.DocumentOwner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IssuerRepository extends JpaRepository<Issuer, Long> {
    List<Issuer> findAllByOrderByNameAsc();

    /**
     * ผู้ออกที่บันทึกไว้ซึ่งตรงกับเจ้าของเลขรัน (ใช้คำนำหน้า/เลขเริ่มของรายนั้น) — ไม่มี = null
     * เลขผู้เสียภาษีตรงกันหลายราย (เช่น บันทึกไว้หลายสาขา) → เลือกรายที่ชื่อตรงกันด้วยก่อน · ดู DocumentOwner
     */
    default Issuer findOwner(DocumentOwner owner) {
        if (owner.isAnyone()) return null;
        Issuer first = null;
        for (Issuer i : findAllByOrderByNameAsc()) {
            if (!owner.owns(i.getTaxId(), i.getName())) continue;
            if (new DocumentOwner(null, i.getName()).name().equals(owner.name())) return i;
            if (first == null) first = i;
        }
        return first;
    }
}
