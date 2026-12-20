package dev.glitch.armor;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public final class ArmorItems {
    public static final int FRAMES = 4;
    private static NamespacedKey key;

    private ArmorItems() {}

    public static void init(JavaPlugin plugin) {
        key = new NamespacedKey(plugin, "piece");
    }

    public static ItemStack create(Piece piece) {
        ItemStack item = new ItemStack(piece.material);
        item.setData(DataComponentTypes.ITEM_MODEL, Key.key("glitch", "glitch_" + piece.id));
        item.setData(DataComponentTypes.EQUIPPABLE,
                Equippable.equippable(piece.slot).assetId(Key.key("glitch", "glitch_1")).build());
        item.editMeta(meta -> {
            meta.displayName(Component.text(piece.display, TextColor.color(0x00A2FF))
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true));
            List<Component> lore = new ArrayList<>();
            lore.add(line("\u2014 " + piece.title + " \u2014", NamedTextColor.RED));
            for (String s : loreFor(piece)) lore.add(line(s, NamedTextColor.GRAY));
            lore.add(Component.empty());
            lore.add(line("Full set: SYSTEM OVERLOAD", NamedTextColor.DARK_PURPLE));
            lore.add(line("Wear the Error. Become the Corruption.", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, true));
            meta.lore(lore);
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, piece.id);
        });
        return item;
    }

    private static Component line(String s, NamedTextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    private static String[] loreFor(Piece p) {
        return switch (p) {
            case HELMET -> new String[]{"Passive: Error Detection - nearby players pulse with a glow",
                    "Ability: System Scan - reveal players through walls (5s)"};
            case CHESTPLATE -> new String[]{"Passive: Corrupted Protection - chance to reduce damage",
                    "Ability: Reality Shift - brief immunity, then a shockwave"};
            case LEGGINGS -> new String[]{"Passive: Broken Physics - speed + less fall damage",
                    "Ability: Data Dash - damaging dash with afterimages"};
            case BOOTS -> new String[]{"Passive: Unstable Position - anti-knockback + glitch dodge",
                    "Ability: Coordinate Error - teleport up to 8 blocks"};
        };
    }

    public static Piece pieceOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : Piece.byId(id);
    }

    public static ItemStack slotItem(Player p, Piece piece) {
        return switch (piece) {
            case HELMET -> p.getInventory().getHelmet();
            case CHESTPLATE -> p.getInventory().getChestplate();
            case LEGGINGS -> p.getInventory().getLeggings();
            case BOOTS -> p.getInventory().getBoots();
        };
    }

    public static boolean wears(Player p, Piece piece) {
        return pieceOf(slotItem(p, piece)) == piece;
    }

    public static EnumSet<Piece> worn(Player p) {
        EnumSet<Piece> set = EnumSet.noneOf(Piece.class);
        for (Piece piece : Piece.values()) if (wears(p, piece)) set.add(piece);
        return set;
    }

    public static boolean fullSet(Player p) {
        return worn(p).size() == Piece.values().length;
    }

    /** Copy of the real item that renders with one of the glitch texture frames (display only). */
    public static ItemStack frame(ItemStack real, Piece piece, int frame) {
        ItemStack copy = real.clone();
        copy.setData(DataComponentTypes.EQUIPPABLE,
                Equippable.equippable(piece.slot).assetId(Key.key("glitch", "glitch_" + (frame + 1))).build());
        return copy;
    }
}
