package dev.jjk.core;

import java.util.*;

public final class PlayerData {
    public final UUID id;
    public String technique = "";
    public double energy = 100;
    public int xp;
    public boolean chosen;
    public final Map<String, Long> cooldowns = new HashMap<>();
    public final Map<String, Integer> stats = new HashMap<>();

    public PlayerData(UUID id) { this.id = id; }

    public long cooldownLeft(String ability, long now) {
        Long until = cooldowns.get(ability);
        if (until == null) return 0;
        if (until <= now) { cooldowns.remove(ability); return 0; }
        return until - now;
    }

    public void startCooldown(String ability, long now, long ms) { cooldowns.put(ability, now + ms); }

    public boolean spend(double cost) {
        if (cost < 0 || energy < cost) return false;
        energy -= cost;
        return true;
    }

    public void regen(double amount, double max) { energy = Math.max(0, Math.min(max, energy + amount)); }

    public int level(List<Integer> thresholds) {
        int level = 0;
        for (int needed : thresholds) if (xp >= needed) level++;
        return level;
    }

    public int stat(String key) { return stats.getOrDefault(key, 0); }
    public void bump(String key) { stats.merge(key, 1, Integer::sum); }
}
