"""Gera os gráficos dos resultados (PNG, 2x) em results/figs/ para o relatório e os slides (Canva).

Uso: py scripts/plots.py [--summary results/summary.csv] [--runs results/raw/runs.csv] [--tag final]
Paleta: slots 1-3 da paleta categórica validada (azul, laranja, água) para os datasets a, b, x.
"""
import argparse
import csv
import os

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SURFACE, INK, INK2, MUTED, GRID = "#fcfcfb", "#0b0b0b", "#52514e", "#8a8984", "#e6e5e1"
COLORS = {"a": "#2a78d6", "b": "#eb6834", "x": "#1baf7a"}
PHASE_COLOR = "#2a78d6"


def style():
    plt.rcParams.update({
        "figure.facecolor": SURFACE, "axes.facecolor": SURFACE, "savefig.facecolor": SURFACE,
        "axes.edgecolor": GRID, "axes.labelcolor": INK2, "xtick.color": INK2, "ytick.color": INK2,
        "text.color": INK, "font.size": 12, "axes.titlesize": 15, "axes.titleweight": "bold",
        "axes.titlelocation": "left", "axes.spines.top": False, "axes.spines.right": False,
        "axes.grid": True, "grid.color": GRID, "grid.linewidth": 0.8, "axes.axisbelow": True,
    })


def read(path):
    with open(path, newline="") as f:
        return list(csv.DictReader(f))


def pct_by_instance(summary, out):
    """Pontos (não barras): o eixo pode começar perto de 100% sem distorcer a leitura."""
    fig, ax = plt.subplots(figsize=(14, 5.2))
    xs, labels, pos = [], [], 0
    for ds in ("a", "b", "x"):
        rs = [r for r in summary if r["dataset"] == ds]
        p = [pos + i for i in range(len(rs))]
        vals = [100 * float(r["ratio"]) for r in rs]
        ax.scatter(p, vals, s=70, color=COLORS[ds], edgecolor=SURFACE, linewidth=2, zorder=3,
                   label=f"dataset {ds.upper()}")
        for pi, v in zip(p, vals):
            if abs(v - 100) >= 0.005:
                up = v > 100
                ax.annotate(f"{v:.2f}%", (pi, v), textcoords="offset points", xytext=(0, 9 if up else -16),
                            ha="center", fontsize=8.5, color=INK2)
        xs += p
        labels += [r["instance"][-8:-4].lstrip("0") for r in rs]
        pos += len(rs) + 1.5
    ax.axhline(100, color=INK2, linewidth=1, linestyle=(0, (4, 3)))
    lo = min(100 * float(r["ratio"]) for r in summary)
    ax.set_ylim(max(0, lo - max(0.5, (100 - lo) * 0.25)), 100 + max(0.3, (100 - lo) * 0.08))
    ax.set_xticks(xs, labels, fontsize=8)
    ax.set_xlabel("instância")
    ax.set_ylabel("% do melhor valor conhecido")
    ax.set_title("Qualidade por instância (100% = empate com o melhor conhecido)", pad=34)
    ax.legend(frameon=False, ncol=3, loc="lower left", bbox_to_anchor=(0, 1.0))
    fig.tight_layout()
    fig.savefig(out, dpi=200)
    plt.close(fig)


def scatter(summary, out):
    fig, ax = plt.subplots(figsize=(6.5, 6))
    for ds in ("a", "b", "x"):
        rs = [r for r in summary if r["dataset"] == ds]
        ax.scatter([float(r["best"]) for r in rs], [max(float(r["objective"]), 1e-3) for r in rs],
                   s=60, color=COLORS[ds], edgecolor=SURFACE, linewidth=2, label=f"dataset {ds.upper()}", zorder=3)
    lim = [1, 2500]
    ax.plot(lim, lim, color=INK2, linewidth=1, linestyle=(0, (4, 3)))
    ax.text(3, 2.1, "y = x (igual ao melhor)", fontsize=9, color=INK2, rotation=38)
    ax.set_xscale("log"); ax.set_yscale("log")
    ax.set_xlim(lim); ax.set_ylim(lim)
    ax.set_xlabel("melhor conhecido (best_objectives)")
    ax.set_ylabel("obtido")
    ax.set_title("Obtido × melhor conhecido")
    ax.legend(frameon=False, loc="upper left")
    fig.tight_layout()
    fig.savefig(out, dpi=200)
    plt.close(fig)


