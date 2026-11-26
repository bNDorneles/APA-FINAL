package org.sbpo2025.challenge;

import org.apache.commons.lang3.time.StopWatch;
import org.sbpo2025.challenge.exact.DinkelbachCpSat;
import org.sbpo2025.challenge.heuristic.LocalSearch;
import org.sbpo2025.challenge.heuristic.Packer;
import org.sbpo2025.challenge.model.Instance;
import org.sbpo2025.challenge.model.Wave;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class ChallengeSolver {
    /** Limite oficial: 10 min. Pode ser reduzido nos experimentos com -Dsbpo.time=segundos. */
    private final long MAX_RUNTIME = 1000L * Long.getLong("sbpo.time", 600L); // milliseconds
    /** Folga de segurança (s) para escrita da saída e encerramento da JVM. */
    private static final long SAFETY_SECONDS = Long.getLong("sbpo.safety", 20L);
    /** Modo: greedy | ils | full (padrão). Permite medir a contribuição de cada etapa. */
    private static final String MODE = System.getProperty("sbpo.mode", "full");
    /** Tamanho (Σ|o| dos pedidos válidos) até o qual tentamos o modelo completo de Dinkelbach. */
    private static final long FULL_MODEL_LIMIT = Long.getLong("sbpo.fullModel", 30000L);
    /** LNS: corredores candidatos por vizinhança (melhores pelo resíduo + aleatórios) e tempo por rodada. */
    private static final int LNS_TOP = Integer.getInteger("sbpo.lnsTop", 15);
    private static final int LNS_RANDOM = Integer.getInteger("sbpo.lnsRandom", 10);
    private static final long LNS_SECONDS = Long.getLong("sbpo.lnsSeconds", 20L);

    protected List<Map<Integer, Integer>> orders;
    protected List<Map<Integer, Integer>> aisles;
    protected int nItems;
    protected int waveSizeLB;
    protected int waveSizeUB;

    public ChallengeSolver(
            List<Map<Integer, Integer>> orders, List<Map<Integer, Integer>> aisles, int nItems, int waveSizeLB, int waveSizeUB) {
        this.orders = orders;
        this.aisles = aisles;
        this.nItems = nItems;
        this.waveSizeLB = waveSizeLB;
        this.waveSizeUB = waveSizeUB;
    }

    public ChallengeSolution solve(StopWatch stopWatch) {
        Instance in = new Instance(orders, aisles, nItems, waveSizeLB, waveSizeUB);
        long start = System.nanoTime();
        long budgetNs = Math.max(1L, (MAX_RUNTIME / 1000 - SAFETY_SECONDS)) * 1_000_000_000L
                - stopWatch.getTime(TimeUnit.NANOSECONDS);
        long end = start + Math.max(budgetNs, 1_000_000_000L);
        StringBuilder stats = new StringBuilder("STATS");

        // Fase 1: construtivas (rápida e gulosa)
        Packer packer = new Packer(in);
        long greedyDeadline = start + (long) ((end - start) * 0.25);
        LocalSearch ls = new LocalSearch(in, packer, 20251125L, greedyDeadline);
        Wave best = ls.constructFast();
        best = ls.constructGreedy(best);
        log(stats, "greedy", best, start);

        // Tamanho do modelo de PLI (nº de termos pedido×item). Instâncias pequenas vão cedo para o
        // modelo completo, que costuma provar o ótimo em segundos e encerrar a execução.
        long modelSize = 0;
        for (int o : in.validOrders) modelSize += in.orderItem[o].length;
        boolean smallModel = modelSize <= FULL_MODEL_LIMIT;

        // Fase 2: ILS
        if (!MODE.equals("greedy") && best != null) {
            double ilsShare = smallModel ? 0.05 : 0.30;
            long ilsDeadline = MODE.equals("ils") ? end : start + (long) ((end - start) * ilsShare);
            LocalSearch ils = new LocalSearch(in, packer, 7L, ilsDeadline);
            Wave w = ils.ils(best, Integer.MAX_VALUE);
            if (w.betterThan(best)) best = w;
            log(stats, "ils", best, start);
        }

        // Fase 3: Dinkelbach + CP-SAT (modelo completo se for pequeno) e LNS com subproblema exato
        boolean optimal = false;
        if (MODE.equals("full") && best != null && System.nanoTime() < end) {
            try {
                boolean verbose = Boolean.getBoolean("sbpo.verbose");
                DinkelbachCpSat dk = new DinkelbachCpSat(in, Runtime.getRuntime().availableProcessors());
                if (smallModel) {
                    long dl = start + (long) ((end - start) * 0.65);
                    Wave w = dk.solve(best, null, Math.min(dl, end), verbose);
                    optimal = dk.provedOptimal;
                    if (w.betterThan(best) && isSolutionFeasible(w.toChallengeSolution())) best = w;
                }
                // LNS adaptativa: vizinhança = corredores da melhor solução + "extra" candidatos.
                // extra = 0 é um re-empacotamento exato dos pedidos; cresce quando a vizinhança é
                // esgotada (provada sem melhora) e encolhe quando o CP-SAT não responde a tempo.
                LocalSearch ranker = new LocalSearch(in, packer, 99L, end);
                java.util.Random rnd = new java.util.Random(2025L);
                int round = 0, extra = 0, maxExtra = LNS_TOP + LNS_RANDOM;
                while (!optimal && System.nanoTime() < end - 1_000_000_000L) {
                    round++;
                    boolean[] allowed = new boolean[in.nAisles];
                    for (int a : best.aisles) allowed[a] = true;
                    int[] ranked = ranker.rankOutside(best.aisles, best.aisles.length, allowed.clone());
                    int top = Math.min(ranked.length, (extra + 1) / 2 + extra / 4);
                    for (int i = 0; i < top; i++) allowed[ranked[i]] = true;
                    for (int i = top; i < extra && ranked.length > top; i++)
                        allowed[ranked[top + rnd.nextInt(ranked.length - top)]] = true;
                    long dl = Math.min(end, System.nanoTime() + LNS_SECONDS * 1_000_000_000L);
                    Wave w = dk.solve(best, allowed, dl, verbose);
                    boolean improved = w.betterThan(best) && isSolutionFeasible(w.toChallengeSolution());
                    if (improved) best = w;
                    if (dk.neighborhoodExhausted) {
                        if (extra >= ranked.length) break; // vizinhança já é a instância inteira
                        extra = Math.min(maxExtra, Math.max(2, extra * 2));
                    } else if (!dk.solverAnswered) {
                        extra = extra / 2;
                    }
                }
                stats.append(" lnsRounds=").append(round);
            } catch (Throwable t) {
                System.err.println("CP-SAT falhou, mantendo heurística: " + t);
            }
            log(stats, "cpsat", best, start);
        }
        stats.append(" optimal=").append(optimal);
        System.out.println(stats);

        if (best == null) return null;
        ChallengeSolution sol = best.toChallengeSolution();
        if (!isSolutionFeasible(sol)) System.err.println("ATENCAO: solucao infactivel!");
        return sol;
    }

    private static void log(StringBuilder sb, String phase, Wave w, long start) {
        double t = (System.nanoTime() - start) / 1e9;
        sb.append(String.format(java.util.Locale.ROOT, " %s=%.6f@%.1fs", phase, w == null ? 0.0 : w.ratio(), t));
        System.out.printf(java.util.Locale.ROOT, "[%6.1fs] %-6s %s%n", t, phase, w);
    }

    /*
     * Get the remaining time in seconds
     */
    protected long getRemainingTime(StopWatch stopWatch) {
        return Math.max(
                TimeUnit.SECONDS.convert(MAX_RUNTIME - stopWatch.getTime(TimeUnit.MILLISECONDS), TimeUnit.MILLISECONDS),
                0);
    }

    protected boolean isSolutionFeasible(ChallengeSolution challengeSolution) {
        Set<Integer> selectedOrders = challengeSolution.orders();
        Set<Integer> visitedAisles = challengeSolution.aisles();
        if (selectedOrders == null || visitedAisles == null || selectedOrders.isEmpty() || visitedAisles.isEmpty()) {
            return false;
        }

        int[] totalUnitsPicked = new int[nItems];
        int[] totalUnitsAvailable = new int[nItems];

        // Calculate total units picked
        for (int order : selectedOrders) {
            for (Map.Entry<Integer, Integer> entry : orders.get(order).entrySet()) {
                totalUnitsPicked[entry.getKey()] += entry.getValue();
            }
        }

        // Calculate total units available
        for (int aisle : visitedAisles) {
            for (Map.Entry<Integer, Integer> entry : aisles.get(aisle).entrySet()) {
                totalUnitsAvailable[entry.getKey()] += entry.getValue();
            }
        }

        // Check if the total units picked are within bounds
        int totalUnits = Arrays.stream(totalUnitsPicked).sum();
        if (totalUnits < waveSizeLB || totalUnits > waveSizeUB) {
            return false;
        }

        // Check if the units picked do not exceed the units available
        for (int i = 0; i < nItems; i++) {
            if (totalUnitsPicked[i] > totalUnitsAvailable[i]) {
                return false;
            }
        }

        return true;
    }

    protected double computeObjectiveFunction(ChallengeSolution challengeSolution) {
        Set<Integer> selectedOrders = challengeSolution.orders();
        Set<Integer> visitedAisles = challengeSolution.aisles();
        if (selectedOrders == null || visitedAisles == null || selectedOrders.isEmpty() || visitedAisles.isEmpty()) {
            return 0.0;
        }
        int totalUnitsPicked = 0;

        // Calculate total units picked
        for (int order : selectedOrders) {
            totalUnitsPicked += orders.get(order).values().stream()
                    .mapToInt(Integer::intValue)
                    .sum();
        }

        // Calculate the number of visited aisles
        int numVisitedAisles = visitedAisles.size();

        // Objective function: total units picked / number of visited aisles
        return (double) totalUnitsPicked / numVisitedAisles;
    }
}
