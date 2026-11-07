# CLAUDE.md — ERP Enxuto com IA para Marketing Digital em PMEs

Este arquivo orienta o Claude (Claude Code) a desenvolver este projeto. Leia-o inteiro antes de escrever qualquer código.

## 1. Contexto

Projeto de TCC (IFRS) de Vinicius Bessega: **"Proposta de um Sistema ERP Integrado à Inteligência Artificial para Automação de Marketing Digital em PMEs"**, em formato de artigo.

O sistema é um **ERP enxuto** (não é CRM nem ERP completo), focado exclusivamente em **analisar os dados de vendas da empresa e gerar marketing digital por IA**. Uma instalação por empresa (não é multiempresa).

Duas IAs:

1. **SLM interna** (small language model, até ~4B parâmetros, quantizada, rodando localmente no Ollama, em CPU). Já vem (fase 2) com fine-tuning em marketing digital; aprende sobre a empresa em tempo de execução, pelos **dados agregados** que o ERP envia. Produz o **briefing** da campanha. Nenhum dado pessoal de cliente sai do servidor.
2. **IA externa** (via API HTTPS). Recebe o briefing + a foto do produto e gera **imagem e legenda**. Fica atrás de uma interface no código para permitir trocar de provedor.

**Estratégia de desenvolvimento**: primeiro o sistema completo usando o **modelo base** da SLM só com prompts; depois (fase 2, fora do escopo deste código) o fine-tuning. Nada no sistema deve depender de o modelo ter fine-tuning: o nome do modelo vem de `configuracao.modelo_slm`.

**Sobre o desenvolvedor**: domina Java/Spring, **está aprendendo React**. Ao escrever código React, explique brevemente os conceitos usados (hooks, estado, efeitos, props) e prefira soluções simples e legíveis a soluções espertas.

## 2. Stack e ambiente

| Camada | Tecnologia |
|---|---|
| Back-end | Java 25, Spring Boot 4.1.x (Spring Framework 7, Hibernate 7, Jackson 3), Maven (wrapper `mvnw`) |
| Banco | PostgreSQL 17 (container Docker) |
| Migrations | Flyway (`spring-boot-starter-flyway` + `flyway-database-postgresql`) |
| Segurança | Spring Security + OAuth2 Resource Server (JWT HS256 emitido pelo próprio back), BCrypt |
| SLM | Ollama (container `ollama/ollama`), chamado por HTTP com `RestClient` (sem Spring AI) |
| Extras back | `commons-csv` (importação), `imageio-webp` TwelveMonkeys (ler WebP), `springdoc-openapi-starter-webmvc-ui` (Swagger), Lombok |
| Testes | JUnit 5, Spring Boot Test, Testcontainers (PostgreSQL) |
| Front-end | React + TypeScript + Vite, MUI (`@mui/material`, `x-data-grid`, `x-tree-view`, `x-date-pickers`, `x-charts`), React Router, TanStack Query, Axios, React Hook Form + Zod, dayjs |

**Não adicione dependências novas sem perguntar ao desenvolvedor**, explicando por que a dependência é necessária.

### Estrutura do repositório

```
erp-marketing/
├── backend/                 # Spring Boot (pacote raiz: erp_marketing.backend)
│   └── src/main/resources/
│       ├── application.properties
│       └── db/migration/    # V1__schema_inicial.sql, V2__dados_iniciais.sql, ...
├── frontend/                # React + Vite + TS
├── compose.yaml             # db (127.0.0.1:5433), slm (127.0.0.1:11434): dev e produção
├── compose.prod.yaml        # serviço app (produção), separado porque exige senhas com ":?"
├── Dockerfile               # multi-stage: front (Node) → jar com o front em static/ (Maven) → JRE
├── backup.ps1               # backup do banco com pg_dump (backups/, fora do Git)
├── IMPLANTACAO.md           # instalação, portas, backup e restauração
├── .dockerignore
├── .env                     # DB_PASSWORD, IA_EXTERNA_API_KEY, JWT_SECRET (fora do Git)
└── CLAUDE.md
```

### Como rodar (Windows)

- Docker Desktop aberto.
- Back: `cd backend` e `mvnw spring-boot:run` (ou Run no IntelliJ com *Working directory* = `$MODULE_WORKING_DIR$`). O `spring-boot-docker-compose` sobe `db` e `slm` sozinho, a partir de `../compose.yaml`, e configura o datasource.
- Front: `cd frontend` e `npm run dev` → `http://localhost:5173`. O Vite faz proxy de `/api` para `http://localhost:8080`.
- Swagger: `http://localhost:8080/swagger-ui.html`.
- Produção: `docker compose -f compose.yaml -f compose.prod.yaml up -d --build` → `http://localhost:8080` (detalhes em `IMPLANTACAO.md`). Usa a mesma porta 8080 do dev: pare um antes de subir o outro.
- O PostgreSQL do container está na porta **5433** do host (a 5432 é de um Postgres instalado no Windows).
- Modelos no Ollama: `docker compose exec slm ollama list`. Candidatos em teste: `qwen3:4b`, `gemma3:4b`, `llama3.2:3b`.

`application.properties` já contém:

```properties
spring.docker.compose.file=../compose.yaml
spring.docker.compose.lifecycle-management=start-only
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
```

## 3. Banco de dados

