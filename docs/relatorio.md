# Relatório técnico — Separação de Pedidos por Ondas (SBPO 2025)

Disciplina: Análise e Projeto de Algoritmos — UNIPAMPA
Autor: Bernardo Dorneles

---

## 1. O problema

Um centro de distribuição recebe **pedidos** (cada um com itens e quantidades) e guarda o estoque em
**corredores**. Uma **onda** é um lote de pedidos coletados juntos. Queremos escolher a onda e os
corredores a visitar de forma a coletar **o máximo de unidades por corredor visitado** — corredor
visitado é caminhada do operador, unidade coletada é produção.

### Dados
| Símbolo | Significado |
|---|---|
| `O`, `I`, `A` | conjuntos de pedidos, itens e corredores |
| `d_oi` | unidades do item `i` no pedido `o` |
| `s_ai` | unidades do item `i` disponíveis no corredor `a` |
| `u_o = Σ_i d_oi` | tamanho (unidades) do pedido `o` |
| `LB`, `UB` | limites inferior e superior de unidades da onda |

### Modelo (programação fracionária 0-1)
Variáveis: `x_o = 1` se o pedido `o` entra na onda; `y_a = 1` se o corredor `a` é visitado.

```
max   Σ_o u_o x_o  /  Σ_a y_a
s.a.  LB ≤ Σ_o u_o x_o ≤ UB                        (tamanho da onda)
      Σ_o d_oi x_o ≤ Σ_a s_ai y_a     ∀ i ∈ I       (estoque suficiente por item)
      Σ_a y_a ≥ 1
      x_o, y_a ∈ {0,1}
```
Observações importantes para o projeto do algoritmo:
* o objetivo é uma **razão** — não é linear, então não dá para jogar direto num solver de PLI;
* fixados os corredores, escolher os pedidos é uma **mochila multidimensional** (um "recurso" por item) — NP-difícil;
* a decisão estrutural é **quais corredores visitar** (poucas centenas), enquanto os pedidos chegam a dezenas de milhares.
  Por isso as heurísticas buscam no espaço de corredores e os pedidos são decididos por um guloso.

## 2. Estratégia: abordagem híbrida

```
Leitura ─► Pré-processamento ─► Construtivas ─► ILS ─► Dinkelbach (modelo completo) ─► LNS com CP-SAT ─► melhor solução
            (descarta pedidos)   (gulosas)    (até 30%)   (só instâncias pequenas)       (resto do tempo)
```

### 2.1 Pré-processamento — `model/Instance.java`
Converte os mapas do framework em vetores esparsos e descarta pedidos que **nunca** podem ser atendidos:
`u_o > UB` ou algum item com demanda maior que o estoque total do armazém.
Custo: `O(Σ|o| + Σ|a|)` (linear no tamanho da entrada).

### 2.2 Empacotamento de pedidos — `heuristic/Packer.java`
Dado um conjunto de corredores `S`: `cap_i = Σ_{a∈S} s_ai`. Percorre os pedidos em ordem decrescente de
`u_o` (*first-fit decreasing*) e aceita cada pedido que cabe em todos os seus itens e no `UB`.
* Custo por chamada: `O(Σ_{a∈S}|a| + Σ_o |o|)` — linear. A ordenação (`O(|O| log |O|)`) é feita uma única vez.
* Truque de implementação: zera apenas as posições de `cap` tocadas pelos corredores de `S`, evitando `O(|I|)` por chamada.

### 2.3 Construtivas — `heuristic/LocalSearch.java`
1. **Rápida**: corredores em ordem decrescente de estoque; avalia cada prefixo. `O(|A| · P)` onde `P` é o custo do Packer.
2. **Gulosa por ganho marginal**: a cada passo adiciona o corredor que mais aumenta as unidades empacotadas.
   **Poda**: com `k` corredores a razão nunca passa de `UB/k`; se `UB/(k+1) ≤ melhor razão`, nenhum passo futuro pode melhorar e o laço para.
   Custo: `O(K · |A| · P)`, com `K` = número de passos (limitado pela poda).

