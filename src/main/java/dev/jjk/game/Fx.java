package dev.jjk.game;

import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

/** Small, capped particle shapes. */
public final class Fx {
    private Fx() {}

    public static void dust(Location at, Color color, int count, double spread, float size) {
        at.getWorld().spawnParticle(Particle.DUST, at, count, spread, spread, spread, 0, new Particle.DustOptions(color, size));
    }

    public static void burst(Location at, Particle particle, int count, double spread) {
        at.getWorld().spawnParticle(particle, at, count, spread, spread, spread, 0.02);
    }

    public static void ring(Location center, double radius, Color color) {
        int points = (int) Math.min(48, 8 + radius * 4);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            dust(center.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius), color, 1, 0, 1.2f);
        }
    }

    public static void line(Location from, Location to, Color color) {
        Vector step = to.toVector().subtract(from.toVector());
        int points = (int) Math.min(40, Math.max(1, step.length() * 2));
        step.multiply(1.0 / points);
        Location at = from.clone();
        for (int i = 0; i <= points; i++, at.add(step)) dust(at, color, 1, 0, 1f);
    }

    public static void sound(Location at, Sound sound, float pitch) { at.getWorld().playSound(at, sound, 1f, pitch); }

    public static Location mid(LivingEntity e) { return e.getLocation().add(0, e.getHeight() / 2, 0); }
}
