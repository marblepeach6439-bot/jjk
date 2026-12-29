package dev.jjk.game;

import dev.jjk.JJKPlugin;
import dev.jjk.core.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.*;

public final class Commands implements TabExecutor {
    private static final List<String> ADMIN = List.of("give", "remove", "reroll", "energy", "mastery", "cooldown", "reload", "info");
    private final JJKPlugin plugin;
    public Commands(JJKPlugin plugin) { this.plugin = plugin; }

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String sub = a.length == 0 ? "menu" : a[0].toLowerCase(Locale.ROOT);
        if (sub.equals("menu") && s instanceof Player p) { plugin.menus.main(p); return true; }
        if (sub.equals("cast") && s instanceof Player p && a.length == 2) {
            try { plugin.abilities.cast(p, Integer.parseInt(a[1])); }
            catch (NumberFormatException e) { s.sendMessage("§c/jjk cast <1-9>"); }
            return true;
        }
        if (!ADMIN.contains(sub)) return false;
        if (!s.hasPermission("jjk.admin")) { s.sendMessage("§cNo permission."); return true; }
        if (sub.equals("reload")) { plugin.reloadConfig(); s.sendMessage("JJK reloaded."); return true; }
        int at = sub.equals("cooldown") ? 2 : 1;
        Player p = a.length > at ? Bukkit.getPlayerExact(a[at]) : sub.equals("info") && s instanceof Player self ? self : null;
        if (p == null) { s.sendMessage("§cPlayer not found."); return true; }
        PlayerData d = plugin.data.get(p.getUniqueId());
        switch (sub) {
            case "give" -> {
                if (a.length < 3 || plugin.techniques.get(a[2]) == null) { s.sendMessage("§cTechniques: " + plugin.techniques.ids()); return true; }
                change(p, d, a[2]);
            }
            case "remove" -> change(p, d, "");
            case "reroll" -> change(p, d, plugin.techniques.random(d.technique));
            case "cooldown" -> {
                if (!a[1].equalsIgnoreCase("reset")) return false;
                d.cooldowns.clear();
            }
            case "energy", "mastery" -> {
                if (a.length < 4 || !(a[2].equals("set") || a[2].equals("add"))) { s.sendMessage("§c/jjk " + sub + " <player> <set|add> <amount>"); return true; }
                double amount;
                try { amount = Double.parseDouble(a[3]); }
                catch (NumberFormatException e) { s.sendMessage("§cNot a number."); return true; }
                if (!Double.isFinite(amount)) return true;
                if (sub.equals("energy")) d.energy = Math.max(0, Math.min(plugin.num("energy.max"), (a[2].equals("add") ? d.energy : 0) + amount));
                else d.xp = (int) Math.max(0, Math.min(1_000_000, (a[2].equals("add") ? d.xp : 0) + amount));
            }
            default -> {}
        }
        plugin.data.save(d);
        s.sendMessage(p.getName() + ": " + (d.technique.isEmpty() ? "none" : d.technique) + ", energy " + (int) d.energy
                + ", mastery " + plugin.abilities.level(d) + " (" + d.xp + " xp)");
        return true;
    }

    private void change(Player p, PlayerData d, String technique) {
        plugin.domains.remove(p.getUniqueId());
        plugin.engine.stop(p.getUniqueId(), null);
        plugin.summons.removeAll(p.getUniqueId());
        plugin.abilities.reset(p);
        d.technique = technique;
        d.chosen = !technique.isEmpty();
    }

    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> options = new ArrayList<>();
        boolean admin = s.hasPermission("jjk.admin");
        if (a.length == 1) { options.add("menu"); options.add("cast"); if (admin) options.addAll(ADMIN); }
        else if (!admin) return List.of();
        else if (a.length == 2 && a[0].equals("cooldown")) options.add("reset");
        else if (a.length == 2 || (a.length == 3 && a[0].equals("cooldown"))) Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
        else if (a.length == 3 && a[0].equals("give")) options.addAll(plugin.techniques.ids());
        else if (a.length == 3 && (a[0].equals("energy") || a[0].equals("mastery"))) options.addAll(List.of("set", "add"));
        String typed = a[a.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