### 2.4 Iterated Local Search
Vizinhanças sobre o conjunto de corredores (primeira melhora):
* **remover** um corredor (`k` vizinhos);
* **adicionar** um corredor candidato;
* **trocar** um corredor de dentro por um candidato de fora (`k · C` vizinhos).

Candidatos: os `C = 40` corredores de fora que mais cobrem a **demanda residual** (demanda total − capacidade atual).
Isso reduz a vizinhança de troca de `k·|A|` para `k·C`. Perturbação: troca 1–3 corredores aleatórios (às vezes adiciona um).
A comparação de razões é feita **em inteiros** (`u1·k2 > u2·k1`), sem erro de ponto flutuante.

### 2.5 Método de Dinkelbach com CP-SAT — `exact/DinkelbachCpSat.java`
Transforma o problema fracionário numa sequência de problemas lineares inteiros. Com `λ = N*/D*`
(razão da melhor solução conhecida):

```
F(λ) = max Σ u_o x_o − λ Σ y_a    (mesmas restrições)
```
* Se `F(λ) > 0`, a solução encontrada tem razão **maior** que `λ` → atualiza `λ` e repete.
* Se `F(λ) = 0` com status ÓTIMO, `λ` é a **razão ótima** (certificado de otimalidade).

Como `λ` é racional, multiplicamos por `D*` e o objetivo fica inteiro: `max D*·Σ u x − N*·Σ y`, adequado ao CP-SAT.
A melhor solução heurística entra como *hint* (warm start) e a restrição `F ≥ 0` impede o solver de devolver algo pior.
Convergência: Dinkelbach é superlinear; na prática 1–3 iterações quando a heurística já é boa
(figura `results/figs/dinkelbach.png`: na instância a/0020 o método vai de λ = 1 → 4 → 5 e para com F = 0).

O modelo completo só é usado quando é pequeno (≤ 30 mil termos pedido×item). Nessas instâncias o CP-SAT
prova o ótimo em poucos segundos e a execução termina cedo; por isso a ILS recebe só 5% do tempo nelas.

### 2.6 Large Neighborhood Search (LNS) com subproblema exato
Nas instâncias grandes (até 68 mil pedidos) o modelo completo não cabe no tempo: nos testes o CP-SAT não
conseguia nem reproduzir a solução de partida. A saída foi resolver o **mesmo Dinkelbach exato**, mas
restrito a uma **vizinhança**: os corredores da melhor solução + `extra` corredores candidatos (os melhores
pela demanda residual e alguns aleatórios). Só entram no modelo os pedidos que cabem nesses corredores, o
que reduz o modelo em uma ou duas ordens de grandeza.

* `extra = 0` é um **re-empacotamento exato**: os corredores ficam fixos e o CP-SAT escolhe os pedidos de forma ótima.
  Isso corrige a principal fraqueza do guloso (não fechar exatamente no `UB`). Exemplos: x/0014 passou de
  4899 para 4901 unidades em 3 corredores (1633,00 → 1633,67) e b/0011 de 8987 para 8988 em 10 corredores
  (898,7 → 898,8). Nos dois casos chegou ao melhor valor conhecido.
* A vizinhança é **adaptativa**: quando o CP-SAT prova que não há melhora nela (`F = 0` ótimo), `extra` dobra;
  quando o solver não responde no tempo da rodada (20 s), `extra` cai pela metade.

### 2.7 Garantias e engenharia
* Toda solução devolvida é validada por `isSolutionFeasible` (mesma lógica do `checker.py`) antes da escrita.
* Se o CP-SAT falhar (memória/tempo), mantém-se a melhor heurística.
* Tempo: folga de segurança de 20 s sobre o limite oficial de 600 s. Nos testes, o CP-SAT às vezes
  **não respeitava o próprio limite de tempo** (um caso passou de 400 s num limite de 120 s). Isso resultaria em
  zero na instância, porque a saída só é escrita no fim. Solução: uma *thread* vigia que chama
  `stopSearch()` no prazo.
