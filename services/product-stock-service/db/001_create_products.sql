-- Product/Stock Service: cria a tabela de produtos no banco ferragista_estoque.
-- Corresponde a entidade br.com.ferragista.productstock.entity.Product.
-- Timestamps em timestamptz (a aplicacao grava Instant em UTC).
-- A remocao de produto e logica: deleted_at preenchido significa produto removido.

CREATE TABLE IF NOT EXISTS products (
    id         UUID           NOT NULL,
    name       VARCHAR(255)   NOT NULL,
    price      NUMERIC(12, 2) NOT NULL,
    quantity   INTEGER        NOT NULL,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ    NOT NULL,
    updated_at TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_products PRIMARY KEY (id),
    CONSTRAINT ck_products_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_products_price_positive CHECK (price > 0),
    CONSTRAINT ck_products_quantity_not_negative CHECK (quantity >= 0)
);
