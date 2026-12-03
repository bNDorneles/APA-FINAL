<h1 align="center">Separação de Pedidos por Ondas</h1>

<p align="center">
  <strong>Wave Order Picking · Desafio Mercado Livre / SBPO 2025</strong><br>
  Trabalho final de Análise e Projeto de Algoritmos · UNIPAMPA
</p>

<p align="center">
  <img alt="Java 17" src="https://img.shields.io/badge/Java-17-1f2937?style=flat-square&logo=openjdk&logoColor=white">
  <img alt="OR-Tools 9.11" src="https://img.shields.io/badge/OR--Tools-9.11_(CP--SAT)-1f2937?style=flat-square&logo=google&logoColor=white">
  <img alt="Soluções factíveis" src="https://img.shields.io/badge/factíveis-50%2F50-2ea043?style=flat-square">
  <img alt="Média do melhor conhecido" src="https://img.shields.io/badge/média_do_melhor_conhecido-99%2C97%25-ff4b4b?style=flat-square">
  <a href="../../actions/workflows/ci.yml"><img alt="CI" src="../../actions/workflows/ci.yml/badge.svg"></a>
</p>

---

## Visão geral

Num centro de distribuição, os pedidos são coletados em **ondas**: lotes de pedidos separados juntos. O problema
é escolher **quais pedidos** formam a onda e **quais corredores** visitar, de modo que:

- o total de unidades da onda fique entre os limites `LB` e `UB`;
- para cada item, o estoque dos corredores visitados cubra o que os pedidos escolhidos pedem;

maximizando a produtividade:

$$\max \; \frac{\text{unidades coletadas}}{\text{corredores visitados}} = \frac{\sum_{o} u_o\,x_o}{\sum_{a} y_a}$$

O objetivo é uma **fração** (não linear) e, mesmo com os corredores fixos, a escolha dos pedidos é uma
**mochila multidimensional** (NP-difícil). As instâncias chegam a **68 mil pedidos** e **483 corredores**.

## Resultados

Todas as 50 instâncias oficiais (datasets A, B e X), validadas com o `checker.py` oficial e comparadas com o
melhor valor conhecido do desafio (`best_objectives.csv`).

| Dataset | Instâncias | % médio do melhor conhecido | Iguais ou acima do melhor | Ótimo provado |
|:--|:--:|:--:|:--:|:--:|
| A | 20 | 99,92% | 19 | 14 |
| B | 15 | 100,01% | 15 | 5 |
| X | 15 | 100,00% | 15 | 4 |
| **Total** | **50** | **99,97%** | **49** | **23** |

- **50/50 soluções factíveis.**
- **b/0012** (568,36) e **b/0013** (757,11) ficaram **acima** do melhor valor conhecido do desafio.
- Tabela por instância: [`results/summary.md`](results/summary.md).

<p align="center">
  <img src="results/figs/qualidade_por_instancia.png" alt="Qualidade por instância" width="900">
</p>

<table>
  <tr>
    <td width="50%"><img src="results/figs/contribuicao_fases.png" alt="Evolução da qualidade por fase"></td>
    <td width="50%"><img src="results/figs/complexidade_packer.png" alt="Complexidade empírica do Packer"></td>
  </tr>
  <tr>
    <td align="center"><sub>Contribuição de cada fase (rodada de 600 s)</sub></td>
    <td align="center"><sub>Verificação empírica: o Packer é O(n), R² = 0,982</sub></td>
  </tr>
</table>

## Abordagem

A decisão difícil é **quais corredores** visitar (centenas); os pedidos (dezenas de milhares) são encaixados por
um guloso de custo linear. Por isso toda a busca acontece no espaço de corredores, e o método exato entra para
provar ótimos e corrigir o encaixe.

```mermaid
flowchart LR
    A[Leitura e<br/>pré-processamento] --> B[Construtiva gulosa<br/>poda UB/k]
    B --> C[ILS<br/>remover · adicionar · trocar]
    C --> D{Modelo<br/>pequeno?}
    D -- sim --> E[Dinkelbach + CP-SAT<br/>modelo completo]
    D -- não --> F[LNS adaptativa<br/>Dinkelbach exato na vizinhança]
    E --> F
    F --> G[Melhor solução<br/>validada]
```

