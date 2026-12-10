-- Financial Service: despesas (banco ferragista_financeiro), seção 18 de docs/arquitetura-servicos.
-- Somente despesas com status PAGA entram no fluxo de caixa, pela payment_date (RN03).
-- idempotency_key: chave do POST de criacao, unica enquanto a linha existir (DELETE fisico libera a chave).
-- original_*: dados da criacao, preservados para comparar reenvios da mesma chave depois de uma edicao.

CREATE TABLE IF NOT EXISTS expenses (
    id                   UUID           NOT NULL,
    description          VARCHAR(255)   NOT NULL,
    amount               NUMERIC(12, 2) NOT NULL,
    expense_date         DATE           NOT NULL,
    status               VARCHAR(10)    NOT NULL,
    payment_date         DATE,
    created_at           TIMESTAMPTZ    NOT NULL,
    idempotency_key      UUID           NOT NULL,
    original_description VARCHAR(255)   NOT NULL,
    original_amount      NUMERIC(12, 2) NOT NULL,
    original_date        DATE           NOT NULL,
    CONSTRAINT pk_expenses PRIMARY KEY (id),
    CONSTRAINT uq_expenses_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT ck_expenses_description CHECK (length(btrim(description)) > 0),
    CONSTRAINT ck_expenses_amount_positive CHECK (amount > 0),
    CONSTRAINT ck_expenses_original_amount_positive CHECK (original_amount > 0),
    CONSTRAINT ck_expenses_status CHECK (status IN ('PENDENTE', 'PAGA')),
    CONSTRAINT ck_expenses_payment_date CHECK ((status = 'PAGA') = (payment_date IS NOT NULL))
);

CREATE INDEX IF NOT EXISTS idx_expenses_expense_date ON expenses (expense_date);
CREATE INDEX IF NOT EXISTS idx_expenses_payment_date ON expenses (payment_date) WHERE status = 'PAGA';
