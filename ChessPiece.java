package com.chesssmp;

import org.bukkit.ChatColor;

public enum ChessPiece {
    PAWN("Pawn", ChatColor.WHITE,
            new String[]{"Advance", "Shield Wall", "Promotion"},
            new String[]{"Dash forward", "Gain damage resistance", "Strength + Speed surge"},
            new int[]{12, 30, 90}),
    KNIGHT("Knight", ChatColor.AQUA,
            new String[]{"Leap", "Fork", "Gallop"},
            new String[]{"L-shaped leap forward", "Strike & slow nearby enemies", "Speed + Jump boost"},
            new int[]{14, 25, 90}),
    BISHOP("Bishop", ChatColor.LIGHT_PURPLE,
            new String[]{"Blink", "Holy Light", "Sanctuary"},
            new String[]{"Teleport where you look", "Heal yourself", "Big absorption shield + repel enemies"},
            new int[]{12, 35, 100}),
    ROOK("Rook", ChatColor.GRAY,
            new String[]{"Fortify", "Castle Slam", "Rampart"},
            new String[]{"Heavy resistance", "Ground slam launches enemies", "Fortress shockwave"},
            new int[]{25, 22, 100}),
    QUEEN("Queen", ChatColor.RED,
            new String[]{"Royal Command", "Queen's Gambit", "Dominion"},
            new String[]{"Pull enemies to you", "Smite your target", "Strength + Speed + Regen"},
            new int[]{25, 18, 120}),
    KING("King", ChatColor.GOLD,
            new String[]{"Decree", "Royal Guard", "Check"},
            new String[]{"Weaken & reveal enemies", "Absorption + resistance", "Wither & slow all nearby enemies"},
            new int[]{30, 40, 120});

    private final String display;
    private final ChatColor color;
    private final String[] abilityNames;
    private final String[] abilityDescs;
    private final int[] cooldowns;

    ChessPiece(String display, ChatColor color, String[] names, String[] descs, int[] cooldowns) {
        this.display = display;
        this.color = color;
        this.abilityNames = names;
        this.abilityDescs = descs;
        this.cooldowns = cooldowns;
    }

    public String display() { return display; }
    public ChatColor color() { return color; }
    public String colored() { return color + display + ChatColor.RESET; }
    /** slot is 1..3 */
    public String abilityName(int slot) { return abilityNames[slot - 1]; }
    public String abilityDesc(int slot) { return abilityDescs[slot - 1]; }
    public int cooldown(int slot) { return cooldowns[slot - 1]; }

    public static ChessPiece parse(String s) {
        for (ChessPiece p : values()) if (p.name().equalsIgnoreCase(s)) return p;
        return null;
    }
}
