package dev.glitch.armor;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

public final class GlitchFx {
    public static final Color BLUE = Color.fromRGB(0, 150, 255);
    public static final Color RED = Color.fromRGB(255, 30, 60);
    public static final Color WHITE = Color.fromRGB(255, 255, 255);
    public static final Color PURPLE = Color.fromRGB(110, 30, 190);

    private GlitchFx() {}

    private static Particle.DustOptions dust(Color c, float size) {
        return new Particle.DustOptions(c, size);
    }

    private static Color pick() {
        int r = ThreadLocalRandom.current().nextInt(10);
        return r < 4 ? BLUE : r < 8 ? RED : r < 9 ? WHITE : PURPLE;
    }

    public static void dustAt(Location l, Color c, float size) {
        l.getWorld().spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, dust(c, size));
    }

    public static void fragments(Location center, int n, double rx, double ry, double rz) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < n; i++) {
            Location l = center.clone().add((r.nextDouble() - 0.5) * 2 * rx,
                    (r.nextDouble() - 0.5) * 2 * ry, (r.nextDouble() - 0.5) * 2 * rz);
            dustAt(l, pick(), 0.6f + r.nextFloat() * 0.9f);
        }
    }

    public static void burst(Location c, int n, double spread) {
        fragments(c, n, spread, spread, spread);
        c.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, c, 4, spread, spread, spread, 0.05);
    }

    public static void ring(Location c, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            Location l = c.clone().add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius);
            dustAt(l, i % 2 == 0 ? BLUE : RED, 1.3f);
        }
    }

    public static void shockwave(Location c, double maxRadius) {
        for (double f : new double[]{0.25, 0.5, 0.75, 1.0}) {
            ring(c, maxRadius * f, (int) (maxRadius * f * 10) + 16);
        }
        burst(c.clone().add(0, 1, 0), 30, 1.2);
    }

    /** A flickering red/blue silhouette left behind by dashes and teleports. */
    public static void afterimage(Location feet) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (double y = 0; y <= 1.8; y += 0.2) {
            dustAt(feet.clone().add(-0.2 + r.nextDouble() * 0.1, y, 0), BLUE, 1.1f);
            dustAt(feet.clone().add(0.2 - r.nextDouble() * 0.1, y, 0), RED, 1.1f);
        }
        dustAt(feet.clone().add(0, 1.95, 0), WHITE, 1.4f);
    }

    public static void aura(Player p) {
        Location base = p.getLocation().add(0, 1, 0);
        fragments(base, 8, 0.5, 0.9, 0.5);
        if (ThreadLocalRandom.current().nextInt(3) == 0) {
            p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, base, 3, 0.4, 0.8, 0.4, 0.05);
        }
    }
}
