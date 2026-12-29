package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.game.Fx;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.potion.*;
import java.util.*;

public final class BoogieWoogie extends Technique {
    private final Map<UUID, Location> markers = new HashMap<>();

    public BoogieWoogie(JJKPlugin plugin) {
        super(plugin);
        add("swap", "Boogie Woogie", "Swap places with what you look at. Cannot be used to run from a fight.", p -> {
            LivingEntity t = aimed(p, v("swap", "range"));
            return t != null && swap(p, t);
        });
        add("feint", "Feint Clap", "The clap and flash, but no swap.", p -> { clap(p.getLocation()); return true; });
        add("marker", "Cursed Marker", "Leave a mark; cast again to return to it. Cooldown applies to each use.", p -> {
            Location mark = markers.remove(p.getUniqueId());
            if (mark != null && plugin.engine.has(p.getUniqueId(), "marker")) {
                plugin.engine.stop(p.getUniqueId(), "marker");
                if (!mark.getWorld().equals(p.getWorld()) || mark.distance(p.getLocation()) > v("marker", "range")
                        || escaping(p, mark, null)) return false;
                clap(p.getLocation());
                return p.teleport(mark);
            }
            Location here = p.getLocation();
            markers.put(p.getUniqueId(), here);
            plugin.engine.forTicks(p.getUniqueId(), "marker", (int) v("marker", "seconds") * 20, age -> {
                if (age % 8 == 0) Fx.ring(here, 0.7, Color.YELLOW);
                return true;
            }, () -> {});
            // The return trip must be castable, so placing the mark only starts a one second cooldown.
            plugin.engine.windup(p.getUniqueId(), 1, a -> {}, () ->
                    plugin.data.get(p.getUniqueId()).startCooldown("marker", System.currentTimeMillis(), 1000));
            return true;
        });
        add("rhythm", "Unbroken Rhythm", "Ultimate: every few beats you swap with a random enemy and strike.", p -> {
            if (plugin.combat.around(p, p.getLocation(), v("rhythm", "range")).isEmpty()) return false;
            plugin.engine.forTicks(p.getUniqueId(), "rhythm", (int) v("rhythm", "seconds") * 20, age -> {
                if (age % 30 != 0 || plugin.control.blocked(p)) return true;
                var near = plugin.combat.around(p, p.getLocation(), v("rhythm", "range"));
                if (near.isEmpty()) return true;
                LivingEntity t = near.get((int) (Math.random() * near.size()));
                if (swap(p, t)) plugin.combat.hit(p, t, v("rhythm", "damage"));
                return true;
            }, () -> {});
            return true;
        });
    }
    /** While combat tagged you may not move to a spot much farther from every enemy. */
    private boolean escaping(Player p, Location to, LivingEntity swapped) {
        if (!plugin.combat.inCombat(p)) return false;
        var enemies = plugin.combat.around(p, p.getLocation(), 24).stream().filter(e -> e instanceof Player).toList();
        if (enemies.isEmpty()) return true;
        double now = enemies.stream().mapToDouble(e -> e.getLocation().distance(p.getLocation())).min().orElse(0);
        double then = enemies.stream().mapToDouble(e -> (e.equals(swapped) ? p.getLocation() : e.getLocation()).distance(to)).min().orElse(0);
        return then > now + 8;
    }
    private boolean swap(Player p, LivingEntity t) {
        Location mine = p.getLocation(), theirs = t.getLocation();
        if (!p.hasLineOfSight(t) || t.isInsideVehicle() || !t.getPassengers().isEmpty()) return false;
        if (escaping(p, theirs, t)) return false;
        Location a = theirs.clone(), b = mine.clone();
        a.setYaw(mine.getYaw()); a.setPitch(mine.getPitch());
        b.setYaw(theirs.getYaw()); b.setPitch(theirs.getPitch());
        if (!p.teleport(a)) return false;
        if (!t.teleport(b)) { p.teleport(mine); return false; }
        clap(a); clap(b);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, plugin.integer("passives.swap-speed-seconds") * 20, 0));
        return true;
    }
    private void clap(Location at) {
        Fx.sound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.7f);
        Fx.burst(at.clone().add(0, 1, 0), Particle.END_ROD, 12, 0.4);
    }
    public String id() { return "boogie"; }
    public String title() { return "Boogie Woogie"; }
    public String passive() { return "Showman: a short burst of speed after swapping."; }
    public String weakness() { return "Almost no direct damage; needs line of sight."; }
    public Material icon() { return Material.ENDER_PEARL; }
}
