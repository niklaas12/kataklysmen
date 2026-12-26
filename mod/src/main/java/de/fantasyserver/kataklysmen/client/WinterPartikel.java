package de.fantasyserver.kataklysmen.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** Client-Partikel des Ewigen Winters (Abschnitt 9): waagrecht fliegende Schneeflocken, Verwehungen und Atemwolken. */
public final class WinterPartikel {
    private WinterPartikel() {}

    /** Schneeflocke: fliegt mit dem Wind, taumelt, verschwindet beim Aufprall. */
    public static class Schnee extends TextureSheetParticle {
        private final float taumel = random.nextFloat() * 6.28f;

        Schnee(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = dy;
            zd = dz;
            gravity = 0f;
            friction = 1f;
            lifetime = 60 + random.nextInt(30);
            quadSize = 0.05f + random.nextFloat() * 0.05f;
            alpha = 0.9f;
            hasPhysics = true;
            roll = random.nextFloat() * 6.28f;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            oRoll = roll;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            double w = Mth.sin(age * 0.25f + taumel) * 0.02;
            move(xd + w, yd, zd - w);
            roll += 0.08f;
            if (onGround || (xd != 0 && x == xo && z == zo)) remove();
            if (age > lifetime - 10) alpha = 0.9f * (lifetime - age) / 10f;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** Atemwolke: klein, steigt leicht auf, waechst und verblasst. */
    public static class Atem extends TextureSheetParticle {
        Atem(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = dy;
            zd = dz;
            gravity = -0.002f;
            friction = 0.9f;
            lifetime = 22 + random.nextInt(8);
            quadSize = 0.08f;
            alpha = 0.45f;
            hasPhysics = false;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            quadSize = 0.08f + 0.18f * t;
            alpha = 0.45f * (1f - t);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    public record SchneeProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Schnee(l, x, y, z, dx, dy, dz, sprites);
        }
    }

    public record AtemProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Atem(l, x, y, z, dx, dy, dz, sprites);
        }
    }
}
