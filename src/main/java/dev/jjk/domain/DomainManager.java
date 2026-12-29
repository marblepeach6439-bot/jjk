package dev.jjk.domain;

import dev.jjk.JJKPlugin;
import dev.jjk.core.ClashResolver;
import dev.jjk.core.PlayerData;
import dev.jjk.game.Fx;
import dev.jjk.tech.TenShadows;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.potion.*;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;

public final class DomainManager implements Listener {
    private final JJKPlugin plugin;
    private final Map<UUID, Domain> domains = new LinkedHashMap<>();
    private final Map<UUID, Long> shelter = new HashMap<>();
    private boolean sureHit;

    public DomainManager(JJKPlugin plugin) { this.plugin = plugin; }

    public boolean sureHit() { return sureHit; }

    public boolean open(Player p, DomainType type) {
        if (domains.containsKey(p.getUniqueId())) return false;
        Location center = p.getLocation();
        double reach = plugin.num("domain.clash-distance");
        List<Domain> near = domains.values().stream().filter(d -> d.center.getWorld().equals(center.getWorld())
                && d.center.distanceSquared(center) <= reach * reach).toList();
        if (near.size() > 1 || (near.size() == 1 && near.get(0).clash != null)) return false;
        double radius = plugin.ability(type.ability, "range");
        float size = (float) radius * 1.4f;
        BlockDisplay floor = center.getWorld().spawn(new Location(center.getWorld(), center.getX(), center.getY(), center.getZ()),
                BlockDisplay.class, d -> {
                    d.setPersistent(false);
                    d.setBlock(type.floor.createBlockData());
                    d.setTransformation(new Transformation(new Vector3f(-size / 2, 0.02f, -size / 2), new Quaternionf(),
                            new Vector3f(size, 0.03f, size), new Quaternionf()));
                });
        Domain domain = new Domain(p.getUniqueId(), type, center, radius,
                (int) (plugin.ability(type.ability, "seconds") * 20), floor);
        domains.put(p.getUniqueId(), domain);
        Fx.sound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f);
        announce(domain, "Domain Expansion: " + type.title);
        if (!near.isEmpty()) {
            Clash clash = new Clash(near.get(0), domain);
            near.get(0).clash = clash;
            domain.clash = clash;
            announce(domain, "DOMAIN CLASH: sneak on each cue and pressure your rival");
        }
        if (type == DomainType.GARDEN && !plugin.summons.has(p.getUniqueId(), "Divine Dog"))
            ((TenShadows) plugin.techniques.get("shadows")).dogs(p);
        return true;
    }

    private void announce(Domain d, String text) {
        for (Player p : d.center.getWorld().getPlayers())
            if (p.getLocation().distanceSquared(d.center) < 2500) plugin.hud.flash(p, text);
    }

    public void shelter(Player p, long ms) {
        shelter.put(p.getUniqueId(), System.currentTimeMillis() + ms);
        Fx.ring(p.getLocation(), 2, Color.AQUA);
        plugin.hud.flash(p, "Simple Domain");
    }

    /** Feeds clash scores and the "hurt the caster to collapse it" counter. */
    public void damaged(Player attacker, LivingEntity victim, double amount) {
        Domain d = domains.get(victim.getUniqueId());
        if (d == null) return;
        if (d.clash != null) {
            Domain rival = d.clash.first == d ? d.clash.second : d.clash.first;
            if (rival.owner.equals(attacker.getUniqueId())) d.clash.damage[d.clash.first == rival ? 0 : 1] += amount;
        } else d.ownerDamage += amount;
    }

    @EventHandler(ignoreCancelled = true)
    public void sneak(PlayerToggleSneakEvent e) {
        Domain d = domains.get(e.getPlayer().getUniqueId());
        if (d == null || d.clash == null || !e.isSneaking()) return;
        Clash c = d.clash;
        int side = c.first == d ? 0 : 1, pulse = c.pulse();
        // Spamming sneak never counts: there must be a quiet half second before the press.
        boolean calm = plugin.ticks() - c.lastSneak[side] > 10;
        c.lastSneak[side] = plugin.ticks();
        if (pulse >= 0 && calm && c.answered[side] != pulse) { c.answered[side] = pulse; c.pulses[side]++; }
    }

    public void tick() {
        for (Domain d : List.copyOf(domains.values())) {
            if (domains.get(d.owner) != d) continue;
            Player owner = Bukkit.getPlayer(d.owner);
            if (owner == null || owner.isDead() || !owner.getWorld().equals(d.center.getWorld())
                    || owner.getLocation().distance(d.center) > d.radius + 1
                    || d.ownerDamage >= plugin.num("domain.collapse-damage")) { remove(d.owner); continue; }
            if (d.age++ % 10 == 0) draw(d);
            if (d.clash != null) { if (d.clash.first == d) clash(d.clash); continue; }
            if (--d.remaining <= 0) { remove(d.owner); continue; }
            apply(owner, d);
        }
    }

    private void draw(Domain d) {
        for (int h = 0; h <= 4; h += 2)
            Fx.ring(d.center.clone().add(0, h, 0), Math.sqrt(Math.max(1, d.radius * d.radius - h * h * 4)), d.type.color);
        double spin = d.age / 20.0;
        for (int i = 0; i < 4; i++) {
            double a = spin + i * Math.PI / 2;
            Fx.dust(d.center.clone().add(Math.cos(a) * d.radius / 2, 3, Math.sin(a) * d.radius / 2), d.type.color, 4, 0.2, 2f);
        }
    }

    private void clash(Clash c) {
        c.age++;
        Player a = Bukkit.getPlayer(c.first.owner), b = Bukkit.getPlayer(c.second.owner);
        if (a == null || b == null) return;
        if (c.age % 5 == 0) {
            String cue = c.pulse() >= 0 ? "SNEAK NOW" : "Domain clash...";
            plugin.hud.flash(a, cue);
            plugin.hud.flash(b, cue);
        }
        if (c.age < plugin.integer("domain.clash-seconds") * 20) return;
        var result = ClashResolver.resolve(side(c, 0, a), side(c, 1, b), plugin.num("domain.clash-draw-margin"));
        if (result == ClashResolver.Result.DRAW) { remove(a.getUniqueId()); remove(b.getUniqueId()); }
        else remove(result == ClashResolver.Result.FIRST ? b.getUniqueId() : a.getUniqueId());
    }

    private ClashResolver.Side side(Clash c, int i, Player p) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        return new ClashResolver.Side(c.damage[i], c.pulses[i], d.energy / plugin.num("energy.max"),
                plugin.abilities.level(d) / 5.0);
    }

    private void apply(Player owner, Domain d) {
        long now = System.currentTimeMillis();
        for (Player p : d.center.getWorld().getPlayers()) {
            UUID id = p.getUniqueId();
            if (p.equals(owner) || d.escaped.contains(id) || !plugin.combat.canAffect(owner, p)) continue;
            double distance = p.getLocation().distance(d.center);
            if (distance <= d.radius) d.captured.add(id);
            if (!d.captured.contains(id)) continue;
            if (d.type.barrier && hold(p, d, distance)) continue;
            if (distance > d.radius) continue;
            if (shelter.getOrDefault(id, 0L) > now) continue;
            effect(owner, p, d);
        }
        for (LivingEntity mob : plugin.combat.around(owner, d.center, d.radius))
            if (!(mob instanceof Player)) effect(owner, mob, d);
        if (d.type == DomainType.GARDEN && d.age % 20 == 0)
            plugin.data.get(d.owner).regen(3, plugin.num("energy.max"));
    }

    /** Barrier: hold sneak at the edge to break through. Teleporting far away also escapes. */
    private boolean hold(Player p, Domain d, double distance) {
        UUID id = p.getUniqueId();
        if (distance > d.radius + 4) { d.escaped.add(id); return true; }
        if (distance < d.radius - 1.5 || !p.isSneaking()) d.escaping.remove(id);
        else if (d.escaping.merge(id, 1, Integer::sum) >= plugin.integer("domain.escape-ticks")) {
            d.escaped.add(id);
            Fx.sound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.6f);
            return true;
        }
        if (distance > d.radius) {
            Vector back = p.getLocation().toVector().subtract(d.center.toVector()).normalize().multiply(d.radius - 0.7);
            Location to = d.center.clone().add(back);
            to.setY(p.getLocation().getY());
            to.setYaw(p.getLocation().getYaw());
            to.setPitch(p.getLocation().getPitch());
            if (to.getBlock().isPassable()) p.teleport(to);
            else d.escaped.add(id);
            plugin.hud.flash(p, "Hold sneak at the edge to escape");
        }
        return false;
    }

    private void effect(Player owner, LivingEntity t, Domain d) {
        String id = d.type.ability;
        boolean interval = plugin.ability(id, "interval") > 0 && d.age % (int) plugin.ability(id, "interval") == 0;
        switch (d.type) {
            case SHRINE -> {
                if (interval) { Fx.burst(Fx.mid(t), Particle.SWEEP_ATTACK, 3, 0.6); strike(owner, t, plugin.ability(id, "damage")); }
            }
            case VOID -> {
                if (d.stunned.add(t.getUniqueId())) {
                    long ms = (long) plugin.ability(id, "stun-ms");
                    if (plugin.control.root(owner, t, ms, false)) plugin.control.silence(t, ms);
                }
                if (d.age % 20 == 0) {
                    potion(t, PotionEffectType.DARKNESS, 0);
                    potion(t, PotionEffectType.SLOWNESS, 0);
                    if (t instanceof Player p) {
                        PlayerData data = plugin.data.get(p.getUniqueId());
                        data.spend(Math.min(5, data.energy));
                    }
                }
            }
            case GARDEN -> {
                if (d.age % 20 == 0) potion(t, PotionEffectType.SLOWNESS, 1);
                if (interval) { Fx.dust(t.getLocation(), Color.BLACK, 25, 0.5, 2f); plugin.control.root(owner, t, 700, false); }
            }
            case PERFECTION -> {
                if (d.age % 20 == 0) potion(t, PotionEffectType.WEAKNESS, 0);
                if (interval) { Fx.burst(Fx.mid(t), Particle.SOUL, 10, 0.5); strike(owner, t, plugin.ability(id, "damage")); }
            }
        }
    }

    private void potion(LivingEntity t, PotionEffectType type, int amplifier) {
        t.addPotionEffect(new PotionEffect(type, 40, amplifier));
    }

    private void strike(Player owner, LivingEntity t, double damage) {
        sureHit = true;
        try { plugin.combat.hit(owner, t, damage); }
        finally { sureHit = false; }
    }

    public void remove(UUID owner) {
        Domain d = domains.remove(owner);
        if (d == null) return;
        d.floor.remove();
        Fx.sound(d.center, Sound.BLOCK_GLASS_BREAK, 0.5f);
        if (d.clash != null) {
            Domain other = d.clash.first == d ? d.clash.second : d.clash.first;
            other.clash = null;
            other.remaining = Math.max(20, other.remaining - plugin.integer("domain.winner-seconds-penalty") * 20);
        }
    }

    public void clear() {
        domains.values().forEach(d -> d.floor.remove());
        domains.clear();
    }
}
