package com.chp.invoice.document;

import java.util.Locale;

/**
 * เจ้าของเลขรันเอกสาร — ผู้ออก (ใบแจ้งหนี้ / ใบเสร็จรับเงิน / ใบกำกับภาษี) หรือผู้เสนอราคา (ใบเสนอราคา)
 * แต่ละบริษัท/บุคคลรันเลขที่ของตัวเอง ไม่ปนกับรายอื่น
 * <p>
 * เอกสารเก็บชื่อและเลขผู้เสียภาษีแบบคัดลอกมา (ไม่มี FK ไปที่ตั้งค่า) จึงจับคู่ด้วยค่าเหล่านี้:
 * <ul>
 *   <li>มีเลขผู้เสียภาษีทั้งสองฝั่ง → ตัดสินด้วยเลขอย่างเดียว (ชื่อเขียนต่างกันเล็กน้อยก็ยังเป็นรายเดียวกัน)</li>
 *   <li>ฝั่งใดไม่มีเลข → เทียบชื่อ โดยไม่สนช่องว่างซ้ำ/หัวท้าย และตัวพิมพ์เล็ก-ใหญ่</li>
 *   <li>ไม่ระบุทั้งชื่อและเลข (หน้าเว็บรุ่นก่อนที่ยังเปิดค้างไว้) → เป็นเจ้าของทุกใบ = รันรวมแบบเดิม</li>
 * </ul>
 * เลขเก่าในฐานข้อมูลไม่ต้องแก้ — เลขถัดไปคิดจากเลขมากสุดที่เจ้าของรายนั้นใช้ไปแล้วเสมอ
 */
public record DocumentOwner(String taxId, String name) {

    public DocumentOwner {
        taxId = digits(taxId);
        name = normalize(name);
    }

    public boolean isAnyone() {
        return taxId.isEmpty() && name.isEmpty();
    }

    /** เอกสารที่ออกในนาม (เลขผู้เสียภาษี, ชื่อ) นี้ เป็นของเจ้าของรายนี้ไหม */
    public boolean owns(String docTaxId, String docName) {
        if (isAnyone()) return true;
        String t = digits(docTaxId);
        if (!taxId.isEmpty() && !t.isEmpty()) return taxId.equals(t);
        return !name.isEmpty() && name.equals(normalize(docName));
    }

    private static String digits(String v) {
        return v == null ? "" : v.replaceAll("\\D", "");
    }

    private static String normalize(String v) {
        return v == null ? "" : v.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
