package com.chp.invoice.expense;

/** หมวดรายจ่ายของงานรับเหมา — ชื่อภาษาไทยอยู่ฝั่ง frontend (features/expense/expense-options.ts) */
public enum ExpenseCategory {
    /** ค่าวัสดุ */
    MATERIAL,
    /** ค่าแรง */
    LABOR,
    /** ค่าขนส่ง */
    TRANSPORT,
    /** ค่าเช่าเครื่องมือ / เครื่องจักร */
    EQUIPMENT,
    /** ค่าน้ำมัน / เดินทาง */
    FUEL,
    /** ค่าอาหาร / เบี้ยเลี้ยง */
    FOOD,
    /** ค่าน้ำ ค่าไฟ / สาธารณูปโภค */
    UTILITY,
    /** อื่น ๆ */
    OTHER
}
