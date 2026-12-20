package dev.glitch.armor;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Runs every 2 ticks: passives, ambient particles and the "glitching" model animation. */
public final class GlitchTask implements Runnable {
    private final GlitchArmorPlugin plugin;
    private final AbilityManager abilities;
    private final Set<UUID> animated = new HashSet<>();
    private int tick = 0;

    public GlitchTask(GlitchArmorPlugin plugin, AbilityManager abilities) {
        this.plugin = plugin;
        this.abilities = abilities;
    }

    public void forget(UUID id) {
        animated.remove(id);
    }

    @Override
    public void run() {
        tick += 2;
        FileConfiguration cfg = plugin.getConfig();
        boolean animate = cfg.getBoolean("animation.enabled", true);
        int interval = Math.max(2, cfg.getInt("animation.interval-ticks", 4));

        for (Player p : Bukkit.getOnlinePlayers()) {
            EnumSet<Piece> worn = ArmorItems.worn(p);
            if (!worn.isEmpty()) {
                if (tick % 4 == 0) ambient(p, worn);
                if (tick % 20 == 0 && worn.contains(Piece.LEGGINGS)) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 0, true, false, false));
                }
                if (tick % 40 == 0 && worn.contains(Piece.HELMET)) errorDetection(p, cfg.getDouble("helmet.passive-radius", 15));
            }
            if (animate && tick % interval == 0) animate(p, worn, cfg);
        }
    }

    private void ambient(Player p, EnumSet<Piece> worn) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        var center = p.getLocation().add(0, 1, 0);
        // small floating glitch fragments
        GlitchFx.fragments(center, worn.size(), 0.6, 0.9, 0.6);
        // occasional "pixel displacement": a short row of dust shifted sideways
        if (r.nextInt(6) == 0) {
            var row = center.clone().add(r.nextDouble() - 0.5, (r.nextDouble() - 0.5) * 1.6, r.nextDouble() - 0.5);
            for (int i = 0; i < 4; i++) {
                GlitchFx.dustAt(row.clone().add(i * 0.12, 0, 0), i % 2 == 0 ? GlitchFx.BLUE : GlitchFx.RED, 0.9f);
            }
        }
        if (worn.contains(Piece.HELMET) && r.nextInt(3) == 0) {
            GlitchFx.dustAt(p.getEyeLocation().add(p.getLocation().getDirection().multiply(0.3)),
                    r.nextBoolean() ? GlitchFx.RED : GlitchFx.BLUE, 0.7f);
        }
    }

    private void errorDetection(Player wearer, double radius) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Player t : wearer.getWorld().getNearbyPlayers(wearer.getLocation(), radius)) {
            if (t == wearer || t.getGameMode() == GameMode.SPECTATOR) continue;
            t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 30, 0, false, false, false));
            if (r.nextInt(100) < 60) GlitchFx.burst(t.getLocation().add(0, 1, 0), 6, 0.5);
        }
    }

    private void animate(Player p, EnumSet<Piece> worn, FileConfiguration cfg) {
        UUID id = p.getUniqueId();
        if (worn.isEmpty()) {
            if (animated.remove(id)) sendEquipment(p, null, cfg);
            return;
        }
        animated.add(id);
        sendEquipment(p, worn, cfg);
    }

    /** worn == null restores the real armor on every viewer. */
    private void sendEquipment(Player p, EnumSet<Piece> worn, FileConfiguration cfg) {
        Map<EquipmentSlot, ItemStack> map = new EnumMap<>(EquipmentSlot.class);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Piece piece : Piece.values()) {
            ItemStack real = ArmorItems.slotItem(p, piece);
            if (real == null) real = new ItemStack(Material.AIR);
            if (worn != null && worn.contains(piece)) {
                map.put(piece.slot, ArmorItems.frame(real, piece, r.nextInt(ArmorItems.FRAMES)));
            } else {
                map.put(piece.slot, real);
            }
        }
        boolean self = cfg.getBoolean("animation.animate-self", false);
        double view = cfg.getDouble("animation.view-distance", 48);
        for (Player viewer : p.getWorld().getNearbyPlayers(p.getLocation(), view)) {
            if (viewer == p && !self) continue;
            viewer.sendEquipmentChange(p, map);
        }
    }
}
