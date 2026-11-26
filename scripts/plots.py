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
    fig, ax = plt.subplots(figsize=(14, 5))
    xs, labels = [], []
    pos = 0
    for ds in ("a", "b", "x"):
        rs = [r for r in summary if r["dataset"] == ds]
        p = [pos + i for i in range(len(rs))]
        vals = [100 * float(r["ratio"]) for r in rs]
        ax.bar(p, vals, width=0.78, color=COLORS[ds], label=f"dataset {ds.upper()}", edgecolor=SURFACE, linewidth=2)
        for pi, v in zip(p, vals):
            if v < 99.95:
                ax.text(pi, v + 0.4, f"{v:.1f}", ha="center", va="bottom", fontsize=8, color=INK2)
        xs += p
        labels += [r["instance"][-8:-4].lstrip("0") for r in rs]
        pos += len(rs) + 1.5
    ax.axhline(100, color=INK2, linewidth=1, linestyle=(0, (4, 3)))
    ax.text(xs[-1] + 0.8, 100, "melhor conhecido", va="center", fontsize=9, color=INK2)
    lo = min(100 * float(r["ratio"]) for r in summary)
    ax.set_ylim(max(0, lo - 5), 102.5)
    ax.set_xticks(xs, labels, fontsize=8)
    ax.set_ylabel("% do melhor valor conhecido")
    ax.set_title("Qualidade por instância (obtido / melhor conhecido)")
    ax.legend(frameon=False, ncol=3, loc="lower left", bbox_to_anchor=(0, 1.02, 1, 0.1))
    ax.title.set_position((0, 1.12))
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
    names = ["Construtiva\ngulosa", "+ ILS", "+ Dinkelbach\nCP-SAT"]
    vals = [sum(acc[p]) / len(acc[p]) for p in ("greedy", "ils", "cpsat")]
    fig, ax = plt.subplots(figsize=(7, 4.5))
    ax.bar(names, vals, width=0.55, color=PHASE_COLOR, edgecolor=SURFACE, linewidth=2)
    for i, v in enumerate(vals):
        ax.text(i, v + 0.3, f"{v:.2f}%", ha="center", va="bottom", fontsize=12, color=INK, fontweight="bold")
    ax.set_ylim(min(vals) - 5, 101)
    ax.set_ylabel("média de % do melhor conhecido")
    ax.set_title(f"Contribuição de cada fase ({len(last)} instâncias)")
    fig.tight_layout()
    fig.savefig(out, dpi=200)
    plt.close(fig)
    return True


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
    print("Gráficos em", figs)


if __name__ == "__main__":
    main()
