-- Financial Service: receitas originadas por vendas (banco ferragista_financeiro).
-- sale_id e a chave primaria: garante no banco uma unica receita por venda, inclusive em chamadas concorrentes.
-- created_at e gravado em UTC pelo proprio banco na primeira gravacao e nunca e alterado.
-- Nao ha chave estrangeira para vendas: elas pertencem ao Sales Service.

CREATE TABLE IF NOT EXISTS revenues (
    sale_id      UUID           NOT NULL,
    total_amount NUMERIC(12, 2) NOT NULL,
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT pk_revenues PRIMARY KEY (sale_id),
    CONSTRAINT ck_revenues_total_positive CHECK (total_amount > 0)
);
