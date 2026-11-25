package org.sbpo2025.challenge.heuristic;

import org.sbpo2025.challenge.model.Instance;
import org.sbpo2025.challenge.model.Wave;

import java.util.Arrays;

/**
 * Subproblema "dado o conjunto de corredores, quais pedidos levar?".
 *
 * <p>Com os corredores fixos, cada item i tem capacidade cap[i] = Σ_{a∈A} s_ai e o problema
 * vira uma mochila multidimensional (NP-difícil). Usamos um guloso estilo
 * <i>first-fit decreasing</i>: percorre os pedidos numa ordem de prioridade e aceita cada
 * pedido que ainda cabe (em todos os seus itens e no limite UB).</p>
 *
 * <p>Complexidade de {@link #pack}: O(Σ_{a∈A}|a| + Σ_{o válido}|o|), ou seja, linear no tamanho
 * da entrada — por isso pode ser chamado milhares de vezes na busca local.</p>
 */
public final class Packer {
    private final Instance in;
    private final int[] cap;
    /** Ordem de prioridade dos pedidos válidos. */
    private int[] priority;

    public Packer(Instance in) {
        this.in = in;
        this.cap = new int[in.nItems];
        this.priority = defaultPriority(in);
    }

    /** Prioridade padrão: pedidos maiores primeiro (desempate pelo índice). */
    public static int[] defaultPriority(Instance in) {
        Integer[] p = Arrays.stream(in.validOrders).boxed().toArray(Integer[]::new);
        Arrays.sort(p, (x, y) -> in.orderUnits[y] != in.orderUnits[x]
                ? Integer.compare(in.orderUnits[y], in.orderUnits[x]) : Integer.compare(x, y));
        return Arrays.stream(p).mapToInt(Integer::intValue).toArray();
    }

    public void setPriority(int[] priority) {
        this.priority = priority;
    }

    public int[] getPriority() {
        return priority;
    }

    /** Unidades empacotadas com os corredores dados (sem materializar a lista de pedidos). */
    public int packUnits(int[] aisles, int n) {
        return run(aisles, n, null);
    }

    /** Empacota e devolve a onda completa. */
    public Wave pack(int[] aisles, int n, String origin) {
        int[] chosen = new int[priority.length];
        int units = run(aisles, n, chosen);
        return new Wave(Arrays.copyOf(chosen, lastCount), Arrays.copyOf(aisles, n), units, origin);
    }

    private int lastCount;

    private int run(int[] aisles, int n, int[] chosenOut) {
        for (int j = 0; j < n; j++) {
            int a = aisles[j];
            int[] it = in.aisleItem[a], q = in.aisleQty[a];
            for (int k = 0; k < it.length; k++) cap[it[k]] += q[k];
        }
        int units = 0, cnt = 0, ub = in.ub;
        for (int o : priority) {
            int u = in.orderUnits[o];
            if (units + u > ub) continue;
            int[] it = in.orderItem[o], q = in.orderQty[o];
            boolean fits = true;
            for (int k = 0; k < it.length; k++) {
                if (cap[it[k]] < q[k]) { fits = false; break; }
            }
            if (!fits) continue;
            for (int k = 0; k < it.length; k++) cap[it[k]] -= q[k];
            units += u;
            if (chosenOut != null) chosenOut[cnt] = o;
            cnt++;
            if (units == ub) break;
        }
        // zera somente as posições tocadas (evita O(nItems) por chamada)
        for (int j = 0; j < n; j++) {
            int[] it = in.aisleItem[aisles[j]];
            for (int k = 0; k < it.length; k++) cap[it[k]] = 0;
        }
        lastCount = cnt;
        return units;
    }
}