def phases(summary, runs, tag, out):
    best = {(r["dataset"], r["instance"]): float(r["best"]) for r in summary}
    rows = [r for r in runs if (not tag or r["tag"] == tag) and r["mode"] == "full"]
    last = {}
    for r in rows:
        last[(r["dataset"], r["instance"])] = r
    if not last:
        return False
    acc = {"greedy": [], "ils": [], "cpsat": []}
    for k, r in last.items():
        prev = 0.0
        for ph in ("greedy", "ils", "cpsat"):
            v = float(r[ph]) if r[ph] else prev
            prev = max(prev, v)
            acc[ph].append(100 * prev / best[k])
    names = ["Construtiva gulosa", "+ ILS", "+ Dinkelbach / LNS (CP-SAT)"]
    vals = [sum(acc[p]) / len(acc[p]) for p in ("greedy", "ils", "cpsat")]
    fig, ax = plt.subplots(figsize=(8, 4.5))
    ax.plot(range(3), vals, color=PHASE_COLOR, linewidth=2, zorder=2)
    ax.scatter(range(3), vals, s=90, color=PHASE_COLOR, edgecolor=SURFACE, linewidth=2, zorder=3)
    for i, v in enumerate(vals):
        ax.annotate(f"{v:.2f}%", (i, v), textcoords="offset points", xytext=(0, -24), ha="center",
                    fontsize=12, color=INK, fontweight="bold")
    ax.set_xticks(range(3), names)
    ax.set_xlim(-0.4, 2.4)
    span = max(100 - min(vals), 0.5)
    ax.set_ylim(min(vals) - span * 0.3, 100 + span * 0.15)
    ax.axhline(100, color=INK2, linewidth=1, linestyle=(0, (4, 3)))
    ax.set_ylabel("média de % do melhor conhecido")
    ax.set_title(f"Evolução da qualidade por fase ({len(last)} instâncias)")
    fig.tight_layout()
    fig.savefig(out, dpi=200)
    plt.close(fig)
    return True


def complexity(path, out):
    """Tempo médio de uma avaliação do Packer × tamanho da entrada (Σ|o| + Σ_{a∈S}|a|), com ajuste linear."""
    rows = read(path)
    xs = [int(r["n_order_terms"]) + int(r["set_aisle_terms"]) for r in rows]
    ys = [float(r["us_per_eval"]) for r in rows]
    n = len(xs)
    mx, my = sum(xs) / n, sum(ys) / n
    b = sum((x - mx) * (y - my) for x, y in zip(xs, ys)) / sum((x - mx) ** 2 for x in xs)
    a = my - b * mx
    ss_res = sum((y - (a + b * x)) ** 2 for x, y in zip(xs, ys))
    ss_tot = sum((y - my) ** 2 for y in ys)
    r2 = 1 - ss_res / ss_tot
    fig, ax = plt.subplots(figsize=(8, 5))
    for ds in ("a", "b", "x"):
        pts = [(x, y) for x, y, r in zip(xs, ys, rows) if r["instance"].startswith(ds + "/")]
        ax.scatter([p[0] for p in pts], [p[1] for p in pts], s=55, color=COLORS[ds], edgecolor=SURFACE,
                   linewidth=2, label=f"dataset {ds.upper()}", zorder=3)
    xl = [0, max(xs) * 1.05]
    ax.plot(xl, [a + b * x for x in xl], color=INK2, linewidth=1.2, linestyle=(0, (4, 3)),
            label=f"ajuste linear (R² = {r2:.3f})")
    ax.set_xlim(left=0); ax.set_ylim(bottom=0)
    ax.set_xlabel("tamanho da entrada  n = Σ|pedido| + Σ|corredor escolhido|")
    ax.set_ylabel("tempo por avaliação do Packer (µs)")
    ax.set_title("Complexidade na prática: o Packer é O(n)")
    ax.legend(frameon=False, loc="upper left")
    fig.tight_layout()
    fig.savefig(out, dpi=200)
    plt.close(fig)
    return r2, b


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--summary", default=os.path.join(ROOT, "results", "summary.csv"))
    ap.add_argument("--runs", default=os.path.join(ROOT, "results", "raw", "runs.csv"))
    ap.add_argument("--tag", default="")
    args = ap.parse_args()
    style()
    figs = os.path.join(ROOT, "results", "figs")
    os.makedirs(figs, exist_ok=True)
    summary = read(args.summary)
    pct_by_instance(summary, os.path.join(figs, "qualidade_por_instancia.png"))
    scatter(summary, os.path.join(figs, "obtido_vs_best.png"))
    if os.path.exists(args.runs):
        phases(summary, read(args.runs), args.tag, os.path.join(figs, "contribuicao_fases.png"))
    comp = os.path.join(ROOT, "results", "complexidade_packer.csv")
    if os.path.exists(comp):
        r2, slope = complexity(comp, os.path.join(figs, "complexidade_packer.png"))
        print(f"Complexidade: R² = {r2:.4f}, inclinação = {slope * 1000:.3f} ns por termo")
    print("Gráficos em", figs)


if __name__ == "__main__":
    main()
