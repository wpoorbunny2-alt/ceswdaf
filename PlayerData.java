package com.chesssmp;

import java.util.EnumSet;
import java.util.Set;

public class PlayerData {
    public String name = "Unknown";
    public int energy = 3;
    public ChessPiece piece = null;
    public final Set<ChessPiece> upgraded = EnumSet.noneOf(ChessPiece.class);
    public boolean checkmated = false;
}