* Execução reprodutível: sementes fixas na ILS/LNS; `scripts/run_all.py --resume` retoma uma execução interrompida.

## 3. Análise de complexidade (resumo)
| Etapa | Custo |
|---|---|
| Leitura + pré-processamento | `O(Σ|o| + Σ|a|)` |
| Ordenação de prioridade | `O(|O| log |O|)` |
| Packer (1 avaliação) | `O(Σ_{a∈S}|a| + Σ_o|o|)` = `O(n)` |
| Construtiva gulosa | `O(K · |A| · n)` |
| 1 passada da busca local | `O((k + C + k·C) · n)` |
| Montagem do modelo de PLI (completo ou da vizinhança) | `O(Σ|o| + Σ|a|)` sobre os pedidos/corredores do modelo |
| CP-SAT (cada iteração de Dinkelbach) | exponencial no pior caso (problema NP-difícil) — limitado por tempo |

### 3.1 Verificação empírica
`bench/PackerBenchmark.java` mede o tempo médio de uma avaliação do Packer nas 50 instâncias (conjuntos de
10 corredores sorteados, com aquecimento da JIT). Ajustando uma reta tempo × `n` (`n = Σ|o| + Σ_{a∈S}|a|`),
obtemos **R² = 0,982**, com ~5,3 ns por termo da entrada: o custo cresce linearmente, como previsto pela
análise (`results/figs/complexidade_packer.png`, dados em `results/complexidade_packer.csv`). Na maior
instância (x/0014, n ≈ 74 mil) uma avaliação custa ~0,4 ms, ou seja, cerca de 2.500 avaliações por segundo,
o que viabiliza a busca local.

O problema de decisão associado é NP-completo (generaliza a mochila multidimensional), então não se espera
algoritmo polinomial exato; a estratégia combina heurísticas lineares por avaliação com um método exato
limitado por tempo, que também serve para **provar** a otimalidade nas instâncias menores.

## 4. Resultados

### 4.1 Ambiente
Notebook com 8 threads e 7,7 GB de RAM, Windows 11, Java 17, OR-Tools 9.11. Limite de 600 s por instância
(o mesmo do desafio). Validação com o `checker.py` oficial; comparação com `best_objectives.csv`
(melhores valores obtidos por todas as equipes nas três fases do desafio).

### 4.2 Testes preliminares (limite de 60–120 s, durante o desenvolvimento)
| Instância | Guloso | + ILS | + Dinkelbach/LNS | Melhor conhecido |
|---|---|---|---|---|
| a/0001 | 13,20 | 15,00 | 15,00 (ótimo provado) | 15,00 |
| a/0004 | 1,375 | 3,50 | 3,50 (ótimo provado) | 3,50 |
| a/0009 | 2,70 | 4,4167 | 4,4167 (ótimo provado) | 4,4167 |
| a/0005 | 176,875 | 177,875 | 177,875 | 177,875 |
| a/0014 | 181,636 | 181,636 | 181,636 | 181,636 |
| b/0011 | 898,70 | 898,70 | **898,80** | 898,80 |
| x/0014 | 1633,00 | 1633,00 | **1633,67** | 1633,67 |

Observações: a construtiva gulosa sozinha já chega perto do melhor nas instâncias grandes; a ILS é decisiva
nas pequenas e médias (muda a escolha de corredores); a LNS fecha o último detalhe do empacotamento.

### 4.3 Execução final (600 s por instância)
Execução de 25 → 26/11/2026, das 23:32 às 04:31 (~5 h para as 50 instâncias; as que têm ótimo provado
terminam em 30 s a 5 min). Tabela completa por instância em `results/summary.md`.

