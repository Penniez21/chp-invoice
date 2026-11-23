package com.chp.invoice.wht;

import com.chp.invoice.web.BadRequestException;
import com.chp.invoice.wht.dto.WhtCertificateRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;

/** หนังสือรับรองการหักภาษี ณ ที่จ่าย (50 ทวิ) — ภาษีแต่ละรายการคำนวณที่นี่ ไม่เชื่อยอดจาก client */
@Service
public class WhtCertificateService {

    private static final int MONEY_SCALE = 2;

    /** อัตราที่หน้ากรอก ภ.ง.ด.3 ของกรมสรรพากรให้เลือก (ร้อยละ) */
    private static final Set<String> NUMERIC_RATES = Set.of("0.5", "0.75", "1", "2", "3", "5", "10", "15");
    /** ไม่หัก ณ ที่จ่าย — ภาษี 0 */
    static final String RATE_NONE = "NONE";
    /** อัตราก้าวหน้า — ผู้ใช้กรอกยอดภาษีเอง */
    static final String RATE_PROGRESSIVE = "PROGRESSIVE";

    private final WhtCertificateRepository repository;

    public WhtCertificateService(WhtCertificateRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<WhtCertificate> findAll() {
        return repository.findAllByOrderByIssueDateDescIdDesc();
    }

    @Transactional(readOnly = true)
    public WhtCertificate findById(Long id) {
        return repository.findWithItemsById(id)
                .orElseThrow(() -> new WhtCertificateNotFoundException(id));
    }

    @Transactional
    public WhtCertificate create(WhtCertificateRequest req) {
        WhtCertificate c = new WhtCertificate();
        apply(c, req);
        return repository.save(c);
    }

    @Transactional
    public WhtCertificate update(Long id, WhtCertificateRequest req) {
        WhtCertificate c = findById(id);
        c.getItems().clear();
        apply(c, req);
        return repository.save(c);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new WhtCertificateNotFoundException(id);
        }
        repository.deleteById(id);
    }

    private void apply(WhtCertificate c, WhtCertificateRequest req) {
        c.setBookNo(trimOrNull(req.bookNo()));
        c.setCertNo(trimOrNull(req.certNo()));
        c.setSequenceNo(trimOrNull(req.sequenceNo()));
        c.setFormType(req.formType() == null ? WhtFormType.PND3 : req.formType());
        c.setIssueDate(req.issueDate());

        c.setPayerName(req.payerName().trim());
        c.setPayerTaxId(trimOrNull(req.payerTaxId()));
        c.setPayerAddress(trimOrNull(req.payerAddress()));

        c.setPayeeTaxId(req.payeeTaxId().trim());
        c.setPayeeTitle(trimOrNull(req.payeeTitle()));
        c.setPayeeFirstName(req.payeeFirstName().trim());
        c.setPayeeMiddleName(trimOrNull(req.payeeMiddleName()));
        c.setPayeeLastName(trimOrNull(req.payeeLastName()));
        c.setAddrBuilding(trimOrNull(req.addrBuilding()));
        c.setAddrRoom(trimOrNull(req.addrRoom()));
        c.setAddrFloor(trimOrNull(req.addrFloor()));
        c.setAddrVillage(trimOrNull(req.addrVillage()));
        c.setAddrNo(trimOrNull(req.addrNo()));
        c.setAddrMoo(trimOrNull(req.addrMoo()));
        c.setAddrSoi(trimOrNull(req.addrSoi()));
        c.setAddrYaek(trimOrNull(req.addrYaek()));
        c.setAddrRoad(trimOrNull(req.addrRoad()));
        c.setAddrProvince(trimOrNull(req.addrProvince()));
        c.setAddrDistrict(trimOrNull(req.addrDistrict()));
        c.setAddrSubdistrict(trimOrNull(req.addrSubdistrict()));
        c.setAddrPostcode(trimOrNull(req.addrPostcode()));

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;
        int order = 0;
        for (WhtCertificateRequest.Item r : req.items()) {
            String note = trimOrNull(r.incomeNote());
            if (r.incomeType() == WhtIncomeType.OTHER && note == null) {
                throw new BadRequestException("กรุณาระบุประเภทเงินได้ในช่อง \"อื่น ๆ (ระบุ)\"");
            }
            BigDecimal amount = r.amount().setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            String rate = normalizeRate(r.taxRate());
            BigDecimal tax = taxFor(amount, rate, r.tax());

            WhtCertificateItem item = new WhtCertificateItem();
            item.setPayDate(r.payDate());
            item.setIncomeType(r.incomeType());
            // ข้อความ "อื่น ๆ" เก็บเฉพาะประเภทอื่น ๆ — เปลี่ยนประเภทแล้วไม่ให้ค้างข้อความเก่า
            item.setIncomeNote(r.incomeType() == WhtIncomeType.OTHER ? note : null);
            item.setAmount(amount);
            item.setTaxRate(rate);
            item.setTax(tax);
            item.setCondition(r.condition() == null ? WhtCondition.WITHHOLD : r.condition());
            item.setSortOrder(order++);
            c.addItem(item);

            totalAmount = totalAmount.add(amount);
            totalTax = totalTax.add(tax);
        }
        c.setTotalAmount(totalAmount);
        c.setTotalTax(totalTax);
    }

    /** "3.00" → "3" · "0.50" → "0.5" · NONE / PROGRESSIVE คงเดิม — อัตรานอกรายการ → 400 */
    static String normalizeRate(String raw) {
        String t = raw.trim().toUpperCase();
        if (RATE_NONE.equals(t) || RATE_PROGRESSIVE.equals(t)) return t;
        try {
            String n = new BigDecimal(t).stripTrailingZeros().toPlainString();
            if (NUMERIC_RATES.contains(n)) return n;
        } catch (NumberFormatException ignored) {
            // ตกไปแจ้งข้อผิดพลาดด้านล่าง
        }
        throw new BadRequestException("อัตราภาษีไม่ถูกต้อง — เลือกได้ 0.5, 0.75, 1, 2, 3, 5, 10, 15 ไม่หัก ณ ที่จ่าย หรือก้าวหน้า");
    }

    /** ภาษีที่หัก = เงินได้ × อัตรา ÷ 100 ปัด 2 ตำแหน่ง · ไม่หัก = 0 · ก้าวหน้า = ยอดที่ผู้ใช้กรอก (0 ถึงเงินได้) */
    static BigDecimal taxFor(BigDecimal amount, String rate, BigDecimal entered) {
        if (RATE_NONE.equals(rate)) return BigDecimal.ZERO.setScale(MONEY_SCALE);
        if (RATE_PROGRESSIVE.equals(rate)) {
            if (entered == null) {
                throw new BadRequestException("อัตราก้าวหน้า — กรุณากรอกจำนวนเงินภาษีที่หัก");
            }
            BigDecimal tax = entered.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            if (tax.signum() < 0 || tax.compareTo(amount) > 0) {
                throw new BadRequestException("จำนวนเงินภาษีที่หักต้องไม่ติดลบ และไม่เกินจำนวนเงินได้ที่จ่าย");
            }
            return tax;
        }
        return amount.multiply(new BigDecimal(rate))
                .divide(BigDecimal.valueOf(100), MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static String trimOrNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
