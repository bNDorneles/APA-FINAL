# Roteiro de fala — vídeo (~15 min)

> Tópicos para **falar com as próprias palavras**, não para ler. Tempo acumulado entre colchetes.
> Dica: grave por blocos (um arquivo por bloco) e junte na edição.

## Bloco 1 — Entendimento do problema [0:00–5:00]

**Slide 1 – Capa [0:00–0:20]**
- Apresentação pessoal; "o trabalho é o desafio do Mercado Livre no SBPO 2025".

**Slide 2 – Cenário [0:20–1:10]**
- Centro de distribuição: muitos pedidos, estoque espalhado em corredores.
- Os operadores não coletam pedido a pedido: agrupam em **ondas**.
- Cada corredor visitado é caminhada → custo. Cada unidade coletada é produção.

**Slide 3 – Exemplo [1:10–2:30]**
- Mostrar os 5 pedidos e os 5 corredores (itens A–E).
- "Se eu pegar os pedidos 1 e 2, preciso de B, D, C e 2×E… o corredor 4 tem tudo isso."
- 5 unidades com 1 corredor → razão 5. "Esse é o ótimo, e mais à frente eu mostro a prova."

**Slide 4 – Restrições [2:30–3:20]**
- LB/UB: a onda não pode ser pequena demais nem grande demais (capacidade do operador/carrinho).
- Estoque por item: não dá para prometer o que os corredores visitados não têm.

**Slide 5 – Objetivo [3:20–4:00]**
- Fração unidades/corredores. Variáveis binárias x (pedido) e y (corredor).

**Slide 6 – Dificuldade [4:00–5:00]**
- Fração não é linear → não dá para jogar direto num solver de PLI.
- Mesmo com os corredores fixos, escolher pedidos é mochila multidimensional (NP-difícil).
- Instâncias reais: até 68 mil pedidos → força bruta impossível (2^68000 combinações).

## Bloco 2 — Abordagem [5:00–11:00]

**Slide 7 – Ideia central [5:00–5:40]**
- "Separei a decisão difícil (corredores) da fácil (pedidos)." Mostrar o fluxo das 4 fases.

**Slide 8 – Packer [5:40–6:30]**
- Guloso tipo first-fit decreasing; custo linear; por isso aguenta milhares de avaliações.
- Mostrar o gráfico de complexidade: não fiquei só na teoria, medi nas 50 instâncias → reta, R² = 0,982.

**Slide 9 – Construtiva [6:30–7:20]**
- Ganho marginal por corredor. Explicar a **poda UB/k** (argumento de limitante superior).

**Slide 10 – ILS [7:20–8:20]**
- 3 vizinhanças, candidatos pela demanda residual, perturbação. Complexidade por passada.

**Slide 11 – Dinkelbach [8:20–9:50]**
- Mostrar o gráfico: cada reta é uma solução; o método "anda" até onde F cruza o zero.
- No exemplo: λ = 1 → 4 → 5, F = 0 → ótimo provado em 3 iterações.
- Truque dos inteiros para o CP-SAT.

**Slide 12 – LNS [9:50–10:40]**
- Modelo completo grande demais → resolve exato só numa vizinhança.
- Adaptativa. Exemplo x/0014: 1633,00 → 1633,67.

**Slide 13 – Engenharia [10:40–11:00]**
- Validação, vigia de tempo (história do bug: CP-SAT passando do limite), folga de 20 s.

## Bloco 3 — Resultados e discussão [11:00–15:00]

**Slide 14 – Resumo [11:00–11:45]**
- 50/50 factíveis; 47 de 50 iguais ou acima do melhor conhecido; média 99,95%.
- 23 ótimos provados; 2 instâncias **acima** do melhor resultado do desafio (b/0012, b/0013).

**Slides 15–16 – Gráficos [11:45–13:00]**
- Quase tudo na linha dos 100%; os 3 pontos abaixo (a/0010, a/0011, b/0006) e o porquê.

**Slide 17 – Fases [13:00–13:40]**
- Guloso 96,27% → ILS 99,80% → Dinkelbach/LNS 99,95%: o guloso é forte, mas os últimos décimos decidem a competição.

**Slide 18 – Discussão crítica [13:40–14:30]**
- Limitações honestas e o que faria com mais tempo.

**Slide 19 – Conclusão [14:30–15:00]**
- Resumo em 3 frases + uso de IA declarado.

## Perguntas prováveis da banca (preparar respostas)
- **Por que Dinkelbach e não linearizar a fração?** Charnes–Cooper exige variáveis contínuas e produtos com binárias;
  Dinkelbach mantém o modelo linear inteiro e converge superlinearmente.
- **Por que o guloso ordena por tamanho decrescente?** First-fit decreasing: itens grandes primeiro reduzem a fragmentação.
- **Qual a complexidade de uma passada da busca local?** O((k + C + k·C)·n).
- **Como você sabe que o Packer é linear na prática?** Benchmark nas 50 instâncias: tempo × n é uma reta (R² = 0,982).
- **A solução é ótima?** Provada nas pequenas; nas grandes, comparada com o melhor conhecido.
- **E se o CP-SAT não terminar?** O vigia interrompe no prazo e sempre existe a solução heurística factível.
