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


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sol", default="solutions")
    ap.add_argument("--out", default=os.path.join("results", "summary.csv"))
    args = ap.parse_args()

    rows, infeasible = [], 0
    with open(os.path.join(ROOT, "best_solutions", "best_objectives.csv")) as f:
        for r in csv.DictReader(f):
            ds, inst, best = r["dataset"], r["instance"], float(r["best_objective"])
            sol = os.path.join(ROOT, args.sol, ds, inst)
            obj, feas = 0.0, False
            if os.path.exists(sol) and os.path.getsize(sol) > 0:
                wop = WaveOrderPicking()
                wop.read_input(os.path.join(ROOT, "datasets", ds, inst))
                o, a = wop.read_output(sol)
                feas = bool(wop.is_solution_feasible(o, a))
                if feas:
                    obj = float(wop.compute_objective_function(o, a))
                else:
                    infeasible += 1
            gap = 100.0 * (best - obj) / best
            rows.append({"dataset": ds, "instance": inst, "objective": f"{obj:.6f}",
                         "best": f"{best:.6f}", "gap_pct": f"{gap:.4f}", "ratio": f"{obj / best:.6f}",
                         "feasible": feas})

    out = os.path.join(ROOT, args.out)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0].keys()))
        w.writeheader()
        w.writerows(rows)

    print(f"{'inst':<20}{'obtido':>12}{'best':>12}{'gap%':>9}")
    for r in rows:
        flag = "" if r["feasible"] else "  INFACTÍVEL/AUSENTE"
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
    print(f"\nGravado em {out}")
    sys.exit(1 if infeasible else 0)


if __name__ == "__main__":
    main()
