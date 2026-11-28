-- คำนำหน้าเลขที่ + เลขเริ่มต้น แยกตามผู้ออก / ผู้เสนอราคา (MySQL)
-- เลขที่เอกสารรันแยกตามเจ้าของเอกสาร (แต่ละบริษัท/บุคคล) — คอลัมน์ชุดนี้บอกรูปแบบของแต่ละราย
-- ค่า DEFAULT = แบบที่ใช้มาตลอด ผู้ออก/ผู้เสนอราคาที่บันทึกไว้แล้วจึงได้เลขเหมือนเดิมทุกประการ
--   ใบแจ้งหนี้: ไม่มีคำนำหน้า เริ่ม 001 · ใบเสร็จ/ใบกำกับภาษี: PS- เริ่ม 032 (ต่อจาก PS-031 ของระบบเดิม)
--   ใบเสนอราคา: PSPO- เริ่ม 001
-- *_start = เลขรันของใบแรก ถ้าผู้ออกรายนั้นมีใบในระบบแล้วจะรันต่อจากเลขมากสุดที่มีอยู่
-- เอกสารเก่าไม่ถูกแก้ — ไม่มีการเปลี่ยนเลขที่ของใบที่ออกไปแล้ว

ALTER TABLE issuers
    ADD COLUMN invoice_prefix VARCHAR(20) NOT NULL DEFAULT '',
    ADD COLUMN invoice_start  INT         NOT NULL DEFAULT 1,
    ADD COLUMN receipt_prefix VARCHAR(20) NOT NULL DEFAULT 'PS-',
    ADD COLUMN receipt_start  INT         NOT NULL DEFAULT 32;

ALTER TABLE quoters
    ADD COLUMN quotation_prefix VARCHAR(20) NOT NULL DEFAULT 'PSPO-',
    ADD COLUMN quotation_start  INT         NOT NULL DEFAULT 1;
