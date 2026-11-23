-- หนังสือรับรองการหักภาษี ณ ที่จ่าย (50 ทวิ) (PostgreSQL)
-- เทียบเท่ากับ db/migration/mysql/V10__wht_certificates.sql — คำอธิบายแต่ละคอลัมน์อยู่ในไฟล์นั้น

CREATE TABLE wht_certificates (
    id                BIGSERIAL PRIMARY KEY,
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

    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE wht_certificate_items (
    id              BIGSERIAL PRIMARY KEY,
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
);

CREATE INDEX idx_wht_items_certificate ON wht_certificate_items (certificate_id);
CREATE INDEX idx_wht_certificates_payee ON wht_certificates (payee_tax_id);
