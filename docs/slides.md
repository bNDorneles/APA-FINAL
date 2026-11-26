# Conteúdo dos slides (para montar no Canva)

Figuras prontas em `results/figs/` (PNG em alta resolução, fundo claro `#fcfcfb`).
Cores das figuras (para combinar com o modelo do Canva): azul `#2a78d6` (pedidos / dataset A),
laranja `#eb6834` (corredores / dataset B), verde-água `#1baf7a` (dataset X), texto `#0b0b0b` / `#52514e`.
Regra de ouro: **pouco texto no slide**; a explicação vai na fala (ver `docs/roteiro.md`).

---

## PARTE 1 — Entendimento do problema (0:00–5:00)

### Slide 1 — Capa
- Título: **Separação de Pedidos por Ondas**
- Subtítulo: Desafio Mercado Livre / SBPO 2025 — Trabalho Final de APA
- Nome, disciplina, UNIPAMPA, data

### Slide 2 — O cenário
- Foto/ícone de um centro de distribuição (banco de imagens do Canva)
- 3 tópicos curtos: **pedidos** chegam · estoque fica em **corredores** · operadores coletam em **ondas**
- Pergunta em destaque: *"Quais pedidos coletar juntos, e em quais corredores entrar?"*

### Slide 3 — Exemplo pequeno (instância a/0020)
- Figura: `exemplo_instancia.png` (5 pedidos, 5 corredores)
- Animação sugerida: primeiro só os cartões; depois destacar Pedido 1 + Pedido 2 + Corredor 4
- Destaque: **5 unidades / 1 corredor = 5** (o ótimo)

### Slide 4 — Regras (restrições)
- ① Tamanho da onda: `LB ≤ unidades ≤ UB`
- ② Estoque: para cada item, o que os pedidos pedem ≤ o que os corredores visitados têm
- ③ Pelo menos um corredor
- Ícones: balança (①), caixa (②)

### Slide 5 — Objetivo
- Fórmula grande: **max  unidades coletadas / corredores visitados**
- Intuição: produtividade = coletar muito andando pouco
- Variáveis: `x_o` (o pedido entra?) e `y_a` (o corredor é visitado?)

### Slide 6 — Por que é difícil
- O objetivo é uma **fração** → não é linear
- Com os corredores fixos, escolher pedidos = **mochila multidimensional** (NP-difícil)
- Tamanho: até **68 mil pedidos**, **54 mil itens**, **483 corredores**
- Visual: 3 "cards" com esses números

---

## PARTE 2 — Abordagem e resultados (5:00–15:00)

### Slide 7 — Ideia central
- "A decisão difícil é **quais corredores** (centenas); os pedidos (dezenas de milhares) a gente encaixa depois"
- Diagrama de fluxo (formas do Canva):
  `Pré-processamento → Construtiva gulosa → ILS → Dinkelbach + CP-SAT (LNS)`

### Slide 8 — Encaixar pedidos (Packer)
- Corredores fixos ⇒ capacidade por item
- Guloso *first-fit decreasing*: pedidos maiores primeiro, aceita se couber
- Custo **O(n)** por avaliação → dá para chamar milhares de vezes
- Figura: `complexidade_packer.png` — **verificação empírica**: reta com R² = 0,982 nas 50 instâncias (~0,4 ms na maior)

### Slide 9 — Construtiva gulosa
- Adiciona o corredor que mais aumenta as unidades
- **Poda**: com k corredores a razão ≤ UB/k → se UB/(k+1) ≤ melhor, para
- Já chega perto de 99% do melhor conhecido em segundos

### Slide 10 — Busca local iterada (ILS)
- Vizinhanças: **remover**, **adicionar**, **trocar** corredor
- Candidatos: 40 corredores que mais cobrem a demanda ainda não atendida
- Perturbação aleatória para sair de ótimos locais
- Comparação de razões em inteiros (`u1·k2 > u2·k1`)

### Slide 11 — Método de Dinkelbach
- Figura: `dinkelbach.png`
- Troca a fração por uma sequência de problemas lineares: `F(λ) = max N − λ·D`
- F > 0 → achou razão melhor; F = 0 → **ótimo provado**
- Truque: objetivo em inteiros `D*·N − N*·D` para o CP-SAT

### Slide 12 — LNS (Large Neighborhood Search)
- O modelo completo é grande demais nas instâncias grandes
- Resolve o Dinkelbach **exato** só com os corredores da melhor solução + alguns candidatos
- Vizinhança **adaptativa**: cresce quando esgota, encolhe quando o solver não responde
- Exemplo real: x/0014 subiu de 1633,00 → **1633,67** (= melhor conhecido) só re-empacotando
- Na execução final, b/0012 e b/0013 ficaram **acima** do melhor valor do desafio

### Slide 13 — Engenharia / garantias
- Toda solução é validada antes de ser escrita (mesma lógica do `checker.py`)
- Vigia de tempo no CP-SAT (aprendizado: o limite de tempo sozinho não bastava)
- Limite oficial de 600 s com 20 s de folga · Java 17 + OR-Tools 9.11 · 8 threads

### Slide 14 — Resultados gerais
- Tabela resumo por dataset (preencher com `results/summary.csv`):

  | Dataset | Instâncias | % médio do melhor | Iguais ou acima | Ótimo provado |
  |---|---|---|---|---|
  | A | 20 | 99,88% | 18 | 14 |
  | B | 15 | 100,005% | 14 | 5 |
  | X | 15 | 100,00% | 15 | 4 |
  | **Total** | **50** | **99,95%** | **47** | **23** |
- Destaques em números grandes (cards): **50/50 factíveis** · **47/50 ≥ melhor conhecido** · **23 ótimos provados** · **2 acima do melhor do desafio** (b/0012, b/0013)

### Slide 15 — Qualidade por instância
- Figura: `qualidade_por_instancia.png`

### Slide 16 — Obtido × melhor conhecido
- Figura: `obtido_vs_best.png` (pontos sobre a diagonal = empate com o melhor)

### Slide 17 — O que cada fase contribui
- Figura: `contribuicao_fases.png` (96,27% → 99,80% → 99,95%)

### Slide 18 — Discussão crítica
- O que funcionou: busca no espaço de corredores + subproblema exato
- Onde ficou abaixo: a/0010 (98,16%), a/0011 (99,41%), b/0006 (99,93%) — muitos corredores, prova não fecha em 10 min
- Limitações: o CP-SAT no modelo completo não escala; ótimo provado só nas pequenas
- Próximos passos: limitantes superiores (relaxação linear), LNS em paralelo

### Slide 19 — Conclusão
- 3 frases: problema · abordagem híbrida · resultado
- Uso de IA declarado (Claude Code) · link do repositório
