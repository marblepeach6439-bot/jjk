package dev.jjk.game;

import dev.jjk.JJKPlugin;
import dev.jjk.core.PlayerData;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;

public final class Lifecycle implements Listener {
    private final JJKPlugin plugin;
    public Lifecycle(JJKPlugin plugin) { this.plugin = plugin; }

    @EventHandler public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data.get(p.getUniqueId());
        if (d.technique.isEmpty() && plugin.getConfig().getBoolean("random-technique-on-join")) {
            d.technique = plugin.techniques.random("");
            d.chosen = true;
        }
        plugin.hud.show(p);
    }

    @EventHandler public void quit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        end(p);
        plugin.combat.forget(p.getUniqueId());
        plugin.hud.hide(p);
        plugin.data.unload(p.getUniqueId());
    }

    @EventHandler public void death(PlayerDeathEvent e) { end(e.getEntity()); }

    @EventHandler public void world(PlayerChangedWorldEvent e) { end(e.getPlayer()); }

    /** Cooldowns and the anti-stun immunity deliberately survive, so relogging resets nothing. */
    private void end(Player p) {
        plugin.domains.remove(p.getUniqueId());
        plugin.engine.stop(p.getUniqueId(), null);
        plugin.summons.removeAll(p.getUniqueId());
        plugin.control.clear(p.getUniqueId());
        plugin.abilities.reset(p);
    }
}
