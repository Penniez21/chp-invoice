package com.chp.invoice.expense;

import com.chp.invoice.expense.dto.ExpenseRequest;
import com.chp.invoice.expense.dto.ExpenseSummaryResponse;
import com.chp.invoice.expense.dto.ExpenseSummaryResponse.Bucket;
import com.chp.invoice.expense.dto.ExpenseSummaryResponse.CategoryTotal;
import com.chp.invoice.expense.dto.ExpenseSummaryResponse.ProjectTotal;
import com.chp.invoice.document.DocumentTotals;
import com.chp.invoice.quotation.VatMode;
import com.chp.invoice.web.BadRequestException;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * บันทึกรายจ่ายรายโครงการ + สรุปยอดรายวัน / รายเดือน / รายปี
 * รวมยอดในหน่วยความจำ (ไม่ใช้ฟังก์ชันวันที่ของ SQL) — ผลเหมือนกันทั้ง H2 / PostgreSQL / MySQL
 */
@Service
public class ExpenseService {

    /** VAT ของรายจ่ายเป็น 7% เสมอ — ผู้ใช้เลือกแค่ว่ายอดที่กรอกรวม VAT แล้ว หรือไม่มี VAT */
    private static final BigDecimal VAT_RATE = new BigDecimal("7.00");

