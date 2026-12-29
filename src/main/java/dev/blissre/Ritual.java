package dev.blissre;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import java.util.*;

/** Repair pedestals: move energy from the server pool into nearby damaged gems. */
public class Ritual {
    private static final class State { int given; int wait; }
    private final BlissPlugin plugin;
    private final Map<Block, State> active = new HashMap<>();

    Ritual(BlissPlugin plugin) { this.plugin = plugin; }

    boolean start(Block b) {
        if (plugin.data.pool <= 0) return false;
        b.setType(Material.BEACON);
        active.put(b, new State());
        Bukkit.broadcast(net.kyori.adventure.text.Component.text("A repair ritual has begun at "
                + b.getX() + ", " + b.getY() + ", " + b.getZ(), net.kyori.adventure.text.format.NamedTextColor.GOLD));
        return true;
    }

    boolean isPedestal(Block b) { return active.containsKey(b); }

    void stop(Block b) { active.remove(b); }

    void cleanup() {
        active.keySet().forEach(b -> b.setType(Material.AIR));
        active.clear();
    }

    void tick() {
        var cfg = plugin.getConfig();
        var it = active.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Block b = entry.getKey();
            State s = entry.getValue();
            if (!b.getChunk().isLoaded()) continue;
            if (b.getType() != Material.BEACON) { it.remove(); continue; }
            b.getWorld().spawnParticle(Particle.END_ROD, b.getLocation().add(0.5, 1.5, 0.5), 20, 0.3, 1, 0.3, 0.02);
            if (++s.wait < cfg.getInt("repair.seconds-per-energy", 3)) continue;
            s.wait = 0;
            int min = cfg.getBoolean("repair.can-repair-broken", true) ? 0 : 1;
            Optional<Player> next = b.getLocation().getNearbyPlayers(cfg.getInt("repair.radius", 5)).stream()
                    .filter(p -> { int e = plugin.data.get(p.getUniqueId()).energy; return e >= min && e < 5; })
                    .min(Comparator.comparingInt(p -> plugin.data.get(p.getUniqueId()).energy));
            if (next.isPresent() && plugin.data.pool > 0) {
                plugin.data.get(next.get().getUniqueId()).energy++;
                plugin.data.pool--;
                s.given++;
                plugin.items.refresh(next.get());
            }
            boolean allPristine = !b.getLocation().getNearbyPlayers(cfg.getInt("repair.radius", 5)).isEmpty()
                    && b.getLocation().getNearbyPlayers(cfg.getInt("repair.radius", 5)).stream()
                    .allMatch(p -> plugin.data.get(p.getUniqueId()).energy >= 5);
            if (s.given >= cfg.getInt("repair.max-energy", 10) || plugin.data.pool <= 0 || allPristine) {
                b.setType(Material.AIR);
                it.remove();
            }
        }
    }
}
