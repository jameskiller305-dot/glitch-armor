package dev.glitch.armor;

public enum Ability {
    SCAN("scan", "System Scan", Piece.HELMET, 35),
    SHIFT("shift", "Reality Shift", Piece.CHESTPLATE, 45),
    DASH("dash", "Data Dash", Piece.LEGGINGS, 25),
    COORD("coord", "Coordinate Error", Piece.BOOTS, 30),
    OVERLOAD("overload", "SYSTEM OVERLOAD", null, 120);

    public final String key;
    public final String display;
    public final Piece piece; // null = full set
    public final int cooldown;

    Ability(String key, String display, Piece piece, int cooldown) {
        this.key = key;
        this.display = display;
        this.piece = piece;
        this.cooldown = cooldown;
    }

    public static Ability byKey(String key) {
        for (Ability a : values()) if (a.key.equalsIgnoreCase(key)) return a;
        return null;
    }
}
