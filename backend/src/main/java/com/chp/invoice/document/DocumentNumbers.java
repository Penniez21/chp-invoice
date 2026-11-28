package com.chp.invoice.document;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * เลขที่เอกสาร = คำนำหน้า + เลขรันเติมศูนย์ให้ครบ 3 หลัก (เช่น PS-032, PSPO-007, 014)
 * ใช้ร่วมกันทั้งใบแจ้งหนี้ ใบเสร็จรับเงิน/ใบกำกับภาษี ใบเสนอราคา และหมายเลขสั่งซื้อ
 * <p>
 * เลขถัดไป = เลขรันมากสุดของคำนำหน้านี้ที่มีอยู่แล้ว + 1 แต่ไม่ต่ำกว่า "เริ่มที่เลข"
 * แล้วข้ามเลขที่มีอยู่แล้ว (ทั้งแบบเติมศูนย์และไม่เติม เช่น 007 กับ 7)
 * เลขรูปแบบอื่นที่ผู้ใช้พิมพ์เอง (คำนำหน้าไม่ตรง) ไม่นับเป็นเลขรัน · เทียบคำนำหน้าแบบไม่สนตัวพิมพ์
 * <p>
 * ส่งเฉพาะเลขของเจ้าของรายนั้นเข้ามา (กรองด้วย DocumentOwner) — แต่ละบริษัท/บุคคลจึงรันเลขของตัวเอง
 */
public final class DocumentNumbers {

    private DocumentNumbers() {
    }

    public static String next(List<String> existing, String prefix, long start) {
        String p = prefix == null ? "" : prefix.trim();
        Pattern running = Pattern.compile("^" + Pattern.quote(p.toUpperCase(Locale.ROOT)) + "(\\d{1,18})$");
        Set<String> used = new HashSet<>();
        long max = Math.max(start, 1) - 1;
        for (String s : existing) {
            if (s == null || s.isBlank()) continue;
            String t = s.trim().toUpperCase(Locale.ROOT);
            used.add(t);
            Matcher m = running.matcher(t);
            if (m.matches()) {
                try {
                    max = Math.max(max, Long.parseLong(m.group(1)));
                } catch (NumberFormatException ignored) {
                    // เลขยาวเกิน long — ข้ามไป ไม่เอามาคิดค่า max
                }
            }
        }
        long n = max + 1;
        // กันชนกับเลขที่มีอยู่แล้ว (เผื่อมีใครพิมพ์เลขข้ามไว้ก่อน)
        while (used.contains(format(p, n).toUpperCase(Locale.ROOT)) || used.contains((p + n).toUpperCase(Locale.ROOT))) {
            n++;
        }
        return format(p, n);
    }

    private static String format(String prefix, long n) {
        return prefix + String.format("%03d", n);
    }
}
