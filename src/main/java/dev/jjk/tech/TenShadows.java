package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.domain.DomainType;
import dev.jjk.game.Fx;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;

public final class TenShadows extends Technique {
    public TenShadows(JJKPlugin plugin) {
        super(plugin);
        add("dogs", "Divine Dogs", "Two hunting shikigami. They can be killed.", p -> {
            if (plugin.summons.has(p.getUniqueId(), "Divine Dog")) return false;
            dogs(p);
            return true;
        });
        add("nue", "Nue", "Flying shikigami that strikes with lightning. Break line of sight or shoot it.", p -> {
            if (plugin.summons.has(p.getUniqueId(), "Nue")) return false;
            plugin.summons.spawn(p, "Nue", Phantom.class, p.getLocation().add(0, 3, 0), 16,
                    v("nue", "damage"), (int) v("nue", "seconds"), aimed(p, v("nue", "range")));
            return true;
        });
        add("toad", "Toad", "Tongue pulls one enemy to you.", p -> {
            LivingEntity t = aimed(p, v("toad", "range"));
            if (t == null) return false;
            Fx.line(p.getEyeLocation(), Fx.mid(t), Color.OLIVE);
            Fx.sound(t.getLocation(), Sound.ENTITY_FROG_TONGUE, 0.8f);
            pull(t, p.getLocation(), 1.3);
            plugin.combat.hit(p, t, v("toad", "damage"));
            return true;
        });
        add("elephant", "Max Elephant", "Drops a torrent of water on a marked area.", p -> {
            Location at = aimPoint(p, v("elephant", "range"));
            telegraph(p, (int) v("elephant", "windup"), () -> at, v("elephant", "radius"), Color.TEAL, () -> {
                Fx.burst(at.clone().add(0, 3, 0), Particle.FALLING_WATER, 150, 1.8);
                Fx.burst(at, Particle.SPLASH, 100, 2);
                Fx.sound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.6f);
                plugin.combat.around(p, at, v("elephant", "radius")).forEach(t -> {
                    plugin.combat.hit(p, t, v("elephant", "damage"));
                    knock(p, t, 0.8);
                });
            });
            return true;
        });
        add("mahoraga", "Mahoraga", "Only at half health or less. Adapts to repeated damage; you cannot cast while it lives.", p -> {
            var max = p.getAttribute(Attribute.MAX_HEALTH);
            if (max == null || p.getHealth() > v("mahoraga", "max-caster-health")) return false;
            plugin.summons.spawn(p, "Mahoraga", IronGolem.class, p.getLocation(), v("mahoraga", "health"),
                    v("mahoraga", "damage"), (int) v("mahoraga", "seconds"), aimed(p, v("mahoraga", "range")));
            Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, 0.7f);
            return true;
        });
        add("garden", "Chimera Shadow Garden", "Domain: shadows slow and grip enemies and feed your energy.",
                p -> plugin.domains.open(p, DomainType.GARDEN));
    }
    public void dogs(Player p) {
        for (int i = -1; i <= 1; i += 2)
            plugin.summons.spawn(p, "Divine Dog", Wolf.class, p.getLocation().add(i, 0, 0), v("dogs", "health"),
                    v("dogs", "damage"), (int) v("dogs", "seconds"), aimed(p, v("dogs", "range")));
    }
    public String id() { return "shadows"; }
    public String title() { return "Ten Shadows"; }
    public String passive() { return "Shadow Cushion: no fall damage."; }
    public String weakness() { return "Power sits in summons that can be killed or kited."; }
    public Material icon() { return Material.BONE; }
}
