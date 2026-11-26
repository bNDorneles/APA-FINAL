package org.sbpo2025.challenge;

import org.junit.jupiter.api.Test;
import org.sbpo2025.challenge.exact.DinkelbachCpSat;
import org.sbpo2025.challenge.heuristic.LocalSearch;
import org.sbpo2025.challenge.heuristic.Packer;
import org.sbpo2025.challenge.model.Instance;
import org.sbpo2025.challenge.model.Wave;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SolverComponentsTest {

    /** Lê uma instância oficial usando o próprio leitor do framework. */
    private static ChallengeSolver load(String path) throws Exception {
        Challenge c = new Challenge();
        c.readInput(path);
        return new ChallengeSolver(get(c, "orders"), get(c, "aisles"), get(c, "nItems"),
                get(c, "waveSizeLB"), get(c, "waveSizeUB"));
    }

    @SuppressWarnings("unchecked")
    private static <T> T get(Object o, String f) throws Exception {
        Field fd = o.getClass().getDeclaredField(f);
        fd.setAccessible(true);
        return (T) fd.get(o);
    }

    private static Instance instance(ChallengeSolver s) {
        return new Instance(s.orders, s.aisles, s.nItems, s.waveSizeLB, s.waveSizeUB);
    }

    @Test
    void preprocessingDiscardsImpossibleOrders() {
        // item 0: estoque 3; pedido 1 pede 5 unidades do item 0 -> impossível; pedido 2 passa do UB
        List<Map<Integer, Integer>> orders = List.of(Map.of(0, 2), Map.of(0, 5), Map.of(1, 9));
        List<Map<Integer, Integer>> aisles = List.of(Map.of(0, 3, 1, 10));
        Instance in = new Instance(orders, aisles, 2, 1, 8);
        assertArrayEquals(new boolean[]{true, false, false}, in.orderValid);
        assertArrayEquals(new int[]{0}, in.validOrders);
        assertEquals(3, in.totalStock[0]);
    }

    @Test
    void packerRespectsCapacityAndUpperBound() {
        List<Map<Integer, Integer>> orders = List.of(Map.of(0, 3), Map.of(0, 2), Map.of(1, 4));
        List<Map<Integer, Integer>> aisles = List.of(Map.of(0, 4), Map.of(1, 4));
        Instance in = new Instance(orders, aisles, 2, 1, 7);
        Packer p = new Packer(in);
        // só corredor 0: cabe o pedido de 3 (maior primeiro), o de 2 não cabe mais (3+2>4)
        assertEquals(3, p.packUnits(new int[]{0}, 1));
        // os dois corredores: 4 + 3 = 7 = UB
        assertEquals(7, p.packUnits(new int[]{0, 1}, 2));
    }

    @Test
    void smallOfficialInstancesReachKnownOptimum() throws Exception {
        String[][] cases = {{"datasets/a/instance_0001.txt", "15.0"}, {"datasets/a/instance_0020.txt", "5.0"},
                {"datasets/a/instance_0002.txt", "2.0"}};
        for (String[] c : cases) {
            ChallengeSolver s = load(c[0]);
            Instance in = instance(s);
            long dl = System.nanoTime() + 3_000_000_000L;
            LocalSearch ls = new LocalSearch(in, new Packer(in), 1L, dl);
            Wave w = ls.constructGreedy(ls.constructFast());
            assertNotNull(w);
            assertTrue(s.isSolutionFeasible(w.toChallengeSolution()), "heurística infactível em " + c[0]);
            DinkelbachCpSat dk = new DinkelbachCpSat(in, 4);
            Wave opt = dk.solve(w, null, System.nanoTime() + 20_000_000_000L, false);
            assertTrue(s.isSolutionFeasible(opt.toChallengeSolution()));
            assertTrue(dk.provedOptimal, "ótimo não provado em " + c[0]);
            assertEquals(Double.parseDouble(c[1]), opt.ratio(), 1e-9, c[0]);
        }
    }
}