**A fonte da verdade do schema são as migrations em `backend/src/main/resources/db/migration/`.** Leia `V1__schema_inicial.sql` antes de criar qualquer entidade. Não duplique o SQL em outro lugar.

- 26 tabelas em 4 domínios: (1) acesso, configuração, empresa, importação; (2) lojas, produtos, estoque; (3) clientes e vendas; (4) campanhas e IA.
- `V2__dados_iniciais.sql` insere `configuracao` (id 1) e o calendário comercial (`data_comemorativa` com `padrao_sistema = true`).
- `V3__cliente_pessoa_juridica.sql`: o cliente pode ser pessoa física ou jurídica (`cliente.tipo_pessoa` = `FISICA`/`JURIDICA`, padrão `FISICA`). Para empresa, `nome` guarda a razão social, `cnpj` é obrigatório (formato alfanumérico da Receita: 12 caracteres `[0-9A-Z]` + 2 dígitos, `ck_cliente_cnpj`, único em `uk_cliente_cnpj`) e `inscricao_estadual` e `nome_fantasia` são opcionais. `ck_cliente_pessoa` garante que cada tipo preenche só os campos dele: empresa não tem CPF, data de nascimento nem gênero e não é anonimizada (a LGPD protege só pessoas físicas). O consentimento LGPD também não se aplica a empresa, mas isso é garantido pela aplicação.
- `V4__venda_codigo_importacao.sql`: `venda.codigo_importacao` (opcional) guarda o código da venda no sistema de origem quando ela vem da importação CSV. O índice único parcial `uk_venda_codigo_importacao` impede importar a mesma venda duas vezes.
- **Nunca altere uma migration já aplicada.** Toda mudança de schema é uma nova migration (`V3__descricao.sql`, ...). O Hibernate **não cria nem altera tabelas** (`ddl-auto=validate`); se uma entidade não bater com o schema, a aplicação não sobe.

### Regras que o banco já garante (não reimplementar, mas tratar o erro)

- `CHECK id = 1` em `empresa` e `configuracao` (registro único).
- Loja `FISICA`/`MISTA` exige CEP, logradouro, número, cidade, UF e horário (RN01).
- Venda: `canal = ONLINE` ⇔ `plataforma_online_id` preenchida; FK composta `(plataforma_online_id, loja_id)` garante plataforma da mesma loja (RN16).
- Venda: `CANCELADA` ⇔ `cancelada_em` e `cancelada_por` preenchidos.
- `estoque.quantidade >= 0` (RN18).
- Movimentação: sinal coerente com o tipo (ENTRADA e DEVOLUCAO_CANCELAMENTO positivas, SAIDA_VENDA negativa, AJUSTE qualquer, nunca zero); SAIDA_VENDA e DEVOLUCAO_CANCELAMENTO exigem `venda_id`; FK composta para `estoque (produto_id, loja_id)`, então a linha de estoque precisa existir antes.
- Índices únicos parciais: uma imagem principal por produto; um consentimento LGPD ativo por cliente; uma geração selecionada por campanha.
- Categoria: `nivel` entre 1 e 3; raiz ⇔ nível 1.
- Produto: os três campos de promoção juntos (todos nulos ou todos preenchidos), `preco_promocional < preco`, `promocao_fim >= promocao_inicio`.
- Campanha `APROVADA`/`PUBLICADA` exige `aprovada_em` e `aprovada_por`; `PUBLICADA` exige `publicada_em`; origem `DATA_COMEMORATIVA` exige `data_comemorativa_id`.
- Geração: a `chamada_api_id` precisa ser da mesma campanha (FK composta); imagem e MIME juntos.
- Termo proibido único por empresa sem diferenciar maiúsculas (`lower(termo)`).
- `ON DELETE RESTRICT` em tudo que tem histórico; `CASCADE` só em listas que pertencem ao pai (imagens do produto, erros da importação, vínculos usuário-loja, redes, cores e termos da empresa).

Traduza violações de constraint (`DataIntegrityViolationException`) em mensagens claras em português, identificando a constraint pelo nome (`ck_...`, `uk_...`, `fk_...`).

### Regras que ficam na aplicação (camada de serviço)

- Loja `ONLINE`/`MISTA` precisa de ao menos uma plataforma ativa (RN01).
- Canal da venda compatível com o tipo da loja: FISICA só BALCAO, ONLINE só ONLINE, MISTA ambos (RN16). Mesma regra para `campanha.canal_alvo` (FISICA só BALCAO, ONLINE só ONLINE, MISTA aceita BALCAO, ONLINE ou AMBOS — RN02).
- Operador só registra/consulta vendas das lojas vinculadas em `usuario_loja`; Administrador acessa todas (RN25).
- Produto só em categoria folha (sem subcategorias); `categoria.nivel = nível do pai + 1` (RN08).
- Não excluir categoria com produtos ou subcategorias; produto/cliente com vendas só podem ser desativados (RN09, RN10). Prefira sempre **desativar** (`ativo = false`).
- Registro de venda, baixa de estoque e movimentações na **mesma transação** (`@Transactional`); cancelamento devolve o estoque na mesma transação (RF24). Venda com saldo insuficiente é recusada (RN18) com mensagem clara (não só pelo CHECK).
- `venda.total = Σ (quantidade × preco_unitario − desconto)` dos itens, calculado no back (RF32). `desconto` é valor em R$ sobre a linha inteira.
- `item_venda.preco_unitario` é sempre o preço do produto **na data da venda**: o promocional dentro do período da promoção, o normal fora dele (RN12, RN26). O back recusa outro valor; abatimento vai no `desconto`. A importação CSV de vendas antigas não passa por essa regra (o preço histórico pode ter sido outro).
- Produto da campanha precisa ter saldo na loja-alvo e, se a campanha foi por categoria, pertencer a ela (RN19, RN24).
- Legenda com termo proibido bloqueia a aprovação (RN21), comparação sem diferenciar maiúsculas e acentos.
- Só uma `campanha_geracao` com `selecionada = true`; ao selecionar outra, desmarcar a anterior na mesma transação.

