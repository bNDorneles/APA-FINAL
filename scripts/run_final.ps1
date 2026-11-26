# Execução final: todas as instâncias com o limite oficial (600 s), depois validação e gráficos.
# Roda 100% offline (não precisa de internet). Leva ~6-8 h. Não deixe o PC suspender.
# Se for interrompida, basta rodar de novo: retoma das instâncias que faltam (--resume).
#
# Uso (PowerShell, na pasta do repositório):
#   powershell -ExecutionPolicy Bypass -File scripts\run_final.ps1
$ErrorActionPreference = "Continue"
Set-Location (Split-Path $PSScriptRoot -Parent)
New-Item -ItemType Directory -Force results\raw | Out-Null
$log = "results\raw\final_run.log"
"Inicio: $(Get-Date)" | Tee-Object -FilePath $log -Append
if (-not (Test-Path target\ChallengeSBPO2025-1.0.jar)) { mvn -q -DskipTests package }
py scripts\run_all.py --time 600 --datasets a b x --out solutions --tag final --resume 2>&1 | Tee-Object -FilePath $log -Append
py scripts\evaluate.py --sol solutions 2>&1 | Tee-Object -FilePath $log -Append
py scripts\plots.py --tag final 2>&1 | Tee-Object -FilePath $log -Append
"Fim: $(Get-Date)" | Tee-Object -FilePath $log -Append
