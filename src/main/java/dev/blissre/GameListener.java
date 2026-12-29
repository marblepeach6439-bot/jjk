package dev.blissre;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.util.List;

public class GameListener implements Listener {
    private final BlissPlugin plugin;

    GameListener(BlissPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        NamespacedKey key = new NamespacedKey(plugin, "projecting");
        String mode = p.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (mode != null) { // server stopped mid projection
            p.setGameMode(GameMode.valueOf(mode));
            p.getPersistentDataContainer().remove(key);
        }
        for (var type : Items.Type.values())
            p.discoverRecipe(new NamespacedKey(plugin, type.name().toLowerCase()));
        plugin.items.refresh(p);
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        plugin.abilities.cancel(e.getPlayer());
        plugin.data.save();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void death(PlayerDeathEvent e) {
        Player victim = e.getPlayer();
        plugin.abilities.cancel(victim);
        e.getDrops().removeIf(plugin.items::isGem);
        PlayerData d = plugin.data.get(victim.getUniqueId());
        if (d.energy <= 0) return;
        d.energy--;
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            plugin.data.pool++;
        } else {
            PlayerData k = plugin.data.get(killer.getUniqueId());
            if (k.energy >= 10) {
                victim.getWorld().dropItemNaturally(victim.getLocation(), plugin.items.create(Items.Type.ENERGY_BOTTLE));
            } else if (k.energy == 0) {
                plugin.data.pool++; // Broken gems need the ritual (assumed for kills)
            } else {
                k.energy++;
                plugin.items.refresh(killer);
            }
        }
        plugin.data.save();
    }

    @EventHandler
    public void respawn(PlayerRespawnEvent e) {
        Bukkit.getScheduler().runTask(plugin, () -> plugin.items.refresh(e.getPlayer()));
    }

    @EventHandler
    public void drop(PlayerDropItemEvent e) {
        if (plugin.items.isGem(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    /** Gems may only be moved around the player's own inventory. */
    @EventHandler
    public void click(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getType() == InventoryType.CRAFTING) return;
        ItemStack hotbar = e.getHotbarButton() >= 0 ? e.getWhoClicked().getInventory().getItem(e.getHotbarButton()) : null;
        ItemStack off = e.getClick() == ClickType.SWAP_OFFHAND ? e.getWhoClicked().getInventory().getItemInOffHand() : null;
        if (plugin.items.isGem(e.getCurrentItem()) || plugin.items.isGem(e.getCursor())
                || plugin.items.isGem(hotbar) || plugin.items.isGem(off)) e.setCancelled(true);
    }

    @EventHandler
    public void closePockets(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Commands.Pockets)) return;
        ItemStack[] contents = e.getInventory().getContents();
        plugin.data.get(e.getPlayer().getUniqueId()).pockets = java.util.Arrays.copyOf(contents, 9);
        plugin.data.save();
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (plugin.items.isGem(e.getOldCursor()) && e.getView().getTopInventory().getType() != InventoryType.CRAFTING)
            e.setCancelled(true);
    }

    @EventHandler
    public void craft(PrepareItemCraftEvent e) {
        boolean ours = e.getRecipe() instanceof org.bukkit.Keyed k && k.getKey().getNamespace().equals("blissrecreation");
        if (ours && plugin.getConfig().getInt("progression", 3) < 3) e.getInventory().setResult(null);
        if (ours) return;
        for (ItemStack i : e.getInventory().getMatrix())
            if (plugin.items.isGem(i) || plugin.items.type(i) != null) e.getInventory().setResult(null);
    }

    @EventHandler
    public void interact(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !e.getAction().isRightClick()) return;
        Player p = e.getPlayer();
        ItemStack item = e.getItem();
        PlayerData d = plugin.data.get(p.getUniqueId());

        if (plugin.items.isOwnGem(item, d)) {
            e.setCancelled(true);
            if (plugin.abilities.releaseCharge(p)) return;
            int slot = p.isSneaking() ? 2 : d.gem == Gem.STRENGTH ? plugin.abilities.strengthSlot(p) : 1;
            plugin.abilities.use(p, slot);
            return;
        }
        Items.Type type = plugin.items.type(item);
        if (type == null) return;
        e.setCancelled(true);
        if (plugin.getConfig().getInt("progression", 3) < 2) { Abilities.say(p, "Not unlocked yet."); return; }
        boolean used = switch (type) {
            case ENERGY_BOTTLE -> {
                if (d.energy <= 0 || d.energy >= 10) yield false;
                d.energy++;
                yield true;
            }
            case UPGRADER -> {
                if (d.tier >= 2) yield false;
                d.tier = 2;
                yield true;
            }
            case TRADER -> {
                plugin.abilities.cancel(p);
                List<Gem> options = new java.util.ArrayList<>(List.of(Gem.values()));
                options.remove(d.gem);
                d.gem = options.get(new java.util.Random().nextInt(options.size()));
                d.cooldowns.clear();
                p.showTitle(net.kyori.adventure.title.Title.title(
                        net.kyori.adventure.text.Component.text(d.gem.title(), d.gem.color()),
                        net.kyori.adventure.text.Component.empty()));
                yield true;
            }
            case REPAIR_KIT -> {
                Block clicked = e.getClickedBlock();
                if (clicked == null) yield false;
                Block spot = clicked.getRelative(e.getBlockFace());
                yield spot.getType().isAir() && plugin.ritual.start(spot);
            }
            case FRAGMENT -> false;
        };
        if (used) {
            item.setAmount(item.getAmount() - 1);
            plugin.items.refresh(p);
            plugin.data.save();
        }
    }

    /** F = third ability, sneak + F = fourth. */
    @EventHandler
    public void swap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data.get(p.getUniqueId());
        // getOffHandItem is what is currently in the main hand
        if (!plugin.items.isOwnGem(e.getOffHandItem(), d)) return;
        e.setCancelled(true);
        if (d.gem == Gem.LIFE || d.gem == Gem.PUFF || d.gem == Gem.FLUX) {
            Abilities.say(p, d.gem.title() + " has no F ability.");
            return;
        }
        int slot = p.isSneaking() ? 4 : 3;
        if (d.gem == Gem.STRENGTH) slot = 2; // Chad Strength
        plugin.abilities.use(p, slot);
    }

    @EventHandler(ignoreCancelled = true)
    public void explode(org.bukkit.event.entity.EntityExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.ritual.isPedestal(b) || plugin.abilities.isTemporary(b));
    }

    @EventHandler(ignoreCancelled = true)
    public void explode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.ritual.isPedestal(b) || plugin.abilities.isTemporary(b));
    }

    @EventHandler(ignoreCancelled = true)
    public void breakBlock(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (plugin.ritual.isPedestal(b)) {
            e.setDropItems(false);
            plugin.ritual.stop(b);
        }
        if (plugin.abilities.isTemporary(b)) e.setDropItems(false);
    }
}
