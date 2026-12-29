package dev.jjk.core;

import java.util.*;

/** Black Flash: two charged hits on the same target, the second inside a narrow window. */
public final class FlashRhythm {
    private record Hit(UUID target, long tick) {}
    private final Map<UUID, Hit> last = new HashMap<>();
    private final Map<UUID, Long> lockedUntil = new HashMap<>();

    public boolean hit(UUID attacker, UUID target, long tick, float charge,
                       int minGap, int maxGap, int lockTicks) {
        if (charge < 0.95f) { last.remove(attacker); return false; }
        Hit previous = last.put(attacker, new Hit(target, tick));
        if (previous == null || !previous.target.equals(target)) return false;
        long gap = tick - previous.tick;
        if (gap < minGap || gap > maxGap) return false;
        if (tick < lockedUntil.getOrDefault(attacker, 0L)) return false;
        lockedUntil.put(attacker, tick + lockTicks);
        last.remove(attacker);
        return true;
    }

    public void forget(UUID attacker) { last.remove(attacker); }
}
