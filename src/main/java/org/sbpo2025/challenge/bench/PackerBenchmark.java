package org.sbpo2025.challenge.bench;

import org.sbpo2025.challenge.Challenge;
import org.sbpo2025.challenge.heuristic.Packer;
import org.sbpo2025.challenge.model.Instance;

import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Mede o tempo de uma avaliação do {@link Packer} em cada instância, para verificar na prática
 * a complexidade O(Σ_{a∈S}|a| + Σ_o|o|) analisada no relatório.
 *
 * <p>Para cada instância: sorteia conjuntos de 10 corredores, faz aquecimento da JIT e mede a média de
 * muitas chamadas de {@code packUnits}. Saída CSV: instância, n = Σ|o| (pedidos válidos),
 * Σ|a| do conjunto, nº de pedidos, tempo médio (µs).</p>
 *
 * <p>Uso: {@code java -cp target/ChallengeSBPO2025-1.0.jar org.sbpo2025.challenge.bench.PackerBenchmark
 * saida.csv datasets/a/instance_0001.txt ...}</p>
 */
public final class PackerBenchmark {
    public static void main(String[] args) throws Exception {
        try (PrintWriter out = new PrintWriter(args[0], "UTF-8")) {
            out.println("instance,n_order_terms,set_aisle_terms,n_orders,n_aisles,us_per_eval");
            for (int f = 1; f < args.length; f++) {
                Instance in = load(args[f]);
                long n = 0;
                for (int o : in.validOrders) n += in.orderItem[o].length;
                Packer p = new Packer(in);
                Random rnd = new Random(42);
                int k = Math.min(10, in.nAisles);
                int sets = 20;
                int[][] S = new int[sets][k];
                long setTerms = 0;
                for (int s = 0; s < sets; s++)
                    for (int j = 0; j < k; j++) {
                        S[s][j] = rnd.nextInt(in.nAisles);
                        setTerms += in.aisleItem[S[s][j]].length;
                    }
                // repetições proporcionais ao tamanho: ~0,5 s de medição por instância
                int reps = (int) Math.max(200, Math.min(200_000, 2e8 / Math.max(1, n)));
                long sink = 0;
                for (int r = 0; r < reps / 4 + 50; r++) sink += p.packUnits(S[r % sets], k); // aquecimento
                long t0 = System.nanoTime();
                for (int r = 0; r < reps; r++) sink += p.packUnits(S[r % sets], k);
                double us = (System.nanoTime() - t0) / 1e3 / reps;
                String name = args[f].replace('\\', '/');
                name = name.substring(name.indexOf("datasets/") + 9);
                out.printf(java.util.Locale.ROOT, "%s,%d,%d,%d,%d,%.3f%n", name, n, setTerms / sets,
                        in.nOrders, in.nAisles, us);
                System.out.printf(java.util.Locale.ROOT, "%-22s n=%8d  %9.2f us/aval  (%d)%n", name, n, us, sink % 7);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Instance load(String path) throws Exception {
        Challenge c = new Challenge();
        c.readInput(path);
        return new Instance((List<Map<Integer, Integer>>) get(c, "orders"), (List<Map<Integer, Integer>>) get(c, "aisles"),
                (Integer) get(c, "nItems"), (Integer) get(c, "waveSizeLB"), (Integer) get(c, "waveSizeUB"));
    }

    private static Object get(Object o, String f) throws Exception {
        Field fd = o.getClass().getDeclaredField(f);
        fd.setAccessible(true);
        return fd.get(o);
    }
}
