package org.sbpo2025.challenge.bench;

import org.sbpo2025.challenge.ChallengeSolution;
import org.sbpo2025.challenge.exact.DinkelbachCpSat;
import org.sbpo2025.challenge.exact.LpRanker;
import org.sbpo2025.challenge.model.Instance;
import org.sbpo2025.challenge.model.Wave;

import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.Random;

/**
 * Refinamento de uma solução existente com <b>LNS guiada pela relaxação linear</b>.
 *
 * <p>A cada rodada, a vizinhança é: corredores da melhor solução + os {@code m} corredores de maior y na
 * relaxação linear do Dinkelbach ({@link LpRanker}) + alguns sorteados entre os 3m seguintes. O subproblema
 * é o Dinkelbach exato restrito a essa vizinhança ({@link DinkelbachCpSat}). {@code m} cresce quando a
 * vizinhança é esgotada sem melhora e volta ao início quando há melhora (a relaxação é recalculada com o
 * novo λ). Só grava a saída se a solução final for estritamente melhor e factível.</p>
 *
 * <p>Uso: {@code java -cp target/ChallengeSBPO2025-1.0.jar org.sbpo2025.challenge.bench.ImproveFromSolution
 * <instância> <solução> <segundos> <saída>}</p>
 */
public final class ImproveFromSolution {
    public static void main(String[] args) throws Exception {
        Instance in = ProveOptimal.load(args[0]);
        Wave start = ProveOptimal.readSolution(in, Path.of(args[1]));
        long seconds = Long.parseLong(args[2]);
        String out = args[3];
        long t0 = System.nanoTime();
        long end = t0 + seconds * 1_000_000_000L;

        DinkelbachCpSat dk = new DinkelbachCpSat(in, Runtime.getRuntime().availableProcessors());
        LpRanker ranker = new LpRanker(in);
        Random rnd = new Random(42);
        Wave best = start;
        int[] rank = ranker.rank(best);
        int m = 8, rounds = 0;
        System.out.printf(java.util.Locale.ROOT, "inicio %.6f (%d corredores), %d corredores com y>0 na relaxacao%n",
                best.ratio(), best.aisles.length, rank.length);

        while (System.nanoTime() < end - 1_000_000_000L) {
            rounds++;
            boolean[] allowed = new boolean[in.nAisles];
            for (int a : best.aisles) allowed[a] = true;
            int top = Math.min(m, rank.length);
            for (int i = 0; i < top; i++) allowed[rank[i]] = true;
            int pool = Math.min(rank.length, 3 * m + 10);
            for (int r = 0; r < m / 2 && pool > top; r++) allowed[rank[top + rnd.nextInt(pool - top)]] = true;
            // diversificação: às vezes um corredor qualquer
            if (rnd.nextInt(3) == 0) allowed[rnd.nextInt(in.nAisles)] = true;

            long dl = Math.min(end, System.nanoTime() + 60_000_000_000L);
            Wave w = dk.solve(best, allowed, dl, false);
            if (w.betterThan(best)) {
                best = w;
                rank = ranker.rank(best);
                m = 8;
                System.out.printf(java.util.Locale.ROOT, "[%5.0fs] melhora: %.6f (%d corredores)%n",
                        (System.nanoTime() - t0) / 1e9, best.ratio(), best.aisles.length);
            } else if (dk.neighborhoodExhausted) {
                m = Math.min(m + 6, Math.max(8, rank.length));
            } else if (!dk.solverAnswered) {
                m = Math.max(4, m / 2);
            }
        }
        System.out.printf(java.util.Locale.ROOT, "RESULT start=%.6f final=%.6f rounds=%d time=%.0fs%n",
                start.ratio(), best.ratio(), rounds, (System.nanoTime() - t0) / 1e9);
        if (best.betterThan(start)) {
            ChallengeSolution s = best.toChallengeSolution();
            try (PrintWriter pw = new PrintWriter(out)) {
                pw.println(s.orders().size());
                for (int o : s.orders()) pw.println(o);
                pw.println(s.aisles().size());
                for (int a : s.aisles()) pw.println(a);
            }
            System.out.println("gravado em " + out);
        }
    }
}
