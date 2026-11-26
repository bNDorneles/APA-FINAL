"""Figuras didáticas para a parte "entendimento do problema" (usa a instância a/0020, 5x5x5).

Gera em results/figs/:
  exemplo_instancia.png   pedidos e corredores, com a solução ótima destacada
  dinkelbach.png          F(λ) = max N − λD (envoltória) e as iterações do método
Uso: py scripts/figuras_didaticas.py
"""
import itertools
import os

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
from matplotlib.patches import FancyBboxPatch  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SURFACE, INK, INK2, MUTED, GRID = "#fcfcfb", "#0b0b0b", "#52514e", "#8a8984", "#e6e5e1"
BLUE, ORANGE, AQUA = "#2a78d6", "#eb6834", "#1baf7a"
ITEM_NAMES = ["A", "B", "C", "D", "E"]


def read(path):
    with open(path) as f:
        L = [list(map(int, l.split())) for l in f if l.strip()]
    no, ni, na = L[0]
    parse = lambda r: {r[1 + 2 * k]: r[2 + 2 * k] for k in range(r[0])}
    orders = [parse(L[1 + j]) for j in range(no)]
    aisles = [parse(L[1 + no + j]) for j in range(na)]
    lb, ub = L[1 + no + na]
    return orders, aisles, lb, ub


def feasible(orders, aisles, lb, ub, O, A):
    units = sum(sum(orders[o].values()) for o in O)
    if not (lb <= units <= ub) or not A:
        return None
    for i in range(5):
        if sum(orders[o].get(i, 0) for o in O) > sum(aisles[a].get(i, 0) for a in A):
            return None
    return units


def all_solutions(orders, aisles, lb, ub):
    sols = []
    for O in itertools.chain.from_iterable(itertools.combinations(range(5), r) for r in range(1, 6)):
        for A in itertools.chain.from_iterable(itertools.combinations(range(5), r) for r in range(1, 6)):
            u = feasible(orders, aisles, lb, ub, O, A)
            if u is not None:
                sols.append((u, len(A), O, A))
    return sols


def card(ax, x, y, w, h, title, lines, color, highlight):
    ax.add_patch(FancyBboxPatch((x, y), w, h, boxstyle="round,pad=0.02,rounding_size=0.08",
                                facecolor=color if highlight else SURFACE, edgecolor=color,
                                linewidth=2.5 if highlight else 1.2, alpha=1))
    tc = SURFACE if highlight else INK
    ax.text(x + w / 2, y + h - 0.22, title, ha="center", va="center", fontsize=12, fontweight="bold", color=tc)
    for k, l in enumerate(lines):
        ax.text(x + w / 2, y + h - 0.55 - 0.27 * k, l, ha="center", va="center", fontsize=10.5, color=tc)


def fig_example(orders, aisles, lb, ub, best, out):
    _, _, O, A = best
    fig, ax = plt.subplots(figsize=(13, 6.2))
    fig.patch.set_facecolor(SURFACE)
    ax.set_xlim(0, 13); ax.set_ylim(0, 6.2); ax.axis("off")
    ax.text(0.2, 5.85, "Pedidos (o que os clientes querem)", fontsize=14, fontweight="bold", color=INK)
    ax.text(0.2, 2.85, "Corredores (onde está o estoque)", fontsize=14, fontweight="bold", color=INK)
    for o, d in enumerate(orders):
        lines = [f"{q}× item {ITEM_NAMES[i]}" for i, q in sorted(d.items())]
        card(ax, 0.2 + o * 2.55, 3.3 + (4 - len(lines)) * 0.27, 2.3, 0.75 + 0.27 * len(lines),
             f"Pedido {o}  ({sum(d.values())} un)", lines, BLUE, o in O)
    for a, s in enumerate(aisles):
        lines = [f"{q}× item {ITEM_NAMES[i]}" for i, q in sorted(s.items())]
        card(ax, 0.2 + a * 2.55, 0.15 + (4 - len(lines)) * 0.27, 2.3, 0.75 + 0.27 * len(lines),
             f"Corredor {a}", lines, ORANGE, a in A)
    u = sum(sum(orders[o].values()) for o in O)
    ax.text(12.9, 5.85, f"Onda: LB = {lb} ≤ unidades ≤ UB = {ub}", ha="right", fontsize=11.5, color=INK2)
    ax.text(12.9, 2.85, f"Ótimo: {u} unidades / {len(A)} corredor = {u / len(A):.0f}",
            ha="right", fontsize=12.5, fontweight="bold", color=INK)
    fig.tight_layout()
    fig.savefig(out, dpi=200)
    plt.close(fig)


