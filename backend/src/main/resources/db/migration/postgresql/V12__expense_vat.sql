-- VAT ของรายจ่าย (PostgreSQL) — เทียบเท่ากับ db/migration/mysql/V12__expense_vat.sql

ALTER TABLE expenses
    ADD COLUMN vat_mode   VARCHAR(10)   NOT NULL DEFAULT 'NONE',
    ADD COLUMN vat_rate   DECIMAL(5,2)  NOT NULL DEFAULT 7.00,
    ADD COLUMN before_vat DECIMAL(14,2) NOT NULL DEFAULT 0,
    ADD COLUMN vat_amount DECIMAL(14,2) NOT NULL DEFAULT 0,
    ADD COLUMN total      DECIMAL(14,2) NOT NULL DEFAULT 0;

-- รายจ่ายที่บันทึกไว้ก่อนหน้านี้ถือว่าไม่มี VAT — ยอดรวมในหน้าสรุปจึงเท่าเดิมทุกบาท
UPDATE expenses SET before_vat = amount, vat_amount = 0, total = amount;
