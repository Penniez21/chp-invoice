package com.chp.invoice.receipt;

import com.chp.invoice.document.DocumentNumbers;
import com.chp.invoice.document.DocumentOwner;
import com.chp.invoice.document.DocumentTotals;
import com.chp.invoice.document.PaymentMethod;
import com.chp.invoice.issuer.Issuer;
import com.chp.invoice.issuer.IssuerRepository;
import com.chp.invoice.quotation.VatMode;
import com.chp.invoice.receipt.dto.ReceiptNextNumbersResponse;
import com.chp.invoice.receipt.dto.ReceiptRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** ใบเสร็จรับเงิน — การคำนวณยอดเหมือน InvoiceService ทุกอย่าง ต่างกันแค่รูปแบบเลขที่ (PS-032, …) */
@Service
public class ReceiptService {

    private static final int MONEY_SCALE = 2;

    /** อัตรา VAT เมื่อ request ไม่ได้ระบุมา */
    private static final BigDecimal DEFAULT_VAT_RATE = new BigDecimal("7.00");

    private final ReceiptRepository repository;
    private final IssuerRepository issuers;

    public ReceiptService(ReceiptRepository repository, IssuerRepository issuers) {
        this.repository = repository;
        this.issuers = issuers;
    }

    @Transactional(readOnly = true)
    public List<Receipt> findAll() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Receipt findById(Long id) {
        return repository.findWithItemsById(id)
                .orElseThrow(() -> new ReceiptNotFoundException(id));
    }

    /**
     * เลขรันถัดไปที่ยังไม่ซ้ำในตารางใบเสร็จของผู้ออกรายนั้น (รันแยกจากใบแจ้งหนี้ และแยกตามผู้ออก — ดู DocumentOwner)
     * - เลขที่ใบเสร็จรับเงิน / ใบกำกับภาษี: คำนำหน้า/เลขเริ่มที่ตั้งไว้กับผู้ออกรายนั้น (ตั้งค่า → ผู้ออก)
     *   ไม่ได้บันทึกผู้ออกไว้ = ค่าเริ่มต้น PS-032… (ระบบเดิมออกไปถึง PS-031)
     * - หมายเลขสั่งซื้อ: เลข 3 หลักเติมศูนย์หน้า (001, 002, ...) เหมือนใบแจ้งหนี้
     * ไม่ระบุผู้ออก = รันรวมทุกใบแบบเดิม
     */
    @Transactional(readOnly = true)
    public ReceiptNextNumbersResponse nextNumbers(String issuerTaxId, String issuerName) {
        DocumentOwner owner = new DocumentOwner(issuerTaxId, issuerName);
        List<String> receiptNos = new ArrayList<>();
        List<String> poNos = new ArrayList<>();
        for (Object[] row : repository.findNumbersWithIssuer()) {
            if (!owner.owns((String) row[2], (String) row[3])) continue;
            receiptNos.add((String) row[0]);
            if (row[1] != null) poNos.add((String) row[1]);
        }
        Issuer saved = issuers.findOwner(owner);
        String prefix = saved == null ? Issuer.DEFAULT_RECEIPT_PREFIX : saved.getReceiptPrefix();
        int start = saved == null ? Issuer.DEFAULT_RECEIPT_START : saved.getReceiptStart();
        return new ReceiptNextNumbersResponse(
                DocumentNumbers.next(receiptNos, prefix, start),
                DocumentNumbers.next(poNos, "", 1));
    }

    @Transactional
    public Receipt create(ReceiptRequest req) {
        Receipt r = new Receipt();
        apply(r, req);
        return repository.save(r);
    }