def fig_dinkelbach(sols, start, out):
    import numpy as np
    lam = np.linspace(0, 7, 400)
    pts = sorted({(u, k) for u, k, _, _ in sols})
    fig, ax = plt.subplots(figsize=(8.5, 5.2))
    fig.patch.set_facecolor(SURFACE); ax.set_facecolor(SURFACE)
    for u, k in pts:
        ax.plot(lam, u - lam * k, color=GRID, linewidth=1)
    env = np.max([u - lam * k for u, k in pts], axis=0)
    ax.plot(lam, env, color=BLUE, linewidth=2.5, label="F(λ) = max (N − λ·D)")
    ax.axhline(0, color=INK2, linewidth=1)
    # iterações de Dinkelbach a partir de uma solução heurística ruim
    u, k = start
    lam_k, it = u / k, 1
    while True:
        Fv = max(uu - lam_k * kk for uu, kk in pts)
        arg = max(pts, key=lambda p: p[0] - lam_k * p[1])
        ax.plot([lam_k], [Fv], "o", color=ORANGE, markersize=9, markeredgecolor=SURFACE, markeredgewidth=2, zorder=5)
        ax.annotate(f"it{it}: λ={lam_k:.2f}, F={Fv:.2f}", (lam_k, Fv), textcoords="offset points",
                    xytext=(8, 8), fontsize=10, color=INK)
        if Fv <= 1e-9:
            break
        lam_k, it = arg[0] / arg[1], it + 1
    ax.annotate("λ* = razão ótima\n(F = 0)", (lam_k, 0), textcoords="offset points", xytext=(15, -40),
                fontsize=10.5, color=INK, arrowprops=dict(arrowstyle="->", color=INK2))
    ax.set_xlabel("λ  (unidades por corredor)"); ax.set_ylabel("F(λ)")
    ax.set_ylim(-6, 13); ax.set_xlim(0, 7)
    for s in ("top", "right"):
        ax.spines[s].set_visible(False)
    ax.grid(color=GRID, linewidth=0.6)
    ax.set_title("Método de Dinkelbach na instância a/0020", loc="left", fontsize=14, fontweight="bold")
    ax.text(0.1, -5.3, "cada reta cinza = uma solução factível (N unidades, D corredores)", fontsize=9.5, color=INK2)
    ax.legend(frameon=False, loc="upper right")
    fig.tight_layout()
    fig.savefig(out, dpi=200)
    plt.close(fig)


def main():
    orders, aisles, lb, ub = read(os.path.join(ROOT, "datasets", "a", "instance_0020.txt"))
    sols = all_solutions(orders, aisles, lb, ub)
    best = max(sols, key=lambda s: (s[0] / s[1], -s[1]))
    figs = os.path.join(ROOT, "results", "figs")
    os.makedirs(figs, exist_ok=True)
    fig_example(orders, aisles, lb, ub, best, os.path.join(figs, "exemplo_instancia.png"))
    worst = min(sols, key=lambda s: s[0] / s[1])
    fig_dinkelbach(sols, (worst[0], worst[1]), os.path.join(figs, "dinkelbach.png"))
    print(f"{len(sols)} soluções factíveis; ótimo = {best[0]}/{best[1]} pedidos {best[2]} corredores {best[3]}")


if __name__ == "__main__":
    main()
