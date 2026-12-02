package org.sbpo2025.challenge.exact;

import com.google.ortools.Loader;
import com.google.ortools.linearsolver.MPConstraint;
import com.google.ortools.linearsolver.MPObjective;
import com.google.ortools.linearsolver.MPSolver;
import com.google.ortools.linearsolver.MPVariable;
import org.sbpo2025.challenge.model.Instance;
import org.sbpo2025.challenge.model.Wave;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Ordena os corredores pela <b>relaxação linear</b> do subproblema de Dinkelbach
 * <pre>
 *   max D·Σ u_o x_o − N·Σ y_a,  0 ≤ x, y ≤ 1
 *   LB ≤ Σ u_o x_o ≤ UB,  Σ_o d_oi x_o ≤ Σ_a s_ai y_a  (∀ i),
 *   x_o ≤ Σ_{a ∋ i} y_a  (∀ o, ∀ i ∈ o)   — cobertura: aperta a relaxação
 * </pre>
 * Corredores com {@code y} fracionário alto são os que a relaxação "quer" visitar. Eles são usados como
 * candidatos da LNS, no lugar (ou além) da ordenação pela demanda residual, que não enxerga corredores
 * com pouca oferta útil mas que completam bem a onda. Resolvido com GLOP (simplex do OR-Tools).
 */
public final class LpRanker {
    private final Instance in;

    public LpRanker(Instance in) {
        this.in = in;
        Loader.loadNativeLibraries();
    }

    /** Corredores fora de {@code best}, do maior para o menor y da relaxação (só os com y &gt; 1e-6). */
    public int[] rank(Wave best) {
        MPSolver lp = MPSolver.createSolver("GLOP");
        int nv = in.validOrders.length;
        MPVariable[] x = new MPVariable[nv];
        MPVariable[] y = new MPVariable[in.nAisles];
        for (int j = 0; j < nv; j++) x[j] = lp.makeNumVar(0, 1, "x" + j);
        for (int a = 0; a < in.nAisles; a++) y[a] = lp.makeNumVar(0, 1, "y" + a);

        MPConstraint size = lp.makeConstraint(in.lb, in.ub, "size");
        for (int j = 0; j < nv; j++) size.setCoefficient(x[j], in.orderUnits[in.validOrders[j]]);
        MPConstraint one = lp.makeConstraint(1, MPSolver.infinity(), "one");
        for (int a = 0; a < in.nAisles; a++) one.setCoefficient(y[a], 1);

        // estoque por item
        MPConstraint[] item = new MPConstraint[in.nItems];
        for (int j = 0; j < nv; j++) {
            int o = in.validOrders[j];
            for (int k = 0; k < in.orderItem[o].length; k++) {
                int i = in.orderItem[o][k];
                if (item[i] == null) item[i] = lp.makeConstraint(-MPSolver.infinity(), 0, "i" + i);
                item[i].setCoefficient(x[j], in.orderQty[o][k]);
            }
        }
        List<List<Integer>> aislesOfItem = new ArrayList<>(in.nItems);
        for (int i = 0; i < in.nItems; i++) aislesOfItem.add(new ArrayList<>());
        for (int a = 0; a < in.nAisles; a++)
            for (int k = 0; k < in.aisleItem[a].length; k++) {
                int i = in.aisleItem[a][k];
                if (item[i] != null) {
                    item[i].setCoefficient(y[a], -in.aisleQty[a][k]);
                    aislesOfItem.get(i).add(a);
                }
            }
        // cobertura: x_o − Σ_{a ∋ i} y_a ≤ 0
        for (int j = 0; j < nv; j++) {
            int o = in.validOrders[j];
            for (int k = 0; k < in.orderItem[o].length; k++) {
                MPConstraint c = lp.makeConstraint(-MPSolver.infinity(), 0);
                c.setCoefficient(x[j], 1);
                for (int a : aislesOfItem.get(in.orderItem[o][k])) c.setCoefficient(y[a], -1);
            }
        }

        long N = best.units, D = best.aisles.length;
        MPObjective obj = lp.objective();
        for (int j = 0; j < nv; j++) obj.setCoefficient(x[j], (double) D * in.orderUnits[in.validOrders[j]]);
        for (int a = 0; a < in.nAisles; a++) obj.setCoefficient(y[a], -N);
        obj.setMaximization();
        lp.solve();

        boolean[] inBest = new boolean[in.nAisles];
        for (int a : best.aisles) inBest[a] = true;
        double[] val = new double[in.nAisles];
        List<Integer> out = new ArrayList<>();
        for (int a = 0; a < in.nAisles; a++) {
            val[a] = y[a].solutionValue();
            if (!inBest[a] && val[a] > 1e-6) out.add(a);
        }
        lp.delete();
        Integer[] arr = out.toArray(new Integer[0]);
        Arrays.sort(arr, (p, q) -> Double.compare(val[q], val[p]));
        return Arrays.stream(arr).mapToInt(Integer::intValue).toArray();
    }
}
