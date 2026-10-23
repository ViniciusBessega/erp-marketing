-- Ajuste do logo na imagem da campanha (RF11): versão alternativa do logo e, em cada geração, a imagem sem
-- o logo e como ele foi aplicado. Assim o Administrador troca posição, tamanho e versão do logo sem chamar
-- a IA externa de novo.

-- Logo em outra cor (ex.: branco para fundos escuros). Opcional, mesmas regras do logo principal.
ALTER TABLE empresa
    ADD COLUMN logo_alternativo      BYTEA,
    ADD COLUMN logo_alternativo_mime VARCHAR(30),
    ADD CONSTRAINT ck_empresa_logo_alternativo      CHECK ((logo_alternativo IS NULL) = (logo_alternativo_mime IS NULL)),
    ADD CONSTRAINT ck_empresa_logo_alternativo_mime CHECK (logo_alternativo_mime IN ('image/png', 'image/jpeg', 'image/webp'));

-- imagem_sem_logo: a imagem da IA (já com a etiqueta de oferta, se houver) antes do logo. Gerações anteriores
-- a esta migration não têm, e o logo delas não pode ser ajustado (é preciso gerar de novo).
-- logo_posicao, logo_tamanho (% do lado menor) e logo_variante: como o logo está aplicado em "imagem".
-- etiqueta_posicao: canto da etiqueta de oferta, que o logo não pode ocupar (nula sem promoção).
ALTER TABLE campanha_geracao
    ADD COLUMN imagem_sem_logo  BYTEA,
    ADD COLUMN logo_posicao     VARCHAR(10),
    ADD COLUMN logo_tamanho     SMALLINT,
    ADD COLUMN logo_variante    VARCHAR(12),
    ADD COLUMN etiqueta_posicao VARCHAR(10),
    ADD CONSTRAINT ck_geracao_logo_posicao     CHECK (logo_posicao IN ('SUP_ESQ', 'SUP_DIR', 'INF_ESQ', 'INF_DIR')),
    ADD CONSTRAINT ck_geracao_logo_tamanho     CHECK (logo_tamanho BETWEEN 10 AND 40),
    ADD CONSTRAINT ck_geracao_logo_variante    CHECK (logo_variante IN ('PRINCIPAL', 'ALTERNATIVO')),
    ADD CONSTRAINT ck_geracao_etiqueta_posicao CHECK (etiqueta_posicao IN ('INF_ESQ', 'INF_DIR')),
    -- o logo e a etiqueta nunca no mesmo canto
    ADD CONSTRAINT ck_geracao_logo_etiqueta    CHECK (logo_posicao IS DISTINCT FROM etiqueta_posicao OR logo_posicao IS NULL);
