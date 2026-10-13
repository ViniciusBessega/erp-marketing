-- =====================================================================
-- V4__venda_codigo_importacao.sql
-- Código da venda no sistema de origem, gravado pela importação CSV (RF35).
--   * Nulo nas vendas registradas pela tela.
--   * Índice único parcial: a mesma venda não pode ser importada duas vezes,
--     o que duplicaria os dados das análises e do contexto da SLM.
-- =====================================================================

ALTER TABLE venda
    ADD COLUMN codigo_importacao VARCHAR(60);

CREATE UNIQUE INDEX uk_venda_codigo_importacao ON venda (codigo_importacao)
    WHERE codigo_importacao IS NOT NULL;
