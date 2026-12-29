package dev.jjk.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.logging.*;

/** One properties file per player, written through a temp file so a crash cannot truncate it. */
public final class DataStore {
    private final Path dir;
    private final Logger log;
    private final Map<UUID, PlayerData> cache = new HashMap<>();

    public DataStore(Path dir, Logger log) { this.dir = dir; this.log = log; }

    public PlayerData get(UUID id) { return cache.computeIfAbsent(id, this::load); }

    private PlayerData load(UUID id) {
        PlayerData data = new PlayerData(id);
        Path file = dir.resolve(id + ".properties");
        if (!Files.exists(file)) return data;
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(in);
            data.technique = p.getProperty("technique", "");
            data.energy = Double.parseDouble(p.getProperty("energy", "100"));
            data.xp = Integer.parseInt(p.getProperty("xp", "0"));
            data.chosen = Boolean.parseBoolean(p.getProperty("chosen", "false"));
            for (String key : p.stringPropertyNames()) {
                if (key.startsWith("cd.")) data.cooldowns.put(key.substring(3), Long.parseLong(p.getProperty(key)));
                if (key.startsWith("stat.")) data.stats.put(key.substring(5), Integer.parseInt(p.getProperty(key)));
            }
        } catch (IOException | IllegalArgumentException e) {
            log.log(Level.SEVERE, "Corrupt player file, keeping a .bad copy: " + file, e);
            try { Files.copy(file, dir.resolve(id + ".bad"), StandardCopyOption.REPLACE_EXISTING); }
            catch (IOException copy) { log.log(Level.SEVERE, "Backup failed", copy); }
        }
        return data;
    }

    public void save(PlayerData d) {
        Properties p = new Properties();
        p.setProperty("technique", d.technique);
        p.setProperty("energy", Double.toString(d.energy));
        p.setProperty("xp", Integer.toString(d.xp));
        p.setProperty("chosen", Boolean.toString(d.chosen));
        d.cooldowns.forEach((k, v) -> p.setProperty("cd." + k, Long.toString(v)));
        d.stats.forEach((k, v) -> p.setProperty("stat." + k, Integer.toString(v)));
        try {
            Files.createDirectories(dir);
            Path tmp = dir.resolve(d.id + ".tmp");
            try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) { p.store(out, "JJK"); }
            Files.move(tmp, dir.resolve(d.id + ".properties"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.log(Level.SEVERE, "Could not save " + d.id, e);
        }
    }

    public void unload(UUID id) {
        PlayerData d = cache.remove(id);
        if (d != null) save(d);
    }

    public void saveAll() { cache.values().forEach(this::save); }
}
