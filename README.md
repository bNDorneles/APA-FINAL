# APA-FINAL — Wave Order Picking (SBPO 2025)

Trabalho final da disciplina **Análise e Projeto de Algoritmos** (UNIPAMPA).
Resolve o *Wave Order Picking Problem* do [Desafio Mercado Livre / SBPO 2025](https://github.com/mercadolibre/challenge-sbpo-2025)
com uma abordagem **híbrida**: heurísticas construtivas + *Iterated Local Search* + **método de Dinkelbach com CP-SAT (OR-Tools)**.

## O problema em uma frase
Escolher um subconjunto de **pedidos** (a "onda") e de **corredores** a visitar de forma que todo item
dos pedidos escolhidos tenha estoque nos corredores visitados, o total de unidades fique entre `LB` e `UB`,
maximizando **unidades coletadas / número de corredores visitados**.

## Abordagem (resumo)
| Fase | Técnica | Papel |
|---|---|---|
| 0 | Pré-processamento | descarta pedidos impossíveis (`u_o > UB` ou demanda > estoque total) |
| 1 | Construtivas gulosas | solução factível rápida (corredores por estoque; guloso por ganho marginal) |
| 2 | ILS (busca local iterada) | remover / adicionar / trocar corredor + perturbação |
| 3 | Dinkelbach + CP-SAT | resolve `max D·Σu·x − N·Σy` com *warm start*; prova otimalidade quando `F(λ)=0` (instâncias pequenas) |
| 4 | LNS com CP-SAT | Dinkelbach exato restrito a uma vizinhança adaptativa de corredores (instâncias grandes) |

Detalhes, modelo matemático e análise de complexidade: [`docs/relatorio.md`](docs/relatorio.md).

## Resultados
| Dataset | Instâncias | % médio do melhor conhecido | Iguais ou acima | Ótimo provado |
|---|---|---|---|---|
| A | 20 | 99,92% | 19 | 14 |
| B | 15 | 100,01% | 15 | 5 |
| X | 15 | 100,00% | 15 | 4 |
| **Total** | **50** | **99,97%** | **49** | **23** |

50/50 soluções factíveis. b/0012 e b/0013 ficaram acima do melhor valor conhecido do desafio.
Soluções da rodada de 600 s, refinadas em a/0010, a/0011 e b/0006 pela LNS guiada pela relaxação linear (`bench/ImproveFromSolution`).
Tabela completa: [`results/summary.md`](results/summary.md) · soluções: [`solutions/`](solutions/) · gráficos: [`results/figs/`](results/figs/).

## Estrutura
```
src/main/java/org/sbpo2025/challenge/
  Challenge*.java              framework oficial (ChallengeSolver.solve orquestra as fases)
  model/Instance.java          vetores esparsos + pré-processamento
  model/Wave.java              solução (pedidos, corredores, unidades)
  heuristic/Packer.java        dado um conjunto de corredores, escolhe pedidos (first-fit decreasing)
  heuristic/LocalSearch.java   construtivas + ILS sobre o conjunto de corredores
  exact/DinkelbachCpSat.java   Dinkelbach com CP-SAT
scripts/run_all.py             execução em lote (Windows/Linux)
scripts/evaluate.py            checker oficial em todas as soluções + comparação com best_objectives.csv
scripts/plots.py               gráficos dos resultados
scripts/figuras_didaticas.py   figuras explicativas (exemplo pequeno e Dinkelbach)
scripts/run_final.ps1          execução final completa (roda, valida e gera gráficos)
docs/                          relatório técnico
solutions/{a,b,x}/             soluções entregues
results/                       summary.csv, gráficos e logs das execuções
```

## Como executar
Pré-requisitos: Java 17, Maven, Python 3 com `numpy` (e `matplotlib` para os gráficos).
OR-Tools vem pelo Maven (inclui as bibliotecas nativas).

```sh
mvn -DskipTests package                                   # gera target/ChallengeSBPO2025-1.0.jar
java -jar target/ChallengeSBPO2025-1.0.jar datasets/a/instance_0001.txt saida.txt
python checker.py datasets/a/instance_0001.txt saida.txt  # checker oficial

python scripts/run_all.py --time 600 --out solutions      # todas as instâncias (limite oficial 600 s)
python scripts/evaluate.py --sol solutions                # valida e gera results/summary.csv e summary.md
python scripts/plots.py                                   # gráficos em results/figs/
```

Execução final completa (Windows, offline, ~6–8 h, retoma se for interrompida):
```powershell
powershell -ExecutionPolicy Bypass -File scripts
un_final.ps1
```
Opções do solver (propriedades JVM): `-Dsbpo.time=<s>` (limite, padrão 600), `-Dsbpo.mode=greedy|ils|full`,
`-Dsbpo.verbose=true` (log das iterações de Dinkelbach).

## Uso de IA
Desenvolvido com apoio do Claude Code (Anthropic) para ideação, codificação e revisão, conforme permitido no enunciado.
As decisões de modelagem e o código estão explicados no relatório.
