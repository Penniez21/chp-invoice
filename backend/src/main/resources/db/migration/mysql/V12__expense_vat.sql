-- VAT ของรายจ่าย (MySQL)
-- ผู้ใช้เลือกว่ายอดที่กรอก "รวม VAT แล้ว" (INCLUDED) / "ยังไม่รวม บวกเพิ่ม" (EXCLUDED) / "ไม่มี VAT" (NONE)
-- อัตราเป็น 7% เสมอ แต่เก็บ vat_rate ไว้ด้วย ใบเก่าจะได้ไม่เปลี่ยนถ้าวันหนึ่งอัตราเปลี่ยน
-- amount = ยอดที่กรอก · total = ยอดจ่ายจริงรวม VAT (หน้าสรุปรวมจากคอลัมน์นี้)

ALTER TABLE expenses
    ADD COLUMN vat_mode   VARCHAR(10)   NOT NULL DEFAULT 'NONE' AFTER amount,
    ADD COLUMN vat_rate   DECIMAL(5,2)  NOT NULL DEFAULT 7.00   AFTER vat_mode,
    ADD COLUMN before_vat DECIMAL(14,2) NOT NULL DEFAULT 0      AFTER vat_rate,
    ADD COLUMN vat_amount DECIMAL(14,2) NOT NULL DEFAULT 0      AFTER before_vat,
    ADD COLUMN total      DECIMAL(14,2) NOT NULL DEFAULT 0      AFTER vat_amount;

-- รายจ่ายที่บันทึกไว้ก่อนหน้านี้ถือว่าไม่มี VAT — ยอดรวมในหน้าสรุปจึงเท่าเดิมทุกบาท
UPDATE expenses SET before_vat = amount, vat_amount = 0, total = amount;