| Dataset | Instâncias | % médio do melhor conhecido | Pior caso | Iguais ou acima do melhor | Ótimo provado | Infactíveis |
|---|---|---|---|---|---|---|
| A | 20 | 99,916% | 98,32% (a/0010) | 19 | 14 | 0 |
| B | 15 | 100,010% | 100,00% | 15 | 5 | 0 |
| X | 15 | 100,000% | 100,00% | 15 | 4 | 0 |
| **Total** | **50** | **99,969%** | 98,32% | **49** | **23** | **0** |

* **50/50 soluções factíveis.**
* **49 de 50** iguais ou acima do melhor valor conhecido do desafio (melhor resultado entre todas as equipes, nas três fases).
* **2 acima do melhor conhecido** (confirmadas com o `checker.py` oficial, `results/raw/checker_oficial_b12_b13.txt`): b/0012 (568,364 contra 567,636; +0,13%) e b/0013 (757,111 contra 757,000; +0,015%).
* **1 abaixo:** a/0010 (16,824 contra 17,112; 98,32%).
* A tabela acima é a das soluções entregues: rodada de 600 s + os refinamentos descritos a seguir em a/0010, a/0011 e b/0006. Só na rodada de 600 s, a média era 99,953% e 47 de 50 empatavam ou superavam o melhor conhecido.
* **23 ótimos provados** pelo Dinkelbach com CP-SAT (todos coincidem com o melhor conhecido, o que confirma que esses valores eram ótimos).

**Rodada estendida (30 min).** O professor não exige o limite de 600 s do desafio, então as instâncias
abaixo do melhor conhecido foram rodadas de novo com 30 min (`scripts/run_estendido.ps1`). a/0010 melhorou de
16,767 para **16,798** (97,99% → 98,16%) e essa solução foi adotada em `solutions/`. b/0006 terminou com o
mesmo valor (83,971) e a/0011 ficou pior (16,55 contra 16,75; nessa rodada sem o modelo completo), então as soluções
de 600 s foram mantidas para essas duas.
Todas as demais soluções são da rodada de 600 s.

**LNS guiada pela relaxação linear.** Pesquisando a literatura de LNS para matheurísticas, encontramos a ideia de usar
a relaxação linear para definir a vizinhança (*Relaxation Induced Neighborhood Search*, RINS; Danna, Rothberg e
Le Pape, 2005). Aplicada ao nosso caso: em vez de escolher os corredores candidatos da LNS pela demanda residual,
resolvemos a **relaxação linear** do subproblema de Dinkelbach
(com as restrições de cobertura `x_o ≤ Σ_{a∋i} y_a`, que a apertam) e usamos os corredores com maior `y` fracionário
(`exact/LpRanker.java`, `bench/ImproveFromSolution.java`). Partindo das soluções já obtidas, com 20 min por instância:

| Instância | Antes | Depois | Melhor conhecido |
|---|---|---|---|
| a/0010 | 16,798 | **16,824** | 17,112 |
| a/0011 | 16,750 | **16,850** (em 4 s) | 16,850 |
| b/0006 | 83,971 | **84,028** | 84,028 |

As três soluções foram validadas pelo `checker.py` oficial e adotadas (log em `results/raw/lns_relaxacao_linear.log`).
A melhora em a/0011 e b/0006 confirma o diagnóstico: os bons corredores dessas instâncias têm pouca oferta "residual"
e ficavam fora dos candidatos; a relaxação linear os aponta diretamente.

**Tentativa de certificar o ótimo de a/0013 e a/0014.** Nessas duas instâncias nossa solução empata com o melhor
conhecido, mas sem prova de otimalidade. Rodamos o Dinkelbach completo no CP-SAT com relaxação linear mais forte (`linearization_level = 2`) por 10 min em cada,
partindo da nossa solução: o valor (igual ao melhor conhecido) não mudou, mas a prova não fechou (limitante de F ainda
284 e 652; `results/raw/certificacao_otimo.txt`). Conclusão: para provar otimalidade nesse modelo, um solver de
branch-and-bound baseado em LP (HiGHS, CPLEX) é mais adequado que o CP-SAT, cujo ponto forte é encontrar soluções.

