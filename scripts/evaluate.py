"""Valida todas as soluções com o checker oficial e compara com best_objectives.csv.

Uso: py scripts/evaluate.py [--sol solutions] [--out results/summary.csv]
Sai com código 1 se alguma solução existente for infactível.
"""
import argparse
import csv
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
from checker import WaveOrderPicking  # noqa: E402  (checker oficial do desafio)


def fast_feasible(wop, orders, aisles):
    """Mesma regra do checker.is_solution_feasible, mas em tempo linear.

    O checker oficial, para cada item, percorre todos os pedidos escolhidos (O(|itens|·|pedidos|)), o que leva
    horas nas instâncias grandes. Aqui acumulamos demanda e oferta por item numa única passada.
    """
    from collections import Counter
    units = sum(sum(wop.orders[o].values()) for o in orders)
    if not (wop.wave_size_lb <= units <= wop.wave_size_ub):
        return False
    need, have = Counter(), Counter()
    for o in orders:
        need.update(wop.orders[o])
    for a in aisles:
        have.update(wop.aisles[a])
    return all(q <= have[i] for i, q in need.items())


def load_optimal_flags():
    """Lê results/raw/runs.csv (se existir) e devolve {(dataset, instancia): ótimo provado?} da última execução."""
    path = os.path.join(ROOT, "results", "raw", "runs.csv")
    flags = {}
    if os.path.exists(path):
        with open(path, newline="") as f:
            for r in csv.DictReader(f):
                flags[(r["dataset"], r["instance"])] = r["optimal"] == "True"
    return flags


def write_markdown(rows, path, infeasible):
    """Tabelas prontas para colar no relatório e nos slides."""
    opt = load_optimal_flags()
    eq = lambda r: float(r["objective"]) >= float(r["best"]) - 1e-6
    lines = ["# Resultados", "", "## Resumo por dataset", "",
             "| Dataset | Instâncias | % médio do melhor | Pior % | Iguais ao melhor | Ótimo provado | Infactíveis | Sem solução |",
             "|---|---|---|---|---|---|---|---|"]
    for ds in ("a", "b", "x"):
        rs = [r for r in rows if r["dataset"] == ds]
        if not rs:
            continue
        pct = [100 * float(r["ratio"]) for r in rs]
        lines.append(f"| {ds.upper()} | {len(rs)} | {sum(pct) / len(pct):.3f}% | {min(pct):.2f}% | "
                     f"{sum(eq(r) for r in rs)} | {sum(opt.get((ds, r['instance']), False) for r in rs)} | "
                     f"{sum(r['exists'] and not r['feasible'] for r in rs)} | {sum(not r['exists'] for r in rs)} |")
    pct = [100 * float(r["ratio"]) for r in rows]
    lines.append(f"| **Total** | {len(rows)} | {sum(pct) / len(pct):.3f}% | {min(pct):.2f}% | "
                 f"{sum(eq(r) for r in rows)} | {sum(opt.get((r['dataset'], r['instance']), False) for r in rows)} | "
                 f"{infeasible} | {sum(not r['exists'] for r in rows)} |")
    lines += ["", "## Por instância", "",
              "| Instância | Obtido | Melhor conhecido | % do melhor | Gap (%) | Ótimo provado |",
              "|---|---|---|---|---|---|"]
    for r in rows:
        k = (r["dataset"], r["instance"])
        lines.append(f"| {r['dataset']}/{r['instance'][9:13]} | {float(r['objective']):.3f} | {float(r['best']):.3f} | "
                     f"{100 * float(r['ratio']):.2f}% | {float(r['gap_pct']):.3f} | {'sim' if opt.get(k) else ''} |")
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sol", default="solutions")
    ap.add_argument("--out", default=os.path.join("results", "summary.csv"))
    ap.add_argument("--official", action="store_true",
                    help="usa o is_solution_feasible do checker oficial (quadrático: horas nas instâncias grandes)")
    args = ap.parse_args()

    rows, infeasible = [], 0
    with open(os.path.join(ROOT, "best_solutions", "best_objectives.csv")) as f:
        for r in csv.DictReader(f):
            ds, inst, best = r["dataset"], r["instance"], float(r["best_objective"])
            sol = os.path.join(ROOT, args.sol, ds, inst)
            obj, feas = 0.0, False
            exists = os.path.exists(sol) and os.path.getsize(sol) > 0
            if exists:
                wop = WaveOrderPicking()
                wop.read_input(os.path.join(ROOT, "datasets", ds, inst))
                o, a = wop.read_output(sol)
                feas = bool(wop.is_solution_feasible(o, a)) if args.official else fast_feasible(wop, o, a)
                if feas:
                    obj = float(wop.compute_objective_function(o, a))
                else:
                    infeasible += 1
            gap = 100.0 * (best - obj) / best
            rows.append({"dataset": ds, "instance": inst, "objective": f"{obj:.6f}",
                         "best": f"{best:.6f}", "gap_pct": f"{gap:.4f}", "ratio": f"{obj / best:.6f}",
                         "feasible": feas, "exists": exists})

    out = os.path.join(ROOT, args.out)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0].keys()))
        w.writeheader()
        w.writerows(rows)

    print(f"{'inst':<20}{'obtido':>12}{'best':>12}{'gap%':>9}")
    for r in rows:
        flag = "" if r["feasible"] else ("  INFACTÍVEL" if r["exists"] else "  sem solução")
        print(f"{r['dataset'] + '/' + r['instance']:<20}{float(r['objective']):>12.3f}"
              f"{float(r['best']):>12.3f}{float(r['gap_pct']):>9.2f}{flag}")
    print("\nResumo por dataset (média de obtido/best):")
    for ds in sorted({r["dataset"] for r in rows}):
        rs = [r for r in rows if r["dataset"] == ds]
        print(f"  {ds}: {sum(float(r['ratio']) for r in rs) / len(rs) * 100:.2f}% do best"
              f"  | soma obtido={sum(float(r['objective']) for r in rs):.1f}"
              f"  soma best={sum(float(r['best']) for r in rs):.1f}")
    tot = sum(float(r["ratio"]) for r in rows) / len(rows) * 100
    print(f"  geral: {tot:.2f}% do best  | infactíveis: {infeasible}")
    write_markdown(rows, os.path.join(os.path.dirname(out), "summary.md"), infeasible)
    print(f"\nGravado em {out} e summary.md")
    sys.exit(1 if infeasible else 0)


if __name__ == "__main__":
    main()
