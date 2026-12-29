package dev.jjk.game;

import dev.jjk.JJKPlugin;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.world.EntitiesUnloadEvent;
import java.util.*;

/** Shikigami: temporary, never saved, no drops, damage only through Combat. */
public final class Summons implements Listener {
    private static final class Summon { Mob mob; UUID owner; String type; long expires; LivingEntity target; double damage; }
    private final JJKPlugin plugin;
    private final Map<UUID, Summon> active = new HashMap<>();

    public Summons(JJKPlugin plugin) { this.plugin = plugin; }

    public void spawn(Player owner, String type, Class<? extends Mob> kind, Location at, double health,
                      double damage, int seconds, LivingEntity target) {
        Mob mob = at.getWorld().spawn(at, kind, m -> {
            m.setPersistent(false);
            m.setRemoveWhenFarAway(true);
            m.customName(net.kyori.adventure.text.Component.text(owner.getName() + "'s " + type));
            var max = m.getAttribute(Attribute.MAX_HEALTH);
            if (max != null) { max.setBaseValue(health); m.setHealth(health); }
            if (m instanceof Phantom phantom) phantom.setAI(false);
            if (m instanceof Ageable a) a.setAdult();
        });
        Summon s = new Summon();
        s.mob = mob; s.owner = owner.getUniqueId(); s.type = type; s.target = target; s.damage = damage;
        s.expires = plugin.ticks() + seconds * 20L;
        active.put(mob.getUniqueId(), s);
        Fx.burst(at, Particle.SQUID_INK, 25, 0.6);
    }

    public boolean isOwnedBy(Entity e, UUID owner) {
        Summon s = active.get(e.getUniqueId());
        return s != null && s.owner.equals(owner);
    }

    public boolean has(UUID owner, String type) {
        return active.values().stream().anyMatch(s -> s.owner.equals(owner) && s.type.equals(type));
    }

    public void tick() {
        long now = plugin.ticks();
        if (now % 5 != 0) return;
        for (Summon s : List.copyOf(active.values())) {
            Player owner = Bukkit.getPlayer(s.owner);
            if (owner == null || owner.isDead() || s.mob.isDead() || now >= s.expires
                    || !owner.getWorld().equals(s.mob.getWorld())
                    || owner.getLocation().distanceSquared(s.mob.getLocation()) > 1600) { remove(s); continue; }
            if (s.target == null || !plugin.combat.canAffect(owner, s.target) || !s.target.isValid()) {
                s.target = plugin.combat.around(owner, owner.getLocation(), 16).stream()
                        .filter(t -> t instanceof Player).findFirst().orElse(null);
            }
            switch (s.type) {
                case "Nue" -> nue(owner, s, now);
                case "Divine Dog" -> s.mob.setTarget(s.target);
                case "Mahoraga" -> {
                    s.mob.setTarget(s.target);
                    Fx.ring(s.mob.getLocation().add(0, 3.2, 0), 0.8, Color.YELLOW);
                    if (now % 40 == 0 && s.target != null && s.target.getLocation().distanceSquared(s.mob.getLocation()) < 16) {
                        Fx.burst(s.mob.getLocation(), Particle.SWEEP_ATTACK, 8, 1.5);
                        plugin.combat.area(owner, s.mob.getLocation(), 4, s.damage);
                    }
                }
                default -> {}
            }
        }
    }

    private void nue(Player owner, Summon s, long now) {
        double angle = now / 15.0;
        Location orbit = (s.target != null ? s.target : owner).getLocation().add(Math.cos(angle) * 3, 4, Math.sin(angle) * 3);
        s.mob.teleport(orbit);
        if (s.target != null && now % plugin.integer("abilities.nue.interval") == 0 && owner.hasLineOfSight(s.target)) {
            Fx.line(s.mob.getLocation(), Fx.mid(s.target), Color.AQUA);
            Fx.sound(s.target.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.8f);
            plugin.combat.hit(owner, s.target, s.damage);
        }
    }

    /** Vanilla summon attacks are replaced by the configured, capped amount. */
    @EventHandler(priority = EventPriority.LOW)
    public void attack(EntityDamageByEntityEvent e) {
        Summon s = active.get(e.getDamager().getUniqueId());
        if (s == null) return;
        e.setCancelled(true);
        Player owner = Bukkit.getPlayer(s.owner);
        if (owner != null && !s.type.equals("Mahoraga") && e.getEntity() instanceof LivingEntity victim)
            plugin.engine.run(s.owner, "bite", false, age -> {
                plugin.combat.hit(owner, victim, s.damage);
                return false;
            }, () -> {});
    }

    @EventHandler(ignoreCancelled = true)
    public void burn(EntityCombustEvent e) {
        if (active.containsKey(e.getEntity().getUniqueId())) e.setCancelled(true);
    }

    /** Mahoraga adapts: every repeat of the same damage cause hurts it less. */
    private final Map<String, Integer> adaptation = new HashMap<>();
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void adapt(EntityDamageEvent e) {
        Summon s = active.get(e.getEntity().getUniqueId());
        if (s == null || !s.type.equals("Mahoraga")) return;
        int seen = adaptation.merge(s.mob.getUniqueId() + ":" + e.getCause(), 1, Integer::sum);
        e.setDamage(e.getDamage() * Math.max(0.5, 1 - 0.05 * (seen - 1)));
    }

    @EventHandler(ignoreCancelled = true)
    public void target(EntityTargetEvent e) {
        Summon s = active.get(e.getEntity().getUniqueId());
        if (s != null && e.getTarget() != null && !e.getTarget().equals(s.target)) e.setCancelled(true);
    }

    @EventHandler
    public void death(EntityDeathEvent e) {
        Summon s = active.get(e.getEntity().getUniqueId());
        if (s == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        forget(s);
    }

    @EventHandler
    public void unload(EntitiesUnloadEvent e) {
        for (Entity entity : e.getEntities()) {
            Summon s = active.get(entity.getUniqueId());
            if (s != null) remove(s);
        }
    }

    private void forget(Summon s) {
        active.remove(s.mob.getUniqueId());
        adaptation.keySet().removeIf(k -> k.startsWith(s.mob.getUniqueId().toString()));
    }

    private void remove(Summon s) { forget(s); s.mob.remove(); }

    public void removeAll(UUID owner) {
        for (Summon s : List.copyOf(active.values())) if (s.owner.equals(owner)) remove(s);
    }

    public void clear() { for (Summon s : List.copyOf(active.values())) remove(s); }
}
