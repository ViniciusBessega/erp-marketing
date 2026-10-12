-- =====================================================================
-- V2__dados_iniciais.sql
-- Dados que o sistema precisa para funcionar desde a primeira execução.
-- O usuário administrador inicial NÃO é criado aqui (precisa de hash BCrypt):
-- a aplicação cria na inicialização se não houver nenhum usuário (ver CLAUDE.md).
-- =====================================================================

-- RF06 — parâmetros padrão (o administrador ajusta depois na tela de configurações)
INSERT INTO configuracao (id, modelo_slm, dias_produto_parado, minimo_vendas_analise, janela_resultado_dias, posicao_logo)
VALUES (1, 'qwen3:4b', 60, 30, 7, 'INF_DIR');

-- RF42 — calendário comercial brasileiro pré-carregado
-- dia_semana segue o padrão ISO (igual a java.time.DayOfWeek.getValue()): 1=segunda ... 7=domingo
INSERT INTO data_comemorativa (nome, tipo_regra, dia, mes, ordem_semana, dia_semana, antecedencia_dias, padrao_sistema) VALUES
    ('Carnaval',            'CARNAVAL',           NULL, NULL, NULL, NULL, 14, TRUE),
    ('Dia do Consumidor',   'FIXA',               15,   3,    NULL, NULL, 10, TRUE),
    ('Páscoa',              'PASCOA',             NULL, NULL, NULL, NULL, 21, TRUE),
    ('Dia das Mães',        'N_ESIMO_DIA_SEMANA', NULL, 5,    2,    7,    21, TRUE),
    ('Dia dos Namorados',   'FIXA',               12,   6,    NULL, NULL, 14, TRUE),
    ('Dia dos Pais',        'N_ESIMO_DIA_SEMANA', NULL, 8,    2,    7,    21, TRUE),
    ('Dia do Cliente',      'FIXA',               15,   9,    NULL, NULL, 10, TRUE),
    ('Dia das Crianças',    'FIXA',               12,   10,   NULL, NULL, 21, TRUE),
    ('Black Friday',        'BLACK_FRIDAY',       NULL, NULL, NULL, NULL, 21, TRUE),
    ('Natal',               'FIXA',               25,   12,   NULL, NULL, 30, TRUE);
