-- หนังสือรับรองการหักภาษี ณ ที่จ่าย ตามมาตรา 50 ทวิ (MySQL)
--
-- ผู้มีหน้าที่หักภาษี (payer_*) = ผู้จ่ายเงิน · ผู้ถูกหักภาษี (payee_*, addr_*) = ผู้มีเงินได้
--   ช่องของผู้ถูกหักภาษีแยกตามหน้ากรอก ภ.ง.ด.3 ของกรมสรรพากร: คำนำหน้า / ชื่อ / ชื่อกลาง / สกุล
--   และที่อยู่ทีละช่อง (อาคาร ห้อง ชั้น หมู่บ้าน เลขที่ หมู่ ซอย แยก ถนน จังหวัด อำเภอ ตำบล รหัสไปรษณีย์)
-- form_type: แบบที่อ้างถึงใน "ลำดับที่ ... ในแบบ" — PND1A / PND1A_SPECIAL / PND2 / PND3 / PND2A / PND3A / PND53
--
-- รายการเงินได้ (wht_certificate_items) — 1 แถวต่อการจ่าย 1 ครั้ง
--   income_type: ประเภทเงินได้ตามหน้ากรอก ภ.ง.ด.3 · OTHER = อื่น ๆ (ข้อความใน income_note)
--   tax_rate: 0.5 / 0.75 / 1 / 2 / 3 / 5 / 10 / 15 / NONE (ไม่หัก ณ ที่จ่าย) / PROGRESSIVE (ก้าวหน้า กรอกภาษีเอง)
--   payer_condition: WITHHOLD (หัก ณ ที่จ่าย) / ALWAYS (ออกให้ตลอดไป) / ONCE (ออกให้ครั้งเดียว)
--     (ตั้งชื่อ payer_condition เพราะ CONDITION เป็นคำสงวนของ MySQL)

CREATE TABLE wht_certificates (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    book_no           VARCHAR(20),
    cert_no           VARCHAR(20),
    sequence_no       VARCHAR(10),
    form_type         VARCHAR(15)   NOT NULL DEFAULT 'PND3',
    issue_date        DATE          NOT NULL,

    payer_name        VARCHAR(255)  NOT NULL,
    payer_tax_id      VARCHAR(13),
    payer_address     TEXT,

    payee_tax_id      VARCHAR(13)   NOT NULL,
    payee_title       VARCHAR(50),
    payee_first_name  VARCHAR(150)  NOT NULL,
    payee_middle_name VARCHAR(100),
    payee_last_name   VARCHAR(150),
    addr_building     VARCHAR(100),
    addr_room         VARCHAR(20),
    addr_floor        VARCHAR(20),
    addr_village      VARCHAR(100),
    addr_no           VARCHAR(30),
    addr_moo          VARCHAR(10),
    addr_soi          VARCHAR(100),
    addr_yaek         VARCHAR(100),
    addr_road         VARCHAR(100),
    addr_province     VARCHAR(100),
    addr_district     VARCHAR(100),
    addr_subdistrict  VARCHAR(100),
    addr_postcode     VARCHAR(5),

    total_amount      DECIMAL(14,2) NOT NULL DEFAULT 0,
    total_tax         DECIMAL(14,2) NOT NULL DEFAULT 0,

    created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE wht_certificate_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    certificate_id  BIGINT        NOT NULL,
    pay_date        DATE          NOT NULL,
    income_type     VARCHAR(30)   NOT NULL,
    income_note     VARCHAR(255),
    amount          DECIMAL(14,2) NOT NULL DEFAULT 0,
    tax_rate        VARCHAR(12)   NOT NULL,
    tax             DECIMAL(14,2) NOT NULL DEFAULT 0,
    payer_condition VARCHAR(10)   NOT NULL DEFAULT 'WITHHOLD',
    sort_order      INT           NOT NULL DEFAULT 0,
    CONSTRAINT fk_wht_items_certificate FOREIGN KEY (certificate_id)
        REFERENCES wht_certificates (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_wht_items_certificate ON wht_certificate_items (certificate_id);
CREATE INDEX idx_wht_certificates_payee ON wht_certificates (payee_tax_id);
