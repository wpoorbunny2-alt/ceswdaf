package com.chesssmp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public class CoreListener implements Listener {
    private final ChessSMP plugin;

    public CoreListener(ChessSMP plugin) { this.plugin = plugin; }

    /** Checkmated players cannot join until revived. */
    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        PlayerData d = plugin.data().peek(e.getUniqueId());
        if (d != null && d.checkmated) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, ChatColor.DARK_RED + "CHECKMATE\n"
                    + ChatColor.GRAY + "You ran out of energy.\nYou stay banned until revived with a Revive Token.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data().get(p);
        if (d.piece == null && d.energy >= plugin.getConfig().getInt("roll-at-energy", 5)) {
            plugin.rollPiece(p, false);
        } else if (d.piece != null) {
            boolean hasBoard = false;
            for (var s : p.getInventory().getContents()) if (plugin.items().isBoard(s)) { hasBoard = true; break; }
            if (!hasBoard) plugin.items().giveBoard(p);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        e.getDrops().removeIf(plugin.items()::isBoard);

        if (killer != null && killer != victim) {
            plugin.changeEnergy(killer, plugin.getConfig().getInt("energy-per-kill", 1));
        }
        boolean any = plugin.getConfig().getBoolean("lose-energy-on-any-death", true);
        if (killer != null || any) {
            int loss = plugin.getConfig().getInt("energy-lost-on-death", 1);
            if (loss > 0) plugin.changeEnergy(victim, -loss);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data().get(p);
        if (d.piece != null) Bukkit.getScheduler().runTask(plugin, () -> plugin.items().giveBoard(p));
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (plugin.items().isBoard(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.items().idOf(e.getItemInHand()) != null) e.setCancelled(true);
    }
}
