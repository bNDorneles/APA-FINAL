package org.sbpo2025.challenge.heuristic;

import org.sbpo2025.challenge.model.Instance;
import org.sbpo2025.challenge.model.Wave;

import java.util.Arrays;
import java.util.Random;

/**
 * Heurísticas sobre o conjunto de corredores (a decisão "difícil" do problema).
 * Os pedidos são sempre decididos pelo {@link Packer}.
 *
 * <ul>
 *   <li>{@link #constructFast()}: corredores em ordem decrescente de estoque, testando cada prefixo.</li>
 *   <li>{@link #constructGreedy()}: a cada passo adiciona o corredor que mais aumenta as unidades
 *       empacotadas; para quando UB/(k+1) ≤ melhor razão (nenhum k maior pode melhorar).</li>
 *   <li>{@link #ils(Wave)}: busca local (remover / trocar / adicionar corredor, primeira melhora)
 *       + perturbação aleatória (Iterated Local Search).</li>
 * </ul>
 */
public final class LocalSearch {
    private final Instance in;
    private final Packer packer;
    private final Random rnd;
    private final long deadline; // System.nanoTime()
    private final int[] residual;
    private final int candidateLimit;

    public long evaluations = 0;

    public LocalSearch(Instance in, Packer packer, long seed, long deadlineNanos) {
        this.in = in;
        this.packer = packer;
        this.rnd = new Random(seed);
        this.deadline = deadlineNanos;
        this.residual = new int[in.nItems];
        this.candidateLimit = Math.min(in.nAisles, 40);
    }

    private boolean timeUp() {
        return System.nanoTime() >= deadline;
    }

    /** (u1/k1) > (u2/k2) com u ≥ LB; comparação exata em inteiros. */
    private boolean better(int u1, int k1, int u2, int k2) {
        if (u1 < in.lb || k1 == 0) return false;
        if (u2 < in.lb || k2 == 0) return true;
        return (long) u1 * k2 > (long) u2 * k1;
    }

    private int eval(int[] set, int k) {
        evaluations++;
        return packer.packUnits(set, k);
    }

    // ------------------------------------------------------------------ construção

    public Wave constructFast() {
        Integer[] order = new Integer[in.nAisles];
        for (int a = 0; a < in.nAisles; a++) order[a] = a;
        Arrays.sort(order, (x, y) -> Integer.compare(in.aisleUnits[y], in.aisleUnits[x]));
        int[] set = new int[in.nAisles];
        int bestK = -1, bestU = -1;
        for (int k = 1; k <= in.nAisles; k++) {
            set[k - 1] = order[k - 1];
            if (bestK > 0 && (long) in.ub * bestK <= (long) bestU * k) break;
            int u = eval(set, k);
            if (better(u, k, bestU, bestK)) { bestU = u; bestK = k; }
        }
        if (bestK < 0) return null;
        return packer.pack(set, bestK, "construtiva-rapida");
    }

