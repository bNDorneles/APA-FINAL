package org.sbpo2025.challenge.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Representação compacta (vetores esparsos) de uma instância do Wave Order Picking.
 *
 * <p>Os mapas do framework oficial são convertidos uma única vez para vetores primitivos,
 * o que torna as heurísticas várias vezes mais rápidas (sem boxing nem hashing).
 * Construção: O(Σ|pedido| + Σ|corredor|).</p>
 */
public final class Instance {
    public final int nOrders, nItems, nAisles, lb, ub;

    /** orderItem[o][k] = k-ésimo item do pedido o; orderQty[o][k] = quantidade. */
    public final int[][] orderItem, orderQty;
    /** u_o: total de unidades do pedido o. */
    public final int[] orderUnits;

    public final int[][] aisleItem, aisleQty;
    /** Total de unidades armazenadas no corredor. */
    public final int[] aisleUnits;

    /** Estoque total de cada item somando todos os corredores. */
    public final int[] totalStock;
    /** Demanda total de cada item somando todos os pedidos válidos. */
    public final int[] totalDemand;

    /** Pedido pode participar de alguma onda (u_o ≤ UB e cada item cabe no estoque total). */
    public final boolean[] orderValid;
    /** Lista dos pedidos válidos. */
    public final int[] validOrders;

    public Instance(List<Map<Integer, Integer>> orders, List<Map<Integer, Integer>> aisles,
                    int nItems, int lb, int ub) {
        this.nOrders = orders.size();
        this.nAisles = aisles.size();
        this.nItems = nItems;
        this.lb = lb;
        this.ub = ub;

        orderItem = new int[nOrders][];
        orderQty = new int[nOrders][];
        orderUnits = new int[nOrders];
        fill(orders, orderItem, orderQty, orderUnits);

        aisleItem = new int[nAisles][];
        aisleQty = new int[nAisles][];
        aisleUnits = new int[nAisles];
        fill(aisles, aisleItem, aisleQty, aisleUnits);

        totalStock = new int[nItems];
        for (int a = 0; a < nAisles; a++)
            for (int k = 0; k < aisleItem[a].length; k++)
                totalStock[aisleItem[a][k]] += aisleQty[a][k];

        // Pré-processamento: descarta pedidos que nunca podem ser atendidos.
        orderValid = new boolean[nOrders];
        totalDemand = new int[nItems];
        List<Integer> valid = new ArrayList<>();
        for (int o = 0; o < nOrders; o++) {
            boolean ok = orderUnits[o] <= ub && orderUnits[o] > 0;
            for (int k = 0; ok && k < orderItem[o].length; k++)
                if (orderQty[o][k] > totalStock[orderItem[o][k]]) ok = false;
            orderValid[o] = ok;
            if (ok) {
                valid.add(o);
                for (int k = 0; k < orderItem[o].length; k++)
                    totalDemand[orderItem[o][k]] += orderQty[o][k];
            }
        }
        validOrders = valid.stream().mapToInt(Integer::intValue).toArray();
    }

    private static void fill(List<Map<Integer, Integer>> src, int[][] items, int[][] qtys, int[] units) {
        for (int j = 0; j < src.size(); j++) {
            Map<Integer, Integer> m = src.get(j);
            items[j] = new int[m.size()];
            qtys[j] = new int[m.size()];
            int k = 0, sum = 0;
            for (Map.Entry<Integer, Integer> e : m.entrySet()) {
                items[j][k] = e.getKey();
                qtys[j][k] = e.getValue();
                sum += e.getValue();
                k++;
            }
            units[j] = sum;
        }
    }
}