    @Transactional
    public Receipt update(Long id, ReceiptRequest req) {
        Receipt r = findById(id);
        r.getItems().clear();
        apply(r, req);
        return repository.save(r);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ReceiptNotFoundException(id);
        }
        repository.deleteById(id);
    }

    /** เขียนข้อมูลจาก request ลง entity + คำนวณยอดใหม่ทั้งหมดฝั่งเซิร์ฟเวอร์ */
    private void apply(Receipt r, ReceiptRequest req) {
        r.setReceiptNo(req.receiptNo());
        r.setPoNo(req.poNo());
        r.setProject(trimOrNull(req.project()));
        r.setIssueDate(req.issueDate());
        r.setDueDate(req.dueDate());

        r.setIssuerName(req.issuerName());
        r.setIssuerTaxId(req.issuerTaxId());
        r.setIssuerBranch(trimOrNull(req.issuerBranch()));
        r.setIssuerAddress(req.issuerAddress());
        r.setIssuerEmail(req.issuerEmail());
        r.setIssuerPhone(req.issuerPhone());

        r.setRecipientName(req.recipientName());
        r.setRecipientTaxId(req.recipientTaxId());
        r.setRecipientBranch(trimOrNull(req.recipientBranch()));
        r.setRecipientAddress(req.recipientAddress());
        r.setRecipientPhone(req.recipientPhone());

        BigDecimal subTotal = BigDecimal.ZERO;
        int order = 0;
        for (ReceiptRequest.Item itemReq : req.items()) {
            BigDecimal qty = nz(itemReq.quantity());
            BigDecimal unit = nz(itemReq.unitPrice());
            BigDecimal lineTotal = qty.multiply(unit).setScale(MONEY_SCALE, RoundingMode.HALF_UP);

            ReceiptItem item = new ReceiptItem();
            item.setDescription(itemReq.description());
            item.setQuantity(qty);
            item.setUnitPrice(unit);
            item.setLineTotal(lineTotal);
            item.setSortOrder(order++);
            r.addItem(item);

            subTotal = subTotal.add(lineTotal);
        }
        subTotal = subTotal.setScale(MONEY_SCALE, RoundingMode.HALF_UP);

        // VAT 3 แบบ + ภาษีหัก ณ ที่จ่ายจากราคาก่อน VAT — กติกาเดียวกับใบแจ้งหนี้ ดู DocumentTotals
        VatMode vatMode = req.vatMode() == null ? VatMode.INCLUDED : req.vatMode();
        BigDecimal vatRate = req.vatRate() == null ? DEFAULT_VAT_RATE : req.vatRate();
        BigDecimal whtRate = nz(req.whtRate());
        DocumentTotals totals = DocumentTotals.compute(subTotal, vatMode, vatRate, whtRate);

        r.setSubTotal(subTotal);
        r.setVatMode(vatMode);
        r.setVatRate(vatRate);
        r.setBeforeVat(totals.beforeVat());
        r.setVatAmount(totals.vatAmount());
        r.setGrandTotal(totals.grandTotal());
        r.setWhtRate(whtRate);
        r.setWhtAmount(totals.whtAmount());
        r.setNetTotal(totals.netTotal());

        // ใบกำกับภาษีต้องแสดง VAT — เลือก "ไม่มี VAT" แล้วออกเป็นใบกำกับภาษีไม่ได้
        r.setTaxInvoice(Boolean.TRUE.equals(req.taxInvoice()) && vatMode != VatMode.NONE);

        // รายละเอียดเช็คเก็บเฉพาะเมื่อเลือกเช็ค — เปลี่ยนเป็นเงินสดแล้วไม่ให้ค้างข้อมูลเช็คเก่า
        boolean cheque = req.paymentMethod() == PaymentMethod.CHEQUE;
        r.setPaymentMethod(req.paymentMethod());
        r.setChequeBank(cheque ? trimOrNull(req.chequeBank()) : null);
        r.setChequeBranch(cheque ? trimOrNull(req.chequeBranch()) : null);
        r.setChequeNo(cheque ? trimOrNull(req.chequeNo()) : null);
        r.setChequeDate(cheque ? req.chequeDate() : null);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static String trimOrNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
