package dev.jjk.ui;

import dev.jjk.JJKPlugin;
import dev.jjk.core.PlayerData;
import dev.jjk.tech.Technique;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.boss.*;
import org.bukkit.entity.Player;
import java.util.*;

public final class Hud {
    private final JJKPlugin plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Long> flashed = new HashMap<>();

    public Hud(JJKPlugin plugin) { this.plugin = plugin; }

    public void show(Player p) {
        BossBar bar = bars.computeIfAbsent(p.getUniqueId(),
                k -> Bukkit.createBossBar("Cursed Energy", BarColor.PURPLE, BarStyle.SEGMENTED_10));
        bar.addPlayer(p);
    }

    public void flash(Player p, String text) {
        flashed.put(p.getUniqueId(), System.currentTimeMillis() + 1500);
        p.sendActionBar(Component.text(text, NamedTextColor.LIGHT_PURPLE));
    }

    public void update() {
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            BossBar bar = bars.get(p.getUniqueId());
            if (bar == null) continue;
            PlayerData d = plugin.data.get(p.getUniqueId());
            Technique t = plugin.techniques.get(d.technique);
            bar.setVisible(t != null);
            if (t == null) continue;
            double max = plugin.num("energy.max");
            bar.setProgress(Math.max(0, Math.min(1, d.energy / max)));
            bar.setTitle(t.title() + " · Cursed Energy " + (int) d.energy + "/" + (int) max);
            if (!plugin.abilities.casting(p) || flashed.getOrDefault(p.getUniqueId(), 0L) > now) continue;
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < t.abilities().size(); i++) {
                var a = t.abilities().get(i);
                long left = d.cooldownLeft(a.id(), now);
                line.append(i + 1).append(' ').append(a.name()).append(left > 0 ? " " + (left + 999) / 1000 + "s" : "").append("  ");
            }
            p.sendActionBar(Component.text(line + "8 Simple  9 Heal", NamedTextColor.WHITE));
        }
    }

    public void hide(Player p) {
        BossBar bar = bars.remove(p.getUniqueId());
        if (bar != null) bar.removeAll();
        flashed.remove(p.getUniqueId());
    }

    public void clear() {
        bars.values().forEach(BossBar::removeAll);
        bars.clear();
    }
}
