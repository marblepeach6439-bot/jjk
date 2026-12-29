package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.game.Fx;
import org.bukkit.*;
import org.bukkit.potion.*;

public final class BloodManipulation extends Technique {
    public BloodManipulation(JJKPlugin plugin) {
        super(plugin);
        add("piercing", "Piercing Blood", "Very fast beam after a short charge. Costs a little health.", p -> {
            if (!payHealth(p, v("piercing", "health-cost"))) return false;
            telegraph(p, (int) v("piercing", "windup"), p::getLocation, 1, Color.RED, () ->
                projectile(p, 4, v("piercing", "range"), 0.3, Color.MAROON, (at, hit) -> {
                    if (hit != null) plugin.combat.hit(p, hit, v("piercing", "damage"));
                }));
            return true;
        });
        add("edge", "Blood Edge", "Your next melee hit cuts again.", p -> {
            if (!payHealth(p, v("edge", "health-cost"))) return false;
            plugin.engine.forTicks(p.getUniqueId(), "edge", (int) v("edge", "seconds") * 20, age -> {
                if (age % 5 == 0) Fx.dust(Fx.mid(p), Color.MAROON, 4, 0.3, 1f);
                return true;
            }, () -> {});
            return true;
        });
        add("scale", "Flowing Red Scale", "Temporary speed and strength, followed by hunger.", p -> {
            if (!payHealth(p, v("scale", "health-cost"))) return false;
            int ticks = (int) v("scale", "seconds") * 20;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, ticks, 0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, ticks, 1));
            Fx.dust(Fx.mid(p), Color.RED, 30, 0.6, 1.3f);
            Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f);
            return true;
        });
        add("supernova", "Supernova", "Ultimate: an orb that bursts on impact.", p -> {
            if (!payHealth(p, v("supernova", "health-cost"))) return false;
            double radius = v("supernova", "radius");
            telegraph(p, (int) v("supernova", "windup"), p::getLocation, 2, Color.MAROON, () ->
                projectile(p, 1.4, v("supernova", "range"), 0.8, Color.MAROON, (at, hit) -> {
                    Fx.dust(at, Color.RED, 100, radius / 2, 2f);
                    Fx.sound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.3f);
                    plugin.combat.area(p, at, radius, v("supernova", "damage"));
                }));
            return true;
        });
    }
    public String id() { return "blood"; }
    public String title() { return "Blood Manipulation"; }
    public String passive() { return "Death Painting: immune to poison."; }
    public String weakness() { return "Abilities spend your own health."; }
    public Material icon() { return Material.REDSTONE; }
}
