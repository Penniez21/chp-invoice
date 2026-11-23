package com.chp.invoice.wht;

/**
 * ประเภทเงินได้ตามหน้ากรอก ภ.ง.ด.3 ของกรมสรรพากร (ชื่อภาษาไทยอยู่ฝั่ง frontend: shared/wht/income-types.ts)
 * บนหนังสือรับรอง 50 ทวิ ทุกประเภทพิมพ์ในข้อ 5 (เงินได้ที่หักตามคำสั่งที่ออกตามมาตรา 3 เตรส)
 * ยกเว้น OTHER พิมพ์ในข้อ 6 "อื่น ๆ (ระบุ)" พร้อมข้อความที่ผู้ใช้กรอก
 */
public enum WhtIncomeType {
    PROF_FINE_ARTS,
    PROF_ACCOUNTING,
    PROF_ARCHITECTURE,
    PROF_ENGINEERING,
    PROF_MEDICAL,
    PROF_LAW,
    SERVICE,
    TRANSPORT,
    PROMOTION_PRIZE,
    ADVERTISING,
    FOREIGN_PERFORMER,
    CONTEST_PRIZE,
    HIRE_OF_WORK,
    RENTAL,
    OTHER
}
