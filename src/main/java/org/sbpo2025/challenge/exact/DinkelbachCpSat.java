package org.sbpo2025.challenge.exact;

import com.google.ortools.Loader;
import com.google.ortools.sat.BoolVar;
import com.google.ortools.sat.CpModel;
import com.google.ortools.sat.CpSolver;
import com.google.ortools.sat.CpSolverStatus;
import com.google.ortools.sat.LinearExpr;
import com.google.ortools.sat.LinearExprBuilder;
import org.sbpo2025.challenge.model.Instance;
import org.sbpo2025.challenge.model.Wave;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Método de Dinkelbach para o problema fracionário 0-1
 * <pre>
 *   max  N(x)/D(y) = Σ u_o x_o / Σ y_a
 *   s.a. LB ≤ Σ u_o x_o ≤ UB
 *        Σ_o d_oi x_o ≤ Σ_a s_ai y_a     ∀ item i
 *        Σ y_a ≥ 1,  x, y ∈ {0,1}
 * </pre>
 * A cada iteração, com λ = N* / D* (razão da melhor solução conhecida), resolve o subproblema
 * linear inteiro F(λ) = max Σ u x − λ Σ y. Como λ é racional, multiplicamos por D* e o objetivo
 * fica inteiro: max D*·Σ u x − N*·Σ y (adequado ao CP-SAT).
 * <ul>
 *   <li>F(λ) &gt; 0 ⇒ a solução encontrada tem razão maior que λ: atualiza λ e repete;</li>
 *   <li>F(λ) = 0 provado ótimo ⇒ λ é a razão ótima (certificado de otimalidade).</li>
 * </ul>
 * A solução atual entra como <i>hint</i> e a restrição F ≥ 0 impede o solver de devolver algo pior.
 *
 * <p>O modelo pode ser <b>restrito</b> a um subconjunto de corredores permitidos: é assim que o
 * método vira o subproblema exato de uma <i>Large Neighborhood Search</i> (LNS) nas instâncias
 * grandes. Com a restrição, só entram os pedidos que cabem nos corredores permitidos.</p>
 */
public final class DinkelbachCpSat {
    private final Instance in;
    private final int workers;
    /** true se o último solve provou otimalidade (só vale para o modelo sem restrição de corredores). */
    public boolean provedOptimal = false;
    /** true se o último solve provou que não há melhora dentro da vizinhança. */
    public boolean neighborhoodExhausted = false;
    public int iterations = 0;
    /** true se o último solve chegou a obter alguma solução do CP-SAT (status FEASIBLE/OPTIMAL). */
    public boolean solverAnswered = false;
    /**
     * Nível de linearização do CP-SAT (-1 = padrão do solver). O nível 2 adiciona mais cortes da relaxação
     * linear, o que fortalece o limitante e ajuda a fechar provas de otimalidade (usado na certificação).
     */
    public int linearizationLevel = -1;

    public DinkelbachCpSat(Instance in, int workers) {
        this.in = in;
        this.workers = workers;
        Loader.loadNativeLibraries();
    }

    /**
     * @param allowed corredores permitidos (null = todos). Deve conter os corredores de {@code start}.
     */
    public Wave solve(Wave start, boolean[] allowed, long deadlineNanos, boolean log) {
        provedOptimal = false;
        neighborhoodExhausted = false;
        solverAnswered = false;

        // corredores e pedidos que entram no modelo
        int[] aisleIds = allowed == null ? range(in.nAisles) : indices(allowed);
        int[] stock = new int[in.nItems];
        for (int a : aisleIds)
            for (int k = 0; k < in.aisleItem[a].length; k++) stock[in.aisleItem[a][k]] += in.aisleQty[a][k];
        List<Integer> ol = new ArrayList<>();
        for (int o : in.validOrders) {
            boolean ok = true;
            for (int k = 0; ok && k < in.orderItem[o].length; k++)
                if (in.orderQty[o][k] > stock[in.orderItem[o][k]]) ok = false;
            if (ok) ol.add(o);
        }
        int[] orderIds = ol.stream().mapToInt(Integer::intValue).toArray();

        Wave best = start;
        while (System.nanoTime() < deadlineNanos) {
            double remaining = (deadlineNanos - System.nanoTime()) / 1e9;
            if (remaining < 0.5) break;
            iterations++;
            long N = best.units, D = best.aisles.length;
            Model m = build(orderIds, aisleIds, N, D, best);

            CpSolver solver = new CpSolver();
            solver.getParameters().setMaxTimeInSeconds(remaining);
            solver.getParameters().setNumWorkers(workers);
            if (linearizationLevel >= 0) solver.getParameters().setLinearizationLevel(linearizationLevel);
            // vigia: garante a parada no prazo mesmo se o CP-SAT demorar a checar o limite de tempo
            java.util.concurrent.ScheduledExecutorService wd =
                    java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                        Thread t = new Thread(r, "cpsat-watchdog");
                        t.setDaemon(true);
                        return t;
                    });
            wd.schedule(solver::stopSearch, (long) (remaining * 1000) + 200, java.util.concurrent.TimeUnit.MILLISECONDS);
            CpSolverStatus st;
            try {
                st = solver.solve(m.model);
            } finally {
                wd.shutdownNow();
            }
            if (st != CpSolverStatus.OPTIMAL && st != CpSolverStatus.FEASIBLE) break;
            solverAnswered = true;

