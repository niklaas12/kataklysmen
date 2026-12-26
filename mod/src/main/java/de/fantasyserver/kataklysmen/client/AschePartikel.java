package de.fantasyserver.kataklysmen.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** Client-Partikel des Aschesommers (Abschnitt 9): feiner grauer Ascheregen, Hitzeflimmern, Dampf ueber Wasser. */
public final class AschePartikel {
    private AschePartikel() {}

    /** Ascheflocke: sinkt langsam, pendelt, verschwindet am Boden. */
    public static class Asche extends TextureSheetParticle {
        private final float pendel = random.nextFloat() * 6.28f;

        Asche(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = dy;
            zd = dz;
            gravity = 0f;
            friction = 1f;
            lifetime = 80 + random.nextInt(40);
            quadSize = 0.03f + random.nextFloat() * 0.04f;
            float g = 0.35f + random.nextFloat() * 0.25f;
            setColor(g, g, g);
            alpha = 0.85f;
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
            double w = Mth.sin(age * 0.12f + pendel) * 0.015;
            move(xd + w, yd, zd + w * 0.5);
            roll += 0.03f;
            if (onGround) remove();
            if (age > lifetime - 10) alpha = 0.85f * (lifetime - age) / 10f;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** Hitzeflimmern: fast durchsichtig, steigt langsam ueber heissem Boden, wabert und blendet weich ein und aus. */
    public static class Flimmern extends TextureSheetParticle {
        private final float phase = random.nextFloat() * 6.28f;
        private final float maxAlpha;

        Flimmern(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = 0.01 + random.nextDouble() * 0.01;
            zd = dz;
            gravity = 0f;
            friction = 1f;
            lifetime = 30 + random.nextInt(20);
            quadSize = 0.4f + random.nextFloat() * 0.4f;
            maxAlpha = 0.10f + random.nextFloat() * 0.08f;
            alpha = 0f;
            hasPhysics = false;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            alpha = maxAlpha * Mth.sin(t * Mth.PI);
            xd = Mth.sin(age * 0.4f + phase) * 0.01;
            roll = Mth.sin(age * 0.2f + phase) * 0.15f;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** Dampf ueber Wasser: steigt auf, waechst und verblasst. */
    public static class Dampf extends TextureSheetParticle {
        Dampf(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = 0.02 + random.nextDouble() * 0.02;
            zd = dz;
            gravity = -0.001f;
            friction = 0.96f;
            lifetime = 40 + random.nextInt(20);
            quadSize = 0.15f;
            alpha = 0.3f;
            hasPhysics = false;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            quadSize = 0.15f + 0.35f * t;
            alpha = 0.3f * (1f - t);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    public record AscheProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Asche(l, x, y, z, dx, dy, dz, sprites);
        }
    }

    public record FlimmernProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Flimmern(l, x, y, z, dx, dy, dz, sprites);
        }
    }

    public record DampfProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Dampf(l, x, y, z, dx, dy, dz, sprites);
        }
    }
}
