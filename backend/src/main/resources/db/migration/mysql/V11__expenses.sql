-- บันทึกรายจ่ายรายโครงการ (MySQL)
--
-- 1 แถว = รายจ่าย 1 รายการ · สรุปยอดรายวัน / รายเดือน / รายปีคำนวณจากตารางนี้ (ExpenseService.summary)
-- project: ชื่อโครงการแบบข้อความ — ชื่อเดียวกับช่อง "ชื่อโครงการ" ของใบแจ้งหนี้ / ใบเสร็จ / ใบเสนอราคา
-- category: MATERIAL (ค่าวัสดุ) / LABOR (ค่าแรง) / TRANSPORT (ค่าขนส่ง) / EQUIPMENT (ค่าเช่าเครื่องมือ)
--           FUEL (ค่าน้ำมัน/เดินทาง) / FOOD (ค่าอาหาร/เบี้ยเลี้ยง) / UTILITY (ค่าน้ำ-ไฟ) / OTHER (อื่น ๆ)

CREATE TABLE expenses (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    expense_date DATE          NOT NULL,
    project      VARCHAR(255)  NOT NULL,
    category     VARCHAR(20)   NOT NULL DEFAULT 'OTHER',
    description  VARCHAR(255)  NOT NULL,
    amount       DECIMAL(14,2) NOT NULL,
    note         VARCHAR(1000),
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_expenses_date    ON expenses (expense_date);
CREATE INDEX idx_expenses_project ON expenses (project, expense_date);
