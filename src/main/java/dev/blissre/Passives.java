package dev.blissre;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Runs once per second. */
public class Passives {
    private final BlissPlugin plugin;
    private int seconds;

    Passives(BlissPlugin plugin) { this.plugin = plugin; }

    static boolean active(BlissPlugin plugin, Player p) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        if (d.disabled || d.energy <= 1) return false;
        if (plugin.abilities.nullified.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) return false;
        return plugin.items.isOwnGem(p.getInventory().getItemInMainHand(), d)
                || plugin.items.isOwnGem(p.getInventory().getItemInOffHand(), d);
    }

    void tick() {
        seconds++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = plugin.data.get(p.getUniqueId());
            boolean on = active(plugin, p);
            if (on) apply(p, d);
            enchants(p, d, on && d.tier >= 2);
            hud(p, d);
        }
        plugin.ritual.tick();
    }

    private void effect(Player p, PotionEffectType type, int level) {
        p.addPotionEffect(new PotionEffect(type, 60, level - 1, true, false, true));
    }

    private void apply(Player p, PlayerData d) {
        switch (d.gem) {
            case FIRE -> effect(p, PotionEffectType.FIRE_RESISTANCE, 1);
            case FLUX -> {
                p.removePotionEffect(PotionEffectType.WEAKNESS);
                p.removePotionEffect(PotionEffectType.SLOWNESS);
                p.removePotionEffect(PotionEffectType.HUNGER);
            }
            case LIFE -> {
                p.removePotionEffect(PotionEffectType.WITHER);
                int every = Math.max(1, plugin.getConfig().getInt("life-heal-every-seconds", 2));
                if (seconds % every == 0) p.heal(d.tier >= 2 ? 1.0 : 0.6);
            }
            case SPEED -> {
                effect(p, PotionEffectType.SPEED, d.tier);
                effect(p, PotionEffectType.DOLPHINS_GRACE, 1);
            }
            case STRENGTH -> effect(p, PotionEffectType.STRENGTH, d.tier);
            case WEALTH -> {
                effect(p, PotionEffectType.LUCK, d.tier);
                effect(p, PotionEffectType.HERO_OF_THE_VILLAGE, 1);
            }
            default -> { }
        }
    }

    private Object[][] grants(Gem gem, Material m) {
        String n = m.name();
        boolean tool = n.endsWith("_PICKAXE") || n.endsWith("_AXE") || n.endsWith("_SHOVEL") || n.endsWith("_HOE");
        boolean sword = n.endsWith("_SWORD");
        return switch (gem) {
            case FIRE -> m == Material.BOW ? new Object[][]{{Enchantment.FLAME, 1}}
                    : sword ? new Object[][]{{Enchantment.FIRE_ASPECT, 2}} : null;
            case PUFF -> m == Material.BOW ? new Object[][]{{Enchantment.POWER, 5}, {Enchantment.PUNCH, 2}}
                    : n.endsWith("_BOOTS") ? new Object[][]{{Enchantment.FEATHER_FALLING, 4}} : null;
            case SPEED -> tool ? new Object[][]{{Enchantment.EFFICIENCY, 5}} : null;
            case STRENGTH -> sword || n.endsWith("_AXE") ? new Object[][]{{Enchantment.SHARPNESS, 5}} : null;
            case WEALTH -> n.endsWith("_PICKAXE") ? new Object[][]{{Enchantment.FORTUNE, 3}, {Enchantment.MENDING, 1}}
                    : sword ? new Object[][]{{Enchantment.LOOTING, 3}, {Enchantment.MENDING, 1}}
                    : tool ? new Object[][]{{Enchantment.MENDING, 1}} : null;
            default -> null;
        };
    }

    /** Temporary enchants are tagged on the item with their previous level, then removed when no longer earned. */
    private void enchants(Player p, PlayerData d, boolean earned) {
        for (ItemStack item : p.getInventory().getContents()) {
            if (item == null || item.getType().isAir() || !item.hasItemMeta() && !earned) continue;
            Object[][] want = earned ? grants(d.gem, item.getType()) : null;
            ItemMeta meta = item.getItemMeta();
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            NamespacedKey marker = new NamespacedKey(plugin, "granted");
            String owner = pdc.get(marker, PersistentDataType.STRING);
            if (owner != null && (want == null || !owner.startsWith(d.gem.name() + ";"))) {
                for (String part : owner.substring(owner.indexOf(';') + 1).split(",")) {
                    String[] kv = part.split("=");
                    Enchantment e = Enchantment.getByKey(NamespacedKey.minecraft(kv[0]));
                    meta.removeEnchant(e);
                    int before = Integer.parseInt(kv[1]);
                    if (before > 0) meta.addEnchant(e, before, true);
                }
                pdc.remove(marker);
                item.setItemMeta(meta);
            } else if (owner == null && want != null) {
                StringBuilder record = new StringBuilder(d.gem.name()).append(';');
                boolean changed = false;
                for (Object[] w : want) {
                    Enchantment e = (Enchantment) w[0];
                    int level = (int) w[1], before = meta.getEnchantLevel(e);
                    if (before >= level) continue;
                    if (changed) record.append(',');
                    record.append(e.getKey().getKey()).append('=').append(before);
                    meta.addEnchant(e, level, true);
                    changed = true;
                }
                if (changed) {
                    pdc.set(marker, PersistentDataType.STRING, record.toString());
                    item.setItemMeta(meta);
                }
            }
        }
    }

    private void hud(Player p, PlayerData d) {
        if (!plugin.items.isOwnGem(p.getInventory().getItemInMainHand(), d)) return;
        StringBuilder s = new StringBuilder(d.gem.title() + " | " + d.stage());
        long now = System.currentTimeMillis();
        d.cooldowns.forEach((slot, ready) -> {
            if (ready > now) s.append(" | ").append(slot).append(": ").append((ready - now) / 1000 + 1).append('s');
        });
        p.sendActionBar(Component.text(s.toString(), d.gem.color()));
    }
}
