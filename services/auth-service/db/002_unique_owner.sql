-- Auth Service: garante no banco que existe no maximo um PROPRIETARIO.
-- Evita dois cadastros simultaneos do primeiro usuario.

CREATE UNIQUE INDEX IF NOT EXISTS uk_users_single_owner
    ON users (role)
    WHERE role = 'PROPRIETARIO';
