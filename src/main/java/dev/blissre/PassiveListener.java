package dev.blissre;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockReceiveGameEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import java.util.*;

public class PassiveListener implements Listener {
    private final BlissPlugin plugin;
    private final Map<UUID, Integer> crits = new HashMap<>();
    private final Map<UUID, Long> shocks = new HashMap<>(), lastMine = new HashMap<>(), lastLaunch = new HashMap<>();
    private final Map<UUID, Integer> mined = new HashMap<>();
    private final Set<UUID> jumped = new HashSet<>();
    final Map<UUID, List<EntitySnapshot>> souls = new HashMap<>();

    PassiveListener(BlissPlugin plugin) { this.plugin = plugin; Commands.souls = souls; }

    private boolean has(Player p, Gem gem) {
        return plugin.data.get(p.getUniqueId()).gem == gem && Passives.active(plugin, p);
    }

    private int tier(Player p) { return plugin.data.get(p.getUniqueId()).tier; }

    @EventHandler(ignoreCancelled = true)
    public void damage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && has(p, Gem.PUFF)) e.setCancelled(true);
        else if (has(p, Gem.ASTRA) && Math.random() < (tier(p) >= 2 ? 0.15 : 0.10)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void hit(EntityDamageByEntityEvent e) {
        if (plugin.abilities.dealingDamage || !(e.getEntity() instanceof LivingEntity target)) return;
        if (e.getDamager() instanceof Arrow arrow && arrow.getShooter() instanceof Player p) {
            long now = System.currentTimeMillis();
            if (has(p, Gem.FLUX) && now - shocks.getOrDefault(p.getUniqueId(), 0L) > 8000
                    && !plugin.abilities.isAlly(p, target)
                    && Math.random() < plugin.getConfig().getDouble("shock-chance", 0.15)) {
                shocks.put(p.getUniqueId(), now);
                target.getWorld().strikeLightningEffect(target.getLocation());
                e.setDamage(e.getDamage() + 2);
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 5));
            }
            return;
        }
        if (!(e.getDamager() instanceof Player p)) return;
        PlayerData d = plugin.data.get(p.getUniqueId());
        boolean holdingGem = plugin.items.isOwnGem(p.getInventory().getItemInMainHand(), d);

        if (has(p, Gem.LIFE) && Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(target.getType()))
            e.setDamage(e.getDamage() * (tier(p) >= 2 ? 3 : 2));

        if (has(p, Gem.STRENGTH) && e.isCritical()) {
            int needed = tier(p) >= 2 ? 3 : 8;
            int count = crits.merge(p.getUniqueId(), 1, Integer::sum);
            if (count > needed) {
                crits.put(p.getUniqueId(), 0);
                e.setDamage(e.getDamage() * 2);
                target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0, 1, 0), 40);
            } else Abilities.say(p, "Crits " + count + "/" + needed);
        }

        if (holdingGem && has(p, Gem.PUFF)
                && System.currentTimeMillis() - lastLaunch.getOrDefault(p.getUniqueId(), 0L) > 5000) {
            lastLaunch.put(p.getUniqueId(), System.currentTimeMillis());
            if (target instanceof Player && !plugin.abilities.isAlly(p, target)) {
                Bukkit.getScheduler().runTask(plugin, () -> target.setVelocity(new Vector(0, 1.2, 0)));
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (target.isValid()) target.setVelocity(new Vector(0, -2, 0));
                }, 60L);
            }
        }

        // Soul capture: sneak + hit a mob, max 2 (held in memory until restart)
        if (p.isSneaking() && has(p, Gem.ASTRA) && target instanceof Mob mob
                && !(mob instanceof Boss) && !(mob instanceof org.bukkit.entity.Warden)) {
            List<EntitySnapshot> list = souls.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>());
            EntitySnapshot snap = mob.createSnapshot();
            if (list.size() < 2 && snap != null) {
                list.add(snap);
                e.setCancelled(true);
                mob.remove();
                Abilities.say(p, "Soul captured (" + list.size() + "/2)");
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void durability(PlayerItemDamageEvent e) {
        if (plugin.abilities.chipping.getOrDefault(e.getPlayer().getUniqueId(), 0L) > System.currentTimeMillis())
            e.setDamage(e.getDamage() * 2);
    }

    @EventHandler
    public void kill(EntityDeathEvent e) {
        Player p = e.getEntity().getKiller();
        if (p != null && !p.isDead() && has(p, Gem.ASTRA)) p.heal(e.getEntity() instanceof Player ? 10 : 5);
    }

    @EventHandler
    public void sneak(PlayerToggleSneakEvent e) {
        Player p = e.getPlayer();
        if (!e.isSneaking() || p.isOnGround()) return;
        if (!has(p, Gem.PUFF) || !jumped.add(p.getUniqueId())) return;
        Vector v = p.getVelocity();
        v.setY(tier(p) >= 2 ? 0.8 : 0.6);
        p.setVelocity(v);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 20, 0.3, 0.1, 0.3, 0.02);
    }

    @EventHandler
    public void move(PlayerMoveEvent e) {
        if (e.getPlayer().isOnGround()) jumped.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void consume(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        if (!has(p, Gem.LIFE)) return;
        Material m = e.getItem().getType();
        float before = p.getSaturation();
        int t = tier(p);
        Bukkit.getScheduler().runTask(plugin, () -> {
            float gained = p.getSaturation() - before;
            if (gained > 0) p.setSaturation(Math.min(p.getFoodLevel(), before + gained * (t >= 2 ? 2f : 1.5f)));
            if (m == Material.GOLDEN_APPLE || m == Material.ENCHANTED_GOLDEN_APPLE) {
                int amp = m == Material.ENCHANTED_GOLDEN_APPLE ? 3 : t - 1; // never lower the vanilla amount
                p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 2400, amp));
            }
        });
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void mine(BlockBreakEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data.get(p.getUniqueId());
        if (p.getGameMode() == GameMode.CREATIVE || !Passives.active(plugin, p)) return;
        if (d.gem == Gem.FLUX) { // Flow State, mining: haste grows while you keep mining
            long now = System.currentTimeMillis();
            if (now - lastMine.getOrDefault(p.getUniqueId(), 0L) > 4000) mined.remove(p.getUniqueId());
            lastMine.put(p.getUniqueId(), now);
            int streak = mined.merge(p.getUniqueId(), 1, Integer::sum);
            if (streak >= 10) p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 80, Math.min(2, streak / 30)));
        }
        boolean smelts = d.gem == Gem.FIRE || d.gem == Gem.WEALTH && d.autoSmelt;
        if (!smelts || !e.isDropItems()) return;
        Block b = e.getBlock();
        String n = b.getType().name();
        if (!n.endsWith("_ORE") && !n.equals("ANCIENT_DEBRIS")) return;
        ItemStack tool = p.getInventory().getItemInMainHand();
        Collection<ItemStack> drops = b.getDrops(tool, p);
        if (drops.isEmpty()) return;
        e.setDropItems(false);
        for (ItemStack drop : drops) {
            Material out = switch (drop.getType()) {
                case RAW_IRON -> Material.IRON_INGOT;
                case RAW_GOLD -> Material.GOLD_INGOT;
                case RAW_COPPER -> Material.COPPER_INGOT;
                case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
                default -> drop.getType();
            };
            b.getWorld().dropItemNaturally(b.getLocation(), new ItemStack(out, drop.getAmount()));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void sculk(BlockReceiveGameEvent e) {
        if (e.getEntity() instanceof Player p && has(p, Gem.PUFF) && tier(p) >= 2) e.setCancelled(true);
    }
}
