package com.chp.invoice.document;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** คำนำหน้า + เลขรัน 3 หลัก ของเลขที่เอกสารทุกชนิด */
class DocumentNumbersTest {

    @Test
    void noPrefix_isPlainThreeDigits_likeInvoicesAndPurchaseOrders() {
        assertThat(DocumentNumbers.next(List.of(), "", 1)).isEqualTo("001");
        assertThat(DocumentNumbers.next(List.of("001", "014", "พิเศษ"), "", 1)).isEqualTo("015");
        // เลขที่ไม่เติมศูนย์ก็นับ และไม่ออกเลขซ้ำกับมัน
        assertThat(DocumentNumbers.next(List.of("1", "2"), "", 1)).isEqualTo("003");
    }

    @Test
    void startNumber_isTheFirstNumber_butNeverGoesBackwards() {
        assertThat(DocumentNumbers.next(List.of(), "PS-", 32)).isEqualTo("PS-032");
        // เลขต่ำกว่าเลขเริ่มที่พิมพ์เองไม่ดึงเลขรันถอยหลัง
        assertThat(DocumentNumbers.next(List.of("PS-005"), "PS-", 32)).isEqualTo("PS-032");
        assertThat(DocumentNumbers.next(List.of("PS-040"), "PS-", 32)).isEqualTo("PS-041");
    }

    @Test
    void onlyNumbersWithThisPrefixCount_ignoringCase() {
        assertThat(DocumentNumbers.next(List.of("PS-090", "inv-7", "INV-003"), "INV-", 1)).isEqualTo("INV-008");
        // คำนำหน้าภาษาไทยก็ได้
        assertThat(DocumentNumbers.next(List.of("ใบเสร็จ/007"), "ใบเสร็จ/", 1)).isEqualTo("ใบเสร็จ/008");
        assertThat(DocumentNumbers.next(List.of("PSPO-999"), "PSPO-", 1)).isEqualTo("PSPO-1000");
    }
}
