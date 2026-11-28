package com.chp.invoice.receipt;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class ReceiptControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    private String sampleReceiptJson(String receiptNo) throws Exception {
        return om.writeValueAsString(Map.of(
                "receiptNo", receiptNo,
                "issueDate", "2026-10-27",
                "issuerName", "ผู้ออก ตัวอย่าง",
                "recipientName", "ผู้รับ ตัวอย่าง",
                "whtRate", 3.00,
                "items", List.of(
                        Map.of("description", "งาน A", "quantity", 2, "unitPrice", 1500),
                        Map.of("description", "งาน B", "quantity", 3, "unitPrice", 250.5)
                )
        ));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void create_computesTotalsLikeAnInvoice() throws Exception {
        // 3,000 + 751.50 = 3,751.50 (รวม VAT แล้ว) ; ก่อน VAT = 3,751.50×100/107 = 3,506.07 ; VAT = 245.43
        // หัก 3% ของ 3,506.07 = 105.1821 → 105.18 ; สุทธิ = 3,751.50 − 105.18 = 3,646.32
        mvc.perform(post("/api/receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sampleReceiptJson("001")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptNo").value("001"))
                .andExpect(jsonPath("$.subTotal").value(3751.50))
                .andExpect(jsonPath("$.beforeVat").value(3506.07))
                .andExpect(jsonPath("$.vatAmount").value(245.43))
                .andExpect(jsonPath("$.whtAmount").value(105.18))
                .andExpect(jsonPath("$.netTotal").value(3646.32))
                .andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void nextNumbers_startAtPS032_thenFollowHighestPSNumber() throws Exception {
        // ระบบเดิมใช้ถึง PS-031 — ผู้ออกรายนี้ยังไม่มีใบ PS- ในระบบนี้ (เลขรูปแบบอื่น เช่น 001 ไม่นับ) → PS-032
        // ระบุผู้ออกเสมอ เลขรันแยกตามผู้ออก ใบ PS- ของผู้ออกรายอื่นในเทสอื่นจึงไม่ปนเข้ามา
        mvc.perform(get("/api/receipts/next-numbers").param("issuerName", "ผู้ออก ตัวอย่าง"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptNo").value("PS-032"));

        // เลขต่ำกว่า 032 ที่พิมพ์เองไม่ดึงเลขรันถอยหลัง
        mvc.perform(post("/api/receipts").contentType(MediaType.APPLICATION_JSON).content(sampleReceiptJson("PS-005")))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/receipts/next-numbers").param("issuerName", "ผู้ออก ตัวอย่าง"))
                .andExpect(jsonPath("$.receiptNo").value("PS-032"));

        mvc.perform(post("/api/receipts").contentType(MediaType.APPLICATION_JSON).content(sampleReceiptJson("PS-040")))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/receipts/next-numbers").param("issuerName", "ผู้ออก ตัวอย่าง"))
                .andExpect(jsonPath("$.receiptNo").value("PS-041"));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void create_withoutReceiptNo_returns400WithThaiMessage() throws Exception {
        String body = om.writeValueAsString(Map.of(
                "receiptNo", "",
                "issueDate", "2026-10-27",
                "issuerName", "A",
                "recipientName", "B",
                "whtRate", 3.00,
                "items", List.of(Map.of("description", "x", "quantity", 1, "unitPrice", 1))
        ));
        mvc.perform(post("/api/receipts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("กรุณากรอกเลขที่ใบเสร็จรับเงิน"));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void project_isSavedAndReturned() throws Exception {
        String body = om.writeValueAsString(Map.of(
                // เลขที่ไม่ใช่ตัวเลขล้วน — เลขรันข้ามไป จึงไม่ไปรบกวน nextNumbers_runSeparatelyFromInvoices
                "receiptNo", "R-PROJECT", "project", "งานวางท่อ", "issueDate", "2026-10-27",
                "issuerName", "A", "recipientName", "B", "whtRate", 3.00,
                "items", List.of(Map.of("description", "x", "quantity", 1, "unitPrice", 1))
        ));
        String created = mvc.perform(post("/api/receipts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = om.readTree(created).get("id").asLong();

        mvc.perform(get("/api/receipts/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project").value("งานวางท่อ"));
    }

    private Map<String, Object> taxInvoiceBody(String vatMode) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("receiptNo", "R-TAX-" + vatMode); // ไม่ใช่ PS- จึงไม่กระทบเลขรัน
        body.put("issueDate", "2026-11-18");
        body.put("issuerName", "บริษัท ผู้ออก จำกัด");
        body.put("issuerBranch", "00000");
        body.put("recipientName", "บริษัท ลูกค้า จำกัด");
        body.put("recipientBranch", "00002");
        body.put("whtRate", 3.00);
        body.put("vatMode", vatMode);
        body.put("vatRate", 7);
        body.put("taxInvoice", true);
        body.put("items", List.of(Map.of("description", "x", "quantity", 1, "unitPrice", 1000)));
        return body;
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void taxInvoice_needsVat_andKeepsBranches() throws Exception {
        mvc.perform(post("/api/receipts").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(taxInvoiceBody("EXCLUDED"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taxInvoice").value(true))
                .andExpect(jsonPath("$.issuerBranch").value("00000"))
                .andExpect(jsonPath("$.recipientBranch").value("00002"))
                .andExpect(jsonPath("$.grandTotal").value(1070.00));

        // ไม่มี VAT ออกเป็นใบกำกับภาษีไม่ได้ แม้จะส่ง taxInvoice = true มา
        mvc.perform(post("/api/receipts").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(taxInvoiceBody("NONE"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taxInvoice").value(false));

        Map<String, Object> badBranch = taxInvoiceBody("INCLUDED");
        badBranch.put("issuerBranch", "สาขา1");
        mvc.perform(post("/api/receipts").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(badBranch)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("รหัสสาขาผู้ออกต้องเป็นตัวเลข 5 หลัก (สำนักงานใหญ่ = 00000)"));
    }

    @Test
    void list_withoutAuth_returns401() throws Exception {
        mvc.perform(get("/api/receipts"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void nextNumbers_runSeparatelyForEachIssuer() throws Exception {
        // ผู้ออกแต่ละรายรันเลขของตัวเอง — ใบของรายอื่นไม่ดันเลขขึ้น
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("receiptNo", "PS-045");
        body.put("poNo", "020");
        body.put("issueDate", "2026-11-28");
        body.put("issuerName", "บริษัท แยกเลข หนึ่ง จำกัด");
        body.put("issuerTaxId", "0105500000011");
        body.put("recipientName", "ลูกค้า");
        body.put("whtRate", 3);
        body.put("items", List.of(Map.of("description", "x", "quantity", 1, "unitPrice", 1)));
        mvc.perform(post("/api/receipts").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body)))
                .andExpect(status().isCreated());

        // เลขผู้เสียภาษีตรงกัน = รายเดียวกัน แม้ชื่อเขียนต่างไป
        mvc.perform(get("/api/receipts/next-numbers")
                        .param("issuerTaxId", "0-1055-00000-01-1").param("issuerName", "บจก. แยกเลข หนึ่ง"))
                .andExpect(jsonPath("$.receiptNo").value("PS-046"))
                .andExpect(jsonPath("$.poNo").value("021"));

        // ผู้ออกอีกรายยังไม่มีใบ → เริ่มที่ PS-032 (ต่อจากระบบเดิม) และหมายเลขสั่งซื้อ 001
        mvc.perform(get("/api/receipts/next-numbers")
                        .param("issuerTaxId", "0105500000022").param("issuerName", "บริษัท แยกเลข สอง จำกัด"))
                .andExpect(jsonPath("$.receiptNo").value("PS-032"))
                .andExpect(jsonPath("$.poNo").value("001"));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void savedIssuer_setsItsOwnReceiptPrefixAndStartNumber() throws Exception {
        // บริษัทใหม่ไม่ได้ต่อจากระบบเดิม — ตั้ง AB- เริ่มที่ 1 แทน PS-032
        mvc.perform(post("/api/issuers").contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(Map.of(
                        "name", "บริษัท เอบี จำกัด", "taxId", "0105500000033", "receiptPrefix", "AB-", "receiptStart", 1))))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/receipts/next-numbers")
                        .param("issuerTaxId", "0105500000033").param("issuerName", "บริษัท เอบี จำกัด"))
                .andExpect(jsonPath("$.receiptNo").value("AB-001"));
    }
}
