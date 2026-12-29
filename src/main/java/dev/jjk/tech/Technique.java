package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import dev.jjk.game.Fx;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import java.util.*;
import java.util.function.*;

public abstract class Technique {
    public record Ability(String id, String name, String info, Predicate<Player> action) {}

    protected final JJKPlugin plugin;
    private final List<Ability> abilities = new ArrayList<>();

    protected Technique(JJKPlugin plugin) { this.plugin = plugin; }

    public abstract String id();
    public abstract String title();
    public abstract String passive();
    public abstract String weakness();
    public abstract Material icon();
    public List<Ability> abilities() { return abilities; }

    protected void add(String id, String name, String info, Predicate<Player> action) {
        abilities.add(new Ability(id, name, info, action));
    }

    protected double v(String id, String key) { return plugin.ability(id, key); }

    /** First valid enemy under the crosshair, not behind blocks. */
    protected LivingEntity aimed(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), range,
                FluidCollisionMode.NEVER, true, 0.4, e -> plugin.combat.canAffect(p, e));
        return r != null && r.getHitEntity() instanceof LivingEntity l ? l : null;
    }

    protected Location aimPoint(Player p, double range) {
        RayTraceResult r = p.rayTraceBlocks(range);
        Location eye = p.getEyeLocation();
        return r == null ? eye.add(eye.getDirection().multiply(range))
                : r.getHitPosition().toLocation(p.getWorld()).subtract(eye.getDirection().multiply(0.3));
    }

    /** Travelling hitbox. Stops on blocks, the first enemy or max range, then calls impact once. */
    protected void projectile(Player p, double speed, double range, double size, Color color,
                              BiConsumer<Location, LivingEntity> impact) {
        Location at = p.getEyeLocation();
        Vector dir = at.getDirection().normalize();
        double[] travelled = {0};
        plugin.engine.run(p.getUniqueId(), "projectile", false, age -> {
            RayTraceResult r = at.getWorld().rayTrace(at, dir, speed, FluidCollisionMode.NEVER, true, size,
                    e -> plugin.combat.canAffect(p, e));
            if (r != null) {
                Location hit = r.getHitPosition().toLocation(at.getWorld());
                Fx.line(at, hit, color);
                impact.accept(hit.subtract(dir.clone().multiply(0.2)), r.getHitEntity() instanceof LivingEntity l ? l : null);
                return false;
            }
            Location next = at.clone().add(dir.clone().multiply(speed));
            if (!next.getWorld().isChunkLoaded(next.getBlockX() >> 4, next.getBlockZ() >> 4)) return false;
            Fx.line(at, next, color);
            at.add(dir.clone().multiply(speed));
            travelled[0] += speed;
            if (travelled[0] < range) return true;
            impact.accept(at, null);
            return false;
        }, () -> {});
    }

    /** Warning ring and rising sound, then impact. Stop and roots cancel it. */
    protected void telegraph(Player p, int ticks, Supplier<Location> where, double radius, Color color, Runnable impact) {
        plugin.engine.windup(p.getUniqueId(), ticks, age -> {
            if (age % 4 != 1) return;
            Location at = where.get();
            Fx.ring(at, radius, color);
            Fx.dust(p.getEyeLocation().add(p.getEyeLocation().getDirection()), color, 8, 0.2, 1.4f);
            Fx.sound(at, Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f + 1.5f * age / ticks);
        }, impact);
    }

    protected void knock(Player p, LivingEntity target, double power) {
        Vector push = target.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        if (push.lengthSquared() < 0.01) push = p.getLocation().getDirection().setY(0);
        if (push.lengthSquared() < 0.01) return;
        target.setVelocity(push.normalize().multiply(power).setY(0.4));
    }

    protected void pull(LivingEntity target, Location to, double power) {
        Vector v = to.toVector().subtract(target.getLocation().toVector());
        if (v.lengthSquared() > 0.25) target.setVelocity(v.normalize().multiply(power).setY(0.3));
    }

    protected boolean payHealth(Player p, double amount) {
        if (p.getHealth() <= amount + 1) return false;
        p.setHealth(p.getHealth() - amount);
        return true;
    }
}