### Mapeamento JPA (pegadinhas — siga à risca)

- **BYTEA**: `byte[]` **sem `@Lob`**. No PostgreSQL `@Lob` vira `oid` (large object) e quebra o `validate`.
- **JSONB** (`campanha.briefing`, `contexto_slm.conteudo`): `@JdbcTypeCode(SqlTypes.JSON)` com `@Column(columnDefinition = "jsonb")`. Pode mapear para `String` ou para um record/`Map`.
- **TEXT**: `@Column(columnDefinition = "text")`.
- **Enums**: `@Enumerated(EnumType.STRING)`; os valores do enum Java devem ser idênticos aos do CHECK.
- **SMALLINT** (`empresa.id`, `configuracao.id`, `categoria.nivel`, campos de `data_comemorativa`): `Short`.
- **NUMERIC(12,2)**: `BigDecimal`. **TIMESTAMP**: `LocalDateTime`. **DATE**: `LocalDate`.
- IDs `BIGINT GENERATED BY DEFAULT AS IDENTITY`: `@GeneratedValue(strategy = GenerationType.IDENTITY)`.
- Chaves compostas (`usuario_loja`, `estoque`): `@EmbeddedId` ou `@IdClass`.
- `empresa` e `configuracao` têm id fixo 1, sem `@GeneratedValue`.
- Imagens ficam em entidades próprias (`ProdutoImagem`, `CampanhaGeracao`); nunca carregue bytes em listagens (RNF09). Associações `@ManyToOne(fetch = LAZY)`.
- Entidades com Lombok: use `@Getter`/`@Setter`, **nunca `@Data`** (equals/hashCode e toString quebram com relacionamentos lazy). DTOs são `record`.
- Use `LocalDateTime` com fuso da JVM `America/Sao_Paulo` (horário local da loja importa para as análises por hora e dia da semana).

## 4. Convenções do back-end

- Organização por domínio: `erp_marketing.backend.<dominio>` com `controller`, `service`, `repository`, `dto`, `entity` (ou subpacotes equivalentes). Domínios: `acesso`, `configuracao`, `empresa`, `loja`, `catalogo` (categoria, produto, imagem), `estoque`, `cliente`, `venda`, `importacao`, `analise`, `calendario` (datas comemorativas), `slm`, `iaexterna`, `campanha`, `comum` (erros, segurança, utilitários).
- Nomes em **português**, coerentes com o banco (`Venda`, `ItemVenda`, `MovimentacaoEstoque`...).
- API REST sob `/api/...`, JSON, DTOs de entrada validados com Bean Validation (`@Valid`). Erros no formato `ProblemDetail` (RFC 9457), mensagens em português.
- Listagens paginadas (`Pageable`) com os filtros dos requisitos.
- Imagens: endpoints próprios que devolvem bytes com o `Content-Type` correto (ex.: `GET /api/produtos/{id}/imagens/{imagemId}`); upload por `multipart/form-data`.
- Lógica de negócio nos `service`, nunca nos `controller`.
- Rotinas agendadas com `@Scheduled` (`@EnableScheduling`). Retry com `@Retryable` nativo do Spring Framework 7 (`@EnableResilientMethods`); não usar `spring-retry`.
- Segredos só em variável de ambiente: `IA_EXTERNA_API_KEY`, `JWT_SECRET` (RNF05). Nunca no código, no banco ou em log. A tela de configurações só mostra se a chave está configurada.
- **Administrador inicial**: na inicialização, se a tabela `usuario` estiver vazia, criar um ADMINISTRADOR com login e senha de `app.admin.login` / `app.admin.senha` (variáveis de ambiente; em dev, padrão `admin` / `admin123`) e registrar no log que a senha deve ser trocada.
- **Registro único da empresa**: se não existir, a tela de dados da empresa cria o registro com id 1 no primeiro salvamento.

### Segurança

- Login (`POST /api/auth/login`) valida BCrypt e devolve JWT assinado com `JWT_SECRET` (HS256, via `NimbusJwtEncoder`); as demais rotas exigem `Authorization: Bearer`. O claim de perfil vira authority `ROLE_ADMINISTRADOR` ou `ROLE_OPERADOR`.
- Controle por perfil em todos os endpoints (RNF06): `@PreAuthorize`. Operador **não** gera nem aprova campanhas e **não** acessa configurações (RN14, RN29).
- Escopo de loja do Operador aplicado no serviço (RN25).
- Usuário desativado não faz login.

## 5. Integrações de IA

### SLM (Ollama)