| Etapa | Técnica | Papel |
|:--|:--|:--|
| Pré-processamento | vetores esparsos | descarta pedidos que nunca cabem (`u_o > UB` ou demanda > estoque total) |
| **Packer** | *first-fit decreasing* | dado um conjunto de corredores, escolhe os pedidos em **O(n)** |
| Construtiva | guloso por ganho marginal | adiciona corredores; para quando `UB/(k+1)` ≤ melhor razão |
| **ILS** | busca local iterada | vizinhanças remover / adicionar / trocar corredor + perturbação |
| **Dinkelbach + CP-SAT** | programação fracionária 0-1 | resolve `max D·Σu·x − N·Σy`; `F(λ) = 0` prova o ótimo |
| **LNS** | busca em vizinhança grande | Dinkelbach exato restrito aos corredores da melhor solução + candidatos |
| Candidatos da LNS | relaxação linear (RINS) | corredores com maior `y` fracionário na relaxação do modelo |

O modelo matemático, a análise de complexidade de cada etapa, os experimentos e a discussão crítica estão no
**[relatório técnico](docs/relatorio.md)**.

## Como executar

**Pré-requisitos:** Java 17, Maven 3.9+ e Python 3.10+ com `numpy` (e `matplotlib` para os gráficos).
O OR-Tools é baixado pelo Maven, já com as bibliotecas nativas para Windows, Linux e macOS.

```sh
mvn package                                                # compila, roda os testes e gera o jar
java -jar target/ChallengeSBPO2025-1.0.jar datasets/a/instance_0001.txt saida.txt
python checker.py datasets/a/instance_0001.txt saida.txt   # checker oficial do desafio
```

**Reproduzir os resultados**

```sh
python scripts/run_all.py --time 600 --out solutions       # 50 instâncias, 600 s cada (retoma com --resume)
python scripts/evaluate.py --sol solutions                 # valida tudo e gera results/summary.{csv,md}
python scripts/plots.py --tag final                        # gráficos em results/figs/
```

No Windows, `powershell -ExecutionPolicy Bypass -File scripts/run_final.ps1` faz as três etapas de uma vez.

**Ferramentas de análise** (classes em `bench/`, executadas com `java -cp target/ChallengeSBPO2025-1.0.jar <classe> ...`):

| Classe | O que faz |
|:--|:--|
| `org.sbpo2025.challenge.bench.PackerBenchmark` | mede o tempo do Packer em cada instância (complexidade empírica) |
| `org.sbpo2025.challenge.bench.ImproveFromSolution` | refina uma solução com a LNS guiada pela relaxação linear |
| `org.sbpo2025.challenge.bench.ProveOptimal` | tenta provar o ótimo de uma solução com o modelo completo |

**Opções do solver** (propriedades da JVM): `-Dsbpo.time=<s>` (limite, padrão 600), `-Dsbpo.mode=greedy|ils|full`,
`-Dsbpo.verbose=true` (log das iterações de Dinkelbach).

## Estrutura do repositório

```
src/main/java/org/sbpo2025/challenge/
├── Challenge*.java            framework oficial do desafio (ChallengeSolver orquestra as fases)
├── model/                     Instance (vetores esparsos, pré-processamento) e Wave (solução)
├── heuristic/                 Packer e LocalSearch (construtivas + ILS)
├── exact/                     DinkelbachCpSat e LpRanker (relaxação linear)
└── bench/                     benchmark, refinamento e certificação
src/test/java/                 testes JUnit
datasets/{a,b,x}/              instâncias oficiais
best_solutions/                melhores valores conhecidos do desafio
solutions/{a,b,x}/             soluções entregues
results/                       resumo, gráficos e registros das execuções
scripts/                       execução em lote, validação e gráficos
docs/relatorio.md              relatório técnico
checker.py                     checker oficial (sem modificações)
```

## Referências

- Desafio Mercado Livre / SBPO 2025 — [mercadolibre/challenge-sbpo-2025](https://github.com/mercadolibre/challenge-sbpo-2025)
- W. Dinkelbach. *On nonlinear fractional programming*. Management Science, 13(7), 1967.
- P. Shaw. *Using constraint programming and local search methods to solve vehicle routing problems*. CP, 1998.
- E. Danna, E. Rothberg, C. Le Pape. *Exploring relaxation induced neighborhoods to improve MIP solutions*. Mathematical Programming, 102(1), 2005.
- H. R. Lourenço, O. C. Martin, T. Stützle. *Iterated Local Search*. Handbook of Metaheuristics, 2003.

## Autoria e uso de IA

Trabalho individual de **Bernardo Gomes Dorneles** para a disciplina de Análise e Projeto de Algoritmos (UNIPAMPA).
Desenvolvido com apoio do Claude Code (Anthropic) em ideação, codificação e revisão, conforme permitido no
enunciado. As decisões de modelagem e o código estão explicados no relatório.
