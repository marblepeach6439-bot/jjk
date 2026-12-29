package dev.blissre;

import java.util.*;

public class PlayerData {
    Gem gem;
    int tier = 1;
    int energy;
    boolean autoSmelt = true;
    boolean disabled;
    final Set<UUID> trusted = new HashSet<>();
    final Map<Integer, Long> cooldowns = new HashMap<>(); // ability slot -> ready time (ms)
    org.bukkit.inventory.ItemStack[] pockets = new org.bukkit.inventory.ItemStack[9];

    String stage() {
        return switch (energy) {
            case 0 -> "Broken";
            case 1 -> "Ruined";
            case 2 -> "Shattered";
            case 3 -> "Cracked";
            case 4 -> "Scratched";
            case 5 -> "Pristine";
            default -> "Pristine +" + (energy - 5);
        };
    }
}