            long f = Math.round(solver.objectiveValue());
            if (log) System.out.printf("  Dinkelbach it%d: |O|=%d |A|=%d lambda=%.4f F=%d %s bound=%.0f%n",
                    iterations, orderIds.length, aisleIds.length, (double) N / D, f, st, solver.bestObjectiveBound());
            if (f <= 0) {
                if (st == CpSolverStatus.OPTIMAL) {
                    neighborhoodExhausted = true;
                    provedOptimal = allowed == null;
                }
                break;
            }
            List<Integer> os = new ArrayList<>();
            int tot = 0;
            for (int j = 0; j < orderIds.length; j++)
                if (solver.booleanValue(m.x[j])) { os.add(orderIds[j]); tot += in.orderUnits[orderIds[j]]; }
            List<Integer> as = new ArrayList<>();
            for (int j = 0; j < aisleIds.length; j++) if (solver.booleanValue(m.y[j])) as.add(aisleIds[j]);
            Wave w = new Wave(os.stream().mapToInt(Integer::intValue).toArray(),
                    as.stream().mapToInt(Integer::intValue).toArray(), tot,
                    allowed == null ? "Dinkelbach/CP-SAT" : "LNS/CP-SAT");
            if (!w.betterThan(best)) break;
            best = w;
        }
        return best;
    }

    private static final class Model {
        CpModel model;
        BoolVar[] x, y;
    }

    private Model build(int[] orderIds, int[] aisleIds, long N, long D, Wave hint) {
        Model m = new Model();
        CpModel model = new CpModel();
        m.model = model;
        int no = orderIds.length, na = aisleIds.length;
        m.x = new BoolVar[no];
        m.y = new BoolVar[na];
        long[] u = new long[no];
        for (int j = 0; j < no; j++) {
            m.x[j] = model.newBoolVar("x" + orderIds[j]);
            u[j] = in.orderUnits[orderIds[j]];
        }
        for (int j = 0; j < na; j++) m.y[j] = model.newBoolVar("y" + aisleIds[j]);

        model.addLinearConstraint(LinearExpr.weightedSum(m.x, u), in.lb, in.ub);
        model.addGreaterOrEqual(LinearExpr.sum(m.y), 1);

        // estoque por item: Σ d_oi x_o − Σ s_ai y_a ≤ 0  (só itens demandados por algum pedido do modelo)
        LinearExprBuilder[] rows = new LinearExprBuilder[in.nItems];
        for (int j = 0; j < no; j++) {
            int o = orderIds[j];
            for (int k = 0; k < in.orderItem[o].length; k++) {
                int i = in.orderItem[o][k];
                if (rows[i] == null) rows[i] = LinearExpr.newBuilder();
                rows[i].addTerm(m.x[j], in.orderQty[o][k]);
            }
        }
        for (int j = 0; j < na; j++) {
            int a = aisleIds[j];
            for (int k = 0; k < in.aisleItem[a].length; k++) {
                int i = in.aisleItem[a][k];
                if (rows[i] != null) rows[i].addTerm(m.y[j], -in.aisleQty[a][k]);
            }
        }
        for (LinearExprBuilder r : rows) if (r != null) model.addLessOrEqual(r, 0);

        // objetivo de Dinkelbach em inteiros: D·Σu x − N·Σy, e F ≥ 0 (nunca pior que a atual)
        long[] cu = new long[no];
        for (int j = 0; j < no; j++) cu[j] = D * u[j];
        long[] ca = new long[na];
        Arrays.fill(ca, -N);
        LinearExprBuilder obj = LinearExpr.newBuilder();
        obj.addWeightedSum(m.x, cu);
        obj.addWeightedSum(m.y, ca);
        LinearExpr objExpr = obj.build();
        model.addGreaterOrEqual(objExpr, 0);
        model.maximize(objExpr);

        // warm start: solução atual (F = 0)
        boolean[] xo = new boolean[in.nOrders];
        for (int o : hint.orders) xo[o] = true;
        boolean[] ya = new boolean[in.nAisles];
        for (int a : hint.aisles) ya[a] = true;
        for (int j = 0; j < no; j++) model.addHint(m.x[j], xo[orderIds[j]] ? 1 : 0);
        for (int j = 0; j < na; j++) model.addHint(m.y[j], ya[aisleIds[j]] ? 1 : 0);
        return m;
    }

    private static int[] range(int n) {
        int[] r = new int[n];
        for (int i = 0; i < n; i++) r[i] = i;
        return r;
    }

    private static int[] indices(boolean[] mask) {
        int c = 0;
        for (boolean b : mask) if (b) c++;
        int[] r = new int[c];
        c = 0;
        for (int i = 0; i < mask.length; i++) if (mask[i]) r[c++] = i;
        return r;
    }
}
