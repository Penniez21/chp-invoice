package com.chp.invoice.quotation;

import com.chp.invoice.document.DocumentNumbers;
import com.chp.invoice.document.DocumentOwner;
import com.chp.invoice.quotation.dto.NextQuotationNoResponse;
import com.chp.invoice.quotation.dto.QuotationRequest;
import com.chp.invoice.quoter.Quoter;
import com.chp.invoice.quoter.QuoterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
public class QuotationService {

    private static final int MONEY_SCALE = 2;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final QuotationRepository repository;
    private final QuoterRepository quoters;

    public QuotationService(QuotationRepository repository, QuoterRepository quoters) {
        this.repository = repository;
        this.quoters = quoters;
    }

    @Transactional(readOnly = true)
    public List<Quotation> findAll() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Quotation findById(Long id) {
        return repository.findWithItemsById(id)
                .orElseThrow(() -> new QuotationNotFoundException(id));
    }

    /**
     * เลขที่ใบเสนอราคาถัดไปของผู้เสนอราคารายนั้น (แต่ละรายรันเลขของตัวเอง — ดู DocumentOwner)
     * ใช้คำนำหน้า/เลขเริ่มที่ตั้งไว้กับผู้เสนอราคารายนั้น (ตั้งค่า → ผู้เสนอราคา) · ไม่ได้บันทึกไว้ = PSPO-001…
     * เช่น มี PSPO-066 อยู่แล้ว → PSPO-067 · ไม่ระบุผู้เสนอราคา = รันรวมทุกใบแบบเดิม
     * ผู้ใช้ยังแก้เลขเองได้ในฟอร์ม — เลขรูปแบบอื่นที่พิมพ์เองจะไม่ถูกนับเป็นเลขรัน
     */
    @Transactional(readOnly = true)
    public NextQuotationNoResponse nextQuotationNo(String sellerTaxId, String sellerName) {
        DocumentOwner owner = new DocumentOwner(sellerTaxId, sellerName);
        List<String> quotationNos = new ArrayList<>();
        for (Object[] row : repository.findNumbersWithSeller()) {
            if (owner.owns((String) row[1], (String) row[2])) quotationNos.add((String) row[0]);
        }
        Quoter saved = quoters.findOwner(owner);
        String prefix = saved == null ? Quoter.DEFAULT_QUOTATION_PREFIX : saved.getQuotationPrefix();
        int start = saved == null ? Quoter.DEFAULT_QUOTATION_START : saved.getQuotationStart();
        return new NextQuotationNoResponse(DocumentNumbers.next(quotationNos, prefix, start));
    }

    /** เลขที่ใบเสนอราคาถัดไปแบบค่าเริ่มต้น (PSPO- + เลขรัน 3 หลัก) */
    static String nextRunning(List<String> existing) {
        return DocumentNumbers.next(existing, Quoter.DEFAULT_QUOTATION_PREFIX, Quoter.DEFAULT_QUOTATION_START);
    }

    @Transactional
    public Quotation create(QuotationRequest req) {
        Quotation q = new Quotation();
        apply(q, req);
        return repository.save(q);
    }

