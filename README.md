# ERP enxuto com IA para marketing digital em PMEs

Código-fonte do TCC "Desenvolvimento e Avaliação de um Sistema ERP Integrado à Inteligência Artificial para Automação de Marketing Digital em PMEs", do curso de Análise e Desenvolvimento de Sistemas do IFRS, Campus Veranópolis (2026).

Autor: Vinícius G. Bessega. Orientador: Roger Sá da Silva.

## Versão usada no artigo

A versão avaliada é a da tag `v1.0-tcc`:

    git clone https://github.com/<usuario>/erp-marketing.git
    cd erp-marketing
    git checkout v1.0-tcc

## O que precisa

- Docker Desktop (Windows) ou Docker Engine com Compose, com cerca de 8 GB de memória para os contêineres
- JDK 25, só para rodar os testes do back-end fora do Docker
- Node.js LTS, só para compilar o front-end fora do Docker
- Chave paga da API do Google Gemini, só para gerar imagem e legenda. Sem ela, o sistema usa o gerador falso.

## Configuração

Copie `.env.exemplo` para `.env` e preencha as variáveis. O `.env` não vai para o Git.

## Executar

    docker compose -f compose.yaml -f compose.prod.yaml up -d --build

Acesse http://localhost:8080. Instalação do zero, backup e restauração estão no `IMPLANTACAO.md`.

## Base sintética

O arquivo `dados/<arquivo do dump>` tem a base usada nos testes do artigo: uma empresa fictícia de informática e games, com 2 lojas, 75 produtos, 51 clientes e 202 vendas. Todos os dados são fictícios. Para restaurar, siga a seção de restauração do `IMPLANTACAO.md`, antes de subir a aplicação.

Login do administrador nessa base: `admin` / `<senha>`.

A base também guarda os registros usados nas medições da seção 5 do artigo: os envios à SLM (`contexto_slm`), as chamadas à IA externa (`chamada_api_externa`) e as comparações de modelos (`comparacao_slm` e `comparacao_slm_resultado`).

## Modelos da SLM

Versão do Ollama usada na comparação de 03/12/2026: 0.40.19.

    docker compose exec slm ollama pull qwen3:4b
    docker compose exec slm ollama pull gemma3:4b
    docker compose exec slm ollama pull gemma3:1b

| Modelo | ID no `ollama list` |
|---|---|
| qwen3:4b | `<id>` |
| gemma3:4b | `<id>` |
| gemma3:1b | `<id>` |

## Testes automatizados

Com o Docker aberto (os testes de integração sobem um PostgreSQL 17 com Testcontainers):

    cd backend
    ./mvnw test        (no Windows: .\mvnw test)

Nenhum teste acessa a internet nem precisa da chave do Gemini. Na tag `v1.0-tcc` são 264 métodos de teste em 45 classes. O Maven mostra <N> execuções porque alguns testes são parametrizados.

Front-end:

    cd frontend
    npm ci
    npm run build

## Repetir a comparação dos modelos (seção 3.6 do artigo)

1. Restaure a base sintética e baixe os três modelos.
2. Reinicie o Ollama, para começar sem nenhum modelo carregado: `docker compose restart slm`.
3. Entre como administrador e abra <caminho da tela de comparação>.
4. Configure: loja online, Instagram, feed, produto Webcam Full HD 1080p; modelos qwen3:4b, gemma3:4b e gemma3:1b, nessa ordem; 3 repetições; temperatura 0,7. O sistema usa as sementes 1001, 1002 e 1003.
5. Não faça outros pedidos à SLM enquanto a comparação roda. No fim, exporte o CSV e salve o log do Ollama.

Os tempos de leitura do prompt e de geração da Tabela 8 vêm do log do Ollama. O CSV e o log da rodada de 03/12/2026 estão em `dados/`.

Os dias sem venda e a promoção dependem da data em que o pedido é montado. Por isso, uma rodada nova não envia exatamente o mesmo pedido de 03/12/2026, mas o pedido original e as respostas de cada execução estão gravados na base.