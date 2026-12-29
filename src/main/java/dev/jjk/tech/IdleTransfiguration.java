package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.domain.DomainType;
import dev.jjk.game.Fx;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.potion.*;

public final class IdleTransfiguration extends Technique {
    public IdleTransfiguration(JJKPlugin plugin) {
        super(plugin);
        add("soultouch", "Soul Touch", "Quick touch-range strike.", p -> strike(p, "soultouch"));
        add("distortion", "Body Distortion", "Sneaking: armoured form. Standing: clawed form. Both slow or expose you.", p -> {
            int ticks = (int) v("distortion", "seconds") * 20;
            boolean guard = p.isSneaking();
            p.addPotionEffect(new PotionEffect(guard ? PotionEffectType.RESISTANCE : PotionEffectType.STRENGTH, ticks, 0));
            p.addPotionEffect(new PotionEffect(guard ? PotionEffectType.SLOWNESS : PotionEffectType.HUNGER, ticks, 0));
            Fx.dust(Fx.mid(p), Color.FUCHSIA, 30, 0.6, 1.6f);
            Fx.sound(p.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 1.4f);
            return true;
        });
        add("manipulation", "Soul Manipulation", "Charged touch that wounds the soul. Back away during the warning.", p -> {
            telegraph(p, (int) v("manipulation", "windup"), p::getLocation, v("manipulation", "range") / 4, Color.FUCHSIA,
                    () -> strike(p, "manipulation"));
            return true;
        });
        add("perfection", "Self-Embodiment of Perfection", "Domain: your hands reach everyone inside.",
                p -> plugin.domains.open(p, DomainType.PERFECTION));
    }
    private boolean strike(Player p, String id) {
        LivingEntity t = aimed(p, v(id, "range"));
        if (t == null) return false;
        Fx.burst(Fx.mid(t), Particle.SOUL, 15, 0.4);
        Fx.sound(t.getLocation(), Sound.PARTICLE_SOUL_ESCAPE, 1f);
        plugin.combat.hit(p, t, v(id, "damage"));
        return true;
    }
    public String id() { return "transfiguration"; }
    public String title() { return "Idle Transfiguration"; }
    public String passive() { return "Stable Soul: roots on you are 30% shorter."; }
    public String weakness() { return "Must get within touch range."; }
    public Material icon() { return Material.ROTTEN_FLESH; }
}
