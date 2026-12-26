package de.fantasyserver.kataklysmen.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * Client-Partikel der Wucherung (Abschnitt 9): leuchtende Sporen, die aufsteigen und im Dunkeln schimmern,
 * Leuchtpartikel ueber Pflanzen und gelbe Pollen (auch fuer die Pollenwolken des Urwuchses).
 */
public final class WucherungPartikel {
    private WucherungPartikel() {}

    /** Leuchtende Spore: steigt langsam, treibt mit der Geschwindigkeit, schimmert (volle Helligkeit). */
    public static class Spore extends TextureSheetParticle {
        private final float phase = random.nextFloat() * 6.28f;

        Spore(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = dy;
            zd = dz;
            gravity = 0f;
            friction = 1f;
            lifetime = 100 + random.nextInt(80);
            quadSize = 0.03f + random.nextFloat() * 0.03f;
            setColor(0.75f + random.nextFloat() * 0.2f, 1f, 0.55f + random.nextFloat() * 0.3f);
            alpha = 0f;
            hasPhysics = false;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            alpha = 0.9f * Mth.sin(t * Mth.PI) * (0.7f + 0.3f * Mth.sin(age * 0.3f + phase));
            xd += Mth.sin(age * 0.07f + phase) * 0.0008;
            zd += Mth.cos(age * 0.07f + phase) * 0.0008;
        }

        @Override
        public int getLightColor(float pt) {
            return LightTexture.FULL_BRIGHT;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** Leuchtpartikel ueber Pflanzen: schwebt auf der Stelle, glimmt auf und ab. */
    public static class Leuchten extends TextureSheetParticle {
        private final float phase = random.nextFloat() * 6.28f;

        Leuchten(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = dy;
            zd = dz;
            gravity = 0f;
            friction = 0.9f;
            lifetime = 60 + random.nextInt(40);
            quadSize = 0.05f + random.nextFloat() * 0.04f;
            setColor(0.85f, 1f, 0.45f);
            alpha = 0f;
            hasPhysics = false;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            alpha = Mth.sin(t * Mth.PI) * (0.5f + 0.5f * Mth.sin(age * 0.25f + phase));
            yd += Mth.sin(age * 0.1f + phase) * 0.0006;
        }

        @Override
        public int getLightColor(float pt) {
            return LightTexture.FULL_BRIGHT;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** Gelbe Pollen: weiche Wolke, treibt, waechst und verblasst. */
    public static class Pollen extends TextureSheetParticle {
        Pollen(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx + (random.nextDouble() - 0.5) * 0.01;
            yd = dy + random.nextDouble() * 0.005;
            zd = dz + (random.nextDouble() - 0.5) * 0.01;
            gravity = 0f;
            friction = 0.98f;
            lifetime = 60 + random.nextInt(40);
            quadSize = 0.2f + random.nextFloat() * 0.2f;
            float g = 0.8f + random.nextFloat() * 0.15f;
            setColor(0.98f, g, 0.3f);
            alpha = 0f;
            hasPhysics = false;
            roll = random.nextFloat() * 6.28f;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            alpha = 0.45f * Mth.sin(t * Mth.PI);
            quadSize *= 1.004f;
            oRoll = roll;
            roll += 0.01f;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    public record SporeProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Spore(l, x, y, z, dx, dy, dz, sprites);
        }
    }

    public record LeuchtenProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Leuchten(l, x, y, z, dx, dy, dz, sprites);
        }
    }

    public record PollenProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Pollen(l, x, y, z, dx, dy, dz, sprites);
        }
    }
}
