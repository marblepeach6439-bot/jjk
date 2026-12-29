package dev.blissre;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class BlissPlugin extends JavaPlugin {
    DataStore data;
    Items items;
    Abilities abilities;
    Ritual ritual;
    Effects effects;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        data = new DataStore(this);
        items = new Items(this);
        effects = new Effects(this);
        abilities = new Abilities(this);
        ritual = new Ritual(this);
        items.registerRecipes();
        var pm = getServer().getPluginManager();
        pm.registerEvents(new GameListener(this), this);
        pm.registerEvents(new PassiveListener(this), this);
        Commands commands = new Commands(this);
        getCommand("bliss").setExecutor(commands);
        getCommand("bliss").setTabCompleter(commands);
        Passives passives = new Passives(this);
        Bukkit.getScheduler().runTaskTimer(this, passives::tick, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, data::save, 6000L, 6000L);
    }

    @Override
    public void onDisable() {
        if (effects != null) effects.cleanup();
        if (ritual != null) ritual.cleanup();
        if (abilities != null) abilities.cleanup();
        if (data != null) data.save();
    }
}
