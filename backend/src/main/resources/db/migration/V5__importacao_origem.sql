-- =====================================================================
-- V5__importacao_origem.sql
-- Permite desfazer uma importação CSV já confirmada.
--   * Cada registro criado por uma importação guarda de qual importação veio (importacao_id).
--     Nulo = cadastrado pelas telas (ou importado antes desta migration).
--   * importacao.origem_registrada: true para importações confirmadas depois desta migration, as únicas
--     que podem ser desfeitas (as anteriores não têm a origem dos dados registrada).
--   * importacao.desfeita_em: quando uma importação confirmada foi desfeita (o status passa a DESCARTADA).
-- =====================================================================

ALTER TABLE importacao
    ADD COLUMN origem_registrada  BOOLEAN   NOT NULL DEFAULT FALSE,
    ADD COLUMN desfeita_em        TIMESTAMP,
    ADD CONSTRAINT ck_importacao_desfeita CHECK (desfeita_em IS NULL OR status = 'DESCARTADA');

ALTER TABLE cliente ADD COLUMN importacao_id BIGINT,
    ADD CONSTRAINT fk_cliente_importacao FOREIGN KEY (importacao_id) REFERENCES importacao (id) ON DELETE RESTRICT;
ALTER TABLE categoria ADD COLUMN importacao_id BIGINT,
    ADD CONSTRAINT fk_categoria_importacao FOREIGN KEY (importacao_id) REFERENCES importacao (id) ON DELETE RESTRICT;
ALTER TABLE produto ADD COLUMN importacao_id BIGINT,
    ADD CONSTRAINT fk_produto_importacao FOREIGN KEY (importacao_id) REFERENCES importacao (id) ON DELETE RESTRICT;
ALTER TABLE venda ADD COLUMN importacao_id BIGINT,
    ADD CONSTRAINT fk_venda_importacao FOREIGN KEY (importacao_id) REFERENCES importacao (id) ON DELETE RESTRICT;
ALTER TABLE movimentacao_estoque ADD COLUMN importacao_id BIGINT,
    ADD CONSTRAINT fk_movimentacao_importacao FOREIGN KEY (importacao_id) REFERENCES importacao (id) ON DELETE RESTRICT;

-- Índices parciais: só as linhas que vieram de importação
CREATE INDEX ix_cliente_importacao      ON cliente (importacao_id)              WHERE importacao_id IS NOT NULL;
CREATE INDEX ix_categoria_importacao    ON categoria (importacao_id)            WHERE importacao_id IS NOT NULL;
CREATE INDEX ix_produto_importacao      ON produto (importacao_id)              WHERE importacao_id IS NOT NULL;
CREATE INDEX ix_venda_importacao        ON venda (importacao_id)                WHERE importacao_id IS NOT NULL;
CREATE INDEX ix_movimentacao_importacao ON movimentacao_estoque (importacao_id) WHERE importacao_id IS NOT NULL;
