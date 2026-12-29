package dev.blissre;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import java.util.*;
import java.util.function.IntPredicate;

public class Abilities {
    private final BlissPlugin plugin;
    private final Set<UUID> charging = new HashSet<>();
    final Map<UUID, Long> nullified = new HashMap<>();
    final Map<UUID, GameMode> projecting = new HashMap<>();
    private final Map<UUID, Horse> mounts = new HashMap<>();
    private final Map<Block, BlockData> temporary = new HashMap<>();
    boolean dealingDamage; // stops ability damage from triggering on-hit passives

    Abilities(BlissPlugin plugin) { this.plugin = plugin; }

    // ---------- shared helpers ----------
    boolean isAlly(Player caster, Entity e) {
        return e.equals(caster) || plugin.data.get(caster.getUniqueId()).trusted.contains(e.getUniqueId());
    }

    double power(Player p) {
        int energy = plugin.data.get(p.getUniqueId()).energy;
        return plugin.getConfig().getDouble("energy.power-multiplier." + energy, 1.0);
    }

    private void hurt(Player caster, LivingEntity target, double amount) {
        dealingDamage = true;
        try { target.damage(amount * power(caster), caster); }
        finally { dealingDamage = false; }
    }

    private static void effect(LivingEntity e, PotionEffectType type, int seconds, int level) {
        e.addPotionEffect(new PotionEffect(type, seconds * 20, level - 1));
    }

    private List<LivingEntity> enemies(Player p, Location at, double radius) {
        return at.getNearbyLivingEntities(radius).stream()
                .filter(e -> !isAlly(p, e) && !(e instanceof ArmorStand)).toList();
    }

