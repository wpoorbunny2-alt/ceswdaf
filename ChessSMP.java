package com.chesssmp;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public class ChessSMP extends JavaPlugin {
    public static final String PREFIX = ChatColor.GOLD + "[" + ChatColor.WHITE + "ChessSMP" + ChatColor.GOLD + "] " + ChatColor.RESET;

    private DataManager data;
    private ItemManager items;
    private AbilityManager abilities;
    private final Random random = new Random();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        data = new DataManager(this);
        data.load();
        items = new ItemManager(this);
        abilities = new AbilityManager(this);
        if (getConfig().getBoolean("recipes-enabled", true)) items.registerRecipes();

        getServer().getPluginManager().registerEvents(new CoreListener(this), this);
        getServer().getPluginManager().registerEvents(new ItemListener(this), this);

        ChessCommand cmd = new ChessCommand(this);
        getCommand("chess").setExecutor(cmd);
        getCommand("chess").setTabCompleter(cmd);

        Bukkit.getScheduler().runTaskTimer(this, this::tickActionBar, 20L, 10L);
        Bukkit.getScheduler().runTaskTimer(this, () -> data.save(), 6000L, 6000L);
        getLogger().info("ChessSMP enabled.");
    }

    @Override
    public void onDisable() {
        if (data != null) data.save();
    }

    public DataManager data() { return data; }
    public ItemManager items() { return items; }
    public AbilityManager abilities() { return abilities; }

    // ------------------------------------------------------------------ energy

    public int maxEnergy() { return getConfig().getInt("max-energy", 8); }

    public void changeEnergy(Player p, int delta) {
        setEnergy(p, data.get(p).energy + delta);
    }

    public void setEnergy(Player p, int value) {
        PlayerData d = data.get(p);
        int old = d.energy;
        d.energy = Math.max(0, Math.min(maxEnergy(), value));

        if (d.energy > old) {
            p.sendMessage(PREFIX + ChatColor.GREEN + "+" + (d.energy - old) + " energy " + ChatColor.GRAY
                    + "(" + d.energy + "/" + maxEnergy() + ")");
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
        } else if (d.energy < old) {
            p.sendMessage(PREFIX + ChatColor.RED + "-" + (old - d.energy) + " energy " + ChatColor.GRAY
                    + "(" + d.energy + "/" + maxEnergy() + ")");
        }

        if (d.energy <= 0) {
            checkmate(p);
            return;
        }
        if (d.piece == null && d.energy >= getConfig().getInt("roll-at-energy", 5)) {
            rollPiece(p, false);
        }
        int ult = getConfig().getInt("ultimate-at-energy", 8);
        if (old < ult && d.energy >= ult && d.piece != null) {
            p.sendMessage(PREFIX + ChatColor.LIGHT_PURPLE + "Max energy! Your ultimate ability is unlocked "
                    + ChatColor.GRAY + "(left-click the board).");
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
    }

    // ------------------------------------------------------------------ pieces

    /** Rolls a random piece (never the one currently held). */
    public void rollPiece(Player p, boolean reroll) {
        PlayerData d = data.get(p);
        List<ChessPiece> pool = new ArrayList<>(Arrays.asList(ChessPiece.values()));
        if (d.piece != null) pool.remove(d.piece);
        ChessPiece np = pool.get(random.nextInt(pool.size()));
        d.piece = np;

        UUID first = data.getClaim(np);
        if (first == null) {
            data.setClaim(np, p.getUniqueId());
            d.upgraded.add(np);
            Bukkit.broadcastMessage(PREFIX + ChatColor.YELLOW + p.getName() + " is the first to claim the "
                    + np.colored() + ChatColor.YELLOW + "! They wield an " + ChatColor.GOLD + "upgraded"
                    + ChatColor.YELLOW + " version of it.");
        }

        boolean up = d.upgraded.contains(np);
        p.sendTitle(np.color() + "" + ChatColor.BOLD + np.display().toUpperCase(),
                up ? ChatColor.GOLD + "Upgraded piece" : ChatColor.GRAY + "You rolled a new piece", 5, 50, 15);
        p.sendMessage(PREFIX + (reroll ? "You rerolled into the " : "You were rolled the ") + np.colored()
                + (up ? ChatColor.GOLD + " (upgraded)" : "") + ChatColor.RESET + ".");
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
        items.giveBoard(p);
        data.save();
    }

    // ------------------------------------------------------------ checkmate / revive

    public void checkmate(Player p) {
        PlayerData d = data.get(p);
        d.checkmated = true;
        d.energy = 0;
        data.save();
        Bukkit.broadcastMessage(PREFIX + ChatColor.DARK_RED + "" + ChatColor.BOLD + "CHECKMATE! " + ChatColor.RED
                + p.getName() + " has run out of energy and is out of the game.");
        Bukkit.getScheduler().runTask(this, () -> {
            if (p.isOnline()) p.kickPlayer(ChatColor.DARK_RED + "CHECKMATE\n" + ChatColor.GRAY
                    + "You ran out of energy.\nYou stay banned until someone revives you with a Revive Token.");
        });
    }

    public boolean revive(UUID id) {
        PlayerData d = data.peek(id);
        if (d == null || !d.checkmated) return false;
        d.checkmated = false;
        d.energy = getConfig().getInt("revive-energy", 3);
        data.save();
        Bukkit.broadcastMessage(PREFIX + ChatColor.GREEN + d.name + " has been revived and is back in the game!");
        return true;
    }

    // ---------------------------------------------------------------- action bar

    private void tickActionBar() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = data.peek(p.getUniqueId());
            if (d == null) continue;
            StringBuilder sb = new StringBuilder();
            sb.append(ChatColor.YELLOW).append("\u26A1 ").append(d.energy).append("/").append(maxEnergy());
            if (d.piece != null) {
                sb.append(ChatColor.DARK_GRAY).append(" | ").append(d.piece.colored());
                if (d.upgraded.contains(d.piece)) sb.append(ChatColor.GOLD).append("\u2605");
                int ult = getConfig().getInt("ultimate-at-energy", 8);
                for (int s = 1; s <= 3; s++) {
                    sb.append(ChatColor.DARK_GRAY).append(" | ").append(ChatColor.WHITE).append(d.piece.abilityName(s)).append(" ");
                    if (s == 3 && d.energy < ult) { sb.append(ChatColor.DARK_GRAY).append("\uD83D\uDD12"); continue; }
                    long rem = abilities.remainingSeconds(p, d.piece, s);
                    sb.append(rem > 0 ? ChatColor.RED + "" + rem + "s" : ChatColor.GREEN + "\u2714");
                }
            } else {
                sb.append(ChatColor.GRAY).append(" | piece at ").append(getConfig().getInt("roll-at-energy", 5)).append(" energy");
            }
            p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(sb.toString()));
        }
    }
}
