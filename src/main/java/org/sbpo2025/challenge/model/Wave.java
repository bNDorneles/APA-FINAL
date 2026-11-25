package org.sbpo2025.challenge.model;

import org.sbpo2025.challenge.ChallengeSolution;

import java.util.HashSet;
import java.util.Set;

/**
 * Uma onda (solução): pedidos escolhidos + corredores visitados.
 * Objetivo = units / aisles.length.
 */
public final class Wave {
    public final int[] orders;
    public final int[] aisles;
    public final int units;
    public final String origin;

    public Wave(int[] orders, int[] aisles, int units, String origin) {
        this.orders = orders;
        this.aisles = aisles;
        this.units = units;
        this.origin = origin;
    }

    public double ratio() {
        return aisles.length == 0 ? 0.0 : (double) units / aisles.length;
    }

    /** true se this é estritamente melhor que other (comparação exata por produto cruzado). */
    public boolean betterThan(Wave other) {
        if (other == null) return true;
        return (long) units * other.aisles.length > (long) other.units * aisles.length;
    }

    public ChallengeSolution toChallengeSolution() {
        Set<Integer> o = new HashSet<>();
        for (int x : orders) o.add(x);
        Set<Integer> a = new HashSet<>();
        for (int x : aisles) a.add(x);
        return new ChallengeSolution(o, a);
    }

    @Override
    public String toString() {
        return String.format("%.4f (%d un / %d corr, %d pedidos, %s)",
                ratio(), units, aisles.length, orders.length, origin);
    }
}
