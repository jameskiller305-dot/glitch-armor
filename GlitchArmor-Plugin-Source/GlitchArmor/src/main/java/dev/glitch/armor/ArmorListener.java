package dev.glitch.armor;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityKnockbackEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import net.kyori.adventure.text.Component;

import java.util.concurrent.ThreadLocalRandom;

public final class ArmorListener implements Listener {
    private final GlitchArmorPlugin plugin;
    private final AbilityManager abilities;
    private final GlitchTask task;

    public ArmorListener(GlitchArmorPlugin plugin, AbilityManager abilities, GlitchTask task) {
        this.plugin = plugin;
        this.abilities = abilities;
        this.task = task;
    }

    // ---------- keybind: F casts, Shift+F switches ability ----------
    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (ArmorItems.worn(p).isEmpty()) return;
        e.setCancelled(true);
        if (p.isSneaking()) {
            abilities.cycle(p);
            return;
        }
        Ability a = abilities.selected(p);
        if (a != null) abilities.cast(p, a);
    }

    // ---------- damage passives ----------
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        DamageCause cause = e.getCause();
        if (cause == DamageCause.VOID || cause == DamageCause.KILL) return;

        // Reality Shift immunity
        if (abilities.isImmune(p)) {
            e.setCancelled(true);
            GlitchFx.burst(p.getLocation().add(0, 1, 0), 4, 0.4);
            return;
        }
        // Leggings: reduced fall damage
        if (cause == DamageCause.FALL && ArmorItems.wears(p, Piece.LEGGINGS)) {
            e.setDamage(e.getDamage() * plugin.getConfig().getDouble("leggings.fall-damage-multiplier", 0.30));
        }
        // Chestplate: Corrupted Protection
        if (ArmorItems.wears(p, Piece.CHESTPLATE)) {
            double chance = plugin.getConfig().getDouble("chestplate.passive-chance", 0.20);
            if (ThreadLocalRandom.current().nextDouble() < chance) {
                double red = plugin.getConfig().getDouble("chestplate.passive-reduction", 0.40);
                e.setDamage(e.getDamage() * (1.0 - red));
                Location c = p.getLocation().add(0, 1, 0);
                GlitchFx.fragments(c, 10, 0.5, 0.8, 0.5);
                GlitchFx.ring(p.getLocation(), 0.9, 18);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        // Boots: glitch dodge
        if (e.getEntity() instanceof Player victim && ArmorItems.wears(victim, Piece.BOOTS) && !abilities.isImmune(victim)) {
            double chance = plugin.getConfig().getDouble("boots.dodge-chance", 0.10);
            if (ThreadLocalRandom.current().nextDouble() < chance) {
                Location dest = findDodgeSpot(victim);
                if (dest != null) {
                    e.setCancelled(true);
                    Location from = victim.getLocation();
                    GlitchFx.afterimage(from);
                    dest.setYaw(from.getYaw());
                    dest.setPitch(from.getPitch());
                    victim.teleport(dest);
                    GlitchFx.burst(dest.clone().add(0, 1, 0), 16, 0.5);
                    victim.sendActionBar(Component.text("Unstable Position - attack dodged"));
                    return;
                }
            }
        }
        // Full set: attacks while overloaded leave glitch particles and corrupt the target
        Player attacker = null;
        if (e.getDamager() instanceof Player pl) attacker = pl;
        else if (e.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player pl) attacker = pl;
        if (attacker != null && abilities.isOverloaded(attacker) && e.getEntity() instanceof LivingEntity target) {
            Location c = target.getLocation().add(0, 1, 0);
            GlitchFx.burst(c, 16, 0.4);
            target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, c, 8, 0.3, 0.5, 0.3, 0.1);
            int ticks = plugin.getConfig().getInt("overload.corruption-ticks", 60);
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 0, false, true, false));
            target.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, ticks, 0, false, true, false));
        }
    }

    private Location findDodgeSpot(Player p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 10; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double d = 2 + r.nextDouble() * 2;
            Location c = p.getLocation().add(Math.cos(ang) * d, 0, Math.sin(ang) * d);
            if (abilities.isStandable(c)) return c;
        }
        return null;
    }

    // Boots: occasionally ignore knockback
    @EventHandler(ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent e) {
        if (!(e.getEntity() instanceof Player p) || !ArmorItems.wears(p, Piece.BOOTS)) return;
        double chance = plugin.getConfig().getDouble("boots.anti-knockback-chance", 0.25);
        if (ThreadLocalRandom.current().nextDouble() < chance) {
            e.setCancelled(true);
            GlitchFx.burst(p.getLocation().add(0, 0.3, 0), 6, 0.4);
        }
    }

    // ---------- resource pack + cleanup ----------
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        String url = plugin.getConfig().getString("resource-pack.url", "");
        if (url == null || url.isBlank()) return;
        String sha = plugin.getConfig().getString("resource-pack.sha1", "");
        byte[] hash = hex(sha);
        Component prompt = Component.text(plugin.getConfig().getString("resource-pack.prompt", "Glitch Armor textures"));
        boolean force = plugin.getConfig().getBoolean("resource-pack.force", false);
        if (hash == null) e.getPlayer().setResourcePack(url, (byte[]) null, prompt, force);
        else e.getPlayer().setResourcePack(url, hash, prompt, force);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        abilities.cleanup(e.getPlayer().getUniqueId());
        task.forget(e.getPlayer().getUniqueId());
    }

    private static byte[] hex(String s) {
        if (s == null || s.length() != 40) return null;
        byte[] out = new byte[20];
        for (int i = 0; i < 20; i++) {
            out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }
}
