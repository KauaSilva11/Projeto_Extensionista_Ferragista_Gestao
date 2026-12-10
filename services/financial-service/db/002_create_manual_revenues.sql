-- Financial Service: receitas manuais (banco ferragista_financeiro), seção 18 de docs/arquitetura-servicos.
-- Separada de revenues (001), que guarda as receitas originadas por venda e nao muda.
-- idempotency_key: chave do POST de criacao, unica enquanto a linha existir (DELETE fisico libera a chave).
-- original_*: dados da criacao, preservados para comparar reenvios da mesma chave depois de uma edicao.
-- revenue_date e a data de calendario usada pelo fluxo de caixa e pelos relatorios.

CREATE TABLE IF NOT EXISTS manual_revenues (
    id                   UUID           NOT NULL,
    description          VARCHAR(255)   NOT NULL,
    amount               NUMERIC(12, 2) NOT NULL,
    revenue_date         DATE           NOT NULL,
    created_at           TIMESTAMPTZ    NOT NULL,
    idempotency_key      UUID           NOT NULL,
    original_description VARCHAR(255)   NOT NULL,
    original_amount      NUMERIC(12, 2) NOT NULL,
    original_date        DATE           NOT NULL,
    CONSTRAINT pk_manual_revenues PRIMARY KEY (id),
    CONSTRAINT uq_manual_revenues_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT ck_manual_revenues_description CHECK (length(btrim(description)) > 0),
    CONSTRAINT ck_manual_revenues_amount_positive CHECK (amount > 0),
    CONSTRAINT ck_manual_revenues_original_amount_positive CHECK (original_amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_manual_revenues_revenue_date ON manual_revenues (revenue_date);
