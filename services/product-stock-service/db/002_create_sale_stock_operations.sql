-- Product/Stock Service: registro da baixa de estoque por saleId.
-- Permite reconhecer reenvios da mesma venda e compensar a baixa uma unica vez.
-- Depende da tabela products (001_create_products.sql).

CREATE TABLE IF NOT EXISTS sale_stock_operations (
    sale_id        UUID        NOT NULL,
    status         VARCHAR(20) NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL,
    compensated_at TIMESTAMPTZ,
    CONSTRAINT pk_sale_stock_operations PRIMARY KEY (sale_id),
    CONSTRAINT ck_sale_stock_operations_status CHECK (status IN ('BAIXADO', 'COMPENSADO')),
    CONSTRAINT ck_sale_stock_operations_compensated CHECK (
        (status = 'COMPENSADO') = (compensated_at IS NOT NULL))
);

CREATE TABLE IF NOT EXISTS sale_stock_items (
    sale_id    UUID           NOT NULL,
    product_id UUID           NOT NULL,
    quantity   INTEGER        NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL,
    CONSTRAINT pk_sale_stock_items PRIMARY KEY (sale_id, product_id),
    CONSTRAINT fk_sale_stock_items_operation FOREIGN KEY (sale_id) REFERENCES sale_stock_operations (sale_id),
    CONSTRAINT fk_sale_stock_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_sale_stock_items_quantity_positive CHECK (quantity > 0),
    CONSTRAINT ck_sale_stock_items_price_positive CHECK (unit_price > 0)
);
