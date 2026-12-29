package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.domain.DomainType;
import dev.jjk.game.Fx;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;

public final class Shrine extends Technique {
    public Shrine(JJKPlugin plugin) {
        super(plugin);
        add("dismantle", "Dismantle", "Fast ranged slash after a brief tell.", p -> {
            telegraph(p, (int) v("dismantle", "windup"), p::getLocation, 1, Color.SILVER, () ->
                projectile(p, 2.5, v("dismantle", "range"), 0.5, Color.SILVER, (at, hit) -> {
                    if (hit == null) return;
                    Fx.burst(Fx.mid(hit), Particle.SWEEP_ATTACK, 3, 0.4);
                    plugin.combat.hit(p, hit, finisher(hit, v("dismantle", "damage")));
                }));
            return true;
        });
        add("cleave", "Cleave", "Touch-range cut that grows with missing health, up to a hard limit.", p -> {
            LivingEntity t = aimed(p, v("cleave", "range"));
            if (t == null) return false;
            var max = t.getAttribute(Attribute.MAX_HEALTH);
            double missing = max == null ? 0 : Math.max(0, 1 - t.getHealth() / max.getValue());
            Fx.burst(Fx.mid(t), Particle.SWEEP_ATTACK, 6, 0.5);
            Fx.sound(t.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.6f);
            plugin.combat.hit(p, t, finisher(t, v("cleave", "damage") + missing * v("cleave", "missing-health-bonus")));
            return true;
        });
        add("furnace", "Furnace", "Marks a zone, then detonates it. Run out of the ring.", p -> {
            Location at = aimPoint(p, v("furnace", "range"));
            telegraph(p, (int) v("furnace", "windup"), () -> at, v("furnace", "radius"), Color.ORANGE, () -> {
                Fx.burst(at, Particle.FLAME, 80, v("furnace", "radius") / 2);
                Fx.burst(at, Particle.EXPLOSION_EMITTER, 1, 0);
                Fx.sound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.7f);
                plugin.combat.area(p, at, v("furnace", "radius"), v("furnace", "damage"));
            });
            return true;
        });
        add("shrine", "Malevolent Shrine", "Open domain: steady sure-hit slashes. You can simply walk out.",
                p -> plugin.domains.open(p, DomainType.SHRINE));
    }
    private double finisher(LivingEntity t, double damage) {
        var max = t.getAttribute(Attribute.MAX_HEALTH);
        return max != null && t.getHealth() < max.getValue() * 0.35 ? damage * plugin.num("passives.finisher-multiplier") : damage;
    }
    public String id() { return "shrine"; }
    public String title() { return "Shrine"; }
    public String passive() { return "Butcher: slashes hit 10% harder under 35% health."; }
    public String weakness() { return "No mobility and no defence."; }
    public Material icon() { return Material.NETHERITE_SWORD; }
}
