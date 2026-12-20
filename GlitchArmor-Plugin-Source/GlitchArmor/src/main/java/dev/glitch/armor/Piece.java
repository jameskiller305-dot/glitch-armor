package dev.glitch.armor;

import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;

public enum Piece {
    HELMET("helmet", Material.NETHERITE_HELMET, EquipmentSlot.HEAD, "Glitch Helmet", "Corrupted Vision"),
    CHESTPLATE("chestplate", Material.NETHERITE_CHESTPLATE, EquipmentSlot.CHEST, "Glitch Chestplate", "Broken Reality"),
    LEGGINGS("leggings", Material.NETHERITE_LEGGINGS, EquipmentSlot.LEGS, "Glitch Leggings", "Glitched Movement"),
    BOOTS("boots", Material.NETHERITE_BOOTS, EquipmentSlot.FEET, "Glitch Boots", "Missing Coordinates");

    public final String id;
    public final Material material;
    public final EquipmentSlot slot;
    public final String display;
    public final String title;

    Piece(String id, Material material, EquipmentSlot slot, String display, String title) {
        this.id = id;
        this.material = material;
        this.slot = slot;
        this.display = display;
        this.title = title;
    }

    public static Piece byId(String id) {
        for (Piece p : values()) if (p.id.equalsIgnoreCase(id)) return p;
        return null;
    }
}
