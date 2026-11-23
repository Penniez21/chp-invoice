package com.chp.invoice.wht.dto;

import com.chp.invoice.wht.WhtCertificate;
import com.chp.invoice.wht.WhtCondition;
import com.chp.invoice.wht.WhtFormType;
import com.chp.invoice.wht.WhtIncomeType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** หนังสือรับรองการหักภาษี ณ ที่จ่าย ที่ส่งกลับให้ frontend (รวมภาษีที่คำนวณแล้ว) */
public record WhtCertificateResponse(
        Long id,
        String bookNo,
        String certNo,
        String sequenceNo,
        WhtFormType formType,
        LocalDate issueDate,
        String payerName,
        String payerTaxId,
        String payerAddress,
        String payeeTaxId,
        String payeeTitle,
        String payeeFirstName,
        String payeeMiddleName,
        String payeeLastName,
        String addrBuilding,
        String addrRoom,
        String addrFloor,
        String addrVillage,
        String addrNo,
        String addrMoo,
        String addrSoi,
        String addrYaek,
        String addrRoad,
        String addrProvince,
        String addrDistrict,
        String addrSubdistrict,
        String addrPostcode,
        BigDecimal totalAmount,
        BigDecimal totalTax,
        LocalDateTime createdAt,
        List<Item> items
) {
    public record Item(
            LocalDate payDate,
            WhtIncomeType incomeType,
            String incomeNote,
            BigDecimal amount,
            String taxRate,
            BigDecimal tax,
            WhtCondition condition
    ) {
    }

    public static WhtCertificateResponse from(WhtCertificate c) {
        List<Item> items = c.getItems().stream()
                .map(it -> new Item(it.getPayDate(), it.getIncomeType(), it.getIncomeNote(),
                        it.getAmount(), it.getTaxRate(), it.getTax(), it.getCondition()))
                .toList();
        return new WhtCertificateResponse(
                c.getId(), c.getBookNo(), c.getCertNo(), c.getSequenceNo(), c.getFormType(), c.getIssueDate(),
                c.getPayerName(), c.getPayerTaxId(), c.getPayerAddress(),
                c.getPayeeTaxId(), c.getPayeeTitle(), c.getPayeeFirstName(), c.getPayeeMiddleName(), c.getPayeeLastName(),
                c.getAddrBuilding(), c.getAddrRoom(), c.getAddrFloor(), c.getAddrVillage(), c.getAddrNo(), c.getAddrMoo(),
                c.getAddrSoi(), c.getAddrYaek(), c.getAddrRoad(),
                c.getAddrProvince(), c.getAddrDistrict(), c.getAddrSubdistrict(), c.getAddrPostcode(),
                c.getTotalAmount(), c.getTotalTax(), c.getCreatedAt(), items
        );
    }
}