- `POST {OLLAMA_URL}/api/chat` (padrão `http://localhost:11434`), com `model` = `configuracao.modelo_slm`, `stream: false`, **`think: false`** (modelos como Qwen3 têm modo de raciocínio que estoura o tempo em CPU) e `format` = **JSON Schema** do briefing (saída estruturada). Valide o JSON devolvido; se inválido, uma nova tentativa e depois erro claro.
- Timeout alinhado ao RNF07 (briefing em até 60 s em CPU).
- O que vai para a SLM: **apenas dados agregados** (RF37–RF39, RF45), dados da empresa e da marca, dados do produto, exemplos de campanhas aprovadas, legendas editadas e resultados medidos (RF51). Nunca dados pessoais de clientes.
- Cada envio de contexto é gravado em `contexto_slm` (`conteudo` JSONB = exatamente o que foi enviado); a campanha aponta para ele. Isso é a rastreabilidade do experimento do artigo.
- **Carga inicial** (RF46): na primeira ligação numa empresa com dados existentes; pode demorar, mas deve exibir progresso (RNF07).
- Briefing (RF49), campos mínimos: produto principal, público, objetivo, tom de voz da marca, chamada para ação compatível com o canal-alvo (RN02), rede social e formato, prompt para a IA externa. Respeitar termos proibidos e RN12 (sem promoção fora do período).
- Com menos vendas que `configuracao.minimo_vendas_analise`, marcar `campanha.baixa_confianca = true` e a SLM deve dizer isso na sugestão (RN15).
- Sempre enviar o **percentual de vendas identificadas** por loja e canal (RF39), para a SLM pesar menos o perfil demográfico quando ele for pouco confiável.

### IA externa

- Interface no código (ex.: `GeradorConteudoExterno`) com uma implementação por provedor (RNF12). **Implemente primeiro um gerador falso** (devolve uma imagem de placeholder e uma legenda fixa), para desenvolver sem chave de API. O provedor real ainda não foi escolhido; ele precisa aceitar a **foto do produto como imagem de referência** (edição de imagem), para não inventar o produto.
- Envio (RF52): prompt com o briefing, as cores da marca e, em promoção, os textos exatos da etiqueta de oferta; proporção conforme o formato (FEED 4:5, STORIES 9:16 — RN30); imagem principal do produto e logo da empresa (e o logo alternativo, se houver) em base64 com MIME, cada imagem marcada por um rótulo (`[FOTO DO PRODUTO]`, `[LOGO DA EMPRESA]`). Só isso (RN13).
- Timeout, até 2 novas tentativas e mensagem clara; o briefing gerado nunca se perde (RNF10).
- Toda chamada, com sucesso ou erro, vira uma linha em `chamada_api_externa` com a duração (RF58). Só a chamada bem-sucedida gera `campanha_geracao`.
- Produto sem imagem principal: gera só a legenda (RN11).

### Imagens

- Formatos aceitos: JPEG, PNG, WebP, até 5 MB (RNF08). Validar lendo com `ImageIO` (o plugin TwelveMonkeys habilita WebP); não confiar só no `Content-Type` enviado.
- Redimensionar antes de enviar à API (RNF08) com Java2D.
- **Logo e etiqueta de oferta** (RF11, RN20, RN12): o logo original (`empresa.logo`, redimensionado para no máximo 512 px) vai junto para a IA, que o compõe na arte **sem alterar** (só redimensiona), de preferência no canto de `configuracao.posicao_logo`. Com logo alternativo, a IA usa a versão de maior contraste. Em promoção, a IA desenha uma etiqueta de oferta no estilo do varejo atual com os textos montados pelo sistema (percentual, "De" riscado, "Por", período). O sistema não sobrepõe nada depois: colado por cima, o logo ou a etiqueta cobriam o produto. As colunas de ajuste de logo da V7 em `campanha_geracao` não são mais usadas.

## 6. Datas comemorativas e análises

- O ERP calcula **quando**; a SLM decide **o quê** (RN22). `data_comemorativa` guarda a regra; a data do ano é calculada, nunca gravada.
- Regras:
  - `FIXA`: `dia`/`mes`.
  - `N_ESIMO_DIA_SEMANA`: `ordem_semana`-ésimo `dia_semana` (ISO, 1 = segunda ... 7 = domingo, igual a `DayOfWeek.getValue()`) do `mes` (ex.: Dia das Mães = 2º domingo de maio).
  - `PASCOA`: algoritmo de Meeus/Jones/Butcher (abaixo).
  - `CARNAVAL`: terça-feira de Carnaval = Páscoa − 47 dias.
  - `BLACK_FRIDAY`: dia seguinte à 4ª quinta-feira de novembro.
- Páscoa (divisões inteiras) — implementar exatamente assim, com teste unitário para vários anos conhecidos:

```java
int a = ano % 19, b = ano / 100, c = ano % 100, d = b / 4, e = b % 4;
int f = (b + 8) / 25, g = (b - f + 1) / 3;
int h = (19 * a + b - d - g + 15) % 30;
int i = c / 4, k = c % 4;
int l = (32 + 2 * e + 2 * i - h - k) % 7;
int m = (a + 11 * h + 22 * l) / 451;
int mes = (h + l - 7 * m + 114) / 31;
int dia = ((h + l - 7 * m + 114) % 31) + 1;
```

