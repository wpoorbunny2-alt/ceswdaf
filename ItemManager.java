package com.chesssmp;

import org.bukkit.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ItemManager {
    public static final String BOARD = "board";
    public static final String REVIVE = "revive";
    public static final String REROLL = "reroll";
    public static final String CRYSTAL = "crystal";
    public static final String KINGSLAYER = "kingslayer";
    public static final String STAFF = "staff";
    public static final List<String> ALL_IDS = Arrays.asList(BOARD, REVIVE, REROLL, CRYSTAL, KINGSLAYER, STAFF);

    private final ChessSMP plugin;
    private final NamespacedKey key;
    private final NamespacedKey targetKey;

    public ItemManager(ChessSMP plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "chess_item");
        this.targetKey = new NamespacedKey(plugin, "revive_target");
    }

    public NamespacedKey targetKey() { return targetKey; }

    // ------------------------------------------------------------- identify

    public String idOf(ItemStack s) {
        if (s == null || !s.hasItemMeta()) return null;
        return s.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public boolean is(ItemStack s, String id) { return id.equals(idOf(s)); }
    public boolean isBoard(ItemStack s) { return is(s, BOARD); }

    /** Removes one item with this id from the player's inventory. */
    public boolean consumeOne(Player p, String id) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (is(s, id)) {
                if (s.getAmount() <= 1) inv.setItem(i, null);
                else s.setAmount(s.getAmount() - 1);
                return true;
            }
        }
        return false;
    }

    // --------------------------------------------------------------- build

    private ItemStack make(String id, Material mat, String name, List<String> lore, boolean glow, boolean unbreakable) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(name);
        m.setLore(lore);
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, id);
        if (glow) {
            m.addEnchant(Enchantment.LURE, 1, true);
            m.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        if (unbreakable) {
            m.setUnbreakable(true);
            m.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        }
        m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        it.setItemMeta(m);
        return it;
    }

    public ItemStack create(String id) {
        switch (id) {
            case BOARD: return board(null, false);
            case REVIVE:
                return make(REVIVE, Material.TOTEM_OF_UNDYING, ChatColor.GREEN + "" + ChatColor.BOLD + "Revive Token",
                        Arrays.asList(ChatColor.GRAY + "Right-click to bring a checkmated",
                                ChatColor.GRAY + "player back into the game."), true, false);
            case REROLL:
                return make(REROLL, Material.ENDER_EYE, ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "Reroll Token",
                        Arrays.asList(ChatColor.GRAY + "Right-click to reroll into a",
                                ChatColor.GRAY + "different chess piece.",
                                ChatColor.DARK_GRAY + "Upgrades you've earned are kept."), true, false);
            case CRYSTAL:
                return make(CRYSTAL, Material.AMETHYST_SHARD, ChatColor.YELLOW + "" + ChatColor.BOLD + "Energy Crystal",
                        Arrays.asList(ChatColor.GRAY + "Right-click to gain +1 energy."), true, false);
            case KINGSLAYER:
                return make(KINGSLAYER, Material.NETHERITE_SWORD, ChatColor.DARK_RED + "" + ChatColor.BOLD + "Kingslayer",
                        Arrays.asList(ChatColor.GOLD + "Legendary Weapon", "",
                                ChatColor.GRAY + "+25% damage dealt.",
                                ChatColor.GRAY + "Hits wither players briefly.",
                                ChatColor.GRAY + "Deals double damage to a King."), true, true);
            case STAFF:
                return make(STAFF, Material.BLAZE_ROD, ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "Bishop's Staff",
                        Arrays.asList(ChatColor.GOLD + "Legendary Weapon", "",
                                ChatColor.GRAY + "Right-click: fire a holy beam",
                                ChatColor.GRAY + "that damages the first target hit.",
                                ChatColor.DARK_GRAY + "8s cooldown."), true, true);
            default: return null;
        }
    }

    /** The chess board that triggers abilities. */
    public ItemStack board(ChessPiece piece, boolean upgraded) {
        List<String> lore = new ArrayList<>();
        if (piece == null) {
            lore.add(ChatColor.GRAY + "Reach " + plugin.getConfig().getInt("roll-at-energy", 5)
                    + " energy to be rolled a piece.");
        } else {
            lore.add(ChatColor.GRAY + "Piece: " + piece.colored() + (upgraded ? ChatColor.GOLD + " \u2605 Upgraded" : ""));
            lore.add("");
            lore.add(ChatColor.YELLOW + "Right-click: " + ChatColor.WHITE + piece.abilityName(1));
            lore.add(ChatColor.DARK_GRAY + "  " + piece.abilityDesc(1));
            lore.add(ChatColor.YELLOW + "Shift + Right-click: " + ChatColor.WHITE + piece.abilityName(2));
            lore.add(ChatColor.DARK_GRAY + "  " + piece.abilityDesc(2));
            lore.add(ChatColor.LIGHT_PURPLE + "Left-click (8 energy): " + ChatColor.WHITE + piece.abilityName(3));
            lore.add(ChatColor.DARK_GRAY + "  " + piece.abilityDesc(3));
        }
        lore.add("");
        lore.add(ChatColor.DARK_GRAY + "Soulbound");
        String name = (piece == null ? ChatColor.WHITE : piece.color()) + "" + ChatColor.BOLD + "Chess Board";
        return make(BOARD, Material.CHISELED_QUARTZ_BLOCK, name, lore, true, false);
    }

    /** Replaces any board in the inventory with a fresh one for the player's current piece. */
    public void giveBoard(Player p) {
        PlayerData d = plugin.data().get(p);
        PlayerInventory inv = p.getInventory();
        int slot = -1;
        for (int i = 0; i < inv.getSize(); i++) {
            if (isBoard(inv.getItem(i))) {
                if (slot == -1) slot = i;
                inv.setItem(i, null);
            }
        }
        ItemStack b = board(d.piece, d.piece != null && d.upgraded.contains(d.piece));
        if (slot != -1) inv.setItem(slot, b);
        else inv.addItem(b).values().forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
    }

    // --------------------------------------------------------------- recipes

    public void registerRecipes() {
        ShapedRecipe revive = new ShapedRecipe(new NamespacedKey(plugin, "revive_token"), create(REVIVE));
        revive.shape("NDN", "DTD", "NDN");
        revive.setIngredient('N', Material.NETHER_STAR);
        revive.setIngredient('D', Material.DIAMOND_BLOCK);
        revive.setIngredient('T', Material.TOTEM_OF_UNDYING);
        Bukkit.addRecipe(revive);

        ShapedRecipe reroll = new ShapedRecipe(new NamespacedKey(plugin, "reroll_token"), create(REROLL));
        reroll.shape("DED", "EGE", "DED");
        reroll.setIngredient('D', Material.DIAMOND);
        reroll.setIngredient('E', Material.ENDER_EYE);
        reroll.setIngredient('G', Material.GOLD_BLOCK);
        Bukkit.addRecipe(reroll);
    }
}
