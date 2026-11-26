# Rodada estendida (30 min por instância) nas 3 instâncias que ficaram abaixo do melhor conhecido em 600 s.
# O professor não exige o limite de 600 s do desafio. Saída separada em solutions_estendido/ (não sobrescreve).
# a/0010 e a/0011: sem o modelo completo (fullModel=0), para dar mais tempo à ILS e à LNS, que não
# ficaram presas no CP-SAT do modelo completo. b/0006: configuração padrão.
$ErrorActionPreference = "Continue"
Set-Location (Split-Path $PSScriptRoot -Parent)
New-Item -ItemType Directory -Force results\raw | Out-Null
$log = "results\raw\estendido.log"
"Inicio: $(Get-Date)" | Out-File -Append -Encoding utf8 $log
py scripts\run_all.py --time 1800 --datasets a --only 0010 0011 --out solutions_estendido --tag estendido "--jvm=-Dsbpo.fullModel=0" 2>&1 | Out-File -Append -Encoding utf8 $log
py scripts\run_all.py --time 1800 --datasets b --only 0006 --out solutions_estendido --tag estendido 2>&1 | Out-File -Append -Encoding utf8 $log
"Fim: $(Get-Date)" | Out-File -Append -Encoding utf8 $log
