-- Auth Service: cria a tabela de usuarios no banco ferragista_auth.
-- Corresponde a entidade br.com.ferragista.auth.entity.User.
-- Timestamps em timestamptz (a aplicacao grava Instant em UTC).

CREATE TABLE IF NOT EXISTS users (
    id            UUID         NOT NULL,
    name          VARCHAR(255) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_email_lowercase CHECK (email = lower(email)),
    CONSTRAINT ck_users_role CHECK (role IN ('PROPRIETARIO', 'FUNCIONARIO'))
);
