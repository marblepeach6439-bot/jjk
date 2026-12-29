package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.game.Fx;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;

public final class ProjectionSorcery extends Technique {
    public ProjectionSorcery(JJKPlugin plugin) {
        super(plugin);
        add("dash", "24 FPS", "Burst of speed along the ground.", p -> {
            Vector dir = p.getLocation().getDirection().setY(0);
            if (dir.lengthSquared() < 0.01) return false;
            p.setVelocity(dir.normalize().multiply(v("dash", "power")).setY(0.25));
            trail(p, 10);
            return true;
        });
        add("frametrap", "Frame Trap", "Mark an enemy; if they are still close when it lands, they freeze.", p -> {
            LivingEntity t = aimed(p, v("frametrap", "range"));
            if (t == null) return false;
            telegraph(p, (int) v("frametrap", "windup"), t::getLocation, 1, Color.SILVER, () -> {
                if (!p.hasLineOfSight(t) || p.getLocation().distance(t.getLocation()) > v("frametrap", "range")) return;
                if (plugin.control.root(p, t, (long) v("frametrap", "ms"), false)) {
                    Fx.sound(t.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.6f);
                    plugin.combat.hit(p, t, v("frametrap", "damage"));
                }
            });
            return true;
        });
        add("framerush", "Frame Rush", "Follow a fixed path: three short steps, striking anyone passed.", p -> {
            Vector dir = p.getLocation().getDirection().setY(0);
            if (dir.lengthSquared() < 0.01) return false;
            Vector step = dir.normalize().multiply(0.9).setY(0.1);
            var struck = new java.util.HashSet<java.util.UUID>();
            plugin.engine.forTicks(p.getUniqueId(), "rush", 12, age -> {
                if (plugin.control.blocked(p)) return false;
                p.setVelocity(step);
                Fx.ring(p.getLocation(), 0.8, Color.WHITE);
                plugin.combat.around(p, Fx.mid(p), 2).forEach(t -> {
                    if (struck.add(t.getUniqueId())) plugin.combat.hit(p, t, v("framerush", "damage"));
                });
                return true;
            }, () -> {});
            return true;
        });
        add("overdrive", "Overdrive", "Ultimate: great speed, but taking a root ends it.", p -> {
            int ticks = (int) v("overdrive", "seconds") * 20;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 2));
            p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, ticks, 1));
            plugin.engine.forTicks(p.getUniqueId(), "overdrive", ticks, age -> {
                if (age % 4 == 0) Fx.dust(Fx.mid(p), Color.SILVER, 6, 0.3, 1f);
                return !plugin.control.blocked(p);
            }, () -> { p.removePotionEffect(PotionEffectType.SPEED); p.removePotionEffect(PotionEffectType.HASTE); });
            Fx.sound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1.5f);
            return true;
        });
    }
    private void trail(Player p, int ticks) {
        plugin.engine.forTicks(p.getUniqueId(), "trail", ticks, age -> {
            Fx.dust(Fx.mid(p), Color.SILVER, 5, 0.2, 1.2f);
            return true;
        }, () -> {});
    }
    public String id() { return "projection"; }
    public String title() { return "Projection Sorcery"; }
    public String passive() { return "Frame Sense: speed while sprinting."; }
    public String weakness() { return "Committed, predictable paths and modest damage."; }
    public Material icon() { return Material.CLOCK; }
}
