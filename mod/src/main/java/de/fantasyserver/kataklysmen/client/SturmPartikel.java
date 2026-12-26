package de.fantasyserver.kataklysmen.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Client-Partikel der Sturmfront (Abschnitt 9): schraeger Regen mit Aufprall-Spritzern und Nebelbaenke. */
public final class SturmPartikel {
    private SturmPartikel() {}

    /** Regentropfen: fliegt mit dem Wind, kippt im Bild mit der Bewegung, spritzt beim Aufprall. */
    public static class Regen extends TextureSheetParticle {
        Regen(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = dy;
            zd = dz;
            gravity = 0f;
            friction = 1f;
            lifetime = 40;
            quadSize = 0.12f + random.nextFloat() * 0.06f;
            alpha = 0.55f;
            hasPhysics = true;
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
            move(xd, yd, zd);
            if (onGround || (xd != 0 && x == xo && z == zo)) {
                level.addParticle(ParticleTypes.SPLASH, x, y + 0.05, z, 0, 0, 0);
                remove();
                return;
            }
            // Im Bild kippen: Bewegung relativ zur Kamera
            Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vector3f left = cam.getLeftVector(), up = cam.getUpVector();
            Vec3 v = new Vec3(xd, yd, zd);
            double h = -(v.x * left.x() + v.y * left.y() + v.z * left.z());
            double u = v.x * up.x() + v.y * up.y() + v.z * up.z();
            roll = (float) Mth.atan2(h, -u);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** Nebelbank: gross, durchscheinend, zieht langsam mit dem Wind, blendet ein und aus. */
    public static class Nebel extends TextureSheetParticle {
        private final float maxAlpha;

        Nebel(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            xd = dx;
            yd = dy;
            zd = dz;
            gravity = 0f;
            friction = 1f;
            lifetime = 140 + random.nextInt(80);
            quadSize = 2.5f + random.nextFloat() * 2f;
            maxAlpha = 0.18f + random.nextFloat() * 0.12f;
            alpha = 0f;
            hasPhysics = false;
            float g = 0.75f + random.nextFloat() * 0.1f;
            setColor(g * 0.95f, g, g * 0.95f);
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float t = age / (float) lifetime;
            alpha = maxAlpha * Math.min(1f, Math.min(t * 5f, (1f - t) * 4f));
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    public record RegenProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Regen(l, x, y, z, dx, dy, dz, sprites);
        }
    }

    public record NebelProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double dx, double dy, double dz) {
            return new Nebel(l, x, y, z, dx, dy, dz, sprites);
        }
    }
}
