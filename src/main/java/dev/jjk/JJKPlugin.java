package dev.jjk;

import dev.jjk.core.DataStore;
import dev.jjk.domain.DomainManager;
import dev.jjk.game.*;
import dev.jjk.tech.Techniques;
import dev.jjk.ui.*;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class JJKPlugin extends JavaPlugin {
    public DataStore data;
    public Engine engine;
    public Combat combat;
    public Control control;
    public Summons summons;
    public DomainManager domains;
    public Abilities abilities;
    public Techniques techniques;
    public Hud hud;
    public Menus menus;
    private long tick;

    @Override public void onEnable() {
        saveDefaultConfig();
        data = new DataStore(getDataFolder().toPath().resolve("players"), getLogger());
        engine = new Engine(getLogger());
        combat = new Combat(this);
        control = new Control(this);
        summons = new Summons(this);
        domains = new DomainManager(this);
        techniques = new Techniques(this);
        abilities = new Abilities(this);
        hud = new Hud(this);
        menus = new Menus(this);
        for (Object listener : new Object[]{combat, control, summons, domains, abilities, menus, new Lifecycle(this)})
            Bukkit.getPluginManager().registerEvents((org.bukkit.event.Listener) listener, this);
        Commands commands = new Commands(this);
        getCommand("jjk").setExecutor(commands);
        getCommand("jjk").setTabCompleter(commands);
        Bukkit.getScheduler().runTaskTimer(this, this::tick, 1, 1);
        Bukkit.getScheduler().runTaskTimer(this, data::saveAll, 1200, 1200);
        Bukkit.getOnlinePlayers().forEach(hud::show);
    }

    private void tick() {
        tick++;
        engine.tick();
        domains.tick();
        summons.tick();
        if (tick % 10 == 0) {
            abilities.tickPlayers();
            hud.update();
        }
    }

    public long ticks() { return tick; }
    public double num(String path) { return getConfig().getDouble(path); }
    public int integer(String path) { return getConfig().getInt(path); }
    public double ability(String id, String key) { return num("abilities." + id + "." + key); }

    @Override public void onDisable() {
        if (domains != null) domains.clear();
        if (engine != null) engine.clear();
        if (summons != null) summons.clear();
        if (hud != null) hud.clear();
        Bukkit.getOnlinePlayers().forEach(p -> { if (menus != null) menus.close(p); });
        if (data != null) data.saveAll();
    }
}
