package com.chp.invoice.wht;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WhtCertificateRepository extends JpaRepository<WhtCertificate, Long> {

    /** ใหม่สุดก่อน: ตามวันที่ออกหนังสือ แล้วตามลำดับที่บันทึก */
    @EntityGraph(attributePaths = "items")
    List<WhtCertificate> findAllByOrderByIssueDateDescIdDesc();

    @EntityGraph(attributePaths = "items")
    Optional<WhtCertificate> findWithItemsById(Long id);
}
