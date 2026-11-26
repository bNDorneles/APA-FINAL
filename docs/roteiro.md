# Roteiro de fala — vídeo (~15 min)

> Tópicos para **falar com as próprias palavras**, não para ler. Tempo acumulado entre colchetes.
> Numeração = slides do Canva ("APA - Separação de Pedidos por Ondas (SBPO 2025)", 22 slides).
> Dica: grave por blocos (um arquivo por bloco) e junte na edição.

## Bloco 1 — Entendimento do problema [0:00–5:00]

**1 · Capa [0:00–0:20]**
- Apresentação pessoal; "o trabalho é o desafio do Mercado Livre no SBPO 2025".

**2 · Roteiro [0:20–0:35]**
- Os 5 blocos em uma frase cada.

**3 · O Problema (divisória) → 4 · O cenário [0:35–1:20]**
- Centro de distribuição: muitos pedidos, estoque espalhado em corredores.
- Os operadores não coletam pedido a pedido: agrupam em **ondas**.
- Cada corredor visitado é caminhada (custo). Cada unidade coletada é produção.

**5 · Um exemplo pequeno [1:20–2:40]**
- Mostrar os 5 pedidos e os 5 corredores (itens A–E).
- "Se eu pegar os pedidos 1 e 2, preciso de B, D, C e 2×E… o corredor 4 tem tudo isso."
- 5 unidades com 1 corredor → razão 5. "Esse é o ótimo, e mais à frente eu mostro a prova."

**6 · Regras e objetivo [2:40–3:50]**
- LB/UB: a onda não pode ser pequena demais nem grande demais.
- Estoque por item: não dá para prometer o que os corredores visitados não têm.
- Objetivo: fração unidades ÷ corredores. Variáveis binárias x (pedido) e y (corredor).

**7 · Por que é difícil? [3:50–5:00]**
- Fração não é linear → não dá para jogar direto num solver de PLI.
- Mesmo com os corredores fixos, escolher pedidos é mochila multidimensional (NP-difícil).
- Instâncias reais: até 68 mil pedidos → força bruta impossível (2^68000).

## Bloco 2 — Abordagem [5:00–10:30]

**8 · A Abordagem (divisória) → 9 · Ideia central [5:00–5:40]**
- "Separei a decisão difícil (corredores) da decisão em massa (pedidos)." Mostrar o fluxo das 4 fases.

**10 · Encaixar pedidos: o Packer [5:40–6:20]**
- Guloso tipo first-fit decreasing; custo linear; por isso aguenta milhares de avaliações.

**11 · Complexidade: da teoria à prática [6:20–7:00]**
- "Não fiquei só na teoria: medi nas 50 instâncias." Tempo × tamanho é uma reta, R² = 0,982.

**12 · Heurísticas sobre os corredores [7:00–8:10]**
- Construtiva: ganho marginal por corredor + **poda UB/k** (argumento de limitante superior).
- ILS: 3 vizinhanças, candidatos pela demanda residual, perturbação; razões comparadas em inteiros.

**13 · Método de Dinkelbach [8:10–9:30]**
- Cada reta cinza é uma solução; o método "anda" até onde F cruza o zero.
- No exemplo: λ = 1 → 4 → 5, F = 0 → ótimo provado em 3 iterações.
- Truque dos inteiros para o CP-SAT: D*·N − N*·D.

**14 · LNS: exato numa vizinhança [9:30–10:30]**
- Modelo completo grande demais → resolve exato só numa vizinhança adaptativa.
- Exemplos: x/0014 (1633,00 → 1633,67) e b/0011 (898,7 → 898,8).
- Engenharia (falar, sem slide): vigia de tempo no CP-SAT (bug: passava do limite), validação de toda solução.

## Bloco 3 — Resultados e discussão [10:30–15:00]

**15 · Resultados (divisória) → 16 · Resultados gerais [10:30–11:30]**
- 50/50 factíveis; 47 de 50 iguais ou acima do melhor conhecido; média 99,95%.
- 23 ótimos provados; 2 instâncias **acima** do melhor resultado do desafio (b/0012, b/0013).

**17 · Qualidade por instância [11:30–12:20]**
- Quase tudo na linha dos 100%; os 3 pontos abaixo (a/0010, a/0011, b/0006) e o porquê.

**18 · O que cada fase contribui [12:20–13:00]**
- Guloso 96,27% → ILS 99,80% → Dinkelbach/LNS 99,95%: o guloso é forte, mas os últimos décimos decidem a competição.

**19 · Discussão e Conclusão (divisória) → 20 · Discussão crítica [13:00–14:20]**
- O que funcionou, onde ficou abaixo e por quê, o que faria com mais tempo.
- Rodada estendida (30 min): a/0010 subiu para 98,16%.

**21 · Referências e uso de IA → 22 · Obrigado [14:20–15:00]**
- Resumo em 3 frases + uso de IA declarado + link do repositório.

## Perguntas prováveis da banca (preparar respostas)
- **Por que Dinkelbach e não linearizar a fração?** Charnes–Cooper exige variáveis contínuas e produtos com binárias;
  Dinkelbach mantém o modelo linear inteiro e converge superlinearmente.
- **Por que o guloso ordena por tamanho decrescente?** First-fit decreasing: itens grandes primeiro reduzem a fragmentação.
- **Qual a complexidade de uma passada da busca local?** O((k + C + k·C)·n).
- **Como você sabe que o Packer é linear na prática?** Benchmark nas 50 instâncias: tempo × n é uma reta (R² = 0,982).
- **A solução é ótima?** Provada em 23 instâncias; nas outras, comparada com o melhor conhecido.
- **E se o CP-SAT não terminar?** O vigia interrompe no prazo e sempre existe a solução heurística factível.