**Contribuição das fases** (rodada de 600 s) (média de % do melhor conhecido nas 50 instâncias, `contribuicao_fases.png`):
construtiva gulosa 96,27% → + ILS 99,80% → + Dinkelbach/LNS 99,95%.

Figuras: `results/figs/qualidade_por_instancia.png`, `results/figs/obtido_vs_best.png`,
`results/figs/contribuicao_fases.png`.

## 5. Discussão crítica
**O que funcionou**
* Separar a decisão estrutural (corredores, centenas) da decisão em massa (pedidos, dezenas de milhares):
  a busca acontece num espaço pequeno e cada avaliação custa tempo linear.
* A poda `UB/k`: um argumento simples de limitante superior que corta a construtiva cedo.
* Combinar heurística e método exato: a heurística dá a solução inicial e o *hint*; o CP-SAT prova o ótimo
  nas pequenas e, via LNS, corrige o empacotamento nas grandes.

**Sobre as instâncias que ficaram abaixo do melhor conhecido na rodada de 600 s**
* a/0010 e a/0011 têm muitos corredores (383 e 375). Por serem pequenas em número de pedidos, o modelo
  completo de Dinkelbach foi usado, mas o CP-SAT não conseguiu nem melhorar a solução da ILS nem provar o
  ótimo em 10 min: com centenas de corredores, o limitante da relaxação fica fraco.
* b/0006 ficou a 0,07%: diferença de poucas unidades no empacotamento, típica do limite de tempo.
* A LNS guiada pela relaxação linear resolveu a/0011 e b/0006 e melhorou a/0010 (ver 4.3).

**Limitações**
* O modelo completo de Dinkelbach não escala: nas instâncias grandes não temos certificado de otimalidade,
  só a comparação com o melhor conhecido.
* O Packer guloso usa uma única ordem de prioridade; a LNS compensa isso, mas só na vizinhança da melhor solução.
* Recursos do notebook (7,7 GB de RAM, 8 threads) limitam o tamanho dos subproblemas exatos.

**O que faria com mais tempo**
* Limitantes superiores pela relaxação linear (mostrar o *gap* de otimalidade, não só a distância ao melhor conhecido).
* Busca paramétrica no número de corredores `k` (para cada `k`, maximizar unidades), alternativa ao Dinkelbach.
* Rodar várias vizinhanças da LNS em paralelo.

## 6. Uso de IA
Ferramenta: Claude Code (Anthropic). Usada para ideação da abordagem, escrita de código, scripts de
experimentação e revisão do texto. Todas as decisões (modelo, Dinkelbach, vizinhanças, poda `UB/k`) foram
estudadas e estão justificadas neste relatório.

## 7. Referências
* Desafio Mercado Livre / SBPO 2025 — https://github.com/mercadolibre/challenge-sbpo-2025
* DINKELBACH, W. On nonlinear fractional programming. *Management Science*, v. 13, n. 7, p. 492–498, 1967.
* SHAW, P. Using constraint programming and local search methods to solve vehicle routing problems. In: *Principles and Practice of Constraint Programming (CP 1998)*. Springer, 1998. p. 417–431.
* DANNA, E.; ROTHBERG, E.; LE PAPE, C. Exploring relaxation induced neighborhoods to improve MIP solutions. *Mathematical Programming*, v. 102, n. 1, p. 71–90, 2005.
* LOURENÇO, H. R.; MARTIN, O. C.; STÜTZLE, T. Iterated Local Search. In: *Handbook of Metaheuristics*. Springer, 2003. p. 320–353.
* Google OR-Tools 9.11 (CP-SAT e GLOP) — https://developers.google.com/optimization
