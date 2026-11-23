-- บันทึกรายจ่ายรายโครงการ (PostgreSQL)
-- เทียบเท่ากับ db/migration/mysql/V11__expenses.sql — คำอธิบายแต่ละคอลัมน์อยู่ในไฟล์นั้น

CREATE TABLE expenses (
    id           BIGSERIAL PRIMARY KEY,
    expense_date DATE          NOT NULL,
    project      VARCHAR(255)  NOT NULL,
    category     VARCHAR(20)   NOT NULL DEFAULT 'OTHER',
    description  VARCHAR(255)  NOT NULL,
    amount       DECIMAL(14,2) NOT NULL,
    note         VARCHAR(1000),
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_expenses_date    ON expenses (expense_date);
CREATE INDEX idx_expenses_project ON expenses (project, expense_date);
