package de.fantasyserver.kataklysmen.zauberdeko;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Partikel vom Server in Formen. Sparsam: Jeder Aufruf je Punkt ist ein Paket. */
public final class Funken {
    private Funken() {}

    public static ParticleOptions staub(int rgb, float groesse) {
        return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), groesse);
    }

    /** Eine Wolke aus {@code zahl} Partikeln in einem einzigen Paket. */
    public static void wolke(ServerLevel l, ParticleOptions p, Vec3 o, int zahl, double breit, double hoch, double tempo) {
        l.sendParticles(p, o.x, o.y, o.z, zahl, breit, hoch, breit, tempo);
    }

    /** Ein einzelner Partikel mit Geschwindigkeit. */
    public static void strahl(ServerLevel l, ParticleOptions p, Vec3 o, Vec3 v) {
        l.sendParticles(p, o.x, o.y, o.z, 0, v.x, v.y, v.z, 1);
    }

    public static void ring(ServerLevel l, ParticleOptions p, Vec3 m, double radius, int zahl, double dreh) {
        for (int i = 0; i < zahl; i++) {
            double a = Math.PI * 2 * i / zahl + dreh;
            l.sendParticles(p, m.x + Math.cos(a) * radius, m.y, m.z + Math.sin(a) * radius, 1, 0.04, 0.04, 0.04, 0);
        }
    }

    public static void linie(ServerLevel l, ParticleOptions p, Vec3 von, Vec3 nach, double abstand) {
        Vec3 d = nach.subtract(von);
        int n = (int) Math.min(48, Math.max(1, d.length() / abstand));
        for (int i = 0; i <= n; i++) {
            Vec3 o = von.add(d.scale((double) i / n));
            l.sendParticles(p, o.x, o.y, o.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    /** Gezackte Linie wie ein Blitz. */
    public static void blitz(ServerLevel l, ParticleOptions p, Vec3 von, Vec3 nach) {
        int teile = (int) Math.max(2, von.distanceTo(nach) / 1.6);
        Vec3 alt = von;
        for (int i = 1; i <= teile; i++) {
            Vec3 o = von.lerp(nach, (double) i / teile);
            if (i < teile) o = o.add((l.random.nextDouble() - 0.5) * 0.9, (l.random.nextDouble() - 0.5) * 0.9, (l.random.nextDouble() - 0.5) * 0.9);
            linie(l, p, alt, o, 0.28);
            alt = o;
        }
    }
}
