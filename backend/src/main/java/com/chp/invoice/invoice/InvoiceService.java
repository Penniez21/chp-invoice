package com.chp.invoice.invoice;

import com.chp.invoice.document.DocumentNumbers;
import com.chp.invoice.document.DocumentOwner;
import com.chp.invoice.document.DocumentTotals;
import com.chp.invoice.document.PaymentMethod;
import com.chp.invoice.invoice.dto.InvoiceRequest;
import com.chp.invoice.invoice.dto.NextNumbersResponse;
import com.chp.invoice.issuer.Issuer;
import com.chp.invoice.issuer.IssuerRepository;
import com.chp.invoice.quotation.VatMode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
public class InvoiceService {

    private static final int MONEY_SCALE = 2;

    /** อัตรา VAT เมื่อ request ไม่ได้ระบุมา */
    private static final BigDecimal DEFAULT_VAT_RATE = new BigDecimal("7.00");

    private final InvoiceRepository repository;
    private final IssuerRepository issuers;

    public InvoiceService(InvoiceRepository repository, IssuerRepository issuers) {
        this.repository = repository;
        this.issuers = issuers;
    }

    @Transactional(readOnly = true)
    public List<Invoice> findAll() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Invoice findById(Long id) {
        return repository.findWithItemsById(id)
                .orElseThrow(() -> new InvoiceNotFoundException(id));
    }

    /**
     * ออกเลขรันถัดไปของ "เลขที่ใบแจ้งหนี้" และ "หมายเลขสั่งซื้อ" ของผู้ออกรายนั้น — แต่ละบริษัท/บุคคลรันเลขของตัวเอง (ดู DocumentOwner)
     * เลขที่ใบแจ้งหนี้ใช้คำนำหน้า/เลขเริ่มที่ตั้งไว้กับผู้ออกรายนั้น (ตั้งค่า → ผู้ออก) · ไม่ได้บันทึกผู้ออกไว้ = ค่าเริ่มต้น 001…
     * หมายเลขสั่งซื้อเป็นเลข 3 หลักเสมอ · ไม่ระบุผู้ออก = รันรวมทุกใบแบบเดิม
     */
    @Transactional(readOnly = true)
    public NextNumbersResponse nextNumbers(String issuerTaxId, String issuerName) {
        DocumentOwner owner = new DocumentOwner(issuerTaxId, issuerName);
        List<String> invoiceNos = new ArrayList<>();
        List<String> poNos = new ArrayList<>();
        for (Object[] row : repository.findNumbersWithIssuer()) {
            if (!owner.owns((String) row[2], (String) row[3])) continue;
            invoiceNos.add((String) row[0]);
            if (row[1] != null) poNos.add((String) row[1]);
        }
        Issuer saved = issuers.findOwner(owner);
        String prefix = saved == null ? Issuer.DEFAULT_INVOICE_PREFIX : saved.getInvoicePrefix();
        int start = saved == null ? Issuer.DEFAULT_INVOICE_START : saved.getInvoiceStart();
        return new NextNumbersResponse(
                DocumentNumbers.next(invoiceNos, prefix, start),
                DocumentNumbers.next(poNos, "", 1));
    }

    @Transactional
    public Invoice create(InvoiceRequest req) {
        Invoice inv = new Invoice();
        apply(inv, req);
        return repository.save(inv);
    }

    @Transactional
    public Invoice update(Long id, InvoiceRequest req) {
        Invoice inv = findById(id);
        inv.getItems().clear();
        apply(inv, req);
        return repository.save(inv);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new InvoiceNotFoundException(id);
        }
        repository.deleteById(id);
    }

    /** เขียนข้อมูลจาก request ลง entity + คำนวณยอดใหม่ทั้งหมดฝั่งเซิร์ฟเวอร์ */
    private void apply(Invoice inv, InvoiceRequest req) {
        inv.setInvoiceNo(req.invoiceNo());
        inv.setPoNo(req.poNo());
        inv.setProject(trimOrNull(req.project()));
        inv.setIssueDate(req.issueDate());
        inv.setDueDate(req.dueDate());

        inv.setIssuerName(req.issuerName());
        inv.setIssuerTaxId(req.issuerTaxId());
        inv.setIssuerAddress(req.issuerAddress());
        inv.setIssuerEmail(req.issuerEmail());
        inv.setIssuerPhone(req.issuerPhone());

        inv.setRecipientName(req.recipientName());
        inv.setRecipientTaxId(req.recipientTaxId());
        inv.setRecipientAddress(req.recipientAddress());
        inv.setRecipientPhone(req.recipientPhone());

        BigDecimal subTotal = BigDecimal.ZERO;
        int order = 0;
        for (InvoiceRequest.Item itemReq : req.items()) {
            BigDecimal qty = nz(itemReq.quantity());
            BigDecimal unit = nz(itemReq.unitPrice());
            BigDecimal lineTotal = qty.multiply(unit).setScale(MONEY_SCALE, RoundingMode.HALF_UP);

            InvoiceItem item = new InvoiceItem();
            item.setDescription(itemReq.description());
            item.setQuantity(qty);
            item.setUnitPrice(unit);
            item.setLineTotal(lineTotal);
            item.setSortOrder(order++);
            inv.addItem(item);

            subTotal = subTotal.add(lineTotal);
        }
        subTotal = subTotal.setScale(MONEY_SCALE, RoundingMode.HALF_UP);

        // VAT 3 แบบ + ภาษีหัก ณ ที่จ่ายจากราคาก่อน VAT — กติกาเดียวกับใบเสร็จ ดู DocumentTotals
        VatMode vatMode = req.vatMode() == null ? VatMode.INCLUDED : req.vatMode();
        BigDecimal vatRate = req.vatRate() == null ? DEFAULT_VAT_RATE : req.vatRate();
        BigDecimal whtRate = nz(req.whtRate());
        DocumentTotals totals = DocumentTotals.compute(subTotal, vatMode, vatRate, whtRate);

        inv.setSubTotal(subTotal);
        inv.setVatMode(vatMode);
        inv.setVatRate(vatRate);
        inv.setBeforeVat(totals.beforeVat());
        inv.setVatAmount(totals.vatAmount());
        inv.setGrandTotal(totals.grandTotal());
        inv.setWhtRate(whtRate);
        inv.setWhtAmount(totals.whtAmount());
        inv.setNetTotal(totals.netTotal());

        // รายละเอียดเช็คเก็บเฉพาะเมื่อเลือกเช็ค — เปลี่ยนเป็นเงินสดแล้วไม่ให้ค้างข้อมูลเช็คเก่า
        boolean cheque = req.paymentMethod() == PaymentMethod.CHEQUE;
        inv.setPaymentMethod(req.paymentMethod());
        inv.setChequeBank(cheque ? trimOrNull(req.chequeBank()) : null);
        inv.setChequeBranch(cheque ? trimOrNull(req.chequeBranch()) : null);
        inv.setChequeNo(cheque ? trimOrNull(req.chequeNo()) : null);
        inv.setChequeDate(cheque ? req.chequeDate() : null);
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
