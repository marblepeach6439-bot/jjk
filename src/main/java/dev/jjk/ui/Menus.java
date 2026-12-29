package dev.jjk.ui;

import dev.jjk.JJKPlugin;
import dev.jjk.core.PlayerData;
import dev.jjk.tech.Technique;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.*;
import java.util.function.Consumer;

public final class Menus implements Listener {
    private static final class Menu implements InventoryHolder {
        final Inventory inventory;
        final Map<Integer, Consumer<ClickType>> clicks = new HashMap<>();
        Menu(String title, int rows) { inventory = Bukkit.createInventory(this, rows * 9, Component.text(title)); }
        @Override public Inventory getInventory() { return inventory; }
        void put(int slot, ItemStack item, Consumer<ClickType> click) {
            inventory.setItem(slot, item);
            if (click != null) clicks.put(slot, click);
        }
    }
    private final JJKPlugin plugin;
    public Menus(JJKPlugin plugin) { this.plugin = plugin; }

    private static ItemStack item(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text("§d" + name));
        List<Component> lines = new ArrayList<>();
        for (String text : lore) {
            StringBuilder line = new StringBuilder();
            for (String word : text.split(" ")) {
                if (line.length() + word.length() > 36) { lines.add(Component.text("§7" + line.toString().trim())); line.setLength(0); }
                line.append(word).append(' ');
            }
            lines.add(Component.text("§7" + line.toString().trim()));
        }
        meta.lore(lines);
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }

    public void main(Player p) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        Technique t = plugin.techniques.get(d.technique);
        Menu m = new Menu("Jujutsu", 3);
        m.put(10, item(t == null ? Material.NETHER_STAR : t.icon(), t == null ? "Choose a technique" : t.title(),
                t == null ? "Click to select" : t.passive(), t == null ? "" : "Weakness: " + t.weakness()), c -> select(p));
        m.put(12, item(Material.BOOK, "Abilities and cooldowns", "Costs, cooldowns and unlocks"), c -> abilities(p));
        m.put(14, item(Material.AMETHYST_SHARD, "Cursed energy", (int) d.energy + " / " + plugin.integer("energy.max"),
                "Regen " + plugin.num("energy.regen-per-second") + " per second, slower in combat",
                "Sneak + F: cast mode. Number keys cast; 8 Simple Domain, 9 heal."), null);
        m.put(16, item(Material.EXPERIENCE_BOTTLE, "Progression", "Mastery " + plugin.abilities.level(d), "XP " + d.xp,
                "Kills " + d.stat("kills") + "/" + plugin.integer("challenges.kills"),
                "Black Flashes " + d.stat("black_flashes") + "/" + plugin.integer("challenges.black_flashes"),
                "Casts " + d.stat("casts") + "/" + plugin.integer("challenges.casts")), null);
        if (p.hasPermission("jjk.admin")) m.put(22, item(Material.COMPARATOR, "Admin configuration"), c -> admin(p, 0));
        p.openInventory(m.inventory);
    }

    private void select(Player p) {
        Menu m = new Menu("Choose your technique", 2);
        int slot = 0;
        for (Technique t : plugin.techniques.all()) {
            m.put(slot++, item(t.icon(), t.title(), t.passive(), "Weakness: " + t.weakness()), c -> {
                PlayerData d = plugin.data.get(p.getUniqueId());
                if (d.chosen || !plugin.getConfig().getBoolean("allow-first-choice")) {
                    p.sendMessage("§cOnly an admin reroll can change your technique.");
                } else {
                    d.technique = t.id();
                    d.chosen = true;
                    plugin.data.save(d);
                }
                main(p);
            });
        }
        p.openInventory(m.inventory);
    }

    private void abilities(Player p) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        Technique t = plugin.techniques.get(d.technique);
        if (t == null) return;
        Menu m = new Menu(t.title() + " abilities", 2);
        for (int i = 0; i < t.abilities().size(); i++) {
            var a = t.abilities().get(i);
            boolean open = plugin.abilities.level(d) >= plugin.ability(a.id(), "unlock");
            m.put(i, item(open ? t.icon() : Material.GRAY_DYE, (i + 1) + ". " + a.name(), a.info(),
                    "Energy " + Math.round(plugin.abilities.cost(d, a.id())),
                    "Cooldown " + (int) plugin.ability(a.id(), "cooldown") + "s, remaining "
                            + d.cooldownLeft(a.id(), System.currentTimeMillis()) / 1000 + "s",
                    open ? "Unlocked" : "Needs mastery " + (int) plugin.ability(a.id(), "unlock")), null);
        }
        m.put(17, item(Material.ARROW, "Back"), c -> main(p));
        p.openInventory(m.inventory);
    }

    private void admin(Player p, int page) {
        if (!p.hasPermission("jjk.admin")) return;
        List<String> ids = new ArrayList<>(plugin.getConfig().getConfigurationSection("abilities").getKeys(false));
        Menu m = new Menu("JJK admin", 6);
        for (int i = 0; i < 45 && page * 45 + i < ids.size(); i++) {
            String id = ids.get(page * 45 + i);
            m.put(i, item(Material.PAPER, id, "Click to edit"), c -> edit(p, id));
        }
        m.put(49, item(Material.ARROW, "Back"), c -> main(p));
        p.openInventory(m.inventory);
    }

    private void edit(Player p, String id) {
        if (!p.hasPermission("jjk.admin")) return;
        Menu m = new Menu("Edit " + id, 3);
        String[] keys = {"damage", "cost", "cooldown"};
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i], path = "abilities." + id + "." + key;
            m.put(11 + i * 2, item(Material.COMPARATOR, key + ": " + plugin.num(path),
                    "Left +1, right -1, shift for 5"), c -> {
                if (!p.hasPermission("jjk.admin")) return;
                double step = (c.isShiftClick() ? 5 : 1) * (c.isRightClick() ? -1 : 1);
                double limit = key.equals("damage") ? plugin.num("combat.max-hit") : 3600;
                plugin.getConfig().set(path, Math.max(0, Math.min(limit, plugin.num(path) + step)));
                plugin.saveConfig();
                edit(p, id);
            });
        }
        m.put(22, item(Material.ARROW, "Back"), c -> admin(p, 0));
        p.openInventory(m.inventory);
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu m)) return;
        e.setCancelled(true);
        Consumer<ClickType> action = m.clicks.get(e.getRawSlot());
        // Opening another inventory inside a click event is unsafe, so wait a tick.
        if (action != null) Bukkit.getScheduler().runTask(plugin, () -> action.accept(e.getClick()));
    }

    @EventHandler public void drag(InventoryDragEvent e) {
        if (e.getInventory().getHolder(false) instanceof Menu) e.setCancelled(true);
    }

    public void close(Player p) {
        if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) p.closeInventory();
    }
}
