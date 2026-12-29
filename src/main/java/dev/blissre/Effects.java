package dev.blissre;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;
import java.util.function.IntConsumer;

/** Visual effects only: particles plus temporary display entities that use the BlissFX pack. */
public class Effects {
    private final BlissPlugin plugin;
    private final Set<Entity> spawned = new HashSet<>();
    private final Random random = new Random();

    Effects(BlissPlugin plugin) { this.plugin = plugin; }

    void cleanup() { spawned.forEach(Entity::remove); spawned.clear(); }

    private void animate(int ticks, IntConsumer frame, Runnable end) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= ticks) { cancel(); if (end != null) end.run(); return; }
                frame.accept(t);
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    private void remove(List<? extends Entity> list) {
        list.forEach(Entity::remove);
        spawned.removeAll(list);
    }

    /** Returns null when models are turned off in the config. */
    private ItemDisplay model(Location at, String name) {
        if (!plugin.getConfig().getBoolean("effects.models", true)) return null;
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey("blissfx", name));
        item.setItemMeta(meta);
        Location flat = at.clone();
        flat.setYaw(0);
        flat.setPitch(0);
        ItemDisplay d = at.getWorld().spawn(flat, ItemDisplay.class, e -> {
            e.setItemStack(item);
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setInterpolationDuration(2);
        });
        spawned.add(d);
        return d;
    }

    private static void shape(ItemDisplay d, float scaleX, float scaleY, Quaternionf rotation, float lift) {
        d.setInterpolationDelay(0);
        d.setTransformation(new Transformation(new Vector3f(0, lift, 0), rotation,
                new Vector3f(scaleX, scaleY, 1), new Quaternionf()));
    }

    private static Quaternionf flat(float spin) {
        return new Quaternionf().rotateY(spin).rotateX((float) (Math.PI / 2));
    }

    private void particle(Particle type, Location at, int count, double spread, double speed) {
        at.getWorld().spawnParticle(type, at, count, spread, spread, spread, speed);
    }

    private void dust(Location at, int rgb, float size) {
        at.getWorld().spawnParticle(Particle.DUST, at, 1, new Particle.DustOptions(Color.fromRGB(rgb), size));
    }

    private static Location around(Location c, double radius, double angle, double y) {
        return c.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    /** A funnel that widens upward. texture is a flat swirl stacked in spinning layers. */
    void tornado(Location base, String texture, int rgb, Particle spark, double height, double radius, int ticks) {
        Location c = base.clone();
        List<ItemDisplay> layers = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            ItemDisplay d = model(c.clone().add(0, height * i / 6 + 0.3, 0), texture);
            if (d != null) layers.add(d);
        }
        animate(ticks, t -> {
            for (int i = 0; i < layers.size(); i++) {
                float size = (float) (radius * (0.5 + i * 0.3));
                shape(layers.get(i), size, size, flat(t * (0.35f - i * 0.03f)), 0);
            }
            for (int arm = 0; arm < 3; arm++) {
                for (double y = 0; y < height; y += 0.6) {
                    double r = radius * (0.2 + y / height);
                    dust(around(c, r, t * 0.4 + y * 1.4 + arm * 2.1, y), rgb, 1.1f);
                }
            }
            particle(spark, c.clone().add(0, height / 2, 0), 6, radius / 2, 0.05);
        }, () -> remove(layers));
    }

    /** A column of fire that shoots up and fades. */
    void firePillar(Location base, float width, float height) {
        Location c = base.clone();
        ItemDisplay a = model(c, "flame"), b = model(c, "flame");
        List<ItemDisplay> both = new ArrayList<>();
        if (a != null && b != null) { both.add(a); both.add(b); }
        c.getWorld().playSound(c, Sound.ITEM_FIRECHARGE_USE, 1.5f, 0.6f);
        animate(24, t -> {
            float grow = Math.min(1f, (t + 2) / 8f);
            float w = width * (t < 16 ? 1 : (24 - t) / 8f);
            float h = height * grow;
            for (int i = 0; i < both.size(); i++)
                shape(both.get(i), w, h, new Quaternionf().rotateY((float) (i * Math.PI / 2)), h / 2);
            for (int i = 0; i < 14; i++) {
                double y = random.nextDouble() * h;
                particle(Particle.FLAME, c.clone().add(0, y, 0), 1, width / 5, 0.03);
            }
            particle(Particle.LAVA, c, 3, width / 4, 0);
        }, () -> remove(both));
    }

    /** Tall crystals that burst from the ground around a point. */
    void crystals(Location base, String texture, int count, float height, double ringRadius) {
        Location c = base.clone();
        List<ItemDisplay> spikes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ItemDisplay d = model(around(c, ringRadius, i * Math.PI * 2 / count, 0), texture);
            if (d != null) spikes.add(d);
        }
        c.getWorld().playSound(c, Sound.BLOCK_AMETHYST_CLUSTER_PLACE, 2f, 0.7f);
        animate(80, t -> {
            float h = height * Math.min(1f, (t + 2) / 10f);
            for (int i = 0; i < spikes.size(); i++) {
                float yaw = (float) (-(i * Math.PI * 2 / spikes.size()) + Math.PI / 2);
                shape(spikes.get(i), h / 3, h, new Quaternionf().rotateY(yaw).rotateX(0.25f), h / 2);
            }
            particle(Particle.SNOWFLAKE, c.clone().add(0, 1, 0), 4, 0.8, 0.01);
        }, () -> {
            particle(Particle.END_ROD, c.clone().add(0, 1, 0), 30, 0.6, 0.15);
            remove(spikes);
        });
    }

    /** A thick beam with shards of light crossing around the impact point. */
    void beam(Location from, Location to) {
        org.bukkit.util.Vector step = to.toVector().subtract(from.toVector());
        double length = step.length();
        if (length < 0.1) return;
        step.normalize().multiply(0.4);
        Location p = from.clone();
        for (double i = 0; i < length; i += 0.4) {
            p.add(step);
            dust(p, 0xBFF3FF, 1.6f);
            if (random.nextInt(3) == 0) particle(Particle.END_ROD, p, 1, 0.1, 0.01);
        }
        List<ItemDisplay> shards = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            ItemDisplay d = model(to, "streak");
            if (d == null) break;
            shards.add(d);
            shape(d, 0.3f, 1f, new Quaternionf().rotateY(random.nextFloat() * 6.3f).rotateZ(random.nextFloat() * 6.3f), 0);
        }
        animate(14, t -> {
            if (t != 2) return;
            for (ItemDisplay d : shards) shape(d, 0.6f, 7f, d.getTransformation().getLeftRotation(), 0);
        }, () -> remove(shards));
        particle(Particle.FLASH, to, 1, 0, 0);
        to.getWorld().playSound(to, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1f, 1.6f);
    }

    /** A jagged dark rift lying just above the ground. */
    void rift(Location at, float size, int ticks) {
        Location c = at.clone().add(0, 0.2, 0);
        ItemDisplay d = model(c, "rift");
        List<ItemDisplay> list = d == null ? List.of() : List.of(d);
        c.getWorld().playSound(c, Sound.BLOCK_END_PORTAL_SPAWN, 0.6f, 1.4f);
        animate(ticks, t -> {
            float s = size * Math.min(1f, Math.min(t + 2, ticks - t) / 10f);
            if (d != null) shape(d, s, s, flat(t * 0.04f), 0);
            particle(Particle.REVERSE_PORTAL, c, 20, size / 4, 0.05);
        }, () -> remove(list));
    }

    /** A glowing cage: bars around the edge and spokes across the roof. Follows the ability radius. */
    void cage(Location center, double radius, int ticks) {
        Location c = center.clone();
        animate(ticks, t -> {
            if (t % 6 != 0) return;
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                for (double y = 0; y <= 8; y += 0.5) dust(around(c, radius, a, y), 0xB040FF, 1f);
            }
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                for (double r = 0; r <= radius; r += 0.6) dust(around(c, r, a, 8), 0xD080FF, 1f);
            }
            particle(Particle.PORTAL, c.clone().add(0, 1, 0), 60, radius / 2, 0.3);
        }, null);
    }

    /** Purple mist across the ground, with a floating Zzz over each slowed target. */
    void sleepMist(Location center, double radius, List<LivingEntity> targets, int ticks) {
        Location c = center.clone();
        List<TextDisplay> labels = new ArrayList<>();
        for (LivingEntity target : targets) {
            TextDisplay label = c.getWorld().spawn(target.getEyeLocation().add(0, 0.6, 0), TextDisplay.class, e -> {
                e.text(net.kyori.adventure.text.Component.text("Z z z", net.kyori.adventure.text.format.TextColor.color(0xD9C8FF)));
                e.setBillboard(Display.Billboard.CENTER);
                e.setPersistent(false);
                e.setTeleportDuration(2);
                e.setDefaultBackground(false);
                e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            });
            spawned.add(label);
            labels.add(label);
        }
        animate(ticks, t -> {
            for (int i = 0; i < 24; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * radius;
                dust(around(c, r, a, 0.3 + Math.sin(a * 3 + t * 0.1) * 0.3), 0x9C7CF0, 2.5f);
            }
            for (int i = 0; i < labels.size(); i++) {
                LivingEntity target = targets.get(i);
                if (target.isValid()) labels.get(i).teleport(target.getEyeLocation().add(0, 0.6 + Math.sin(t * 0.2) * 0.15, 0));
                else labels.get(i).remove();
            }
        }, () -> remove(labels));
    }

    /** An expanding ring along the ground. */
    void shockwave(Location center, int rgb, double radius) {
        Location c = center.clone();
        animate(16, t -> {
            double r = radius * (t + 2) / 16;
            for (int i = 0; i < 48; i++) dust(around(c, r, i * Math.PI / 24, 0.2), rgb, 1.8f);
        }, null);
    }

    /** Two ribbons of particles spiralling up an entity. */
    void aura(Entity target, int rgb, Particle extra, int ticks) {
        animate(ticks, t -> {
            if (!target.isValid()) return;
            Location c = target.getLocation();
            double y = (t % 24) / 12.0;
            for (int i = 0; i < 2; i++) dust(around(c, 0.8, t * 0.35 + i * Math.PI, y), rgb, 1.3f);
            if (t % 8 == 0) particle(extra, c.add(0, 1, 0), 2, 0.4, 0.02);
        }, null);
    }

    /** Short flourish shown for every ability. */
    void cast(Player p, int rgb) {
        Location c = p.getLocation();
        c.getWorld().playSound(c, Sound.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.7f);
        animate(14, t -> {
            double r = 0.5 + t * 0.15;
            for (int i = 0; i < 20; i++) dust(around(c, r, i * Math.PI / 10, 0.1), rgb, 1.2f);
            for (int i = 0; i < 3; i++) dust(around(c, 1.0, t * 0.6 + i * 2.1, t * 0.17), rgb, 1.5f);
        }, null);
    }

    /** One frame of the orb that grows in front of a charging player. */
    void charging(Player p, int rgb, double pct) {
        Location c = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(1.8)).add(0, -0.3, 0);
        for (int i = 0; i < 8; i++) {
            double x = random.nextGaussian(), y = random.nextGaussian(), z = random.nextGaussian();
            double scale = (0.15 + 0.5 * pct) / Math.max(0.1, Math.sqrt(x * x + y * y + z * z));
            dust(c.clone().add(x * scale, y * scale, z * scale), rgb, 0.8f);
        }
    }

    ItemDisplay projectile(Location at, String texture, float size, org.bukkit.util.Vector direction) {
        ItemDisplay d = model(at, texture);
        if (d == null) return null;
        d.setTeleportDuration(1);
        float yaw = (float) Math.atan2(direction.getX(), direction.getZ());
        shape(d, size, size, new Quaternionf().rotateY(yaw).rotateX((float) (Math.PI / 2)), 0);
        return d;
    }

    void move(ItemDisplay d, Location to) {
        if (d == null) return;
        Location flat = to.clone();
        flat.setYaw(0);
        flat.setPitch(0);
        d.teleport(flat);
    }

    void discard(ItemDisplay d) {
        if (d != null) remove(List.of(d));
    }

    /** Sprites circling an entity. */
    void orbit(Entity target, String texture, int count, int ticks) {
        List<ItemDisplay> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ItemDisplay d = model(target.getLocation().add(0, 1, 0), texture);
            if (d == null) return;
            d.setTeleportDuration(2);
            list.add(d);
        }
        animate(ticks, t -> {
            for (int i = 0; i < list.size(); i++) {
                ItemDisplay d = list.get(i);
                if (!target.isValid() || target.getWorld() != d.getWorld()) { d.setViewRange(0); continue; }
                d.setViewRange(1);
                double a = t * 0.18 + i * Math.PI * 2 / list.size();
                move(d, around(target.getLocation(), 1.3, a, 1 + Math.sin(a * 2) * 0.3));
                shape(d, 0.6f, 0.6f, new Quaternionf().rotateY((float) -a), 0);
            }
        }, () -> remove(list));
    }

    /** A pulsing thread of particles between two entities. */
    void tether(Entity from, Entity to, int rgb) {
        animate(30, t -> {
            if (!from.isValid() || !to.isValid() || from.getWorld() != to.getWorld()) return;
            Location a = from.getLocation().add(0, 1, 0);
            org.bukkit.util.Vector line = to.getLocation().add(0, 1, 0).toVector().subtract(a.toVector());
            for (int i = 0; i <= 24; i++) {
                Location at = a.clone().add(line.clone().multiply(i / 24.0));
                at.add(0, Math.sin(i * 0.7 + t * 0.5) * 0.25, 0);
                dust(at, rgb, (i + t / 2) % 6 == 0 ? 2f : 0.9f);
            }
        }, null);
    }
}
