-- Sales Service: vendas e itens vendidos (banco ferragista_vendas).
-- Os precos de sale_items sao os precos historicos devolvidos pelo estoque na baixa.
-- unit_price e total_amount ficam nulos ate o estoque confirmar a baixa.
-- Nao ha chave estrangeira para produtos: eles pertencem ao Product/Stock Service.

CREATE TABLE IF NOT EXISTS sales (
    id            UUID           NOT NULL,
    status        VARCHAR(30)    NOT NULL,
    status_reason VARCHAR(40),
    total_amount  NUMERIC(12, 2),
    created_by    UUID           NOT NULL,
    created_at    TIMESTAMPTZ    NOT NULL,
    updated_at    TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_sales PRIMARY KEY (id),
    CONSTRAINT ck_sales_status CHECK (status IN (
        'PENDENTE', 'CONCLUIDA', 'CANCELADA', 'REJEITADA', 'PENDENTE_RECONCILIACAO')),
    CONSTRAINT ck_sales_total_positive CHECK (total_amount IS NULL OR total_amount > 0),
    CONSTRAINT ck_sales_concluded_has_total CHECK (status <> 'CONCLUIDA' OR total_amount IS NOT NULL)
);

CREATE TABLE IF NOT EXISTS sale_items (
    sale_id    UUID           NOT NULL,
    product_id UUID           NOT NULL,
    quantity   INTEGER        NOT NULL,
    unit_price NUMERIC(12, 2),
    CONSTRAINT pk_sale_items PRIMARY KEY (sale_id, product_id),
    CONSTRAINT fk_sale_items_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT ck_sale_items_quantity_positive CHECK (quantity > 0),
    CONSTRAINT ck_sale_items_price_positive CHECK (unit_price IS NULL OR unit_price > 0)
);

-- Apoia a localizacao de vendas que aguardam reconciliacao manual.
CREATE INDEX IF NOT EXISTS idx_sales_status ON sales (status);
