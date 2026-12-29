package dev.blissre;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import java.io.File;
import java.io.IOException;
import java.util.*;

public class DataStore {
    private final BlissPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerData> players = new HashMap<>();
    int pool;

    DataStore(BlissPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
        load();
    }

    PlayerData get(UUID id) {
        return players.computeIfAbsent(id, k -> {
            PlayerData d = new PlayerData();
            d.gem = Gem.values()[new Random().nextInt(Gem.values().length)];
            d.energy = plugin.getConfig().getInt("energy.start", 5);
            return d;
        });
    }

    private void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        pool = y.getInt("pool", plugin.getConfig().getInt("energy.initial-pool"));
        ConfigurationSection all = y.getConfigurationSection("players");
        if (all == null) return;
        for (String key : all.getKeys(false)) {
            try {
                ConfigurationSection s = all.getConfigurationSection(key);
                PlayerData d = new PlayerData();
                d.gem = Gem.valueOf(s.getString("gem"));
                d.tier = s.getInt("tier", 1);
                d.energy = s.getInt("energy", 5);
                d.autoSmelt = s.getBoolean("autosmelt", true);
                d.disabled = s.getBoolean("disabled");
                for (String t : s.getStringList("trusted")) d.trusted.add(UUID.fromString(t));
                List<?> pockets = s.getList("pockets", List.of());
                for (int i = 0; i < Math.min(9, pockets.size()); i++) d.pockets[i] = (ItemStack) pockets.get(i);
                players.put(UUID.fromString(key), d);
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Skipping bad player entry " + key + ": " + e.getMessage());
            }
        }
    }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("pool", pool);
        players.forEach((id, d) -> {
            String p = "players." + id + ".";
            y.set(p + "gem", d.gem.name());
            y.set(p + "tier", d.tier);
            y.set(p + "energy", d.energy);
            y.set(p + "autosmelt", d.autoSmelt);
            y.set(p + "disabled", d.disabled);
            y.set(p + "trusted", d.trusted.stream().map(UUID::toString).toList());
            y.set(p + "pockets", Arrays.asList(d.pockets));
        });
        try {
            // write to a temp file first so a crash cannot truncate data.yml
            File tmp = new File(file.getPath() + ".tmp");
            y.save(tmp);
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save data.yml: " + e.getMessage());
        }
    }
}
