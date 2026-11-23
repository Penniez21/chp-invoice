package com.chp.invoice.wht;

/** เงื่อนไขการหักภาษี (ช่อง "ผู้จ่ายเงิน" บนหนังสือรับรอง 50 ทวิ) */
public enum WhtCondition {
    /** (1) หัก ณ ที่จ่าย */
    WITHHOLD,
    /** (2) ออกให้ตลอดไป */
    ALWAYS,
    /** (3) ออกให้ครั้งเดียว */
    ONCE
}