    /** ช่วงวันที่เมื่อไม่ได้ระบุ — ส่งค่าจริงเสมอ (ดูเหตุผลที่ ExpenseRepository) */
    private static final LocalDate MIN_DATE = LocalDate.of(1900, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

    public enum Group { DAY, MONTH, YEAR }

    private final ExpenseRepository repository;
    private final EntityManager em;

    public ExpenseService(ExpenseRepository repository, EntityManager em) {
        this.repository = repository;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public List<Expense> search(LocalDate from, LocalDate to, String project) {
        LocalDate f = from == null ? MIN_DATE : from;
        LocalDate t = to == null ? MAX_DATE : to;
        String p = trimOrNull(project);
        return p == null
                ? repository.findByExpenseDateBetweenOrderByExpenseDateDescIdDesc(f, t)
                : repository.findByProjectAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(p, f, t);
    }

    @Transactional(readOnly = true)
    public Expense findById(Long id) {
        return repository.findById(id).orElseThrow(() -> new ExpenseNotFoundException(id));
    }

    @Transactional
    public Expense create(ExpenseRequest req) {
        Expense e = new Expense();
        apply(e, req);
        return repository.save(e);
    }

    @Transactional
    public Expense update(Long id, ExpenseRequest req) {
        Expense e = findById(id);
        apply(e, req);
        return repository.save(e);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) throw new ExpenseNotFoundException(id);
        repository.deleteById(id);
    }

    /**
     * ชื่อโครงการสำหรับช่องเลือก — จากรายจ่ายที่บันทึกไว้ + ชื่อโครงการในใบแจ้งหนี้ / ใบเสร็จ / ใบเสนอราคา
     * (ผู้ใช้จะได้ไม่ต้องพิมพ์ชื่อเดิมซ้ำ และชื่อตรงกันทุกที่) เรียงตามตัวอักษร
     */
    @Transactional(readOnly = true)
    public List<String> projects() {
        TreeSet<String> names = new TreeSet<>(repository.findDistinctProjects());
        for (String entity : List.of("Invoice", "Receipt", "Quotation")) {
            names.addAll(em.createQuery(
                    "select distinct x.project from " + entity + " x where x.project is not null", String.class)
                    .getResultList());
        }
        return names.stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
    }

    /**
     * สรุปยอด — DAY ต้องมีปี+เดือน · MONTH ต้องมีปี · YEAR ทุกปีที่มีข้อมูล
     * ปี/เดือนเป็น ค.ศ. (frontend แปลงเป็น พ.ศ. ตอนแสดง)
     */
    @Transactional(readOnly = true)
    public ExpenseSummaryResponse summary(Group group, Integer year, Integer month, String project) {
        LocalDate from;
        LocalDate to;
        switch (group) {
            case DAY -> {
                if (year == null || month == null || month < 1 || month > 12) {
                    throw new BadRequestException("สรุปรายวันต้องระบุปีและเดือน");
                }
                YearMonth ym = YearMonth.of(year, month);
                from = ym.atDay(1);
                to = ym.atEndOfMonth();
            }
            case MONTH -> {
                if (year == null) throw new BadRequestException("สรุปรายเดือนต้องระบุปี");
                from = LocalDate.of(year, 1, 1);
                to = LocalDate.of(year, 12, 31);
            }
            default -> {
                from = null;
                to = null;
            }
        }
        List<Expense> rows = search(from, to, project);

        Function<Expense, String> keyOf = switch (group) {
            case DAY -> e -> e.getExpenseDate().toString();
            case MONTH -> e -> YearMonth.from(e.getExpenseDate()).toString();
            case YEAR -> e -> String.valueOf(e.getExpenseDate().getYear());
        };
        // TreeMap = เรียงจากเก่าไปใหม่ · รายเดือนใส่ครบ 12 เดือน (เดือนที่ไม่มีรายจ่ายเป็น 0 กราฟจะได้ไม่ขาดช่วง)
        Map<String, List<Expense>> byKey = new TreeMap<>(rows.stream().collect(Collectors.groupingBy(keyOf)));
        if (group == Group.MONTH) {
            for (int m = 1; m <= 12; m++) byKey.putIfAbsent(YearMonth.of(year, m).toString(), List.of());
        }
        List<Bucket> buckets = byKey.entrySet().stream()
                .map(en -> new Bucket(en.getKey(), sum(en.getValue()), en.getValue().size()))
                .toList();

        List<CategoryTotal> byCategory = rows.stream()
                .collect(Collectors.groupingBy(Expense::getCategory))
                .entrySet().stream()
                .map(en -> new CategoryTotal(en.getKey(), sum(en.getValue()), en.getValue().size()))
                .sorted(Comparator.comparing(CategoryTotal::total).reversed())
                .toList();

        List<ProjectTotal> byProject = rows.stream()
                .collect(Collectors.groupingBy(Expense::getProject))
                .entrySet().stream()
                .map(en -> new ProjectTotal(en.getKey(), sum(en.getValue()), en.getValue().size()))
                .sorted(Comparator.comparing(ProjectTotal::total).reversed())
                .toList();

        return new ExpenseSummaryResponse(group.name(), year, month, trimOrNull(project),
                sum(rows), sumVat(rows), rows.size(), buckets, byCategory, byProject);
    }

    private void apply(Expense e, ExpenseRequest req) {
        e.setExpenseDate(req.expenseDate());
        e.setProject(req.project().trim());
        e.setCategory(req.category() == null ? ExpenseCategory.OTHER : req.category());
        e.setDescription(req.description().trim());
        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        VatMode mode = req.vatMode() == null ? VatMode.NONE : req.vatMode();
        if (mode == VatMode.EXCLUDED) {
            throw new BadRequestException("รายจ่ายเลือกได้แค่ ไม่มี VAT หรือ รวม VAT แล้ว");
        }
        // รวม VAT แล้ว: VAT = ยอด × 7 / 107 · ก่อน VAT = ส่วนต่าง · ยอดจ่ายจริง = ยอดที่กรอก — กติกาเดียวกับใบแจ้งหนี้
        // ภาษีหัก ณ ที่จ่ายไม่เกี่ยวกับรายจ่าย — ส่ง 0 แล้วใช้แค่ ก่อน VAT / VAT / ยอดรวม
        DocumentTotals totals = DocumentTotals.compute(amount, mode, VAT_RATE, BigDecimal.ZERO);
        e.setAmount(amount);
        e.setVatMode(mode);
        e.setVatRate(VAT_RATE);
        e.setBeforeVat(totals.beforeVat());
        e.setVatAmount(totals.vatAmount());
        e.setTotal(totals.grandTotal());
        e.setNote(trimOrNull(req.note()));
    }

    /** ยอดที่จ่ายจริง (รวม VAT แล้ว) — รายจ่ายที่ไม่มี VAT total = amount จึงรวมได้ตรง ๆ */
    private static BigDecimal sum(List<Expense> list) {
        return list.stream().map(Expense::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal sumVat(List<Expense> list) {
        return list.stream().map(Expense::getVatAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }

    private static String trimOrNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
