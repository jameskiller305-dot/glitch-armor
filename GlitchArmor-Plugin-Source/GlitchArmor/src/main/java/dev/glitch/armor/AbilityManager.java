package dev.glitch.armor;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class AbilityManager {
    private final GlitchArmorPlugin plugin;
    private final Map<UUID, EnumMap<Ability, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, Ability> selected = new HashMap<>();
    private final Set<UUID> immune = new HashSet<>();
    private final Set<UUID> overloaded = new HashSet<>();

    public AbilityManager(GlitchArmorPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    public boolean isImmune(Player p) { return immune.contains(p.getUniqueId()); }
    public boolean isOverloaded(Player p) { return overloaded.contains(p.getUniqueId()); }

    public void cleanup(UUID id) {
        immune.remove(id);
        overloaded.remove(id);
        selected.remove(id);
    }

    private void bar(Player p, String text, NamedTextColor color) {
        p.sendActionBar(Component.text(text, color));
    }

    // ---------- ability selection ----------
    public List<Ability> available(Player p) {
        List<Ability> list = new ArrayList<>();
        for (Ability a : Ability.values()) {
            boolean ok = a.piece == null ? ArmorItems.fullSet(p) : ArmorItems.wears(p, a.piece);
            if (ok) list.add(a);
        }
        return list;
    }

    public Ability selected(Player p) {
        List<Ability> list = available(p);
        if (list.isEmpty()) return null;
        Ability cur = selected.get(p.getUniqueId());
        if (cur == null || !list.contains(cur)) {
            cur = list.get(0);
            selected.put(p.getUniqueId(), cur);
        }
        return cur;
    }

    public void cycle(Player p) {
        List<Ability> list = available(p);
        if (list.isEmpty()) return;
        Ability cur = selected(p);
        Ability next = list.get((list.indexOf(cur) + 1) % list.size());
        selected.put(p.getUniqueId(), next);
        bar(p, "Selected: " + next.display + "  (F = cast, Shift+F = switch)", NamedTextColor.AQUA);
    }

    // ---------- casting ----------
    public boolean cast(Player p, Ability a) {
        boolean ok = a.piece == null ? ArmorItems.fullSet(p) : ArmorItems.wears(p, a.piece);
        if (!ok) {
            bar(p, a.piece == null ? "Requires the full Glitch Armor set." : "You must wear the " + a.piece.display + ".",
                    NamedTextColor.RED);
            return false;
        }
        long now = System.currentTimeMillis();
        EnumMap<Ability, Long> cds = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new EnumMap<>(Ability.class));
        long ready = cds.getOrDefault(a, 0L);
        if (ready > now) {
            long secs = (ready - now + 999) / 1000;
            bar(p, a.display + " recharging: " + secs + "s", NamedTextColor.RED);
            return false;
        }
        boolean fired = switch (a) {
            case SCAN -> scan(p);
            case SHIFT -> shift(p);
            case DASH -> dash(p);
            case COORD -> coord(p);
            case OVERLOAD -> overload(p);
        };
        if (fired) {
            cds.put(a, now + cfg().getInt("cooldowns." + a.key, a.cooldown) * 1000L);
        }
        return fired;
    }

    // ---------- helmet ----------
    private boolean scan(Player p) {
        double r = cfg().getDouble("scan.radius", 50);
        int ticks = cfg().getInt("scan.duration-ticks", 100);
        int found = 0;
        for (Player t : p.getWorld().getPlayers()) {
            if (t == p || t.getGameMode() == GameMode.SPECTATOR) continue;
            if (t.getLocation().distanceSquared(p.getLocation()) > r * r) continue;
            t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, ticks, 0, false, false, false));
            GlitchFx.burst(t.getLocation().add(0, 1, 0), 14, 0.5);
            found++;
        }
        final int count = found;
        new BukkitRunnable() {
            double rad = 1;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                GlitchFx.ring(p.getLocation(), rad, (int) (rad * 8) + 16);
                rad += 2;
                if (rad > 20) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
        bar(p, "SYSTEM SCAN: " + count + " target(s) revealed", NamedTextColor.AQUA);
        return true;
    }

    // ---------- chestplate ----------
    private boolean shift(Player p) {
        final UUID id = p.getUniqueId();
        final int ticks = cfg().getInt("shift.immunity-ticks", 60);
        immune.add(id);
        bar(p, "REALITY SHIFT", NamedTextColor.LIGHT_PURPLE);
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline() || p.isDead()) { immune.remove(id); cancel(); return; }
                if (t >= ticks) {
                    immune.remove(id);
                    cancel();
                    shockwave(p, cfg().getDouble("shift.shockwave-radius", 6.0),
                            cfg().getDouble("shift.shockwave-strength", 1.7), 0);
                    return;
                }
                if (t % 2 == 0) GlitchFx.aura(p);
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    // ---------- leggings ----------
    private boolean dash(Player p) {
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1e-4) dir = new Vector(0, 0, 1);
        final Vector d = dir.normalize();
        final double speed = cfg().getDouble("dash.speed", 1.3);
        final int ticks = cfg().getInt("dash.ticks", 8);
        final double dmg = cfg().getDouble("dash.damage", 6.0);
        final Set<UUID> hit = new HashSet<>();
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline() || p.isDead() || t++ >= ticks) { cancel(); return; }
                p.setVelocity(d.clone().multiply(speed).setY(Math.max(0.05, p.getVelocity().getY())));
                p.setFallDistance(0);
                GlitchFx.afterimage(p.getLocation());
                for (Entity e : p.getNearbyEntities(1.6, 1.3, 1.6)) {
                    if (e instanceof LivingEntity le && e != p && hit.add(e.getUniqueId())) {
                        le.damage(dmg, p);
                        GlitchFx.burst(le.getLocation().add(0, 1, 0), 14, 0.4);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        bar(p, "DATA DASH", NamedTextColor.AQUA);
        return true;
    }

    // ---------- boots ----------
    private boolean coord(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        double max = cfg().getDouble("coord.max-distance", 8.0);
        RayTraceResult hit = p.getWorld().rayTraceBlocks(eye, dir, max, FluidCollisionMode.NEVER, true);
        double dist = hit == null ? max : Math.max(0, hit.getHitPosition().distance(eye.toVector()) - 0.9);
        Location dest = null;
        for (double d = dist; d >= 1.0; d -= 0.5) {
            Location c = p.getLocation().add(dir.clone().multiply(d));
            if (isFree(c)) { dest = c; break; }
        }
        if (dest == null) {
            bar(p, "COORDINATE ERROR: no valid coordinates", NamedTextColor.RED);
            return false;
        }
        Location from = p.getLocation();
        GlitchFx.afterimage(from);
        GlitchFx.burst(from.clone().add(0, 1, 0), 20, 0.5);
        dest.setYaw(from.getYaw());
        dest.setPitch(from.getPitch());
        p.teleport(dest);
        p.setFallDistance(0);
        GlitchFx.burst(dest.clone().add(0, 1, 0), 20, 0.5);
        bar(p, "COORDINATE ERROR", NamedTextColor.RED);
        return true;
    }

    /** Feet and head space are free and not liquid. */
    public boolean isFree(Location c) {
        Block feet = c.getBlock();
        Block head = c.clone().add(0, 1, 0).getBlock();
        return feet.isPassable() && !feet.isLiquid() && head.isPassable() && !head.isLiquid();
    }

    /** Free space with solid ground underneath (used for the passive dodge). */
    public boolean isStandable(Location c) {
        return isFree(c) && c.clone().subtract(0, 1, 0).getBlock().isSolid();
    }

    // ---------- full set ----------
    private boolean overload(Player p) {
        final UUID id = p.getUniqueId();
        if (overloaded.contains(id)) return false;
        final int secs = cfg().getInt("overload.duration-seconds", 12);
        final int ticks = secs * 20;
        overloaded.add(id);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 1, false, false, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, ticks, 0, false, false, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, ticks, 0, false, false, false));
        p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 50, 0, false, false, false)); // screen distortion
        GlitchFx.shockwave(p.getLocation(), 3);
        bar(p, "S Y S T E M   O V E R L O A D", NamedTextColor.RED);
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline() || p.isDead()) { overloaded.remove(id); cancel(); return; }
                if (t >= ticks) {
                    overloaded.remove(id);
                    cancel();
                    p.removePotionEffect(PotionEffectType.GLOWING);
                    shockwave(p, cfg().getDouble("overload.shockwave-radius", 10.0),
                            cfg().getDouble("overload.shockwave-strength", 2.2),
                            cfg().getDouble("overload.shockwave-damage", 5.0));
                    return;
                }
                if (t % 2 == 0) GlitchFx.aura(p);
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    // ---------- shared ----------
    private void shockwave(Player p, double radius, double strength, double damage) {
        Location c = p.getLocation();
        GlitchFx.shockwave(c, radius);
        for (Entity e : p.getNearbyEntities(radius, radius, radius)) {
            if (!(e instanceof LivingEntity le) || e == p) continue;
            if (le instanceof Player pl && pl.getGameMode() == GameMode.SPECTATOR) continue;
            Vector v = le.getLocation().toVector().subtract(c.toVector());
            v.setY(0);
            if (v.lengthSquared() < 1e-4) {
                v = new Vector(ThreadLocalRandom.current().nextDouble() - 0.5, 0, ThreadLocalRandom.current().nextDouble() - 0.5);
            }
            v.normalize().multiply(strength).setY(0.45);
            le.setVelocity(v);
            if (damage > 0) le.damage(damage, p);
        }
    }
}