    @Transactional
    public Quotation update(Long id, QuotationRequest req) {
        Quotation q = findById(id);
        q.getItems().clear();
        apply(q, req);
        return repository.save(q);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new QuotationNotFoundException(id);
        }
        repository.deleteById(id);
    }

    /** เขียนข้อมูลจาก request ลง entity + คำนวณยอดใหม่ทั้งหมดฝั่งเซิร์ฟเวอร์ */
    private void apply(Quotation q, QuotationRequest req) {
        q.setQuotationNo(req.quotationNo().trim());
        q.setIssueDate(req.issueDate());
        q.setCustomerNo(trimOrNull(req.customerNo()));
        q.setProject(trimOrNull(req.project()));
        q.setLocation(trimOrNull(req.location()));

        q.setSellerName(req.sellerName().trim());
        q.setSellerTaxId(trimOrNull(req.sellerTaxId()));
        q.setSellerAddress(trimOrNull(req.sellerAddress()));
        q.setSellerPhone(trimOrNull(req.sellerPhone()));
        q.setSellerEmail(trimOrNull(req.sellerEmail()));
        q.setSellerLogo(logoOrSavedQuoters(trimOrNull(req.sellerLogo()), q.getSellerName(), q.getSellerTaxId()));
        q.setSellerContactName(trimOrNull(req.sellerContactName()));
        q.setSellerContactPhone(trimOrNull(req.sellerContactPhone()));
        q.setSellerContactEmail(trimOrNull(req.sellerContactEmail()));

        q.setCustomerName(req.customerName().trim());
        q.setCustomerTaxId(trimOrNull(req.customerTaxId()));
        q.setCustomerAddress(trimOrNull(req.customerAddress()));
        q.setCustomerAttn(trimOrNull(req.customerAttn()));
        q.setCustomerPhone(trimOrNull(req.customerPhone()));
        q.setCustomerEmail(trimOrNull(req.customerEmail()));

        q.setRemark(trimOrNull(req.remark()));

        BigDecimal itemsTotal = BigDecimal.ZERO;
        int order = 0;
        for (QuotationRequest.Item itemReq : req.items()) {
            BigDecimal qty = nz(itemReq.quantity());
            BigDecimal unit = nz(itemReq.unitPrice());
            BigDecimal lineTotal = qty.multiply(unit).setScale(MONEY_SCALE, RoundingMode.HALF_UP);

            QuotationItem item = new QuotationItem();
            item.setDescription(itemReq.description().trim());
            item.setDetails(trimOrNull(itemReq.details()));
            item.setQuantity(qty);
            item.setUnit(trimOrNull(itemReq.unit()));
            item.setUnitPrice(unit);
            item.setLineTotal(lineTotal);
            item.setSortOrder(order++);
            q.addItem(item);

            itemsTotal = itemsTotal.add(lineTotal);
        }
        itemsTotal = itemsTotal.setScale(MONEY_SCALE, RoundingMode.HALF_UP);

        VatMode mode = req.vatMode();
        BigDecimal rate = nz(req.vatRate());
        BigDecimal beforeVat;
        BigDecimal vatAmount;
        BigDecimal grandTotal;
        switch (mode) {
            case INCLUDED -> {
                // ราคารวม VAT แล้ว: ถอดมูลค่าก่อน VAT = ยอดรวม × 100 / (100 + อัตรา) แล้ว VAT = ส่วนต่าง
                // ใช้ส่วนต่างแทนการคูณอัตราตรง ๆ เพื่อให้ ก่อน VAT + VAT = ยอดรวม พอดีทุกสตางค์
                grandTotal = itemsTotal;
                beforeVat = itemsTotal.multiply(HUNDRED)
                        .divide(HUNDRED.add(rate), MONEY_SCALE, RoundingMode.HALF_UP);
                vatAmount = grandTotal.subtract(beforeVat);
            }
            case EXCLUDED -> {
                beforeVat = itemsTotal;
                vatAmount = itemsTotal.multiply(rate).divide(HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
                grandTotal = beforeVat.add(vatAmount);
            }
            default -> {
                beforeVat = itemsTotal;
                vatAmount = BigDecimal.ZERO.setScale(MONEY_SCALE);
                grandTotal = itemsTotal;
            }
        }

        q.setVatMode(mode);
        q.setVatRate(rate);
        q.setItemsTotal(itemsTotal);
        q.setBeforeVat(beforeVat);
        q.setVatAmount(vatAmount);
        q.setGrandTotal(grandTotal);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /**
     * โลโก้จัดการที่เมนูผู้เสนอราคาเท่านั้น (ฟอร์มใบเสนอราคาไม่มีช่องโลโก้ — ผู้ใช้ขอ)
     * ใบที่ไม่ได้ส่งโลโก้มา เช่น พิมพ์ชื่อผู้เสนอราคาเองแทนการเลือกจาก dropdown
     * ใช้โลโก้ของผู้เสนอราคาที่บันทึกไว้ซึ่งชื่อ + เลขภาษีตรงกัน
     */
    private String logoOrSavedQuoters(String logo, String sellerName, String sellerTaxId) {
        if (logo != null) return logo;
        return (sellerTaxId == null
                ? quoters.findFirstByNameAndTaxIdIsNullAndLogoIsNotNull(sellerName)
                : quoters.findFirstByNameAndTaxIdAndLogoIsNotNull(sellerName, sellerTaxId))
                .map(Quoter::getLogo)
                .orElse(null);
    }

    private static String trimOrNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
