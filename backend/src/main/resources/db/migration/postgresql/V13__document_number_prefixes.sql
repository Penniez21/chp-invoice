-- คำนำหน้าเลขที่ + เลขเริ่มต้น แยกตามผู้ออก / ผู้เสนอราคา (PostgreSQL)
-- เทียบเท่ากับ db/migration/mysql/V13__document_number_prefixes.sql — คำอธิบายอยู่ในไฟล์นั้น

ALTER TABLE issuers
    ADD COLUMN invoice_prefix VARCHAR(20) NOT NULL DEFAULT '',
    ADD COLUMN invoice_start  INT         NOT NULL DEFAULT 1,
    ADD COLUMN receipt_prefix VARCHAR(20) NOT NULL DEFAULT 'PS-',
    ADD COLUMN receipt_start  INT         NOT NULL DEFAULT 32;

ALTER TABLE quoters
    ADD COLUMN quotation_prefix VARCHAR(20) NOT NULL DEFAULT 'PSPO-',
    ADD COLUMN quotation_start  INT         NOT NULL DEFAULT 1;
