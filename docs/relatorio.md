# Relatório técnico — Wave Order Picking (SBPO 2025)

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

## 2. Estratégia: abordagem híbrida em 4 fases

```
Leitura ─► Pré-processamento ─► Construtivas ─► ILS ─► Dinkelbach + CP-SAT ─► melhor solução factível
            (descarta pedidos)   (gulosas)     (25–45% do tempo)  (resto do tempo, warm start)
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
A melhor solução heurística entra como *hint* (warm start), garantindo que o solver começa com `F = 0`.
Convergência: Dinkelbach é superlinear; na prática 1–3 iterações quando a heurística já é boa.

### 2.6 Garantias
* Toda solução devolvida é validada por `isSolutionFeasible` (mesma lógica do `checker.py`) antes da escrita.
* Se o CP-SAT falhar (memória/tempo), mantém-se a melhor heurística.
* Tempo controlado por `getRemainingTime` com folga de segurança de 20 s sobre o limite oficial de 600 s.

## 3. Análise de complexidade (resumo)
| Etapa | Custo |
|---|---|
| Leitura + pré-processamento | `O(Σ|o| + Σ|a|)` |
| Ordenação de prioridade | `O(|O| log |O|)` |
| Packer (1 avaliação) | `O(Σ_{a∈S}|a| + Σ_o|o|)` = `O(n)` |
| Construtiva gulosa | `O(K · |A| · n)` |
| 1 passada da busca local | `O((k + C + k·C) · n)` |
| CP-SAT | exponencial no pior caso (problema NP-difícil) — limitado por tempo |

O problema de decisão associado é NP-completo (generaliza a mochila multidimensional), então não se espera
algoritmo polinomial exato; a estratégia combina heurísticas lineares por avaliação com um método exato
limitado por tempo, que também serve para **provar** a otimalidade nas instâncias menores.

## 4. Resultados
_(preenchido após a execução final — ver `results/summary.csv` e `results/figs/`)_

## 5. Discussão crítica
_(preenchido após a execução final)_

## 6. Uso de IA
Ferramenta: Claude Code (Anthropic). Usada para ideação da abordagem, escrita de código, scripts de
experimentação e revisão do texto. Todas as decisões (modelo, Dinkelbach, vizinhanças, poda `UB/k`) foram
estudadas e estão justificadas neste relatório.
