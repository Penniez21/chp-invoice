package com.chp.invoice.wht;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** ข้อมูลในเทสเป็นข้อมูลสมมุติทั้งหมด — repo เป็น public ห้ามใช้ชื่อ/เลขภาษีจริงจากเอกสารของผู้ใช้ */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class WhtCertificateControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    private static Map<String, Object> item(String incomeType, double amount, String taxRate) {
        Map<String, Object> m = new HashMap<>();
        m.put("payDate", "2026-10-21");
        m.put("incomeType", incomeType);
        m.put("amount", amount);
        m.put("taxRate", taxRate);
        return m;
    }

    private Map<String, Object> body(List<Map<String, Object>> items) {
        Map<String, Object> b = new HashMap<>();
        b.put("issueDate", "2026-10-21");
        b.put("payerName", "บริษัท ผู้จ่าย ทดสอบ จำกัด");
        b.put("payerTaxId", "0105500000001");
        b.put("payeeTaxId", "1100000000001");
        b.put("payeeTitle", "นาย");
        b.put("payeeFirstName", "ทดสอบ");
        b.put("payeeLastName", "ตัวอย่าง");
        b.put("addrNo", "1/1");
        b.put("addrMoo", "2");
        b.put("addrProvince", "สุรินทร์");
        b.put("addrPostcode", "32150");
        b.put("items", items);
        return b;
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void create_computesTaxPerRate_andTotals() throws Exception {
        // 2,500 × 3% = 75.00 · 1,234.56 × 0.75% = 9.2592 → 9.26 · ไม่หัก = 0 · รวม 4,734.56 / 84.26
        Map<String, Object> other = item("OTHER", 1000, "NONE");
        other.put("incomeNote", "  ค่าจ้าง  ");
        String json = om.writeValueAsString(body(List.of(
                item("HIRE_OF_WORK", 2500, "3"),
                item("SERVICE", 1234.56, "0.75"),
                other)));

        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.formType").value("PND3"))
                .andExpect(jsonPath("$.items[0].tax").value(75.00))
                .andExpect(jsonPath("$.items[0].condition").value("WITHHOLD"))
                .andExpect(jsonPath("$.items[1].taxRate").value("0.75"))
                .andExpect(jsonPath("$.items[1].tax").value(9.26))
                .andExpect(jsonPath("$.items[2].tax").value(0.00))
                .andExpect(jsonPath("$.items[2].incomeNote").value("ค่าจ้าง"))
                .andExpect(jsonPath("$.totalAmount").value(4734.56))
                .andExpect(jsonPath("$.totalTax").value(84.26));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void rateIsNormalized_andNoteIsDroppedForNonOtherTypes() throws Exception {
        Map<String, Object> it = item("ADVERTISING", 200, "2.00");
        it.put("incomeNote", "ข้อความค้าง");
        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(body(List.of(it)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].taxRate").value("2"))
                .andExpect(jsonPath("$.items[0].tax").value(4.00))
                .andExpect(jsonPath("$.items[0].incomeNote").doesNotExist());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void progressiveRate_usesEnteredTax_andRequiresIt() throws Exception {
        Map<String, Object> it = item("SERVICE", 10000, "PROGRESSIVE");
        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(body(List.of(it)))))
                .andExpect(status().isBadRequest());

        it.put("tax", 123.456);
        it.put("condition", "ONCE");
        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(body(List.of(it)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].tax").value(123.46))
                .andExpect(jsonPath("$.items[0].condition").value("ONCE"));

        it.put("tax", 20000);
        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(body(List.of(it)))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void rejectsBadInput() throws Exception {
        // อัตรานอกรายการ
        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(body(List.of(item("SERVICE", 100, "4"))))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        // อื่น ๆ แต่ไม่ระบุ
        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(body(List.of(item("OTHER", 100, "3"))))))
                .andExpect(status().isBadRequest());

        // เลขผู้เสียภาษีของผู้ถูกหักต้องครบ 13 หลัก
        Map<String, Object> b = body(List.of(item("SERVICE", 100, "3")));
        b.put("payeeTaxId", "12345");
        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(b)))
                .andExpect(status().isBadRequest());

        // ไม่มีรายการ
        mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(body(List.of()))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void update_replacesItems_thenDelete() throws Exception {
        String created = mvc.perform(post("/api/wht-certificates").contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(body(List.of(item("SERVICE", 100, "3"), item("RENTAL", 100, "5"))))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = om.readTree(created).get("id").asLong();

        Map<String, Object> b = body(List.of(item("TRANSPORT", 5000, "1")));
        b.put("formType", "PND53");
        b.put("certNo", " 015 ");
        mvc.perform(put("/api/wht-certificates/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(b)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formType").value("PND53"))
                .andExpect(jsonPath("$.certNo").value("015"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalTax").value(50.00));

        mvc.perform(delete("/api/wht-certificates/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/wht-certificates/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void withoutLogin_returns401() throws Exception {
        mvc.perform(get("/api/wht-certificates")).andExpect(status().isUnauthorized());
    }
}
