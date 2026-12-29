package dev.jjk.game;

import dev.jjk.JJKPlugin;
import dev.jjk.core.ControlGuard;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.potion.*;
import java.util.*;

/** Roots (movement), silences (abilities). Melee and eating always stay possible. */
public final class Control implements Listener {
    private record State(long until, boolean sleep) {}
    private final JJKPlugin plugin;
    private final ControlGuard guard = new ControlGuard();
    private final Map<UUID, State> rooted = new HashMap<>();
    private final Map<UUID, Long> silenced = new HashMap<>();

    public Control(JJKPlugin plugin) { this.plugin = plugin; }

    public boolean root(Player caster, LivingEntity target, long ms, boolean sleep) {
        if (!plugin.combat.canAffect(caster, target)) return false;
        if (target instanceof Player p) {
            String tech = plugin.data.get(p.getUniqueId()).technique;
            if (tech.equals("transfiguration")) ms = (long) (ms * plugin.num("passives.cc-multiplier"));
        }
        long now = System.currentTimeMillis();
        long granted = guard.grant(target.getUniqueId(), now, ms,
                plugin.integer("control.max-ms"), plugin.integer("control.immunity-ms"));
        if (granted == 0) return false;
        plugin.engine.interrupt(target.getUniqueId());
        if (target instanceof Player p) {
            rooted.put(p.getUniqueId(), new State(now + granted, sleep));
            if (sleep) p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, (int) (granted / 50), 0));
            plugin.hud.flash(p, sleep ? "Asleep: damage wakes you" : "Rooted");
        } else {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (granted / 50), 6));
        }
        return true;
    }

    public void silence(LivingEntity target, long ms) {
        plugin.engine.interrupt(target.getUniqueId());
        silenced.merge(target.getUniqueId(), System.currentTimeMillis() + ms, Math::max);
    }

    public boolean blocked(Player p) {
        long now = System.currentTimeMillis();
        State s = rooted.get(p.getUniqueId());
        return silenced.getOrDefault(p.getUniqueId(), 0L) > now || (s != null && s.until > now);
    }

    public void wake(UUID id) {
        State s = rooted.get(id);
        if (s != null && s.sleep) {
            rooted.remove(id);
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) p.removePotionEffect(PotionEffectType.DARKNESS);
        }
    }

    public void clear(UUID id) { rooted.remove(id); silenced.remove(id); }

    private boolean isRooted(Player p) {
        State s = rooted.get(p.getUniqueId());
        if (s == null) return false;
        if (s.until > System.currentTimeMillis()) return true;
        rooted.remove(p.getUniqueId());
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void move(PlayerMoveEvent e) {
        if (e instanceof PlayerTeleportEvent || !isRooted(e.getPlayer())) return;
        Location from = e.getFrom(), to = e.getTo();
        // Falling is allowed so a root never holds someone in mid-air.
        if (from.getX() == to.getX() && from.getZ() == to.getZ() && to.getY() <= from.getY()) return;
        Location fixed = to.clone();
        fixed.setX(from.getX()); fixed.setZ(from.getZ()); fixed.setY(Math.min(from.getY(), to.getY()));
        e.setTo(fixed);
    }

    @EventHandler(ignoreCancelled = true)
    public void pearl(PlayerTeleportEvent e) {
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL && isRooted(e.getPlayer())) e.setCancelled(true);
    }
}
