package de.fantasyserver.kataklysmen.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** Client-Partikel der Ewigen Nacht (Abschnitt 9): dunkle, bewegte Schatten am Boden (auch fuer die Schattenhaende). */
public final class NachtPartikel {
    private NachtPartikel() {}

    /** Schatten: flach ueber dem Boden, kriecht langsam, blendet ein und aus. */
    public static class Schatten extends TextureSheetParticle {
        private final float phase = random.nextFloat() * 6.28f;

        Schatten(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = dy;
            zd = dz;
            gravity = 0f;
            friction = 0.98f;
            lifetime = 60 + random.nextInt(60);
            quadSize = 0.35f + random.nextFloat() * 0.4f;
            float d = random.nextFloat() * 0.04f;
            setColor(0.04f + d, 0.02f + d, 0.08f + d);
            alpha = 0f;
            hasPhysics = false;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            alpha = 0.7f * Mth.sin(t * Mth.PI);
            xd += Mth.sin(age * 0.05f + phase) * 0.001;
            zd += Mth.cos(age * 0.05f + phase) * 0.001;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    public record SchattenProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Schatten(l, x, y, z, dx, dy, dz, sprites);
        }
    }
}