- Rotina agendada diária (RF44): para cada data ativa cuja ocorrência está dentro de `antecedencia_dias`, deixar pronta uma sugestão de campanha (`origem = DATA_COMEMORATIVA`), sem duplicar se já existir para aquela ocorrência.
- RF45: comparar vendas por categoria nas semanas da mesma data no ano anterior com a média do período; sem histórico, a SLM sugere só com o conhecimento dela e informa isso (RN23).
- Análises (RF37–RF40) são **consultas agregadas** sobre `venda` + `item_venda` (sem tabelas próprias), sempre excluindo vendas `CANCELADA` (RN07):
  - "O quê e quando" (RF37): **todas** as vendas válidas, inclusive anônimas — produtos e categorias mais vendidos, sazonalidade mensal, dia da semana, hora, ticket médio, forma de pagamento, desempenho por loja e canal.
  - "Quem" (RF38): **só** vendas com cliente que tinha consentimento ativo e não está anonimizado — gênero, faixa etária e cidade cruzados com produto e categoria (RN04, RN05, RN28).
  - Vendas para cliente **pessoa jurídica** ficam fora dos cruzamentos de gênero e faixa etária, porque empresa não tem esses dados (V3).
  - Idade calculada **na data da venda** e agrupada em faixas 18–24, 25–34, 35–44, 45–54, 55+ (RN06). Dados derivados (idade, faixa, variação percentual, data comemorativa do ano) nunca são gravados.
  - Produto parado (RF26): saldo > 0 na loja e sem venda há `configuracao.dias_produto_parado` dias.
- Resultado da campanha (RF60, RN27): só para `PUBLICADA`, após o fim da janela; compara quantidade e receita do produto principal na loja-alvo nos N dias antes e depois de `publicada_em` (N = `configuracao.janela_resultado_dias`, gravado em `resultado_campanha.janela_dias`). Indica associação, não causalidade.

## 7. LGPD

- Consentimento é histórico (`consentimento_lgpd`): aceite cria linha; revogação preenche `data_revogacao`; novo aceite cria nova linha (RF28, RF29).
- Anonimização (RF30): substitui nome por um marcador (ex.: "Cliente anonimizado"), apaga CPF, e-mail, telefone, data de nascimento, gênero, cidade, UF e país; marca `anonimizado = true` e `anonimizado_em`. As vendas continuam e passam a contar só nas análises de "o quê e quando".
- Dados pessoais processados apenas localmente (RNF05).

## 8. Front-end

- Interface em **português**, para usuário sem conhecimento técnico de marketing ou IA (RNF11).
- Estrutura sugerida: `src/api` (Axios com interceptor que injeta o JWT e trata 401), `src/pages`, `src/components`, `src/hooks`, `src/types` (espelho dos DTOs).
- Dados do servidor com TanStack Query; formulários com React Hook Form + Zod; tabelas com `DataGrid`; árvore de categorias com `x-tree-view` (RF17); gráficos do dashboard (RF40) e do comparativo (RF61) com `x-charts`.
- Rotas protegidas por perfil; menu de Configurações só para Administrador.
- Cor da marca com `<input type="color">`; copiar legenda com `navigator.clipboard`; baixar imagem por link de blob (RF56).
- Telas de cadastro e listagem devem responder em até 2 s (RNF07).
- Explique os trechos de React ao desenvolvedor (seção 1).

## 9. Ordem de implementação

Implemente em fatias verticais (back + front + testes de cada uma), nesta ordem. Ao terminar cada etapa, pare e mostre ao desenvolvedor o que foi feito antes de seguir.

1. **Base**: entidades e repositórios do domínio 1, segurança JWT, admin inicial, tratamento de erros, configurações, dados da empresa e identidade visual (RF01–RF11, sem a composição do logo).
2. **Catálogo e estoque**: lojas e plataformas, categorias em árvore, produtos e imagens, estoque e movimentações (RF12–RF26).
3. **Clientes e vendas**: clientes, LGPD, vendas com baixa/devolução de estoque, cancelamento, filtros (RF27–RF34).
4. **Importação CSV** com validação por linha e confirmação (RF35, RF36).
5. **Análises e dashboard** (RF37–RF40).
6. **Calendário comercial**: cálculo das datas, rotina agendada (RF41–RF45).
7. **SLM**: contexto, carga inicial, sugestões e briefing com o modelo base via prompt (RF46–RF51).
8. **IA externa e campanhas**: gerador falso, geração, logo, revisão, aprovação, download (RF52–RF58).
9. **Resultados**: publicação e medição (RF59–RF61).
10. **Implantação**: Dockerfile multi-stage (build do front copiado para `static/` do Spring + build Maven + JRE), serviço `app` do compose, encaminhamento das rotas do SPA para `index.html`, rotina de backup documentada com `pg_dump` (RNF02, RNF13).

## 10. Testes

- Testes unitários para cálculo de datas (Páscoa, Carnaval, n-ésimo dia, Black Friday), faixa etária na data da venda, total da venda, regras de canal × tipo de loja e validação de termos proibidos.
- Testes de integração com **Testcontainers (PostgreSQL)** para tudo que depende das migrations (CHECKs, índices parciais, FKs compostas) e para o fluxo venda → estoque → cancelamento.
- Não use H2: o schema usa recursos específicos do PostgreSQL.

