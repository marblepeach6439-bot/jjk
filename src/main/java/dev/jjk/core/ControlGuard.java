package dev.jjk.core;

import java.util.*;

/** Anti stun-lock: after any crowd control ends the victim is immune for a fixed time. */
public final class ControlGuard {
    private final Map<UUID, Long> immuneUntil = new HashMap<>();

    /** Returns the duration actually granted in ms, or 0 if the victim is immune. */
    public long grant(UUID victim, long now, long wantedMs, long maxMs, long immunityMs) {
        if (now < immuneUntil.getOrDefault(victim, 0L)) return 0;
        long granted = Math.max(0, Math.min(wantedMs, maxMs));
        if (granted > 0) immuneUntil.put(victim, now + granted + immunityMs);
        return granted;
    }
}