    private LivingEntity aim(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), range,
                FluidCollisionMode.NEVER, true, 0.5,
                e -> e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.equals(p));
        return r != null && r.getHitEntity() instanceof LivingEntity le ? le : null;
    }

    private void ring(Location c, double radius, Color color) {
        for (int i = 0; i < 40; i++) {
            double a = Math.PI * 2 * i / 40;
            c.getWorld().spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * radius, 0.2, Math.sin(a) * radius),
                    1, new Particle.DustOptions(color, 1.5f));
        }
    }

    /** Runs step every 'period' ticks until it returns false or 'ticks' have passed. */
    private void repeat(int period, int ticks, IntPredicate step, Runnable end) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= ticks || !step.test(t)) { cancel(); if (end != null) end.run(); return; }
                t += period;
            }
        }.runTaskTimer(plugin, 0L, period);
    }

    private static boolean alive(Player p) { return p.isOnline() && !p.isDead(); }

    private void setTemporary(Block b, Material m) {
        temporary.putIfAbsent(b, b.getBlockData().clone());
        b.setType(m, false);
    }

    private void restore(Collection<Block> blocks) {
        for (Block b : blocks) {
            BlockData old = temporary.remove(b);
            Material now = b.getType();
            // leave anything a player has since built there
            if (old != null && (now.isAir() || now == Material.NETHERRACK || now == Material.CAMPFIRE || now == Material.WATER))
                b.setBlockData(old, false);
        }
    }

    boolean isTemporary(Block b) { return temporary.containsKey(b); }

    // ---------- dispatch ----------
    /** slot: 1 primary, 2 secondary, 3 tertiary, 4 quaternary (wealth: 3 unfortunate, 4 amplify). */
    void use(Player p, int slot) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        if (d.disabled) { say(p, "Your gem is disabled."); return; }
        if (d.energy <= 0) { say(p, "Your gem is Broken."); return; }
        if (nullified.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) { say(p, "Your gem is nullified."); return; }
        boolean tierOneAllowed = slot == 1;
        if (!tierOneAllowed && d.tier < 2) { p.sendMessage(Component.text("That ability needs a Tier 2 gem. Use a Gem Upgrader.", NamedTextColor.RED)); return; }
        if (charging.contains(p.getUniqueId())) return;
        long left = d.cooldowns.getOrDefault(slot, 0L) - System.currentTimeMillis();
        if (left > 0) { say(p, "Cooldown: " + (left / 1000 + 1) + "s"); return; }

        boolean done = switch (d.gem) {
            case ASTRA -> astra(p, slot);
            case FIRE -> fire(p, slot);
            case FLUX -> flux(p, slot);
            case LIFE -> life(p, slot);
            case PUFF -> puff(p, slot);
            case SPEED -> speed(p, slot);
            case STRENGTH -> strength(p, slot);
            case WEALTH -> wealth(p, slot);
        };
        // charged abilities start their cooldown when fired
        if (done) plugin.effects.cast(p, d.gem.rgb);
        if (done && !charging.contains(p.getUniqueId())) startCooldown(p, slot);
    }

    private void startCooldown(Player p, int slot) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        List<Integer> list = plugin.getConfig().getIntegerList("cooldowns." + d.gem.key());
        if (slot > list.size()) return;
        double mult = plugin.getConfig().getDouble("energy.cooldown-multiplier." + d.energy, 1.0);
        d.cooldowns.put(slot, System.currentTimeMillis() + (long) (list.get(slot - 1) * 1000 * mult));
    }

    static void say(Player p, String s) { p.sendActionBar(Component.text(s, NamedTextColor.GRAY)); }

    /** Charge for up to 15s; using the gem again (or 1s after full) releases. */
    private final Set<UUID> release = new HashSet<>();

    boolean releaseCharge(Player p) {
        if (!charging.contains(p.getUniqueId())) return false;
        release.add(p.getUniqueId());
        return true;
    }

    private void charge(Player p, java.util.function.DoubleConsumer fire) {
        UUID id = p.getUniqueId();
        charging.add(id);
        release.remove(id);
        int[] t = {0};
        new BukkitRunnable() {
            @Override public void run() {
                if (!alive(p) || !charging.contains(id)) { charging.remove(id); cancel(); return; }
                double pct = Math.min(1.0, t[0] / 300.0);
                if (release.remove(id) || t[0] >= 320) {
                    charging.remove(id);
                    fire.accept(pct);
                    startCooldown(p, 1);
                    cancel();
                    return;
                }
                say(p, "Charging " + (int) (pct * 100) + "%");
                plugin.effects.charging(p, plugin.data.get(id).gem.rgb, pct);
                ring(p.getLocation(), 1 + pct, plugin.data.get(id).gem.bukkit());
                t[0] += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    void cancel(Player p) {
        charging.remove(p.getUniqueId());
        endProjection(p);
        Horse h = mounts.remove(p.getUniqueId());
        if (h != null) { h.remove(); p.setInvisible(false); }
    }

    void cleanup() {
        for (Player p : Bukkit.getOnlinePlayers()) cancel(p);
        restore(new ArrayList<>(temporary.keySet()));
    }

    // ---------- Astra ----------
    private boolean astra(Player p, int slot) {
        switch (slot) {
            case 1 -> {
                for (int angle : new int[]{-15, 0, 15}) {
                    Vector dir = p.getEyeLocation().getDirection().rotateAroundY(Math.toRadians(angle));
                    Location at = p.getEyeLocation();
                    var blade = plugin.effects.projectile(at, "dagger", 0.9f, dir);
                    repeat(1, 10, t -> {
                        at.add(dir.clone().multiply(1.5));
                        at.getWorld().spawnParticle(Particle.DUST, at, 4, new Particle.DustOptions(Gem.ASTRA.bukkit(), 1.2f));
                        for (LivingEntity e : enemies(p, at, 1.0)) { hurt(p, e, 4); return false; }
                        plugin.effects.move(blade, at);
                        return !at.getBlock().getType().isSolid();
                    }, () -> plugin.effects.discard(blade));
                }
            }
            case 2 -> {
                if (projecting.containsKey(p.getUniqueId())) return false;
                projecting.put(p.getUniqueId(), p.getGameMode());
                p.getPersistentDataContainer().set(new NamespacedKey(plugin, "projecting"),
                        org.bukkit.persistence.PersistentDataType.STRING, p.getGameMode().name());
                p.setGameMode(GameMode.SPECTATOR);
                say(p, "Projection: /bliss tag or /bliss spook");
                plugin.effects.rift(p.getLocation(), 3f, 40);
                Bukkit.getScheduler().runTaskLater(plugin, () -> endProjection(p), 100L);
            }
            case 3 -> {
                Horse h = p.getWorld().spawn(p.getLocation(), Horse.class, horse -> {
                    horse.setTamed(true);
                    horse.setOwner(p);
                    horse.setInvisible(true);
                    horse.setInvulnerable(true);
                    horse.setPersistent(false);
                    horse.getInventory().setSaddle(new org.bukkit.inventory.ItemStack(Material.SADDLE));
                });
                h.addPassenger(p);
                plugin.effects.rift(p.getLocation(), 6f, 60);
                p.setInvisible(true);
                mounts.put(p.getUniqueId(), h);
                repeat(5, 300, t -> {
                    if (!alive(p) || !h.isValid() || !h.getPassengers().contains(p)) return false;
                    h.getWorld().spawnParticle(Particle.WITCH, h.getLocation(), 3);
                    return true;
                }, () -> { if (mounts.remove(p.getUniqueId(), h)) { h.remove(); p.setInvisible(false); } });
            }
            default -> {
                Location c = p.getLocation();
                plugin.effects.cage(c, 10, 160);
                plugin.effects.rift(c, 5f, 160);
                repeat(10, 160, t -> {
                    ring(c, 10, Gem.ASTRA.bukkit());
                    for (LivingEntity e : enemies(p, c, 10)) {
                        nullified.put(e.getUniqueId(), System.currentTimeMillis() + 1000);
                        effect(e, PotionEffectType.MINING_FATIGUE, 2, 1);
                        effect(e, PotionEffectType.WEAKNESS, 2, 1);
                    }
                    return true;
                }, null);
            }
        }
        return true;
    }

    void endProjection(Player p) {
        GameMode old = projecting.remove(p.getUniqueId());
        if (old == null) return;
        p.setGameMode(old);
        p.getPersistentDataContainer().remove(new NamespacedKey(plugin, "projecting"));
    }

    void projectionAction(Player p, boolean tag) {
        if (!projecting.containsKey(p.getUniqueId())) { say(p, "You are not projecting."); return; }
        if (tag) {
            p.getNearbyEntities(30, 30, 30).stream().filter(e -> e instanceof Player && !isAlly(p, e))
                    .min(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(p.getLocation())))
                    .ifPresent(target -> repeat(10, 600, t -> {
                        if (t == 0) plugin.effects.orbit(target, "dagger", 3, 100);
                        if (!alive(p) || !target.isValid() || target.getWorld() != p.getWorld()) return false;
                        Vector to = target.getLocation().toVector().subtract(p.getLocation().toVector());
                        float diff = (float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ())) - p.getLocation().getYaw();
                        String[] arrows = {"↑", "→", "↓", "←"};
                        int idx = Math.floorMod(Math.round(diff / 90f), 4);
                        say(p, arrows[idx] + " " + target.getName() + " " + (int) to.length() + "m");
                        return true;
                    }, null));
        } else {
            plugin.effects.shockwave(p.getLocation(), 0x6A0BB8, 8);
            plugin.effects.rift(p.getLocation(), 8f, 30);
            for (LivingEntity e : enemies(p, p.getLocation(), 8)) {
                effect(e, PotionEffectType.BLINDNESS, 3, 1);
                effect(e, PotionEffectType.NAUSEA, 3, 1);
            }
        }
    }

    // ---------- Fire ----------
    private boolean fire(Player p, int slot) {
        switch (slot) {
            case 1 -> charge(p, pct -> {
                Vector dir = p.getEyeLocation().getDirection();
                Location at = p.getEyeLocation();
                var orb = plugin.effects.projectile(at, "orb", (float) (0.8 + 2 * pct), dir);
                repeat(1, 60, t -> {
                    at.add(dir.clone().multiply(1.2));
                    at.getWorld().spawnParticle(Particle.FLAME, at, 15, 0.2, 0.2, 0.2, 0.02);
                    plugin.effects.move(orb, at);
                    if (!at.getBlock().getType().isSolid() && enemies(p, at, 1.0).isEmpty()) return true;
                    double radius = 1 + 2 * pct;
                    // particle explosion only, so terrain is not destroyed
                    at.getWorld().spawnParticle(Particle.EXPLOSION, at, (int) radius);
                    at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f);
                    plugin.effects.firePillar(at, (float) radius, (float) (3 + 4 * pct));
                    plugin.effects.shockwave(at, 0xFF7700, radius + 1);
                    for (LivingEntity e : enemies(p, at, radius)) { hurt(p, e, 6 + 12 * pct); e.setFireTicks(80); }
                    return false;
                }, () -> plugin.effects.discard(orb));
            });
            case 2 -> {
                Block b = p.getLocation().getBlock();
                if (!b.getType().isAir()) { say(p, "No room for a campfire."); return false; }
                setTemporary(b, Material.CAMPFIRE);
                Location c = b.getLocation().add(0.5, 0, 0.5);
                plugin.effects.firePillar(c, 1.5f, 4f);
                repeat(20, 300, t -> {
                    if (b.getType() != Material.CAMPFIRE) return false;
                    ring(c, 5, Gem.FIRE.bukkit());
                    for (Player a : c.getNearbyPlayers(5)) if (isAlly(p, a)) effect(a, PotionEffectType.REGENERATION, 2, 4);
                    for (LivingEntity e : enemies(p, c, 5)) { hurt(p, e, 2); e.setFireTicks(40); }
                    return true;
                }, () -> restore(List.of(b)));
            }
            case 3 -> {
                Block c = p.getLocation().getBlock();
                plugin.effects.shockwave(p.getLocation(), 0xFF5500, 10);
                for (int i = 0; i < 6; i++)
                    plugin.effects.firePillar(p.getLocation().add(Math.cos(i * Math.PI / 3) * 8, 0, Math.sin(i * Math.PI / 3) * 8), 2f, 6f);
                Set<Block> changed = new LinkedHashSet<>();
                repeat(20, 300, t -> {
                    for (int x = -10; x <= 10; x++) for (int y = -3; y <= 3; y++) for (int z = -10; z <= 10; z++) {
                        if (x * x + z * z > 100) continue;
                        Block b = c.getRelative(x, y, z);
                        Material m = b.getType();
                        if (temporary.containsKey(b) && !changed.contains(b)) continue;
                        if (m == Material.WATER) { setTemporary(b, Material.AIR); changed.add(b); }
                        else if (m == Material.GRASS_BLOCK || m == Material.DIRT || m == Material.STONE || m == Material.SAND) {
                            setTemporary(b, Material.NETHERRACK); changed.add(b);
                        }
                    }
                    return true;
                }, () -> restore(changed));
            }
            default -> {
                Block target = p.getTargetBlockExact(50);
                if (target == null) { say(p, "Look at a block within 50."); return false; }
                Location c = target.getLocation().add(0.5, 1, 0.5);
                Random r = new Random();
                repeat(8, 160, t -> {
                    Location hit = c.clone().add(r.nextDouble() * 16 - 8, 0, r.nextDouble() * 16 - 8);
                    for (int y = 0; y < 8; y++) hit.getWorld().spawnParticle(Particle.FLAME, hit.clone().add(0, y, 0), 4);
                    hit.getWorld().spawnParticle(Particle.EXPLOSION, hit, 1);
                    plugin.effects.firePillar(hit, 2f, 7f);
                    for (LivingEntity e : enemies(p, hit, 2.5)) { hurt(p, e, 5); e.setFireTicks(100); }
                    return true;
                }, null);
            }
        }
        return true;
    }

    // ---------- Flux ----------
    private boolean flux(Player p, int slot) {
        if (slot == 1) {
            charge(p, pct -> {
                Location at = p.getEyeLocation();
                LivingEntity e = aim(p, 30);
                plugin.effects.beam(at, e != null ? e.getLocation().add(0, 1, 0)
                        : at.clone().add(at.getDirection().multiply(30)));
                if (e == null) return;
                boolean ally = isAlly(p, e);
                if (e instanceof Player target) {
                    var worn = target.getInventory().getArmorContents();
                    for (var armor : worn) {
                        if (armor == null || !(armor.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable m)) continue;
                        int max = armor.getType().getMaxDurability();
                        int delta = (int) (150 * pct) * (ally ? -1 : 1);
                        m.setDamage(Math.max(0, Math.min(max - 1, m.getDamage() + delta)));
                        armor.setItemMeta(m);
                    }
                    target.getInventory().setArmorContents(worn);
                }
                if (!ally) hurt(p, e, 5 + 10 * pct);
            });
            return true;
        }
        if (slot != 2) return false;
        LivingEntity e = aim(p, 15);
        if (e == null || isAlly(p, e)) { say(p, "No target."); return false; }
        effect(e, PotionEffectType.SLOWNESS, 4, 256);
        effect(e, PotionEffectType.MINING_FATIGUE, 4, 256);
        effect(e, PotionEffectType.WEAKNESS, 4, 256);
        plugin.effects.crystals(e.getLocation(), "crystal", 7, 4f, 0.9);
        plugin.effects.tether(p, e, 0x5ED7FF);
        return true;
    }

    // ---------- Life ----------
    private boolean life(Player p, int slot) {
        if (slot == 1) {
            LivingEntity e = aim(p, 15);
            if (e == null || isAlly(p, e)) { say(p, "No target."); return false; }
            effect(e, PotionEffectType.WITHER, 20, 2);
            plugin.effects.aura(e, 0x3A0A20, Particle.SOUL, 400);
            plugin.effects.tether(e, p, 0xFF4F8B);
            plugin.effects.orbit(e, "thorn", 4, 80);
        } else if (slot == 2) {
            Location c = p.getLocation();
            plugin.effects.tornado(c, "swirl_pink", 0xFF4F8B, Particle.CHERRY_LEAVES, 4, 3, 200);
            repeat(20, 200, t -> {
                ring(c, 8, Gem.LIFE.bukkit());
                c.getWorld().spawnParticle(Particle.HEART, c.clone().add(0, 1, 0), 8, 4, 0.5, 4);
                if (alive(p) && p.getWorld() == c.getWorld() && p.getLocation().distance(c) <= 8)
                    effect(p, PotionEffectType.REGENERATION, 3, 3);
                for (LivingEntity e : enemies(p, c, 8)) effect(e, PotionEffectType.WITHER, 2, 2);
                return true;
            }, null);
        } else return false;
        return true;
    }

    // ---------- Puff ----------
    private boolean puff(Player p, int slot) {
        if (slot == 1) p.setVelocity(p.getEyeLocation().getDirection().multiply(2.0));
        else if (slot == 2) p.setVelocity(new Vector(0, 2.0, 0));
        else return false;
        plugin.effects.tornado(p.getLocation(), "swirl_white", 0xE8F4FF, Particle.CLOUD, 5, 1.8, 40);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1f, 1f);
        return true;
    }

    // ---------- Speed ----------
    private boolean speed(Player p, int slot) {
        switch (slot) {
            case 1 -> {
                plugin.effects.sleepMist(p.getLocation(), 10, enemies(p, p.getLocation(), 10), 200);
                for (LivingEntity e : enemies(p, p.getLocation(), 10)) {
                    effect(e, PotionEffectType.SLOWNESS, 10, 4);
                    effect(e, PotionEffectType.MINING_FATIGUE, 10, 3);
                }
            }
            case 2 -> {
                effect(p, PotionEffectType.SPEED, 10, 6);
                plugin.effects.tornado(p.getLocation(), "swirl_storm", 0xFFF2A0, Particle.ELECTRIC_SPARK, 14, 3, 100);
                p.getWorld().strikeLightningEffect(p.getLocation());
                repeat(5, 200, t -> {
                    if (!alive(p)) return false;
                    p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation(), 6, 0.3, 0.5, 0.3, 0);
                    return true;
                }, null);
            }
            case 3 -> {
                effect(p, PotionEffectType.SPEED, 6, plugin.data.get(p.getUniqueId()).energy);
                plugin.effects.aura(p, 0xFFE13B, Particle.ELECTRIC_SPARK, 120);
                plugin.effects.orbit(p, "streak", 4, 120);
                AttributeInstance a = p.getAttribute(Attribute.ATTACK_SPEED);
                NamespacedKey key = new NamespacedKey(plugin, "adrenaline");
                a.removeModifier(key);
                // transient: never written to the player file, so a crash cannot leave it behind
                a.addTransientModifier(new org.bukkit.attribute.AttributeModifier(key, 100,
                        org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER));
                Bukkit.getScheduler().runTaskLater(plugin, () -> a.removeModifier(key), 120L);
            }
            default -> { return false; }
        }
        return true;
    }

    // ---------- Strength ----------
    private boolean strength(Player p, int slot) {
        switch (slot) {
            case 1 -> {
                double ratio = p.getHealth() / p.getAttribute(Attribute.MAX_HEALTH).getValue();
                plugin.effects.shockwave(p.getLocation(), 0xC1121F, 5);
                plugin.effects.crystals(p.getLocation(), "thorn", 12, 2.5f, 2.5);
                for (LivingEntity e : enemies(p, p.getLocation(), 5)) hurt(p, e, 5 * (0.5 + ratio / 2));
            }
            case 2 -> {
                effect(p, PotionEffectType.STRENGTH, 10, 2);
                effect(p, PotionEffectType.RESISTANCE, 10, 2);
                plugin.effects.aura(p, 0xC1121F, Particle.CRIT, 200);
                plugin.effects.firePillar(p.getLocation(), 1.2f, 4f);
                plugin.effects.orbit(p, "thorn", 6, 200);
            }
            case 3 -> {
                LivingEntity e = aim(p, 15);
                if (e == null || isAlly(p, e)) return false;
                effect(e, PotionEffectType.WEAKNESS, 10, 3);
                effect(e, PotionEffectType.WITHER, 5, 2);
                plugin.effects.aura(e, 0x550000, Particle.SMOKE, 200);
                plugin.effects.crystals(e.getLocation(), "thorn", 6, 2f, 0.9);
                plugin.effects.tether(p, e, 0x8B0000);
            }
            default -> { return false; }
        }
        return true;
    }

    /** Right-click: aimed uses Frailer Power (Tier 2), otherwise Bloodthorns. */
    int strengthSlot(Player p) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        return d.tier >= 2 && aim(p, 15) != null ? 3 : 1;
    }

    // ---------- Wealth ----------
    final Map<UUID, Long> chipping = new HashMap<>();

    private boolean wealth(Player p, int slot) {
        switch (slot) {
            // sources describe a 2x durability toggle without saying whose; applied here to enemies (assumed)
            case 1 -> {
                plugin.effects.shockwave(p.getLocation(), 0x2ECC71, 8);
                plugin.effects.orbit(p, "coin", 8, 60);
                for (LivingEntity e : enemies(p, p.getLocation(), 8))
                    chipping.put(e.getUniqueId(), System.currentTimeMillis() + 15000);
            }
            case 2 -> {
                effect(p, PotionEffectType.HASTE, 120, 3);
                effect(p, PotionEffectType.LUCK, 120, 4);
                plugin.effects.aura(p, 0x2ECC71, Particle.HAPPY_VILLAGER, 100);
                plugin.effects.orbit(p, "coin", 6, 100);
            }
            case 3 -> {
                LivingEntity e = aim(p, 15);
                if (e == null || isAlly(p, e)) return false;
                effect(e, PotionEffectType.UNLUCK, 40, 3);
                plugin.effects.aura(e, 0x145A32, Particle.SMOKE, 100);
                plugin.effects.orbit(e, "coin", 5, 100);
                plugin.effects.tether(p, e, 0x145A32);
            }
            default -> {
                plugin.effects.shockwave(p.getLocation(), 0xFFD75A, 3);
                plugin.effects.orbit(p, "coin", 10, 60);
                for (PotionEffect f : List.copyOf(p.getActivePotionEffects())) {
                    if (f.getDuration() < 0 || f.getAmplifier() >= 4) continue;
                    p.addPotionEffect(new PotionEffect(f.getType(), f.getDuration(), f.getAmplifier() + 1));
                }
            }
        }
        return true;
    }
}
