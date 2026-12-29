package dev.jjk.game;

import dev.jjk.JJKPlugin;
import dev.jjk.core.*;
import org.bukkit.*;
import org.bukkit.damage.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.potion.*;
import java.util.*;

public final class Combat implements Listener {
    private final JJKPlugin plugin;
    private final DamageBudget budget = new DamageBudget();
    private final FlashRhythm flash = new FlashRhythm();
    private final Map<UUID, Float> charge = new HashMap<>();
    private final Map<UUID, Long> tagged = new HashMap<>();
    private final Map<String, Long> victims = new HashMap<>();
    private LivingEntity pending;   // victim of the ability hit currently being applied
    private UUID pendingCaster;

    public Combat(JJKPlugin plugin) { this.plugin = plugin; }

    public boolean canAffect(Player caster, Entity target) {
        if (!(target instanceof LivingEntity living) || target.equals(caster) || living.isDead()
                || target instanceof ArmorStand || !target.getWorld().equals(caster.getWorld())) return false;
        if (plugin.summons.isOwnedBy(target, caster.getUniqueId())) return false;
        if (target instanceof Player p) {
            if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return false;
            if (!caster.getWorld().getPVP() || !caster.canSee(p)) return false;
            var team = caster.getScoreboard().getEntryTeam(caster.getName());
            if (team != null && team.hasEntry(p.getName()) && !team.allowFriendlyFire()) return false;
        }
        return true;
    }

    public List<LivingEntity> around(Player caster, Location at, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : at.getWorld().getNearbyEntities(at, radius, radius, radius))
            if (canAffect(caster, e) && Fx.mid((LivingEntity) e).distanceSquared(at) <= radius * radius)
                out.add((LivingEntity) e);
        return out;
    }

    /** Deals {@code amount} health to the reference kit through normal armor calculation. */
    public void hit(Player caster, LivingEntity target, double amount) {
        if (amount <= 0 || !canAffect(caster, target)) return;
        DamageSource source = DamageSource.builder(DamageType.PLAYER_ATTACK)
                .withCausingEntity(caster).withDirectEntity(caster).build();
        LivingEntity oldPending = pending;
        UUID oldCaster = pendingCaster;
        pending = target; pendingCaster = caster.getUniqueId();
        try { target.damage(Balance.rawFor(amount), source); }
        finally { pending = oldPending; pendingCaster = oldCaster; }
    }

    public void area(Player caster, Location at, double radius, double amount) {
        List<LivingEntity> targets = around(caster, at, radius);
        double each = amount * Balance.areaFactor(targets.size());
        targets.forEach(t -> hit(caster, t, each));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void cap(EntityDamageEvent e) {
        if (pending == null || !e.getEntity().equals(pending)) return;
        double allowed = Math.min(plugin.num("combat.max-hit"), budget.remaining(e.getEntity().getUniqueId(),
                System.currentTimeMillis(), plugin.integer("combat.window-ms"), plugin.num("combat.window-limit")));
        double dealt = e.getFinalDamage();
        if (allowed <= 0.05) e.setCancelled(true);
        else if (dealt > allowed) e.setDamage(e.getDamage() * allowed / dealt);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void record(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof LivingEntity victim)) return;
        if (victim == pending) {
            double dealt = e.getFinalDamage();
            budget.record(victim.getUniqueId(), System.currentTimeMillis(), dealt);
            Player caster = Bukkit.getPlayer(pendingCaster);
            if (caster != null) {
                plugin.domains.damaged(caster, victim, dealt);
                if (victim instanceof Player) {
                    tag(caster); tag((Player) victim);
                    plugin.abilities.addXp(caster, (int) Math.round(dealt * plugin.num("mastery.xp-per-damage")));
                }
            }
        } else if (e instanceof EntityDamageByEntityEvent by && victim instanceof Player p
                && by.getDamager() instanceof Player attacker) {
            tag(p); tag(attacker);
            plugin.domains.damaged(attacker, p, e.getFinalDamage());
        }
        if (victim instanceof Player p && e.getFinalDamage() > 0) {
            plugin.engine.stop(p.getUniqueId(), "rct");
            plugin.control.wake(p.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beforeMelee(PrePlayerAttackEntityEvent e) {
        charge.put(e.getPlayer().getUniqueId(), e.getPlayer().getAttackCooldown());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void melee(EntityDamageByEntityEvent e) {
        if (e.getEntity() == pending || !(e.getDamager() instanceof Player p)
                || !(e.getEntity() instanceof LivingEntity target)
                || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        UUID id = p.getUniqueId();
        PlayerData d = plugin.data.get(id);
        if (d.technique.isEmpty()) return;
        plugin.engine.stop(id, "infinity");
        plugin.abilities.onMelee(p, target);
        float strength = charge.getOrDefault(id, 0f);
        if (!flash.hit(id, target.getUniqueId(), plugin.ticks(), strength,
                plugin.integer("black-flash.min-gap-ticks"), plugin.integer("black-flash.max-gap-ticks"),
                plugin.integer("black-flash.lockout-ticks"))) return;
        if (Math.random() >= plugin.num("black-flash.chance")) return;
        e.setDamage(Balance.rawFor(Balance.effective(e.getDamage()) + plugin.num("black-flash.bonus-damage")));
        d.regen(plugin.num("black-flash.energy"), plugin.num("energy.max"));
        d.bump("black_flashes");
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, plugin.integer("black-flash.buff-seconds") * 20, 0));
        Location at = Fx.mid(target);
        Fx.dust(at, Color.BLACK, 40, 0.5, 2f);
        Fx.dust(at, Color.RED, 25, 0.7, 1.4f);
        Fx.burst(at, Particle.ELECTRIC_SPARK, 20, 0.6);
        Fx.sound(at, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.6f);
        plugin.hud.flash(p, "BLACK FLASH");
    }

    public void tag(Player p) {
        tagged.put(p.getUniqueId(), System.currentTimeMillis() + plugin.integer("combat.tag-seconds") * 1000L);
    }

    public boolean inCombat(Player p) { return tagged.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    @EventHandler
    public void death(PlayerDeathEvent e) {
        Player victim = e.getEntity(), killer = victim.getKiller();
        budget.forget(victim.getUniqueId());
        tagged.remove(victim.getUniqueId());
        if (killer == null || killer.equals(victim)) return;
        String key = killer.getUniqueId() + ":" + victim.getUniqueId();
        long now = System.currentTimeMillis();
        if (victims.getOrDefault(key, 0L) > now) return;
        victims.put(key, now + plugin.integer("mastery.repeat-victim-seconds") * 1000L);
        plugin.data.get(killer.getUniqueId()).bump("kills");
        plugin.abilities.addXp(killer, plugin.integer("mastery.xp-per-kill"));
    }

    public void forget(UUID id) { charge.remove(id); flash.forget(id); }
}
