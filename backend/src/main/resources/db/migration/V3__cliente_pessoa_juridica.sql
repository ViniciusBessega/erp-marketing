-- =====================================================================
-- V3__cliente_pessoa_juridica.sql
-- Cliente pode ser pessoa física ou empresa (pessoa jurídica).
--   * Empresa: a coluna "nome" guarda a razão social; CNPJ obrigatório;
--     inscrição estadual e nome fantasia opcionais.
--   * O CNPJ aceita o formato alfanumérico da Receita Federal (a partir de 2026):
--     12 caracteres [0-9A-Z] + 2 dígitos verificadores numéricos.
--   * Empresa não tem CPF, data de nascimento nem gênero, e não é anonimizada
--     (a LGPD protege só pessoas físicas). O consentimento LGPD também não se
--     aplica a empresa; isso é garantido pela aplicação.
-- =====================================================================

ALTER TABLE cliente
    ADD COLUMN tipo_pessoa         VARCHAR(10)  NOT NULL DEFAULT 'FISICA',
    ADD COLUMN cnpj                VARCHAR(14),
    ADD COLUMN inscricao_estadual  VARCHAR(20),
    ADD COLUMN nome_fantasia       VARCHAR(150);

ALTER TABLE cliente
    ADD CONSTRAINT ck_cliente_tipo_pessoa CHECK (tipo_pessoa IN ('FISICA', 'JURIDICA')),
    ADD CONSTRAINT uk_cliente_cnpj UNIQUE (cnpj),                -- aceita vários nulos
    ADD CONSTRAINT ck_cliente_cnpj CHECK (cnpj ~ '^[0-9A-Z]{12}[0-9]{2}$'),
    -- cada tipo preenche só os campos que usa
    ADD CONSTRAINT ck_cliente_pessoa CHECK (
        (tipo_pessoa = 'FISICA'
            AND cnpj IS NULL AND inscricao_estadual IS NULL AND nome_fantasia IS NULL)
        OR (tipo_pessoa = 'JURIDICA'
            AND cnpj IS NOT NULL AND cpf IS NULL AND data_nascimento IS NULL AND genero IS NULL
            AND NOT anonimizado)
    );
