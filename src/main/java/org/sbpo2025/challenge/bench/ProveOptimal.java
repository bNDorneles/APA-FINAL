package org.sbpo2025.challenge.bench;

import org.sbpo2025.challenge.Challenge;
import org.sbpo2025.challenge.exact.DinkelbachCpSat;
import org.sbpo2025.challenge.model.Instance;
import org.sbpo2025.challenge.model.Wave;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Certificação de otimalidade: parte de uma solução já encontrada e roda o Dinkelbach no modelo completo,
 * com nível de linearização configurável, até provar F(λ) = 0 (ótimo) ou acabar o tempo.
 * Não altera a solução entregue; só informa se o valor dela é ótimo.
 *
 * <p>Uso: {@code java -cp target/ChallengeSBPO2025-1.0.jar org.sbpo2025.challenge.bench.ProveOptimal
 * <instância> <solução> <segundos> <nível de linearização>}</p>
 */
public final class ProveOptimal {
    public static void main(String[] args) throws Exception {
        Instance in = load(args[0]);
        Wave start = readSolution(in, Path.of(args[1]));
        long seconds = Long.parseLong(args[2]);
        int level = Integer.parseInt(args[3]);

        DinkelbachCpSat dk = new DinkelbachCpSat(in, Runtime.getRuntime().availableProcessors());
        dk.linearizationLevel = level;
        long t0 = System.nanoTime();
        Wave w = dk.solve(start, null, t0 + seconds * 1_000_000_000L, true);
        double t = (System.nanoTime() - t0) / 1e9;
        System.out.printf(java.util.Locale.ROOT, "RESULT start=%.6f final=%.6f proved=%s time=%.1fs level=%d%n",
                start.ratio(), w.ratio(), dk.provedOptimal, t, level);
    }

    static Wave readSolution(Instance in, Path p) throws Exception {
        List<String> l = Files.readAllLines(p);
        int no = Integer.parseInt(l.get(0).trim());
        int[] orders = new int[no];
        int units = 0;
        for (int i = 0; i < no; i++) {
            orders[i] = Integer.parseInt(l.get(1 + i).trim());
            units += in.orderUnits[orders[i]];
        }
        int na = Integer.parseInt(l.get(1 + no).trim());
        int[] aisles = new int[na];
        for (int i = 0; i < na; i++) aisles[i] = Integer.parseInt(l.get(2 + no + i).trim());
        return new Wave(orders, aisles, units, "solução entregue");
    }

    @SuppressWarnings("unchecked")
    static Instance load(String path) throws Exception {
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