## 11. Fora do escopo (não implementar)

Financeiro, fiscal (NF-e), estoque avançado (lotes, validade, custo médio, inventário), compras, RH, produção; multiempresa; publicação automática em redes sociais; integração com APIs de marketplaces; vídeo e carrossel com vários produtos; preço diferente por canal; funil de vendas e gestão de leads; devolução parcial e troca (só cancelamento da venda inteira).

## 12. Requisitos

### Atores

| Ator | Responsabilidades |
|---|---|
| Administrador | Dono ou gestor da PME. Configura a empresa, cadastra lojas e usuários, gera e aprova campanhas. |
| Operador | Vendedor ou atendente. Registra vendas e clientes, consulta produtos. Não gera campanhas. |
| SLM interna | Analisa os dados agregados e produz o briefing de marketing. |
| IA externa | Gera imagem e legenda a partir do briefing e da foto do produto. |

### Requisitos funcionais

| ID | Requisito |
|---|---|
| RF01 | Autenticar usuários por login e senha. |
| RF02 | Cadastrar, editar e desativar usuários com perfil Administrador ou Operador. |
| RF03 | Restringir funcionalidades conforme o perfil. |
| RF04 | Vincular o Operador a uma ou mais lojas; o Administrador acessa todas. |
| RF05 | Administrador redefine a senha de qualquer usuário; cada usuário troca a própria senha. |
| RF06 | Manter, em tela exclusiva do Administrador, os parâmetros: modelo da SLM, dias sem venda para produto parado, mínimo de vendas para análise confiável, janela em dias para medir resultado e posição do logo na imagem. |
| RF07 | Manter os dados da empresa: nome, segmento, descrição do negócio, público-alvo declarado e redes sociais. |
| RF08 | Cadastrar o logo da empresa, armazenado no banco (BYTEA) com o tipo MIME. |
| RF09 | Cadastrar as cores da marca em hexadecimal, cada uma com seu papel (primária, secundária, destaque). |
| RF10 | Definir o tom de voz (padrão pré-definido mais descrição livre), o slogan e os termos proibidos da marca. |
| RF11 | Enviar o logo original à IA externa para ser composto na imagem sem alteração (só redimensionado), de preferência na posição configurada. |
| RF12 | Cadastrar, editar e desativar lojas. |
| RF13 | Definir o tipo da loja: só física, só online ou mista. |
| RF14 | Para loja física ou mista, registrar endereço completo e horário de funcionamento. |
| RF15 | Para loja online ou mista, registrar uma ou mais plataformas de venda online com nome e link. |
| RF16 | Cadastrar, editar e desativar categorias hierárquicas com até 3 níveis. |
| RF17 | Exibir as categorias em árvore. |
| RF18 | Cadastrar, editar e desativar produtos com nome, descrição, categoria, preço, preço promocional (opcional), período da promoção e situação. |
| RF19 | Anexar uma ou mais imagens ao produto, armazenadas no banco (BYTEA) com o tipo MIME, marcando uma como principal. |
| RF20 | Listar e filtrar produtos por categoria, situação, promoção e situação de estoque. |
| RF21 | Controlar o saldo de cada produto por loja, compartilhado entre todos os canais da loja. |
| RF22 | Definir o estoque mínimo por produto e loja e alertar quando o saldo ficar abaixo dele. |
| RF23 | Registrar movimentações de entrada, saída por venda, ajuste e devolução por cancelamento, com data, quantidade, usuário e venda de origem. |
| RF24 | Baixar o estoque automaticamente ao registrar uma venda e devolvê-lo ao cancelá-la. |
| RF25 | Consultar o saldo e o histórico de movimentações por produto e loja. |
| RF26 | Identificar produtos parados (com saldo e sem venda há um número de dias configurável) para sugestão de campanha. |
| RF27 | Cadastrar, editar e desativar clientes pessoa física ou jurídica. Pessoa física: nome, CPF (opcional), e-mail, telefone, data de nascimento, gênero (feminino, masculino, outro, prefiro não informar), cidade, UF e país. Pessoa jurídica: razão social, CNPJ (obrigatório), inscrição estadual e nome fantasia (opcionais), e-mail, telefone, cidade, UF e país. |
| RF28 | Registrar o consentimento LGPD do cliente (aceite e data) para uso dos dados em análises de marketing. |
| RF29 | Registrar a revogação do consentimento LGPD (data), a pedido do cliente, a qualquer momento. |
| RF30 | Anonimizar os dados pessoais de um cliente a pedido do titular, mantendo as vendas dele no histórico como anônimas. |
| RF31 | Registrar venda com data e hora, loja, canal (balcão ou online; se online, a plataforma), forma de pagamento (dinheiro, Pix, débito, crédito, boleto, outro), cliente (opcional) e itens (produto, quantidade, preço unitário do cadastro na data da venda e desconto). |
| RF32 | Calcular automaticamente o total da venda. |
| RF33 | Cancelar venda, mantendo o registro com status cancelada. |
| RF34 | Listar e filtrar vendas por período, loja, canal, forma de pagamento, cliente e produto. |
| RF35 | Importar clientes, produtos, categorias, saldos iniciais de estoque e vendas existentes via arquivo CSV com layout definido. |
| RF36 | Validar o arquivo e exibir um relatório de erros por linha antes de confirmar a importação. |
| RF37 | Gerar consultas agregadas sobre "o quê e quando", com todas as vendas válidas: produtos e categorias mais vendidos, sazonalidade mensal, dia da semana, horário, ticket médio, forma de pagamento e desempenho por loja e canal. |
| RF38 | Gerar consultas agregadas sobre "quem", só com vendas identificadas de clientes com consentimento ativo: gênero, faixa etária e cidade, cruzados com produto e categoria. |
| RF39 | Calcular o percentual de vendas identificadas por loja e canal e enviá-lo junto às análises. |
| RF40 | Exibir um painel (dashboard) com os principais indicadores. |
| RF41 | Cadastrar, editar e desativar datas comemorativas com nome, regra (data fixa ou calculada) e antecedência ideal da campanha em dias. |
| RF42 | Pré-carregar o calendário comercial brasileiro (ex.: Carnaval, Páscoa, Dia das Mães, Dia dos Namorados, Dia dos Pais, Dia das Crianças, Black Friday, Natal) e permitir datas próprias da empresa. |
| RF43 | Calcular automaticamente a data de cada comemoração no ano corrente, inclusive as móveis (Páscoa pelo algoritmo de Meeus/Jones/Butcher, Carnaval, n-ésimo domingo do mês, Black Friday). |
| RF44 | Executar rotina agendada que identifica as datas dentro da janela de antecedência e deixa pronta uma sugestão de campanha para cada uma. |
| RF45 | Comparar as vendas por categoria nas semanas da mesma data no ano anterior com a média do período e enviar o resultado à SLM. |
| RF46 | Executar a carga inicial de conhecimento quando o sistema é ligado pela primeira vez numa empresa com dados existentes. |
| RF47 | Atualizar o contexto da SLM sempre que houver novos dados relevantes (por agendamento ou sob demanda). |
| RF48 | Gerar sugestões de campanha (produto ou categoria, público e objetivo), justificadas pelos dados, priorizando produtos parados e descartando produtos sem saldo. |
| RF49 | Gerar o briefing da campanha: produto principal, público, objetivo, tom de voz da marca, chamada para ação compatível com o canal-alvo, rede social e formato, e prompt para a IA externa, respeitando os termos proibidos. |
| RF50 | Permitir ao usuário escolher loja, canal-alvo (em loja mista: balcão, online ou ambos), rede social (Instagram ou Facebook) e formato (feed ou stories) e, opcionalmente, um produto ou uma categoria. Com categoria, a SLM escolhe o produto principal pela análise dos dados; sem escolha, a SLM sugere. |
| RF51 | Usar campanhas aprovadas, legendas editadas pelo usuário e resultados medidos de campanhas anteriores como exemplos no contexto da SLM. |
| RF52 | Enviar à IA externa o briefing, as cores da marca, a proporção da imagem conforme o formato, a imagem principal do produto e o logo da empresa em base64, com o tipo MIME. |
| RF53 | Receber e armazenar a imagem gerada (já com o logo composto pela IA) e a legenda. |
| RF54 | Permitir ao usuário revisar, editar a legenda, regenerar ou descartar o resultado. |
| RF55 | Aprovar campanha, alterando o status para aprovada. |
| RF56 | Baixar a imagem e copiar a legenda da campanha aprovada para publicação manual. |
| RF57 | Manter histórico de campanhas com status (rascunho, gerada, aprovada, publicada, descartada), loja, canal-alvo, rede social, formato, produto principal, data comemorativa de origem (opcional), briefing, prompt enviado e resultado. |
| RF58 | Registrar cada chamada à API externa: data, duração, sucesso ou erro. |
| RF59 | Registrar a data em que a campanha aprovada foi publicada, alterando o status para publicada. |
| RF60 | Comparar as vendas do produto principal na loja-alvo nos N dias antes e depois da publicação (N configurável) e exibir o resultado na campanha. |
| RF61 | Exibir um comparativo do resultado de todas as campanhas publicadas, por produto, categoria, rede social, formato e canal. |

