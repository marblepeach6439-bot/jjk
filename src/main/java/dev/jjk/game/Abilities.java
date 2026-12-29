package dev.jjk.game;

import dev.jjk.JJKPlugin;
import dev.jjk.core.PlayerData;
import dev.jjk.tech.Technique;
import dev.jjk.tech.Technique.Ability;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.potion.*;
import java.util.*;

/** Casting, input, passives, Infinity, Reverse Cursed Technique and Simple Domain. */
public final class Abilities implements Listener {
    private final JJKPlugin plugin;
    private final Set<UUID> castMode = new HashSet<>();
    private final Map<UUID, Double> infinity = new HashMap<>();

    public Abilities(JJKPlugin plugin) { this.plugin = plugin; }

    public boolean casting(Player p) { return castMode.contains(p.getUniqueId()); }

    public int level(PlayerData d) {
        return d.level(plugin.getConfig().getIntegerList("mastery.levels"));
    }

    public void addXp(Player p, int amount) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        int before = level(d);
        d.xp += Math.max(0, amount);
        for (String challenge : new String[]{"kills", "black_flashes", "casts"}) {
            if (d.stat("done_" + challenge) == 0 && d.stat(challenge) >= plugin.integer("challenges." + challenge)) {
                d.bump("done_" + challenge);
                d.xp += plugin.integer("mastery.xp-per-challenge");
                p.sendMessage("§dChallenge complete: " + challenge.replace('_', ' '));
            }
        }
        if (level(d) > before) p.sendMessage("§dTechnique mastery " + level(d) + "! Check /jjk menu for unlocks.");
    }

    private boolean ready(Player p) {
        if (!p.hasPermission("jjk.use") || p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return false;
        if (plugin.getConfig().getStringList("disabled-worlds").contains(p.getWorld().getName())) return fail(p, "Disabled in this world");
        if (plugin.control.blocked(p)) return fail(p, "You cannot use abilities right now");
        if (plugin.engine.has(p.getUniqueId(), "windup") || plugin.engine.has(p.getUniqueId(), "rct")) return fail(p, "Already casting");
        return true;
    }

    private boolean fail(Player p, String why) { plugin.hud.flash(p, why); return false; }

    public void cast(Player p, int slot) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        Technique t = plugin.techniques.get(d.technique);
        if (slot == 8) { simpleDomain(p); return; }
        if (t == null || !ready(p)) return;
        if (slot == 9) { reverse(p); return; }
        if (slot < 1 || slot > t.abilities().size()) return;
        Ability a = t.abilities().get(slot - 1);
        String id = a.id();
        if (plugin.summons.has(p.getUniqueId(), "Mahoraga")) { fail(p, "Mahoraga demands your full focus"); return; }
        if (level(d) < plugin.ability(id, "unlock")) { fail(p, "Needs mastery " + (int) plugin.ability(id, "unlock")); return; }
        long now = System.currentTimeMillis();
        if (d.cooldownLeft(id, now) > 0) { fail(p, a.name() + " " + (d.cooldownLeft(id, now) + 999) / 1000 + "s"); return; }
        double cost = cost(d, id);
        if (d.energy < cost) { fail(p, "Not enough cursed energy"); return; }
        // Charge first so that a cast which re-enters this method cannot be free.
        d.spend(cost);
        double cut = 1 - level(d) * plugin.num("mastery.cooldown-reduction-per-level");
        d.startCooldown(id, now, (long) (plugin.ability(id, "cooldown") * 1000 * cut));
        if (!a.action().test(p)) {
            d.cooldowns.remove(id);
            d.regen(cost, plugin.num("energy.max"));
            fail(p, "No valid target");
            return;
        }
        d.bump("casts");
        addXp(p, 0);
        plugin.hud.flash(p, a.name());
    }

    public double cost(PlayerData d, String id) {
        return plugin.ability(id, "cost") * (d.technique.equals("limitless") ? plugin.num("passives.cost-multiplier") : 1);
    }

    private void reverse(Player p) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        long now = System.currentTimeMillis();
        if (d.cooldownLeft("rct", now) > 0) { fail(p, "Reverse Technique " + (d.cooldownLeft("rct", now) + 999) / 1000 + "s"); return; }
        if (!d.spend(plugin.num("reverse-technique.cost"))) { fail(p, "Not enough cursed energy"); return; }
        d.startCooldown("rct", now, plugin.integer("reverse-technique.cooldown") * 1000L);
        int ticks = plugin.integer("reverse-technique.channel-ticks");
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 1));
        plugin.engine.run(p.getUniqueId(), "rct", true, age -> {
            Fx.dust(Fx.mid(p), Color.WHITE, 6, 0.4, 1f);
            if (age < ticks) return true;
            var max = p.getAttribute(Attribute.MAX_HEALTH);
            if (max != null && !p.isDead())
                p.setHealth(Math.min(max.getValue(), p.getHealth() + plugin.num("reverse-technique.heal")));
            Fx.burst(Fx.mid(p), Particle.HEART, 6, 0.5);
            Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.8f);
            return false;
        }, () -> p.removePotionEffect(PotionEffectType.SLOWNESS));
    }

    private void simpleDomain(Player p) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        long now = System.currentTimeMillis();
        if (d.technique.isEmpty() || plugin.control.blocked(p) || d.cooldownLeft("simple", now) > 0) return;
        if (!d.spend(plugin.num("simple-domain.cost"))) { fail(p, "Not enough cursed energy"); return; }
        d.startCooldown("simple", now, plugin.integer("simple-domain.cooldown") * 1000L);
        plugin.domains.shelter(p, plugin.integer("simple-domain.seconds") * 1000L);
    }

    public void raiseInfinity(Player p) {
        infinity.put(p.getUniqueId(), plugin.ability("infinity", "absorb"));
        plugin.engine.forTicks(p.getUniqueId(), "infinity", (int) (plugin.ability("infinity", "seconds") * 20), age -> {
            if (age % 5 == 0) Fx.ring(p.getLocation().add(0, 1, 0), 1.3, Color.AQUA);
            return infinity.containsKey(p.getUniqueId());
        }, () -> infinity.remove(p.getUniqueId()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void absorb(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player p) || plugin.domains.sureHit()) return;
        Double pool = infinity.get(p.getUniqueId());
        if (pool == null) return;
        if (e.getDamager() instanceof Player attacker && attacker.getInventory().getItemInMainHand().getType().name().endsWith("_AXE")) {
            plugin.engine.stop(p.getUniqueId(), "infinity");
            Fx.sound(p.getLocation(), Sound.ITEM_SHIELD_BREAK, 1f);
            return;
        }
        double dealt = e.getFinalDamage();
        if (dealt <= pool) {
            infinity.put(p.getUniqueId(), pool - dealt);
            e.setCancelled(true);
        } else {
            e.setDamage(e.getDamage() * (dealt - pool) / dealt);
            plugin.engine.stop(p.getUniqueId(), "infinity");
        }
    }

    /** Blood Edge and Flowing Red Scale add to normal melee instead of replacing it. */
    public void onMelee(Player p, LivingEntity target) {
        if (!plugin.engine.has(p.getUniqueId(), "edge")) return;
        plugin.engine.stop(p.getUniqueId(), "edge");
        Fx.dust(Fx.mid(target), Color.MAROON, 20, 0.4, 1.5f);
        // Delayed past the vanilla invulnerability frames of the melee hit.
        plugin.engine.run(p.getUniqueId(), "edgecut", false, age -> {
            if (age < 11) return true;
            plugin.combat.hit(p, target, plugin.ability("edge", "damage"));
            return false;
        }, () -> {});
    }

    @EventHandler(ignoreCancelled = true)
    public void toggle(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (casting(p)) { castMode.remove(p.getUniqueId()); plugin.hud.flash(p, "Cast mode off"); }
        else if (p.isSneaking() && !plugin.data.get(p.getUniqueId()).technique.isEmpty()) castMode.add(p.getUniqueId());
        else return;
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void select(PlayerItemHeldEvent e) {
        if (!casting(e.getPlayer())) return;
        e.setCancelled(true);
        cast(e.getPlayer(), e.getNewSlot() + 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void passives(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && e.getCause() == EntityDamageEvent.DamageCause.FALL
                && plugin.data.get(p.getUniqueId()).technique.equals("shadows")) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void poison(EntityPotionEffectEvent e) {
        if (e.getEntity() instanceof Player p && e.getNewEffect() != null
                && e.getNewEffect().getType().equals(PotionEffectType.POISON)
                && plugin.data.get(p.getUniqueId()).technique.equals("blood")) e.setCancelled(true);
    }

    public void tickPlayers() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = plugin.data.get(p.getUniqueId());
            if (d.technique.isEmpty()) continue;
            double amount = plugin.num("energy.regen-per-second") / 2;
            if (plugin.combat.inCombat(p)) amount *= plugin.num("energy.combat-regen-multiplier");
            if (p.isSneaking() && d.technique.equals("speech")) amount *= plugin.num("passives.sneak-regen-multiplier");
            d.regen(amount, plugin.num("energy.max"));
            if (d.technique.equals("projection") && p.isSprinting())
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30, 0, true, false));
        }
    }

    public void reset(Player p) {
        castMode.remove(p.getUniqueId());
        infinity.remove(p.getUniqueId());
    }
}
