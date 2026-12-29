package dev.blissre;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import java.util.*;

public class Commands implements TabExecutor {
    static Map<UUID, List<EntitySnapshot>> souls;
    private final BlissPlugin plugin;

    Commands(BlissPlugin plugin) { this.plugin = plugin; }

    static final class Pockets implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }

        static void open(BlissPlugin plugin, Player p) {
            PlayerData d = plugin.data.get(p.getUniqueId());
            Pockets holder = new Pockets();
            holder.inventory = Bukkit.createInventory(holder, InventoryType.DISPENSER, Component.text("Pockets"));
            holder.inventory.setContents(d.pockets.clone());
            p.openInventory(holder.inventory);
        }
    }

    private void msg(CommandSender s, String text) { s.sendMessage(Component.text(text)); }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String sub = a.length == 0 ? "info" : a[0].toLowerCase();
        if (sub.equals("pool")) { msg(s, "Energy pool: " + plugin.data.pool); return true; }
        if (List.of("give", "set", "reset", "disable", "progression").contains(sub)) return admin(s, sub, a);
        if (!(s instanceof Player p)) { msg(s, "Players only."); return true; }
        PlayerData d = plugin.data.get(p.getUniqueId());
        boolean wealth2 = d.gem == Gem.WEALTH && d.tier >= 2 && Passives.active(plugin, p);
        switch (sub) {
            case "info" -> msg(p, d.gem.title() + " | Tier " + d.tier + " | " + d.stage() + " (" + d.energy + "/10)");
            case "withdraw" -> {
                if (d.energy <= 1) { msg(p, "Not enough energy."); break; }
                if (p.getInventory().firstEmpty() < 0) { msg(p, "Inventory full."); break; }
                d.energy--;
                p.getInventory().addItem(plugin.items.create(Items.Type.ENERGY_BOTTLE));
                plugin.items.refresh(p);
                plugin.data.save();
            }
            case "trust", "untrust" -> {
                Player other = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (other == null) { msg(p, "That player is not online."); break; }
                if (sub.equals("trust")) d.trusted.add(other.getUniqueId()); else d.trusted.remove(other.getUniqueId());
                msg(p, "Updated trust for " + other.getName());
            }
            case "trustedlist" -> msg(p, "Trusted: " + String.join(", ", d.trusted.stream()
                    .map(id -> String.valueOf(Bukkit.getOfflinePlayer(id).getName())).toList()));
            case "ability" -> {
                if (a.length > 1 && a[1].matches("[1-4]")) {
                    if (plugin.items.isOwnGem(p.getInventory().getItemInMainHand(), d)) plugin.abilities.use(p, Integer.parseInt(a[1]));
                    else msg(p, "Hold your gem.");
                }
            }
            case "tag", "spook" -> plugin.abilities.projectionAction(p, sub.equals("tag"));
            case "souls" -> msg(p, "Captured: " + souls.getOrDefault(p.getUniqueId(), List.of()).stream()
                    .map(x -> x.getEntityType().name()).toList());
            case "release" -> {
                List<EntitySnapshot> list = souls.get(p.getUniqueId());
                if (d.gem != Gem.ASTRA || list == null || list.isEmpty()) { msg(p, "No souls."); break; }
                list.remove(0).createEntity(p.getLocation());
            }
            case "pockets" -> { if (wealth2) Commands.Pockets.open(plugin, p); else msg(p, "Needs an active Tier 2 Wealth gem."); }
            case "autosmelt" -> { if (wealth2) { d.autoSmelt = !d.autoSmelt; msg(p, "Auto-smelt: " + d.autoSmelt); } }
            default -> msg(p, "/bliss info|pool|withdraw|trust|untrust|trustedlist|ability|tag|spook|souls|release|pockets|autosmelt");
        }
        return true;
    }

    private boolean admin(CommandSender s, String sub, String[] a) {
        if (!s.hasPermission("bliss.admin")) { msg(s, "No permission."); return true; }
        try {
            if (sub.equals("progression")) {
                plugin.getConfig().set("progression", Math.max(1, Math.min(3, Integer.parseInt(a[1]))));
                plugin.saveConfig();
                return true;
            }
            Player p = Objects.requireNonNull(Bukkit.getPlayerExact(a[1]));
            PlayerData d = plugin.data.get(p.getUniqueId());
            switch (sub) {
                case "give" -> p.getInventory().addItem(plugin.items.create(Items.Type.valueOf(a[2].toUpperCase())));
                case "set" -> {
                    switch (a[2].toLowerCase()) {
                        case "gem" -> { plugin.abilities.cancel(p); d.gem = Gem.valueOf(a[3].toUpperCase()); d.cooldowns.clear(); }
                        case "energy" -> d.energy = Math.max(0, Math.min(10, Integer.parseInt(a[3])));
                        case "tier" -> d.tier = Math.max(1, Math.min(2, Integer.parseInt(a[3])));
                        default -> throw new IllegalArgumentException();
                    }
                }
                case "reset" -> d.cooldowns.clear();
                case "disable" -> d.disabled = !d.disabled;
                default -> { }
            }
            plugin.items.refresh(p);
            plugin.data.save();
            msg(s, "Done.");
        } catch (RuntimeException e) {
            msg(s, "Usage: /bliss give <player> <item> | set <player> gem|energy|tier <value> | reset <player> | disable <player> | progression <1-3>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (a.length != 1) return null;
        return java.util.stream.Stream.of("info", "pool", "withdraw", "trust", "untrust", "trustedlist", "ability",
                "tag", "spook", "souls", "release", "pockets", "autosmelt", "give", "set", "reset", "disable", "progression")
                .filter(x -> x.startsWith(a[0].toLowerCase())).toList();
    }
}
