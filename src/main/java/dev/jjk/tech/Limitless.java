package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.domain.DomainType;
import dev.jjk.game.Fx;
import org.bukkit.*;

public final class Limitless extends Technique {
    public Limitless(JJKPlugin plugin) {
        super(plugin);
        add("infinity", "Infinity", "Absorbs a limited amount of damage. Axes and domains break through; attacking drops it.",
                p -> { plugin.abilities.raiseInfinity(p); Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.8f); return true; });
        add("blue", "Blue", "After a short warning, pulls enemies to a point.", p -> {
            Location to = aimPoint(p, v("blue", "range"));
            telegraph(p, (int) v("blue", "windup"), () -> to, v("blue", "radius"), Color.BLUE, () -> {
                Fx.dust(to, Color.BLUE, 60, 0.8, 2f);
                plugin.combat.around(p, to, v("blue", "radius")).forEach(t -> {
                    pull(t, to, 1.0);
                    plugin.combat.hit(p, t, v("blue", "damage"));
                });
            });
            return true;
        });
        add("red", "Red", "Charged blast with heavy knockback.", p -> {
            telegraph(p, (int) v("red", "windup"), p::getLocation, 1.5, Color.RED, () ->
                projectile(p, 1.8, v("red", "range"), 0.6, Color.RED, (at, hit) -> {
                    Fx.burst(at, Particle.EXPLOSION, 3, 0.5);
                    plugin.combat.around(p, at, 2.5).forEach(t -> {
                        plugin.combat.hit(p, t, v("red", "damage"));
                        knock(p, t, v("red", "knockback"));
                    });
                }));
            return true;
        });
        add("purple", "Hollow Purple", "Two-second charge, then a slow, huge sphere. Sidestep it or interrupt.", p -> {
            Fx.sound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.5f);
            telegraph(p, (int) v("purple", "windup"), p::getLocation, 3, Color.PURPLE, () ->
                projectile(p, 1.2, v("purple", "range"), v("purple", "radius"), Color.PURPLE, (at, hit) -> {
                    Fx.dust(at, Color.PURPLE, 80, 1.5, 3f);
                    Fx.burst(at, Particle.EXPLOSION_EMITTER, 1, 0);
                    plugin.combat.area(p, at, v("purple", "radius") + 1, v("purple", "damage"));
                }));
            return true;
        });
        add("void", "Unlimited Void", "Domain: brief overload, then dimmed senses and energy drain.",
                p -> plugin.domains.open(p, DomainType.VOID));
    }
    public String id() { return "limitless"; }
    public String title() { return "Limitless"; }
    public String passive() { return "Six Eyes: abilities cost 15% less."; }
    public String weakness() { return "Axes break Infinity; big attacks are slow and visible."; }
    public Material icon() { return Material.ENDER_EYE; }
}
