package dev.jjk.core;

import java.util.*;

/** Caps how much ability damage one victim can take inside a rolling window, from all casters. */
public final class DamageBudget {
    private record Entry(long at, double amount) {}
    private final Map<UUID, Deque<Entry>> taken = new HashMap<>();

    public double remaining(UUID victim, long now, long windowMs, double limit) {
        Deque<Entry> q = taken.get(victim);
        if (q == null) return limit;
        while (!q.isEmpty() && now - q.peekFirst().at >= windowMs) q.pollFirst();
        double sum = 0;
        for (Entry e : q) sum += e.amount;
        return Math.max(0, limit - sum);
    }

    public void record(UUID victim, long now, double amount) {
        taken.computeIfAbsent(victim, k -> new ArrayDeque<>()).add(new Entry(now, amount));
    }

    public void forget(UUID victim) { taken.remove(victim); }
}