### Regras de negócio

| ID | Regra |
|---|---|
| RN01 | Loja só física exige endereço e horário; loja só online exige ao menos uma plataforma com link; loja mista exige os dois. |
| RN02 | A chamada para ação da legenda segue o canal-alvo: balcão convida a visitar a loja e informa o endereço; online direciona para a plataforma e nunca sugere ir à loja física; ambos menciona as duas opções. |
| RN03 | Venda sem cliente é registrada com cliente nulo. Não existe cliente fictício "Consumidor Final". |
| RN04 | Vendas anônimas entram nas análises de "o quê e quando" e ficam fora das análises de "quem". |
| RN05 | Clientes sem consentimento LGPD são tratados como anônimos nas análises. |
| RN06 | A idade é calculada na data da venda, não na data atual, e agrupada em faixas etárias (18–24, 25–34, 35–44, 45–54, 55+). |
| RN07 | Vendas canceladas não entram em nenhuma análise. |
| RN08 | O produto deve estar vinculado a uma categoria do nível mais específico. Não pode haver mais de 3 níveis. |
| RN09 | Não é possível excluir categoria com produtos ou subcategorias vinculadas, apenas desativar. |
| RN10 | Produtos e clientes com vendas registradas não podem ser excluídos, apenas desativados. |
| RN11 | Só é possível gerar imagem para produto com imagem principal cadastrada. Sem imagem, a campanha gera apenas a legenda. |
| RN12 | Preço promocional só vale dentro do período da promoção. Fora dele, a venda usa o preço normal e a legenda não pode citar promoção. |
| RN13 | Para a IA externa vão apenas o briefing agregado, os dados, as cores e o logo da empresa, os dados do produto e a imagem do produto. Nenhum dado pessoal de cliente sai do servidor. |
| RN14 | Nenhuma campanha é publicada ou considerada final sem aprovação de um Administrador. |
| RN15 | Com volume de vendas baixo para análise confiável (abaixo do mínimo configurado), a SLM informa a baixa confiança na sugestão. |
| RN16 | O canal da venda deve ser compatível com o tipo da loja: loja só física registra apenas balcão; só online, apenas online; mista, ambos. |
| RN17 | Em loja mista, o estoque é único e compartilhado entre o balcão e todas as plataformas online. |
| RN18 | Não é possível registrar venda com saldo de estoque insuficiente. |
| RN19 | Produto sem saldo na loja-alvo não pode ser sugerido nem usado em campanha. |
| RN20 | O logo nunca é inventado ou redesenhado pela IA externa: o sistema envia o logo original e a IA só o encaixa e redimensiona na arte. |
| RN21 | A legenda não pode conter termos proibidos da marca; o sistema valida e impede a aprovação enquanto houver algum. |
| RN22 | As datas comemorativas são calculadas pelo ERP, nunca pela SLM. A SLM decide o que fazer em cada data; o ERP decide quando. |
| RN23 | Sem histórico de vendas da data no ano anterior, a SLM sugere a campanha só com o conhecimento do fine-tuning e informa que não há dados próprios da empresa para aquela data. |
| RN24 | Toda campanha tem exatamente um produto principal. Em campanha por categoria, a SLM escolhe esse produto dentro da categoria, respeitando a RN19. |
| RN25 | O Operador só registra e consulta vendas das lojas às quais está vinculado. |
| RN26 | O produto tem preço único, igual em todos os canais e plataformas. |
| RN27 | O resultado só é medido para campanhas publicadas e indica associação, não causalidade: outros fatores podem influenciar as vendas no período. |
| RN28 | Revogado o consentimento, nenhuma venda do cliente entra mais nas análises de "quem"; as vendas continuam nas análises de "o quê e quando" como anônimas. |
| RN29 | Somente o Administrador acessa a tela de configurações. |
| RN30 | A proporção da imagem segue o formato: feed 4:5 e stories 9:16. |

