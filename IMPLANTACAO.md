git add# Implantação, backup e mudança de máquina

Este guia explica como instalar o ERP numa máquina (RNF02), como fazer e restaurar o backup do banco (RNF13)
e como **levar o sistema inteiro para outra máquina** sem perder nenhum dado.

Todos os comandos são para o **PowerShell do Windows** e estão completos: é só copiar e colar.

## Sumário

1. [Como o sistema é instalado](#1-como-o-sistema-é-instalado)
2. [Pré-requisitos](#2-pré-requisitos)
3. [O arquivo `.env`](#3-o-arquivo-env)
4. [Instalação nova (empresa começando do zero)](#4-instalação-nova-empresa-começando-do-zero)
5. [Comandos do dia a dia](#5-comandos-do-dia-a-dia)
6. [Backup](#6-backup)
7. [Restaurar um backup na mesma máquina](#7-restaurar-um-backup-na-mesma-máquina)
8. [Instalação completa em máquina nova (com os dados)](#8-instalação-completa-em-máquina-nova-com-os-dados)
9. [Atualizar para uma nova versão](#9-atualizar-para-uma-nova-versão)
10. [Portas e rede](#10-portas-e-rede)
11. [Problemas comuns](#11-problemas-comuns)

---

## 1. Como o sistema é instalado

São três containers Docker rodando na mesma máquina:

| Serviço | O que é | Porta no host |
|---|---|---|
| `app` | Spring Boot servindo a API (`/api`) e as telas do React | `8080` (aberta na rede) |
| `db` | PostgreSQL 17 com todos os dados, inclusive as imagens | `127.0.0.1:5433` (só na própria máquina) |
| `slm` | Ollama com a SLM interna | `127.0.0.1:11434` (só na própria máquina) |

**Onde ficam os dados.** Os containers podem ser apagados e recriados à vontade: os dados ficam em dois
*volumes* do Docker, que são pastas gerenciadas pelo próprio Docker:

| Volume | Conteúdo | Precisa de backup? |
|---|---|---|
| `pgdata` | O banco inteiro: cadastros, vendas, clientes, imagens dos produtos, logo, campanhas, imagens geradas e o `contexto_slm` | **Sim**: é tudo o que a empresa tem |
| `ollama` | Os modelos da SLM baixados | Não: podem ser baixados de novo com um comando |

**Arquivos do projeto envolvidos na implantação:**

| Arquivo | Para quê |
|---|---|
| `compose.yaml` | Define o `db` e o `slm`. É usado no desenvolvimento e na produção. |
| `compose.prod.yaml` | Acrescenta o serviço `app`. Fica separado porque exige as senhas do `.env`; se ficasse no `compose.yaml`, o desenvolvimento deixaria de subir sem elas. |
| `Dockerfile` | Receita da imagem da aplicação, em três estágios: o Node compila o React, o Maven gera o jar com o React dentro, e a imagem final tem só o Java e o jar. |
| `.env` | Senhas e configurações da instalação. **Não vai para o Git.** |
| `backup.ps1` | Script que faz o backup do banco. |

> **Importante:** todos os comandos `docker compose` deste guia precisam ser executados **dentro da pasta do
> projeto** (a pasta que tem o `compose.yaml`). Por isso cada bloco começa com `Set-Location`.
>
> Nos exemplos, a pasta do projeto é:
> - `D:\Projetos\erp-marketing` na máquina atual;
> - `C:\erp-marketing` numa máquina nova.
>
> Se você usar outra pasta, troque o caminho no `Set-Location`.

---

## 2. Pré-requisitos

Na máquina onde o sistema vai rodar:

1. **Windows 10 ou 11** de 64 bits, com **16 GB de RAM** (RNF04). A SLM de ~4B parâmetros usa de 3 a 5 GB, e o
   Java fica limitado a 25% da RAM (`JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=25` no `compose.prod.yaml`).
2. **Espaço em disco**: uns 10 GB para as imagens Docker e o modelo, mais o banco e os backups.
3. **Docker Desktop**: baixe em <https://www.docker.com/products/docker-desktop/> e instale com as opções
   padrão (ele usa o WSL 2). Depois de instalar, abra o Docker Desktop e espere aparecer "Engine running".
4. **Git**: baixe em <https://git-scm.com/download/win> e instale com as opções padrão.

Não é preciso instalar Java, Maven nem Node: o Docker baixa e usa tudo isso só durante o build da imagem.

Confira a instalação abrindo um PowerShell novo:

```powershell
docker --version
docker compose version
git --version
```

Os três comandos devem mostrar um número de versão. Se o `docker` disser que não consegue se conectar, o Docker
Desktop não está aberto.

**Permissão para rodar scripts.** O Windows bloqueia scripts `.ps1` por padrão. Neste guia o `backup.ps1` é
sempre chamado assim, o que libera só aquela execução:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\backup.ps1
```

---

## 3. O arquivo `.env`

O `.env` fica na pasta do projeto, ao lado do `compose.yaml`. É um arquivo de texto com uma variável por linha.

| Variável | Obrigatória | Para quê |
|---|---|---|
| `DB_PASSWORD` | sim | Senha do usuário `erp` do PostgreSQL |
| `JWT_SECRET` | sim | Segredo que assina os tokens de login. Mínimo de 32 caracteres. |
| `ADMIN_SENHA` | sim | Senha do administrador criado na primeira vez que o sistema sobe (só se o banco ainda não tiver usuários) |
| `ADMIN_LOGIN` | não | Login desse administrador (padrão `admin`) |
| `IA_EXTERNA_PROVEDOR` | não | `falso` (padrão, não chama a internet) ou `gemini` |
| `IA_EXTERNA_MODELO` | não | Modelo do provedor externo (padrão `gemini-3.1-flash-image-preview`) |
| `IA_EXTERNA_API_KEY` | não | Chave da IA externa. A tela de Configurações só mostra se ela está definida (RNF05) |

Se `DB_PASSWORD`, `JWT_SECRET` ou `ADMIN_SENHA` faltarem, a produção não sobe e o Docker mostra a mensagem
`Defina ADMIN_SENHA no .env` (ou da variável que faltar).

### Gerar senhas fortes

Este comando gera um texto aleatório de 64 caracteres. Rode uma vez para o `DB_PASSWORD` e outra vez para o
`JWT_SECRET`, e copie cada resultado para o `.env`:

```powershell
$bytes = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes); [Convert]::ToBase64String($bytes)
```

### Exemplo de `.env`

Troque os valores da direita pelos seus (os valores abaixo são só exemplos, não use em produção):

```properties
DB_PASSWORD=Xq3vT8pLr2mNw9KsY4bHc7JdF1gZe6Ua0iOyR5tVnBk
JWT_SECRET=mP4kR8sT2vX6zB0dF3hJ7lN1qS5uW9yA2cE6gI0kM4oQ8rU1wY5zC9eG3iK7mO2q
ADMIN_LOGIN=admin
ADMIN_SENHA=TroqueEstaSenha2026
IA_EXTERNA_PROVEDOR=falso
IA_EXTERNA_API_KEY=
```

### Cuidados com o `.env`

- **`DB_PASSWORD` só vale na criação do banco.** O PostgreSQL grava a senha na primeira vez que o volume
  `pgdata` é criado. Se você mudar o `DB_PASSWORD` depois disso, o banco continua com a senha antiga e a
  aplicação não consegue conectar (veja a seção [Problemas comuns](#11-problemas-comuns)).
- **`ADMIN_SENHA` só é usada com o banco vazio.** Depois que existe algum usuário, ela não muda nada: cada
  usuário troca a própria senha na tela **Minha senha**. Mesmo assim ela precisa continuar no `.env`, porque o
  `compose.prod.yaml` exige a variável.
- **Trocar o `JWT_SECRET`** não perde dados: só obriga todo mundo a fazer login de novo.
- O `.env` tem senhas: não mande por e-mail ou WhatsApp e não coloque no Git.

---

## 4. Instalação nova (empresa começando do zero)

Use esta seção quando a empresa ainda não tem dados no sistema. Para levar um sistema que já está em uso para
outra máquina, vá para a [seção 8](#8-instalação-completa-em-máquina-nova-com-os-dados).

**Passo 1 — Baixar o projeto** para `C:\erp-marketing`:

```powershell
git clone https://github.com/ViniciusBessega/erp-marketing C:\erp-marketing
```

Se o repositório for privado, o Git abre uma janela pedindo o login do GitHub.

**Passo 2 — Criar o `.env`** em `C:\erp-marketing\.env`, como na [seção 3](#3-o-arquivo-env). Para abrir no
Bloco de Notas:

```powershell
notepad C:\erp-marketing\.env
```

Na primeira vez, o Bloco de Notas pergunta se quer criar o arquivo: responda **Sim**, cole o conteúdo, salve e
feche. Confira se o arquivo não ficou com o nome `.env.txt`:

```powershell
Get-ChildItem -Force C:\erp-marketing\.env
```

**Passo 3 — Construir a imagem e subir os três containers:**

```powershell
Set-Location C:\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml up -d --build
```

- `-f compose.yaml -f compose.prod.yaml` junta os dois arquivos (banco e SLM + aplicação).
- `up` cria e inicia os containers; `-d` deixa rodando em segundo plano; `--build` constrói a imagem da
  aplicação a partir do `Dockerfile`.

A primeira vez demora (de 5 a 15 minutos), porque o Docker baixa as imagens base, as dependências do Maven e
do npm. Nas próximas vezes ele reaproveita o que já baixou.

**Passo 4 — Esperar a aplicação ficar pronta.** Acompanhe o log:

```powershell
Set-Location C:\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml logs -f app
```

Quando aparecer a linha `Started BackendApplication`, a aplicação está no ar. Aperte `Ctrl+C` para sair do log
(isso **não** para a aplicação). Na primeira subida, o Flyway cria todas as tabelas sozinho e o log mostra o
aviso `Usuário administrador inicial 'admin' criado. TROQUE A SENHA no primeiro acesso`.

**Passo 5 — Baixar o modelo da SLM** (uma vez só; ele fica guardado no volume `ollama`):

```powershell
Set-Location C:\erp-marketing
docker compose exec slm ollama pull qwen3:4b
```

São uns 2,5 GB. Para ver os modelos instalados:

```powershell
Set-Location C:\erp-marketing
docker compose exec slm ollama list
```

**Passo 6 — Primeiro acesso:**

1. Abra <http://localhost:8080> no navegador.
2. Entre com o `ADMIN_LOGIN` e a `ADMIN_SENHA` do `.env`.
3. Troque a senha em **Minha senha**.
4. Em **Configurações**, escolha o modelo da SLM que você baixou no passo 5.
5. Preencha **Dados da empresa** e **Identidade visual**.

**Passo 7 — Agendar o backup diário**, como na [seção 6](#agendar-o-backup-diário).

---

## 5. Comandos do dia a dia

Todos rodam na pasta do projeto. Na máquina nova, use `Set-Location C:\erp-marketing`.

```powershell
Set-Location C:\erp-marketing

# Ver se os containers estão rodando
docker compose -f compose.yaml -f compose.prod.yaml ps

# Ver o log da aplicação (Ctrl+C para sair do log)
docker compose -f compose.yaml -f compose.prod.yaml logs -f app

# Parar tudo (os dados continuam nos volumes)
docker compose -f compose.yaml -f compose.prod.yaml down

# Subir tudo de novo, sem reconstruir a imagem
docker compose -f compose.yaml -f compose.prod.yaml up -d

# Parar e iniciar só a aplicação (o banco continua rodando)
docker compose -f compose.yaml -f compose.prod.yaml stop app
docker compose -f compose.yaml -f compose.prod.yaml start app
```

- Os containers têm `restart: unless-stopped`: voltam sozinhos quando o Docker Desktop abre (por exemplo, depois
  de religar o computador), a menos que você os tenha parado com `stop` ou `down`. Para o sistema subir sozinho
  ao ligar o computador, ative em Docker Desktop → Settings → General → **Start Docker Desktop when you sign in
  to your computer**.
- Todo comando com `-f compose.prod.yaml` precisa do `.env` completo, porque o Docker confere as variáveis antes
  de fazer qualquer coisa. Comandos sem o `-f compose.prod.yaml` (como `docker compose exec slm ollama list`,
  `docker compose up -d db` e o `backup.ps1`) não precisam.

> **Nunca rode `docker compose down -v`.** O `-v` apaga os volumes, ou seja, o banco inteiro, sem pedir
> confirmação. Para parar o sistema, use `down` sem o `-v`.

---

## 6. Backup

### O que entra no backup

Só o banco (volume `pgdata`). Ele tem **tudo** o que a empresa cadastrou e gerou: usuários e senhas (com hash),
configurações, dados da empresa, logo, lojas, produtos e imagens, estoque, clientes e consentimentos LGPD,
vendas, datas comemorativas, campanhas, imagens geradas, resultados e o `contexto_slm`.

Fora do backup ficam:

- os **modelos da SLM** (volume `ollama`), que podem ser baixados de novo com `ollama pull`;
- o **`.env`**, que você guarda separado (veja a [seção 8](#8-instalação-completa-em-máquina-nova-com-os-dados));
- o **código**, que está no GitHub.

As imagens ficam dentro do banco (BYTEA), então são elas que mais pesam no backup. Para ver o tamanho do banco:

```powershell
Set-Location C:\erp-marketing
docker compose exec -T db psql -U erp -d erp -c "select pg_size_pretty(pg_database_size('erp')) as tamanho"
```

### Fazer o backup

O banco precisa estar rodando. A aplicação pode continuar no ar: o `pg_dump` lê um retrato consistente do banco
naquele instante, sem bloquear as vendas.

```powershell
Set-Location C:\erp-marketing
powershell -NoProfile -ExecutionPolicy Bypass -File .\backup.ps1
```

O script:

1. roda o `pg_dump` **dentro** do container do banco e gera o arquivo lá dentro;
2. copia o arquivo para a pasta `backups` do projeto, com a data e a hora no nome
   (por exemplo, `backups\erp-2026-10-23_2300.dump`);
3. apaga os backups com mais de 30 dias.

Para guardar por mais tempo, por exemplo 90 dias:

```powershell
Set-Location C:\erp-marketing
powershell -NoProfile -ExecutionPolicy Bypass -File .\backup.ps1 -DiasGuardar 90
```

O arquivo está no formato *custom* do PostgreSQL (`-Fc`): já vem compactado e só é lido pelo `pg_restore`.

> **Por que o script não usa `pg_dump > arquivo.dump`?** No Windows PowerShell 5.1, o `>` regrava a saída
> como texto (UTF-16) e o arquivo de backup fica corrompido, sem nenhum aviso. Por isso o dump é gerado dentro
> do container e copiado com `docker compose cp`, que copia os bytes sem alterar nada.

### Conferir se o backup está bom

Um backup só serve se ele restaurar. De vez em quando, teste o backup mais recente num banco **temporário**
(`erp_teste`), sem mexer no banco de verdade:

```powershell
Set-Location C:\erp-marketing

# Escolhe o backup mais recente da pasta backups
$arquivo = Get-ChildItem .\backups\erp-*.dump | Sort-Object LastWriteTime | Select-Object -Last 1
Write-Host "Testando o backup $($arquivo.Name)"

# Copia para dentro do container e restaura num banco temporário
docker compose cp $arquivo.FullName db:/tmp/restaurar.dump
docker compose exec -T db createdb -U erp erp_teste
docker compose exec -T db pg_restore -U erp -d erp_teste --no-owner --exit-on-error /tmp/restaurar.dump

# Compara o banco real com o restaurado: os números devem ser iguais
docker compose exec -T db psql -U erp -d erp -c "select (select count(*) from venda) as vendas, (select count(*) from produto) as produtos, (select count(*) from cliente) as clientes"
docker compose exec -T db psql -U erp -d erp_teste -c "select (select count(*) from venda) as vendas, (select count(*) from produto) as produtos, (select count(*) from cliente) as clientes"

# Apaga o banco temporário e o arquivo copiado
docker compose exec -T db dropdb -U erp erp_teste
docker compose exec -T db rm /tmp/restaurar.dump
```

Se o `pg_restore` não mostrar nenhum erro e os números forem iguais (ou o real tiver um pouco mais, se houve
vendas depois do backup), o backup está bom.

### Agendar o backup diário

Este comando cria uma tarefa no **Agendador de Tarefas** do Windows que roda o backup todo dia às 23h:

```powershell
schtasks /Create /TN "ERP Marketing - backup" /SC DAILY /ST 23:00 /TR "powershell -NoProfile -ExecutionPolicy Bypass -File C:\erp-marketing\backup.ps1"
```

Para conferir a tarefa, rodar agora (para testar) e ver o resultado da última execução:

```powershell
schtasks /Query /TN "ERP Marketing - backup" /V /FO LIST
schtasks /Run /TN "ERP Marketing - backup"
Get-ChildItem C:\erp-marketing\backups
```

Para apagar a tarefa:

```powershell
schtasks /Delete /TN "ERP Marketing - backup" /F
```

Observações:

- O Docker Desktop roda na sessão do usuário: no horário do backup, o computador precisa estar ligado, com o
  usuário logado e o Docker Desktop aberto.
- Se o projeto estiver em outra pasta, troque `C:\erp-marketing\backup.ps1` no comando.

### Guardar uma cópia fora da máquina

Um backup que fica no mesmo computador não protege contra disco queimado, roubo ou vírus de sequestro de
dados (*ransomware*). Copie a pasta `backups` com frequência (toda semana, por exemplo) para um HD externo ou
pendrive. Supondo que o HD externo apareça como unidade `E:` no Explorador de Arquivos:

```powershell
New-Item -ItemType Directory -Force E:\backups-erp
Copy-Item C:\erp-marketing\backups\erp-*.dump E:\backups-erp\
Get-ChildItem E:\backups-erp
```

Se o HD aparecer com outra letra (`F:`, `G:`), troque o `E:` nos três comandos.

O backup contém dados pessoais de clientes (LGPD): guarde o HD ou pendrive com o mesmo cuidado que o próprio
servidor.

---

## 7. Restaurar um backup na mesma máquina

Use quando precisar **voltar o banco para o estado de um backup** (por exemplo, depois de um erro grave ou de
uma importação errada). A restauração **substitui todos os dados atuais** pelos do backup: tudo o que foi
registrado depois do backup se perde.

```powershell
Set-Location C:\erp-marketing

# 1. Fazer um backup do estado atual, por segurança (se der errado, dá para voltar)
powershell -NoProfile -ExecutionPolicy Bypass -File .\backup.ps1

# 2. Parar a aplicação, para ninguém registrar nada durante a restauração (o banco continua rodando)
docker compose -f compose.yaml -f compose.prod.yaml stop app

# 3. Ver os backups disponíveis (o mais recente fica por último)
Get-ChildItem .\backups\erp-*.dump | Sort-Object LastWriteTime
```

Escolha o arquivo que quer restaurar e coloque o nome dele na primeira linha abaixo. **Cuidado:** o mais recente
agora é o backup que você acabou de fazer no passo 1, então escolha o arquivo pela data e hora do nome.

```powershell
Set-Location C:\erp-marketing
$arquivo = Get-Item .\backups\erp-2026-10-23_2300.dump

# 4. Copiar o backup para dentro do container e restaurar por cima do banco atual
docker compose cp $arquivo.FullName db:/tmp/restaurar.dump
docker compose exec -T db pg_restore -U erp -d erp --no-owner --clean --if-exists --exit-on-error /tmp/restaurar.dump
docker compose exec -T db rm /tmp/restaurar.dump

# 5. Subir a aplicação de novo
docker compose -f compose.yaml -f compose.prod.yaml start app
```

O que cada opção do `pg_restore` faz:

| Opção | Significado |
|---|---|
| `-U erp -d erp` | Conecta como o usuário `erp` no banco `erp` |
| `--no-owner` | Não tenta mudar o dono das tabelas (tudo fica do usuário `erp`) |
| `--clean --if-exists` | Apaga cada tabela antes de recriá-la a partir do backup; o `--if-exists` evita erro se ela não existir |
| `--exit-on-error` | Para no primeiro erro em vez de continuar e deixar o banco pela metade |

---

## 8. Instalação completa em máquina nova (com os dados)

Use esta seção para montar o sistema **do zero** numa máquina nova (computador novo, formatação, troca de
servidor) **levando todos os dados e todas as IAs**. São quatro partes:

| Parte | Onde | O que faz |
|---|---|---|
| A | Máquina atual | Prepara o projeto, faz o backup e copia para o pendrive |
| B | Máquina nova | Instala o Docker Desktop e o Git |
| C | Máquina nova | Baixa o projeto e sobe os três containers (banco, SLM e aplicação) |
| D | Máquina nova | Coloca o banco do backup e baixa as IAs |

O que vai de uma máquina para a outra:

| Item | Como vai |
|---|---|
| Dados (banco inteiro, com usuários, senhas e imagens) | Arquivo de backup, no pendrive |
| Senhas e configurações (`.env`) | Arquivo `env.txt`, no pendrive |
| Código | Pelo GitHub (`git clone`) |
| IAs (modelos do Ollama) | Baixadas de novo na máquina nova, com `ollama pull` |

Nos comandos, a máquina atual tem o projeto em `D:\Projetos\erp-marketing`, a nova em `C:\erp-marketing`, e o
pendrive aparece como unidade `E:`. Se o pendrive tiver outra letra (`F:`, `G:`), troque o `E:` nos comandos.

---

### PARTE A: na máquina atual

#### A1. Colocar `ADMIN_SENHA` no `.env`

A produção não sobe sem essa variável (seção 3). Abra o `.env`:

```powershell
notepad D:\Projetos\erp-marketing\.env
```

Se a linha `ADMIN_SENHA=` ainda não existir, acrescente no final (pode ser outra senha), salve e feche:

```properties
ADMIN_SENHA=TroqueEstaSenha2026
```

Ela só é usada com o banco vazio. Como o backup vai ser restaurado, os usuários e senhas de hoje continuam
valendo.

#### A2. Enviar o código atual para o GitHub

A máquina nova baixa o código do GitHub, então tudo precisa estar enviado (inclusive o `Dockerfile`, o
`compose.prod.yaml` e o `backup.ps1`):

```powershell
Set-Location D:\Projetos\erp-marketing
git status
git add .
git commit -m "versão para instalar na máquina nova"
git push
```

Se o `git status` disser `nothing to commit, working tree clean`, pule o `add` e o `commit` e rode só o
`git push`.

#### A3. Parar a aplicação

Assim nenhuma venda fica de fora do backup. Avise os usuários antes.

- Se a aplicação roda pelo IntelliJ ou pelo `mvnw spring-boot:run`: botão **Stop** ou `Ctrl+C` no terminal.
- Se roda no container:

```powershell
Set-Location D:\Projetos\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml stop app
```

O banco continua rodando, e ele precisa estar rodando para o backup.

#### A4. Fazer o backup

Com o Docker Desktop aberto:

```powershell
Set-Location D:\Projetos\erp-marketing
powershell -NoProfile -ExecutionPolicy Bypass -File .\backup.ps1
```

O script mostra no final o nome e o tamanho do arquivo gerado em `backups\`.

#### A5. Anotar os números para conferir depois

```powershell
Set-Location D:\Projetos\erp-marketing
docker compose exec -T db psql -U erp -d erp -c "select (select count(*) from usuario) as usuarios, (select count(*) from venda) as vendas, (select count(*) from produto) as produtos, (select count(*) from cliente) as clientes, (select count(*) from campanha) as campanhas"
docker compose exec -T db psql -U erp -d erp -c "select modelo_slm from configuracao"
docker compose exec slm ollama list
```

Anote (ou tire um print de):

- os números de usuários, vendas, produtos, clientes e campanhas;
- o modelo configurado (`modelo_slm`);
- a lista de IAs instaladas. Hoje são seis: `qwen2.5:1.5b`, `gemma3:1b`, `llama3.2:1b`, `llama3.2:3b`,
  `gemma3:4b` e `qwen3:4b`. Se a lista estiver diferente, ajuste o passo D4.

#### A6. Copiar o backup e o `.env` para o pendrive

```powershell
Set-Location D:\Projetos\erp-marketing
New-Item -ItemType Directory -Force E:\erp-migracao
$arquivo = Get-ChildItem .\backups\erp-*.dump | Sort-Object LastWriteTime | Select-Object -Last 1
Copy-Item $arquivo.FullName E:\erp-migracao\
Copy-Item .\.env E:\erp-migracao\env.txt
Get-ChildItem E:\erp-migracao
```

Devem aparecer dois arquivos: o backup (`erp-AAAA-MM-DD_HHmm.dump`) e o `env.txt`. O `.env` vai com o nome
`env.txt` porque alguns programas escondem arquivos que começam com ponto; na máquina nova ele volta a se chamar
`.env`.

**Deixe a aplicação da máquina atual parada daqui em diante.** Se as duas ficarem no ar, o que for registrado
na atual não vai para a nova. Não apague nada da máquina atual até a nova estar funcionando: ela é a sua
garantia.

---

### PARTE B: na máquina nova, instalar os programas

#### B1. Instalar o WSL, o Docker Desktop e o Git

Abra o PowerShell **como administrador** (botão direito no menu Iniciar → **Terminal (Admin)**) e rode:

```powershell
wsl --install --no-distribution
winget install -e --id Docker.DockerDesktop --accept-package-agreements --accept-source-agreements
winget install -e --id Git.Git --accept-package-agreements --accept-source-agreements
```

- O WSL 2 é o subsistema Linux do Windows; o Docker Desktop roda os containers dentro dele.
- O `winget` é o instalador de programas do próprio Windows.

Depois, **reinicie o computador**.

#### B2. Abrir o Docker Desktop

Abra o **Docker Desktop** pelo menu Iniciar, aceite os termos de uso e espere aparecer **Engine running** no
canto inferior esquerdo da janela.

Para o sistema voltar sozinho sempre que o computador ligar, ative em Docker Desktop → **Settings** →
**General** → **Start Docker Desktop when you sign in to your computer**.

#### B3. Conferir as instalações

Abra um PowerShell **normal** (não o de administrador) e rode:

```powershell
docker --version
docker compose version
git --version
```

Os três devem mostrar um número de versão. Se o `docker` disser que não consegue se conectar, o Docker Desktop
ainda não terminou de abrir.

---

### PARTE C: na máquina nova, instalar o sistema e subir os containers

#### C1. Baixar o projeto

```powershell
git clone https://github.com/ViniciusBessega/erp-marketing C:\erp-marketing
```

Se o repositório for privado, o Git abre uma janela pedindo o login do GitHub.

#### C2. Colocar o `.env` e o backup na pasta do projeto

```powershell
New-Item -ItemType Directory -Force C:\erp-marketing\backups
Copy-Item E:\erp-migracao\env.txt C:\erp-marketing\.env
Copy-Item E:\erp-migracao\erp-*.dump C:\erp-marketing\backups\
Get-ChildItem -Force C:\erp-marketing\.env
Get-ChildItem C:\erp-marketing\backups
```

O primeiro `Get-ChildItem` deve mostrar o `.env`, e o segundo, o arquivo de backup.

#### C3. Construir e subir os três containers

```powershell
Set-Location C:\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml up -d --build
```

- `-f compose.yaml -f compose.prod.yaml` junta os dois arquivos: banco e SLM + aplicação.
- `up -d` cria e inicia os containers em segundo plano.
- `--build` constrói a imagem da aplicação a partir do `Dockerfile`.

A primeira vez leva de 5 a 15 minutos: o Docker baixa o PostgreSQL, o Ollama, o Java e o Node e compila o
sistema.

#### C4. Ver se os três containers estão rodando

```powershell
Set-Location C:\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml ps
```

Devem aparecer `app`, `db` e `slm`, todos com STATUS `Up`; o `db` também com `(healthy)`.

#### C5. Esperar a aplicação terminar de subir

```powershell
Set-Location C:\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml logs -f app
```

Quando aparecer a linha `Started BackendApplication`, aperte `Ctrl+C`. Isso só sai do log, não para a aplicação.

Neste ponto o sistema está instalado e funcionando, mas com o **banco vazio**: o Flyway criou as tabelas e a
aplicação criou um administrador novo com a `ADMIN_SENHA`. A parte D troca esse banco vazio pelo seu.

---

### PARTE D: na máquina nova, colocar o banco e as IAs

#### D1. Parar só a aplicação

O banco continua rodando:

```powershell
Set-Location C:\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml stop app
```

#### D2. Restaurar o backup

```powershell
Set-Location C:\erp-marketing
$arquivo = Get-ChildItem .\backups\erp-*.dump | Sort-Object LastWriteTime | Select-Object -Last 1
Write-Host "Restaurando $($arquivo.Name)"
docker compose cp $arquivo.FullName db:/tmp/restaurar.dump
docker compose exec -T db pg_restore -U erp -d erp --no-owner --clean --if-exists --exit-on-error /tmp/restaurar.dump
docker compose exec -T db rm /tmp/restaurar.dump
```

- `docker compose cp` copia o arquivo para dentro do container do banco.
- O `--clean --if-exists` apaga as tabelas vazias que a aplicação criou no C5 e recria cada uma com os dados do
  backup (a seção 7 explica cada opção do `pg_restore`).
- Se o `pg_restore` terminar sem mostrar nenhuma mensagem, deu certo.

#### D3. Subir a aplicação de novo

```powershell
Set-Location C:\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml start app
docker compose -f compose.yaml -f compose.prod.yaml logs -f app
```

Espere `Started BackendApplication` e aperte `Ctrl+C`. O Flyway confere que o banco restaurado está na versão
certa e não cria nada novo. O administrador criado no C5 sumiu junto com o banco vazio: agora valem os usuários
do backup.

#### D4. Baixar todas as IAs

São as mesmas seis que estão instaladas hoje (uns 11 GB no total):

```powershell
Set-Location C:\erp-marketing
docker compose exec slm ollama pull qwen2.5:1.5b
docker compose exec slm ollama pull gemma3:1b
docker compose exec slm ollama pull llama3.2:1b
docker compose exec slm ollama pull llama3.2:3b
docker compose exec slm ollama pull gemma3:4b
docker compose exec slm ollama pull qwen3:4b
docker compose exec slm ollama list
```

O `ollama list` no final deve mostrar as seis. Os modelos ficam guardados no volume `ollama`: não é preciso
baixar de novo quando o computador reiniciar.

#### D5. Conferir os dados

Os números devem ser **iguais** aos anotados no A5:

```powershell
Set-Location C:\erp-marketing
docker compose exec -T db psql -U erp -d erp -c "select (select count(*) from usuario) as usuarios, (select count(*) from venda) as vendas, (select count(*) from produto) as produtos, (select count(*) from cliente) as clientes, (select count(*) from campanha) as campanhas"
docker compose exec -T db psql -U erp -d erp -c "select modelo_slm from configuracao"
```

#### D6. Testar no navegador

1. Abra <http://localhost:8080>.
2. Entre com o **mesmo login e senha** que você usava na máquina atual.
3. Abra um produto com imagem e uma campanha, para ver se as imagens aparecem.
4. Em **Inteligência artificial**, a SLM deve aparecer como acessível e com o modelo configurado instalado.
5. Em **Configurações**, o modelo deve ser o mesmo anotado no A5 (ele veio no backup).

#### D7. Liberar o acesso de outros computadores e celulares

Só é preciso se outros aparelhos da empresa vão usar o sistema. No PowerShell **como administrador**:

```powershell
New-NetFirewallRule -DisplayName "ERP Marketing (porta 8080)" -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow
```

Para descobrir o endereço da máquina na rede (pode ser no PowerShell normal):

```powershell
Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } | Select-Object InterfaceAlias, IPAddress
```

Se aparecer, por exemplo, `192.168.0.25`, os outros aparelhos acessam por `http://192.168.0.25:8080`.

#### D8. Agendar o backup diário

Backup todo dia às 23h, com um teste na hora:

```powershell
schtasks /Create /TN "ERP Marketing - backup" /SC DAILY /ST 23:00 /TR "powershell -NoProfile -ExecutionPolicy Bypass -File C:\erp-marketing\backup.ps1"
schtasks /Run /TN "ERP Marketing - backup"
Get-ChildItem C:\erp-marketing\backups
```

O `schtasks /Run` roda o backup na hora: depois de alguns segundos, o `Get-ChildItem` deve mostrar um arquivo
novo. A seção 6 explica como consultar e apagar a tarefa.

#### D9. Apagar o `env.txt` do pendrive

Ele tem as suas senhas. O backup pode ficar no pendrive, guardado em lugar seguro.

```powershell
Remove-Item E:\erp-migracao\env.txt
```

#### D10. Desativar a máquina antiga

Depois de alguns dias usando a máquina nova sem problemas, na máquina antiga:

```powershell
schtasks /Delete /TN "ERP Marketing - backup" /F
Set-Location D:\Projetos\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml down
```

O `schtasks /Delete` só é preciso se existir uma tarefa de backup na máquina antiga (se não existir, ele mostra
um erro que pode ser ignorado). O `down` para os containers mas mantém os volumes: os dados antigos só somem se
você apagar os volumes de propósito.

---

## 9. Atualizar para uma nova versão

Quando houver uma versão nova do código no GitHub:

```powershell
Set-Location C:\erp-marketing

# 1. Backup antes de qualquer atualização
powershell -NoProfile -ExecutionPolicy Bypass -File .\backup.ps1

# 2. Baixar o código novo
git pull

# 3. Reconstruir a imagem e recriar a aplicação
docker compose -f compose.yaml -f compose.prod.yaml up -d --build

# 4. Acompanhar a subida (Ctrl+C para sair do log)
docker compose -f compose.yaml -f compose.prod.yaml logs -f app
```

Se a versão nova tiver migrations novas (um arquivo `V8__nova_tabela.sql`, por exemplo), o Flyway as aplica sozinho na subida. Se
alguma falhar, a aplicação não sobe e o erro aparece no log. Nesse caso, volte para a versão anterior e
restaure o backup do passo 1 ([seção 7](#7-restaurar-um-backup-na-mesma-máquina)).

O build da imagem não roda os testes automatizados (eles precisam do Docker para subir um PostgreSQL de teste).
Na máquina de desenvolvimento, rode os testes antes de publicar uma versão:

```powershell
Set-Location D:\Projetos\erp-marketing\backend
.\mvnw test
```

---

## 10. Portas e rede

| Porta | Quem acessa |
|---|---|
| `8080` | Aberta para a rede: é por ela que os usuários entram no sistema |
| `127.0.0.1:5433` (banco) | Só a própria máquina (DBeaver, `psql`, desenvolvimento) |
| `127.0.0.1:11434` (SLM) | Só a própria máquina |

O banco e a SLM só são publicados em `127.0.0.1` (*localhost*): de outro computador da rede, ninguém consegue
conectar neles. A aplicação não depende dessas portas, porque conversa com eles pela rede interna do Docker
(`db:5432` e `slm:11434`).

Se for preciso acessar o banco de outro computador, use um túnel SSH em vez de abrir a porta.

**Desenvolvimento x produção.** No desenvolvimento, o Spring roda direto na máquina (`mvnw spring-boot:run`) e
acessa `localhost:5433` e `localhost:11434`, que continuam funcionando. Como o modo dev e o container `app`
usam a mesma porta `8080`, pare um antes de subir o outro:

```powershell
Set-Location D:\Projetos\erp-marketing
docker compose -f compose.yaml -f compose.prod.yaml stop app
```

---

## 11. Problemas comuns

| Sintoma | Causa | Solução |
|---|---|---|
| `required variable ADMIN_SENHA is missing a value: Defina ADMIN_SENHA no .env` | Falta a variável no `.env` (o mesmo vale para `DB_PASSWORD` e `JWT_SECRET`) | Acrescente a linha no `.env` (seção 3). Confira se o arquivo se chama `.env` e não `.env.txt`. |
| `error during connect` ou `cannot find the file specified` ao rodar `docker` | O Docker Desktop não está aberto | Abra o Docker Desktop e espere "Engine running". |
| Log da aplicação com `password authentication failed for user "erp"` | O `DB_PASSWORD` do `.env` não é o mesmo de quando o volume `pgdata` foi criado | Volte o `.env` para a senha antiga. A senha do banco não muda trocando o `.env`. |
| `port is already allocated` ou `ports are not available: exposing port TCP 0.0.0.0:8080` | Outro programa (por exemplo, o `mvnw spring-boot:run` do desenvolvimento) já usa a porta 8080 | Pare o outro programa e rode o `up -d` de novo. |
| `pg_restore` mostra um erro terminando em `already exists` | A restauração foi feita sem `--clean --if-exists` num banco que já tinha as tabelas | Pare a aplicação (`docker compose -f compose.yaml -f compose.prod.yaml stop app`) e restaure com `--clean --if-exists`, como na seção 7. Depois, `start app`. |
| `Validate failed: Migrations have failed validation` no log | O código é mais antigo que o banco restaurado | Atualize o código (`git pull`) para a mesma versão da máquina antiga ou uma mais nova. |
| `.\backup.ps1 não pode ser carregado porque a execução de scripts foi desabilitada` | Política de scripts do Windows | Rode como no guia: `powershell -NoProfile -ExecutionPolicy Bypass -File .\backup.ps1`. |
| `O pg_dump falhou. O container do banco (db) está rodando?` | O banco está parado | `docker compose up -d db` e rode o backup de novo. |
| A tela de Inteligência artificial diz que o modelo não está instalado | O modelo configurado não foi baixado nesta máquina | `docker compose exec slm ollama pull gemma3:4b` (com o nome do modelo configurado). |
| Outros computadores não abrem `http://IP-da-máquina:8080` | Firewall do Windows | Crie a regra do passo D7 da seção 8. |
