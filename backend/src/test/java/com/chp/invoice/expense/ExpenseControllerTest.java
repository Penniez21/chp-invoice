package com.chp.invoice.expense;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * ทุกคลาสเทสใช้ฐานข้อมูล H2 ตัวเดียวกัน — แต่ละเทสใช้ชื่อโครงการ/ปีของตัวเอง ยอดสรุปจึงไม่ปนกัน
 * ข้อมูลสมมุติทั้งหมด (repo เป็น public)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@WithMockUser(username = "admin", roles = "ADMIN")
class ExpenseControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    private long add(String date, String project, String category, String description, double amount, String vatMode) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("expenseDate", date);
        b.put("project", project);
        if (category != null) b.put("category", category);
        b.put("description", description);
        b.put("amount", amount);
        if (vatMode != null) b.put("vatMode", vatMode);
        String res = mvc.perform(post("/api/expenses").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(b)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return om.readTree(res).get("id").asLong();
    }

    private long add(String date, String project, String category, String description, double amount) throws Exception {
        return add(date, project, category, description, amount, null);
    }

    @Test
    void summary_byDay_month_andYear() throws Exception {
        String p = "โครงการทดสอบสรุปยอด";
        add("2031-03-05", p, "MATERIAL", "ปูนซีเมนต์", 1200.50);
        add("2031-03-05", p, "LABOR", "ค่าแรงช่าง", 800);
        add("2031-03-20", p, "TRANSPORT", "ค่ารถขนของ", 300.25);
        add("2031-07-01", p, null, "เบ็ดเตล็ด", 99.99);
        add("2032-01-15", p, "MATERIAL", "เหล็กเส้น", 5000);
        add("2031-03-05", "โครงการอื่นที่ไม่เกี่ยว", "MATERIAL", "ไม่ควรถูกนับ", 777);

        // รายวันของ มี.ค. 2031: 5 มี.ค. = 2,000.50 (2 รายการ) · 20 มี.ค. = 300.25
        mvc.perform(get("/api/expenses/summary").param("group", "DAY").param("year", "2031").param("month", "3").param("project", p))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2300.75))
                .andExpect(jsonPath("$.count").value(3))
                .andExpect(jsonPath("$.buckets.length()").value(2))
                .andExpect(jsonPath("$.buckets[0].key").value("2031-03-05"))
                .andExpect(jsonPath("$.buckets[0].total").value(2000.50))
                .andExpect(jsonPath("$.buckets[0].count").value(2))
                .andExpect(jsonPath("$.buckets[1].key").value("2031-03-20"))
                .andExpect(jsonPath("$.byCategory[0].category").value("MATERIAL"))
                .andExpect(jsonPath("$.byCategory[0].total").value(1200.50));

        // รายเดือนของปี 2031: ครบ 12 เดือน — มี.ค. 2,300.75 · ก.ค. 99.99 (หมวดว่าง = OTHER) · เดือนอื่น 0
        mvc.perform(get("/api/expenses/summary").param("group", "MONTH").param("year", "2031").param("project", p))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buckets.length()").value(12))
                .andExpect(jsonPath("$.buckets[0].key").value("2031-01"))
                .andExpect(jsonPath("$.buckets[0].total").value(0.00))
                .andExpect(jsonPath("$.buckets[2].total").value(2300.75))
                .andExpect(jsonPath("$.buckets[6].total").value(99.99))
                .andExpect(jsonPath("$.total").value(2400.74))
                .andExpect(jsonPath("$.byCategory[*].category", hasItem("OTHER")));

        // รายปี: 2031 = 2,400.74 · 2032 = 5,000
        mvc.perform(get("/api/expenses/summary").param("group", "YEAR").param("project", p))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buckets.length()").value(2))
                .andExpect(jsonPath("$.buckets[0].key").value("2031"))
                .andExpect(jsonPath("$.buckets[0].total").value(2400.74))
                .andExpect(jsonPath("$.buckets[1].key").value("2032"))
                .andExpect(jsonPath("$.total").value(7400.74));

        // ทุกโครงการในวันเดียวกัน — แยกยอดตามโครงการ มากสุดก่อน
        mvc.perform(get("/api/expenses/summary").param("group", "DAY").param("year", "2031").param("month", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byProject[0].project").value(p))
                .andExpect(jsonPath("$.byProject[1].project").value("โครงการอื่นที่ไม่เกี่ยว"));
    }

    @Test
    void list_filtersByDateRangeAndProject_newestFirst() throws Exception {
        String p = "โครงการทดสอบรายการ";
        add("2033-05-01", p, "FUEL", "น้ำมันรถ", 500);
        add("2033-05-31", p, "FOOD", "ข้าวกลางวัน", 250);
        add("2033-06-01", p, "FOOD", "นอกช่วง", 100);

        mvc.perform(get("/api/expenses").param("from", "2033-05-01").param("to", "2033-05-31").param("project", p))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].expenseDate").value("2033-05-31"))
                .andExpect(jsonPath("$[1].category").value("FUEL"));
    }

    @Test
    void update_delete_andValidation() throws Exception {
        long id = add("2034-01-10", "  โครงการแก้ไข  ", "LABOR", "  ค่าแรง  ", 1000);
        mvc.perform(get("/api/expenses/{id}", id))
                .andExpect(jsonPath("$.project").value("โครงการแก้ไข"))
                .andExpect(jsonPath("$.description").value("ค่าแรง"));

        Map<String, Object> b = new HashMap<>(Map.of("expenseDate", "2034-01-11", "project", "โครงการแก้ไข",
                "category", "EQUIPMENT", "description", "เช่านั่งร้าน", "amount", 1234.567, "note", " ทดสอบ "));
        mvc.perform(put("/api/expenses/{id}", id).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(b)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(1234.57))
                .andExpect(jsonPath("$.category").value("EQUIPMENT"))
                .andExpect(jsonPath("$.note").value("ทดสอบ"));

        // จำนวนเงิน 0 / ไม่มีโครงการ → 400
        b.put("amount", 0);
        mvc.perform(post("/api/expenses").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(b)))
                .andExpect(status().isBadRequest());
        b.put("amount", 10);
        b.put("project", " ");
        mvc.perform(post("/api/expenses").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(b)))
                .andExpect(status().isBadRequest());

        // สรุปรายวันไม่ระบุเดือน → 400
        mvc.perform(get("/api/expenses/summary").param("group", "DAY").param("year", "2034"))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/expenses/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/expenses/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void projects_includeDocumentProjects() throws Exception {
        add("2035-02-02", "โครงการจากรายจ่าย", "OTHER", "x", 1);
        Map<String, Object> inv = Map.of("invoiceNo", "EXP-1", "project", "โครงการจากใบแจ้งหนี้", "issueDate", "2035-02-02",
                "issuerName", "A", "recipientName", "B", "whtRate", 3,
                "items", List.of(Map.of("description", "x", "quantity", 1, "unitPrice", 1)));
        mvc.perform(post("/api/invoices").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(inv)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/expenses/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("โครงการจากรายจ่าย")))
                .andExpect(jsonPath("$", hasItem("โครงการจากใบแจ้งหนี้")));
    }

    @Test
    void vat_isTakenOutOfTheAmount_whenIncluded() throws Exception {
        String p = "โครงการทดสอบ VAT";
        // รวม VAT แล้ว: VAT = ยอด × 7 / 107 · ก่อน VAT = ส่วนต่าง · ยอดจ่ายจริงเท่ากับที่กรอก
        long included = add("2036-04-01", p, "MATERIAL", "ค่าวัสดุมีใบกำกับ", 10700, "INCLUDED");
        mvc.perform(get("/api/expenses/{id}", included))
                .andExpect(jsonPath("$.vatMode").value("INCLUDED"))
                .andExpect(jsonPath("$.vatRate").value(7.00))
                .andExpect(jsonPath("$.amount").value(10700.00))
                .andExpect(jsonPath("$.vatAmount").value(700.00))
                .andExpect(jsonPath("$.beforeVat").value(10000.00))
                .andExpect(jsonPath("$.total").value(10700.00));

        long thousand = add("2036-04-02", p, "EQUIPMENT", "ค่าเช่าเครื่องมือ", 1000, "INCLUDED");
        mvc.perform(get("/api/expenses/{id}", thousand))
                .andExpect(jsonPath("$.vatAmount").value(65.42))
                .andExpect(jsonPath("$.beforeVat").value(934.58))
                .andExpect(jsonPath("$.total").value(1000.00));

        // ไม่ส่ง vatMode = ไม่มี VAT (ของเดิมที่บันทึกไว้ก่อนมีช่องนี้ก็ถือแบบนี้)
        long none = add("2036-04-03", p, "LABOR", "ค่าแรง", 500, null);
        mvc.perform(get("/api/expenses/{id}", none))
                .andExpect(jsonPath("$.vatMode").value("NONE"))
                .andExpect(jsonPath("$.vatAmount").value(0.00))
                .andExpect(jsonPath("$.total").value(500.00));

        // "ยังไม่รวม VAT" ถูกเอาออกจากรายจ่ายแล้ว — ส่งมาจะไม่ยอมบันทึก
        Map<String, Object> excluded = new HashMap<>(Map.of("expenseDate", "2036-04-04", "project", p,
                "description", "บวก VAT เพิ่ม", "amount", 100, "vatMode", "EXCLUDED"));
        mvc.perform(post("/api/expenses").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(excluded)))
                .andExpect(status().isBadRequest());

        // หน้าสรุปรวมยอดจ่ายจริง และรวม VAT ของช่วงนั้นไว้ด้วย
        mvc.perform(get("/api/expenses/summary").param("group", "MONTH").param("year", "2036").param("project", p))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(12200.00))
                .andExpect(jsonPath("$.vat").value(765.42))
                .andExpect(jsonPath("$.count").value(3));
    }
}
