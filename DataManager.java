package com.chesssmp;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DataManager {
    private final ChessSMP plugin;
    private final File file;
    private final Map<UUID, PlayerData> players = new ConcurrentHashMap<>();
    private final Map<ChessPiece, UUID> claims = new EnumMap<>(ChessPiece.class);

    public DataManager(ChessSMP plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public PlayerData get(Player p) {
        PlayerData d = get(p.getUniqueId(), p.getName());
        d.name = p.getName();
        return d;
    }

    public PlayerData get(UUID id, String name) {
        return players.computeIfAbsent(id, k -> {
            PlayerData d = new PlayerData();
            d.name = name;
            d.energy = plugin.getConfig().getInt("start-energy", 3);
            return d;
        });
    }

    /** Returns null if we have never seen this player. */
    public PlayerData peek(UUID id) { return players.get(id); }

    public Map<UUID, PlayerData> all() { return players; }

    public UUID findByName(String name) {
        for (Map.Entry<UUID, PlayerData> e : players.entrySet())
            if (e.getValue().name.equalsIgnoreCase(name)) return e.getKey();
        return null;
    }

    public UUID getClaim(ChessPiece p) { return claims.get(p); }
    public void setClaim(ChessPiece p, UUID id) { claims.put(p, id); }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection ps = y.getConfigurationSection("players");
        if (ps != null) {
            for (String key : ps.getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    ConfigurationSection s = ps.getConfigurationSection(key);
                    if (s == null) continue;
                    PlayerData d = new PlayerData();
                    d.name = s.getString("name", "Unknown");
                    d.energy = s.getInt("energy", 3);
                    d.piece = ChessPiece.parse(s.getString("piece", ""));
                    d.checkmated = s.getBoolean("checkmated", false);
                    for (String u : s.getStringList("upgraded")) {
                        ChessPiece cp = ChessPiece.parse(u);
                        if (cp != null) d.upgraded.add(cp);
                    }
                    players.put(id, d);
                } catch (IllegalArgumentException ignored) { }
            }
        }
        ConfigurationSection cs = y.getConfigurationSection("claims");
        if (cs != null) {
            for (String key : cs.getKeys(false)) {
                ChessPiece cp = ChessPiece.parse(key);
                String u = cs.getString(key);
                if (cp == null || u == null) continue;
                try { claims.put(cp, UUID.fromString(u)); } catch (IllegalArgumentException ignored) { }
            }
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerData> e : players.entrySet()) {
            String base = "players." + e.getKey();
            PlayerData d = e.getValue();
            y.set(base + ".name", d.name);
            y.set(base + ".energy", d.energy);
            y.set(base + ".piece", d.piece == null ? "" : d.piece.name());
            y.set(base + ".checkmated", d.checkmated);
            List<String> up = new ArrayList<>();
            for (ChessPiece cp : d.upgraded) up.add(cp.name());
            y.set(base + ".upgraded", up);
        }
        for (Map.Entry<ChessPiece, UUID> e : claims.entrySet())
            y.set("claims." + e.getKey().name(), e.getValue().toString());
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save data.yml: " + ex.getMessage());
        }
    }
}
