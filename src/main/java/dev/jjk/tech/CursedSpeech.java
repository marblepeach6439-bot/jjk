package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.game.Fx;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.util.Vector;
import java.util.function.Consumer;

public final class CursedSpeech extends Technique {
    public CursedSpeech(JJKPlugin plugin) {
        super(plugin);
        add("dontmove", "Don't Move", "Briefly roots enemies in front of you.", p -> speak(p, "dontmove",
                t -> plugin.control.root(p, t, (long) v("dontmove", "ms"), false)));
        add("blast", "Blast Away", "Knocks back a cone of enemies.", p -> speak(p, "blast", t -> {
            plugin.combat.hit(p, t, v("blast", "damage"));
            knock(p, t, v("blast", "knockback"));
        }));
        add("sleep", "Sleep", "Delayed root that any damage ends.", p -> {
            LivingEntity t = aimed(p, v("sleep", "range"));
            if (t == null || !payHealth(p, v("sleep", "recoil"))) return false;
            telegraph(p, (int) v("sleep", "windup"), t::getLocation, 1.2, Color.NAVY, () -> {
                if (p.hasLineOfSight(t) && p.getLocation().distance(t.getLocation()) <= v("sleep", "range") + 2)
                    plugin.control.root(p, t, (long) v("sleep", "ms"), true);
            });
            return true;
        });
        add("stop", "Stop", "Interrupts charging attacks and silences one enemy.", p -> {
            LivingEntity t = aimed(p, v("stop", "range"));
            if (t == null || !payHealth(p, v("stop", "recoil"))) return false;
            Fx.line(p.getEyeLocation(), Fx.mid(t), Color.WHITE);
            Fx.sound(p.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 0.5f);
            plugin.control.silence(t, (long) v("stop", "silence-ms"));
            return true;
        });
        add("crush", "Get Crushed", "Ultimate: a warned zone is slammed down. Heavy throat recoil.", p -> {
            Location at = aimPoint(p, v("crush", "range"));
            if (!payHealth(p, v("crush", "recoil"))) return false;
            telegraph(p, (int) v("crush", "windup"), () -> at, v("crush", "radius"), Color.BLACK, () -> {
                Fx.burst(at, Particle.EXPLOSION, 12, 2);
                Fx.sound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8f);
                plugin.combat.around(p, at, v("crush", "radius")).forEach(t -> {
                    plugin.combat.hit(p, t, v("crush", "damage"));
                    t.setVelocity(new Vector(0, -1, 0));
                });
            });
            return true;
        });
    }
    private boolean speak(Player p, String id, Consumer<LivingEntity> effect) {
        Vector look = p.getEyeLocation().getDirection();
        var targets = plugin.combat.around(p, p.getLocation(), v(id, "range")).stream()
                .filter(t -> p.hasLineOfSight(t)
                        && Fx.mid(t).toVector().subtract(p.getEyeLocation().toVector()).normalize().dot(look) > 0.7)
                .toList();
        if (targets.isEmpty() || !payHealth(p, v(id, "recoil"))) return false;
        Fx.burst(p.getEyeLocation().add(look), Particle.ENCHANT, 40, 0.5);
        Fx.sound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 0.7f);
        targets.forEach(effect);
        return true;
    }
    public String id() { return "speech"; }
    public String title() { return "Cursed Speech"; }
    public String passive() { return "Throat Care: 50% faster energy regen while sneaking."; }
    public String weakness() { return "Every command hurts your own throat; low damage."; }
    public Material icon() { return Material.GOAT_HORN; }
}