    public Wave constructGreedy(Wave incumbent) {
        boolean[] used = new boolean[in.nAisles];
        int[] set = new int[in.nAisles];
        int k = 0;
        int bestU = incumbent == null ? -1 : incumbent.units;
        int bestK = incumbent == null ? -1 : incumbent.aisles.length;
        Wave best = incumbent;
        while (k < in.nAisles && !timeUp()) {
            if (bestK > 0 && (long) in.ub * bestK <= (long) bestU * (k + 1)) break;
            int bestA = -1, bestAU = -1;
            for (int a = 0; a < in.nAisles; a++) {
                if (used[a]) continue;
                set[k] = a;
                int u = eval(set, k + 1);
                if (u > bestAU || (u == bestAU && in.aisleUnits[a] < in.aisleUnits[bestA])) {
                    bestAU = u;
                    bestA = a;
                }
            }
            if (bestA < 0) break;
            set[k++] = bestA;
            used[bestA] = true;
            if (better(bestAU, k, bestU, bestK)) {
                bestU = bestAU;
                bestK = k;
                best = packer.pack(set, k, "construtiva-gulosa");
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ busca local

    /** Candidatos a entrar: corredores fora do conjunto que mais cobrem a demanda ainda não atendida. */
    private int[] candidates(int[] set, int k, boolean[] inSet) {
        int[] all = rankOutside(set, k, inSet);
        return Arrays.copyOf(all, Math.min(all.length, candidateLimit));
    }

    /**
     * Ordena todos os corredores fora do conjunto pela cobertura da demanda residual
     * Σ_i min(s_ai, demanda_i − capacidade_i). Custo O(Σ|a| + |A| log |A|).
     */
    public int[] rankOutside(int[] set, int k, boolean[] inSet) {
        System.arraycopy(in.totalDemand, 0, residual, 0, in.nItems);
        for (int j = 0; j < k; j++) {
            int[] it = in.aisleItem[set[j]], q = in.aisleQty[set[j]];
            for (int t = 0; t < it.length; t++) residual[it[t]] -= q[t];
        }
        long[] score = new long[in.nAisles];
        Integer[] boxed = new Integer[in.nAisles - k];
        int c = 0;
        for (int a = 0; a < in.nAisles; a++) {
            if (inSet[a]) continue;
            long sc = 0;
            int[] it = in.aisleItem[a], q = in.aisleQty[a];
            for (int t = 0; t < it.length; t++) if (residual[it[t]] > 0) sc += Math.min(q[t], residual[it[t]]);
            score[a] = sc;
            boxed[c++] = a;
        }
        Arrays.sort(boxed, 0, c, (x, y) -> Long.compare(score[y], score[x]));
        int[] out = new int[c];
        for (int i = 0; i < c; i++) out[i] = boxed[i];
        return out;
    }

    private void shuffle(int[] a, int n) {
        for (int i = n - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = a[i]; a[i] = a[j]; a[j] = t;
        }
    }

    /** Busca local de primeira melhora. Retorna {units, k}; set/inSet são modificados. */
    private int[] descend(int[] set, int k, boolean[] inSet, int units) {
        int[] tmp = new int[in.nAisles];
        boolean improved = true;
        while (improved && !timeUp()) {
            improved = false;

            // 1) remover um corredor
            for (int i = 0; i < k && k > 1; i++) {
                int last = k - 1;
                System.arraycopy(set, 0, tmp, 0, k);
                tmp[i] = tmp[last];
                int u = eval(tmp, k - 1);
                if (better(u, k - 1, units, k)) {
                    inSet[set[i]] = false;
                    set[i] = set[last];
                    k--;
                    units = u;
                    improved = true;
                    i = -1;
                }
            }
            if (timeUp()) break;

            int[] cand = candidates(set, k, inSet);

            // 2) adicionar um corredor
            for (int b : cand) {
                set[k] = b;
                int u = eval(set, k + 1);
                if (better(u, k + 1, units, k)) {
                    inSet[b] = true;
                    k++;
                    units = u;
                    improved = true;
                    break;
                }
            }
            if (improved) continue;

            // 3) trocar um corredor de dentro por um de fora
            int[] posOrder = new int[k];
            for (int i = 0; i < k; i++) posOrder[i] = i;
            shuffle(posOrder, k);
            outer:
            for (int pi = 0; pi < k; pi++) {
                int i = posOrder[pi];
                System.arraycopy(set, 0, tmp, 0, k);
                for (int b : cand) {
                    if (timeUp()) break outer;
                    tmp[i] = b;
                    int u = eval(tmp, k);
                    if (better(u, k, units, k)) {
                        inSet[set[i]] = false;
                        inSet[b] = true;
                        set[i] = b;
                        units = u;
                        improved = true;
                        break outer;
                    }
                }
            }
        }
        return new int[]{units, k};
    }

    /** Iterated Local Search a partir de uma onda inicial, até o prazo ou maxNoImprove perturbações sem melhora. */
    public Wave ils(Wave start, int maxNoImprove) {
        int n = in.nAisles;
        int[] set = new int[n];
        boolean[] inSet = new boolean[n];
        int k = start.aisles.length;
        System.arraycopy(start.aisles, 0, set, 0, k);
        for (int j = 0; j < k; j++) inSet[set[j]] = true;

        int[] r = descend(set, k, inSet, eval(set, k));
        int units = r[0];
        k = r[1];
        Wave best = start;
        if (better(units, k, best.units, best.aisles.length)) best = packer.pack(set, k, "busca-local");

        int noImprove = 0;
        while (!timeUp() && noImprove < maxNoImprove) {
            // perturbação: troca de 1 a 3 corredores aleatórios por candidatos aleatórios
            int[] pset = Arrays.copyOf(best.aisles, n);
            boolean[] pin = new boolean[n];
            int pk = best.aisles.length;
            for (int j = 0; j < pk; j++) pin[pset[j]] = true;
            int moves = 1 + rnd.nextInt(Math.min(3, pk));
            for (int m = 0; m < moves; m++) {
                int i = rnd.nextInt(pk);
                int b = rnd.nextInt(n);
                if (pin[b]) continue;
                pin[pset[i]] = false;
                pin[b] = true;
                pset[i] = b;
            }
            if (rnd.nextInt(4) == 0 && pk < n) { // às vezes adiciona um corredor extra
                int b = rnd.nextInt(n);
                if (!pin[b]) { pin[b] = true; pset[pk++] = b; }
            }
            int[] pr = descend(pset, pk, pin, eval(pset, pk));
            if (better(pr[0], pr[1], best.units, best.aisles.length)) {
                best = packer.pack(pset, pr[1], "ILS");
                noImprove = 0;
            } else {
                noImprove++;
            }
        }
        return best;
    }
}
