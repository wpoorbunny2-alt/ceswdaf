package com.chesssmp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class ChessCommand implements CommandExecutor, TabCompleter {
    private final ChessSMP plugin;

    public ChessCommand(ChessSMP plugin) { this.plugin = plugin; }

    private void help(CommandSender s) {
        s.sendMessage(ChessSMP.PREFIX + ChatColor.YELLOW + "Commands:");
        s.sendMessage(ChatColor.GRAY + "/chess info [player] " + ChatColor.DARK_GRAY + "- view energy & piece");
        s.sendMessage(ChatColor.GRAY + "/chess board " + ChatColor.DARK_GRAY + "- get your board back");
        if (s.hasPermission("chesssmp.admin")) {
            s.sendMessage(ChatColor.GRAY + "/chess energy <set|add> <player> <n>");
            s.sendMessage(ChatColor.GRAY + "/chess piece <player> <pawn|knight|bishop|rook|queen|king|none>");
            s.sendMessage(ChatColor.GRAY + "/chess give <player> <board|revive|reroll|crystal|kingslayer|staff>");
            s.sendMessage(ChatColor.GRAY + "/chess revive <player>");
        }
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 0 || a[0].equalsIgnoreCase("help")) { help(s); return true; }
        String sub = a[0].toLowerCase();

        switch (sub) {
            case "info": {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player ? (Player) s : null);
                if (t == null) { s.sendMessage(ChatColor.RED + "Player not found."); return true; }
                PlayerData d = plugin.data().get(t);
                s.sendMessage(ChessSMP.PREFIX + ChatColor.WHITE + t.getName() + ChatColor.GRAY + " - energy "
                        + ChatColor.YELLOW + d.energy + "/" + plugin.maxEnergy() + ChatColor.GRAY + " - piece "
                        + (d.piece == null ? ChatColor.DARK_GRAY + "none" : d.piece.colored()
                        + (d.upgraded.contains(d.piece) ? ChatColor.GOLD + " \u2605" : "")));
                return true;
            }
            case "board": {
                if (!(s instanceof Player)) return true;
                Player p = (Player) s;
                if (plugin.data().get(p).piece == null) {
                    p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "You don't have a piece yet.");
                    return true;
                }
                plugin.items().giveBoard(p);
                return true;
            }
        }

        if (!s.hasPermission("chesssmp.admin")) {
            s.sendMessage(ChatColor.RED + "You don't have permission.");
            return true;
        }

        switch (sub) {
            case "energy": {
                if (a.length < 4) { help(s); return true; }
                Player t = Bukkit.getPlayerExact(a[2]);
                if (t == null) { s.sendMessage(ChatColor.RED + "Player must be online."); return true; }
                int n;
                try { n = Integer.parseInt(a[3]); } catch (NumberFormatException ex) {
                    s.sendMessage(ChatColor.RED + "Invalid number."); return true;
                }
                if (a[1].equalsIgnoreCase("set")) plugin.setEnergy(t, n);
                else if (a[1].equalsIgnoreCase("add")) plugin.changeEnergy(t, n);
                else { help(s); return true; }
                s.sendMessage(ChessSMP.PREFIX + ChatColor.GREEN + "Done.");
                return true;
            }
            case "piece": {
                if (a.length < 3) { help(s); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { s.sendMessage(ChatColor.RED + "Player must be online."); return true; }
                PlayerData d = plugin.data().get(t);
                if (a[2].equalsIgnoreCase("none")) {
                    d.piece = null;
                } else {
                    ChessPiece cp = ChessPiece.parse(a[2]);
                    if (cp == null) { s.sendMessage(ChatColor.RED + "Unknown piece."); return true; }
                    d.piece = cp;
                    plugin.items().giveBoard(t);
                }
                s.sendMessage(ChessSMP.PREFIX + ChatColor.GREEN + "Done.");
                return true;
            }
            case "give": {
                if (a.length < 3) { help(s); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { s.sendMessage(ChatColor.RED + "Player must be online."); return true; }
                ItemStack it = plugin.items().create(a[2].toLowerCase());
                if (it == null) { s.sendMessage(ChatColor.RED + "Unknown item."); return true; }
                t.getInventory().addItem(it).values().forEach(l -> t.getWorld().dropItemNaturally(t.getLocation(), l));
                s.sendMessage(ChessSMP.PREFIX + ChatColor.GREEN + "Gave " + a[2] + " to " + t.getName() + ".");
                return true;
            }
            case "revive": {
                if (a.length < 2) { help(s); return true; }
                UUID id = plugin.data().findByName(a[1]);
                if (id == null || !plugin.revive(id)) {
                    s.sendMessage(ChatColor.RED + "That player isn't checkmated.");
                }
                return true;
            }
            default:
                help(s);
                return true;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> out = new ArrayList<>();
        boolean admin = s.hasPermission("chesssmp.admin");
        if (a.length == 1) {
            out.addAll(Arrays.asList("info", "board", "help"));
            if (admin) out.addAll(Arrays.asList("energy", "piece", "give", "revive"));
        } else if (admin && a.length == 2) {
            if (a[0].equalsIgnoreCase("energy")) out.addAll(Arrays.asList("set", "add"));
            else if (a[0].equalsIgnoreCase("revive")) {
                plugin.data().all().values().stream().filter(d -> d.checkmated).forEach(d -> out.add(d.name));
            } else Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        } else if (admin && a.length == 3) {
            if (a[0].equalsIgnoreCase("energy")) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
            else if (a[0].equalsIgnoreCase("give")) out.addAll(ItemManager.ALL_IDS);
            else if (a[0].equalsIgnoreCase("piece")) {
                for (ChessPiece cp : ChessPiece.values()) out.add(cp.name().toLowerCase());
                out.add("none");
            }
        }
        String last = a[a.length - 1].toLowerCase();
        return out.stream().filter(x -> x.toLowerCase().startsWith(last)).collect(Collectors.toList());
    }
}
