"""Executa o solver em lote (substitui o run_challenge.py oficial, que depende do `timeout` do Linux).

Uso:
    py scripts/run_all.py --time 600 --datasets a b x --out solutions
    py scripts/run_all.py --time 60 --datasets a --only 0005 0006 --mode ils --out out/ils

Cada execução grava a solução em <out>/<dataset>/instance_XXXX.txt e acrescenta uma linha
em results/raw/runs.csv com os valores por fase (guloso, ILS, CP-SAT) impressos pelo solver.
"""
import argparse
import csv
import os
import re
import subprocess
import sys
import time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAR = os.path.join(ROOT, "target", "ChallengeSBPO2025-1.0.jar")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--time", type=int, default=600, help="limite por instância (s), padrão oficial 600")
    ap.add_argument("--datasets", nargs="+", default=["a", "b", "x"])
    ap.add_argument("--only", nargs="*", default=None, help="números de instância, ex.: 0005 0014")
    ap.add_argument("--out", default="solutions")
    ap.add_argument("--mode", default="full", choices=["greedy", "ils", "full"])
    ap.add_argument("--xmx", default="4g")
    ap.add_argument("--tag", default="", help="rótulo gravado em runs.csv")
    ap.add_argument("--jvm", default="", help="propriedades extras para a JVM separadas por vírgula, ex.: --jvm=-Dsbpo.fullModel=0")
    ap.add_argument("--resume", action="store_true",
                    help="pula instâncias que já têm solução em --out (retoma uma execução interrompida)")
    args = ap.parse_args()

    if not os.path.exists(JAR):
        sys.exit("jar não encontrado: rode `mvn -DskipTests package` antes")

    raw_dir = os.path.join(ROOT, "results", "raw")
    os.makedirs(raw_dir, exist_ok=True)
    runs_csv = os.path.join(raw_dir, "runs.csv")
    new_file = not os.path.exists(runs_csv)

    with open(runs_csv, "a", newline="") as fcsv:
        w = csv.writer(fcsv)
        if new_file:
            w.writerow(["tag", "mode", "time_limit", "dataset", "instance", "wall_s",
                        "greedy", "greedy_t", "ils", "ils_t", "cpsat", "cpsat_t", "optimal"])
        for ds in args.datasets:
            in_dir = os.path.join(ROOT, "datasets", ds)
            out_dir = os.path.join(ROOT, args.out, ds)
            os.makedirs(out_dir, exist_ok=True)
            for fn in sorted(os.listdir(in_dir)):
                num = fn.split("_")[-1].split(".")[0]
                if args.only and num not in args.only:
                    continue
                out_file = os.path.join(out_dir, fn)
                if args.resume and os.path.exists(out_file) and os.path.getsize(out_file) > 0:
                    print(f"{ds}/{fn}: já resolvida, pulando", flush=True)
                    continue
                cmd = ["java", f"-Xmx{args.xmx}", f"-Dsbpo.time={args.time}", f"-Dsbpo.mode={args.mode}",
                       *[j for j in args.jvm.split(",") if j], "-jar", JAR, os.path.join(in_dir, fn), os.path.join(out_dir, fn)]
                t0 = time.time()
                try:
                    p = subprocess.run(cmd, capture_output=True, text=True, timeout=args.time + 30)
                    out = p.stdout
                    if p.returncode != 0:
                        print(p.stderr[-2000:], file=sys.stderr)
                except subprocess.TimeoutExpired:
                    out = ""
                    print(f"TIMEOUT {ds}/{fn}", file=sys.stderr)
                wall = time.time() - t0
                vals = {}
                for ph in ("greedy", "ils", "cpsat"):
                    m = re.search(rf"{ph}=([0-9.]+)@([0-9.]+)s", out)
                    vals[ph] = (m.group(1), m.group(2)) if m else ("", "")
                opt = "optimal=true" in out
                w.writerow([args.tag, args.mode, args.time, ds, fn, f"{wall:.1f}",
                            vals["greedy"][0], vals["greedy"][1], vals["ils"][0], vals["ils"][1],
                            vals["cpsat"][0], vals["cpsat"][1], opt])
                fcsv.flush()
                best = max([float(v[0]) for v in vals.values() if v[0]] or [0])
                print(f"{ds}/{fn}: {best:.4f}  ({wall:.0f}s){'  [ótimo provado]' if opt else ''}", flush=True)


if __name__ == "__main__":
    main()
