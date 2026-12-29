package dev.blissre;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;

public class Items {
    enum Type {
        ENERGY_BOTTLE(Material.EXPERIENCE_BOTTLE, "Energy Bottle"),
        UPGRADER(Material.NETHER_STAR, "Gem Upgrader"),
        TRADER(Material.ECHO_SHARD, "Gem Trader"),
        FRAGMENT(Material.PRISMARINE_SHARD, "Gem Fragment"),
        REPAIR_KIT(Material.BEACON, "Repair Kit");
        final Material material; final String title;
        Type(Material m, String t) { material = m; title = t; }
    }

    private final BlissPlugin plugin;
    private final NamespacedKey itemKey, gemKey;

    Items(BlissPlugin plugin) {
        this.plugin = plugin;
        itemKey = new NamespacedKey(plugin, "item");
        gemKey = new NamespacedKey(plugin, "gem");
    }

    private static Component plain(String s, net.kyori.adventure.text.format.TextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    /** custom_model_data number used by the Bliss resource pack (Solstatecz). */
    private static int packNumber(PlayerData d) {
        int tier = d.tier >= 2 ? 1 : 0;   // tier 2 art is on the next number up
        if (d.energy <= 0) return 95 + tier;
        int base = switch (d.gem) {
            case FIRE -> 1;
            case LIFE -> 3;
            case PUFF -> 5;
            case SPEED -> 7;
            case STRENGTH -> 9;
            case WEALTH -> 11;
            case ASTRA -> 13;
            case FLUX -> 97;
        };
        int damage = Math.max(0, 5 - d.energy); // 0 pristine ... 4 ruined
        return base + damage * 20 + tier;
    }

    ItemStack create(Type type) {
        ItemStack item = new ItemStack(type.material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(type.title, NamedTextColor.AQUA));
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, type.name());
        if (plugin.getConfig().getBoolean("custom-textures", true))
            meta.setItemModel(new NamespacedKey("blissfx", type.name().toLowerCase()));
        item.setItemMeta(meta);
        return item;
    }

    ItemStack gem(PlayerData d) {
        ItemStack item = new ItemStack(d.tier >= 2 ? Material.PRISMARINE_SHARD : Material.AMETHYST_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(d.gem.title(), d.gem.color()));
        meta.lore(List.of(plain("Tier " + d.tier, NamedTextColor.GRAY), plain(d.stage(), NamedTextColor.GRAY)));
        meta.setEnchantmentGlintOverride(d.energy >= 10);
        meta.getPersistentDataContainer().set(gemKey, PersistentDataType.STRING, d.gem.name());
        if (plugin.getConfig().getBoolean("custom-textures", true)) meta.setCustomModelData(packNumber(d));
        item.setItemMeta(meta);
        return item;
    }

    Type type(ItemStack i) {
        if (i == null || !i.hasItemMeta()) return null;
        String s = i.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        return s == null ? null : Type.valueOf(s);
    }

    boolean isGem(ItemStack i) {
        return i != null && i.hasItemMeta() && i.getItemMeta().getPersistentDataContainer().has(gemKey);
    }

    /** True only for the gem this player currently owns, so old or duplicated gems are inert. */
    boolean isOwnGem(ItemStack i, PlayerData d) {
        return isGem(i) && d.gem.name().equals(i.getItemMeta().getPersistentDataContainer().get(gemKey, PersistentDataType.STRING));
    }

    /** Leaves the player with exactly one up to date gem. */
    void refresh(Player p) {
        PlayerData d = plugin.data.get(p.getUniqueId());
        PlayerInventory inv = p.getInventory();
        int slot = -1;
        for (int i = 0; i < inv.getSize(); i++) {
            if (!isGem(inv.getItem(i))) continue;
            if (slot == -1) slot = i; else inv.setItem(i, null);
        }
        if (isGem(p.getItemOnCursor())) p.setItemOnCursor(null);
        if (slot >= 0) inv.setItem(slot, gem(d));
        else if (inv.firstEmpty() >= 0) inv.addItem(gem(d));
        else { // full inventory: the item in the last hotbar slot is dropped, never deleted
            p.getWorld().dropItemNaturally(p.getLocation(), inv.getItem(8));
            inv.setItem(8, gem(d));
        }
    }

    void registerRecipes() {
        for (Type type : Type.values()) {
            ConfigurationSection s = plugin.getConfig().getConfigurationSection("recipes." + type.name().toLowerCase());
            if (s == null || s.getStringList("shape").isEmpty()) continue;
            NamespacedKey key = new NamespacedKey(plugin, type.name().toLowerCase());
            plugin.getServer().removeRecipe(key);
            try {
                ShapedRecipe r = new ShapedRecipe(key, create(type));
                r.shape(s.getStringList("shape").toArray(new String[0]));
                for (String k : s.getConfigurationSection("keys").getKeys(false)) {
                    String v = s.getString("keys." + k);
                    if (v.equals("FRAGMENT")) r.setIngredient(k.charAt(0), new RecipeChoice.ExactChoice(create(Type.FRAGMENT)));
                    else r.setIngredient(k.charAt(0), Material.valueOf(v));
                }
                plugin.getServer().addRecipe(r);
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Bad recipe for " + type + ": " + e.getMessage());
            }
        }
    }
}