### Requisitos não funcionais

| ID | Categoria | Requisito |
|---|---|---|
| RNF01 | Tecnologia | Back-end em Java com Spring Boot expondo API REST, banco PostgreSQL e front-end em React com Vite. |
| RNF02 | Implantação | Uma instalação por empresa, empacotada com Docker Compose (aplicação, PostgreSQL e servidor da SLM). |
| RNF03 | SLM | Modelo pequeno (até ~4B parâmetros), quantizado, executado localmente via Ollama, com fine-tuning em marketing digital já incorporado. |
| RNF04 | Hardware | A SLM deve rodar em hardware acessível a uma PME, sem exigir GPU dedicada (ex.: 16 GB de RAM). |
| RNF05 | Privacidade / LGPD | Dados pessoais processados apenas localmente. Senhas com hash (BCrypt). Chave da API externa em variável de ambiente, nunca no código ou no banco; a tela de configurações só mostra se ela está configurada. |
| RNF06 | Segurança | Comunicação com a API externa via HTTPS e controle de acesso por perfil em todos os endpoints. |
| RNF07 | Desempenho | Telas de cadastro e listagem em até 2 s. Briefing da SLM em até 60 s em CPU. A carga inicial pode ser demorada, mas exibe progresso. |
| RNF08 | Imagens | Formatos JPEG, PNG e WebP, até 5 MB por imagem, com redimensionamento antes do envio à API. |
| RNF09 | Performance do banco | Imagens em tabela própria, carregadas só quando necessário, para não pesar as listagens de produtos. |
| RNF10 | Resiliência | Falhas da API externa tratadas com timeout, até 2 novas tentativas e mensagem clara ao usuário, sem perder o briefing gerado. |
| RNF11 | Usabilidade | Interface em português, voltada a usuário sem conhecimento técnico de marketing ou IA. |
| RNF12 | Manutenibilidade | A IA externa fica atrás de uma interface no código, permitindo trocar de provedor sem alterar o resto do sistema. |
| RNF13 | Backup | Rotina de backup do banco documentada, já que as imagens aumentam o tamanho da base. |

## 13. Como trabalhar neste projeto

- Antes de cada etapa, leia esta seção do requisito e o trecho correspondente do `V1__schema_inicial.sql`.
- Se um requisito estiver ambíguo ou entrar em conflito com outro, **pergunte** em vez de decidir sozinho. Decisões de escopo são do desenvolvedor e do orientador.
- Não mude o escopo (seção 11) nem o schema existente sem pedir.
- Prefira código simples e didático: este código será descrito no artigo e defendido na banca.
- Rode `mvnw test` (back) e `npm run build` (front) antes de dar uma etapa por concluída.
- Mensagens de commit e comentários em português.

