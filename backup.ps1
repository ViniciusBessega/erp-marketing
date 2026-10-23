<#
.SYNOPSIS
    Backup do banco do ERP (RNF13), com pg_dump no formato custom (compactado).

.DESCRIPTION
    Gera backups\erp-AAAA-MM-DD_HHmm.dump e apaga os backups com mais de -DiasGuardar dias.
    O dump é gerado DENTRO do container e depois copiado com "docker compose cp": redirecionar a saída
    com ">" no Windows PowerShell 5.1 regrava os bytes como texto e corrompe o arquivo.
    O banco precisa estar rodando. Restauração e agendamento: ver IMPLANTACAO.md.

.EXAMPLE
    .\backup.ps1
    .\backup.ps1 -DiasGuardar 60
#>
param(
    [int] $DiasGuardar = 30
)

$ErrorActionPreference = 'Stop'

# Funciona chamado de qualquer pasta (inclusive pelo Agendador de Tarefas)
$compose = Join-Path $PSScriptRoot 'compose.yaml'
$pasta = Join-Path $PSScriptRoot 'backups'
New-Item -ItemType Directory -Force $pasta | Out-Null

$nome = 'erp-{0:yyyy-MM-dd_HHmm}.dump' -f (Get-Date)
$destino = Join-Path $pasta $nome
$temporario = '/tmp/backup-erp.dump'

Write-Host "Gerando o backup do banco..."
docker compose -f $compose exec -T db pg_dump -U erp -d erp -Fc -f $temporario
if ($LASTEXITCODE -ne 0) { throw "O pg_dump falhou. O container do banco (db) está rodando?" }

docker compose -f $compose cp "db:$temporario" $destino
if ($LASTEXITCODE -ne 0) { throw "Não foi possível copiar o backup do container para $destino." }
docker compose -f $compose exec -T db rm -f $temporario

$tamanhoMb = [math]::Round((Get-Item $destino).Length / 1MB, 1)
Write-Host "Backup gravado: $destino ($tamanhoMb MB)"

# Mantém só os últimos $DiasGuardar dias
$limite = (Get-Date).AddDays(-$DiasGuardar)
Get-ChildItem $pasta -Filter 'erp-*.dump' |
    Where-Object { $_.LastWriteTime -lt $limite } |
    ForEach-Object {
        Write-Host "Apagando backup antigo: $($_.Name)"
        Remove-Item $_.FullName -Confirm:$false
    }
