package de.fantasyserver.kataklysmen.kreatur;

import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Sturmfront: der Boeenwicht blaest alles fort, der Donnerwidder rennt es um. */
public final class Sturmkreaturen {
    private Sturmkreaturen() {}

    /** Geschosse wirft sein Wirbel zurueck, ausser er holt gerade Luft. */
    public static class Boeenwicht extends Kreatur {
        private static final double WEIT = 6.5;

        public Boeenwicht(EntityType<? extends Boeenwicht> t, Level l) {
            super(t, l);
        }

        @Override
        public EventType event() {
            return EventType.STURMFRONT;
        }

        @Override
        protected double reichweite() {
            return 5;
        }

        @Override
        protected double abstand() {
            return 3.5;
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            beginne("boee");
            pause = 60 + random.nextInt(20);
            zeichen(l, KampfEffekt.Art.KEGEL, 0x93D8FF, position(), WEIT, 38, getYRot(), 17);
            playSound(SoundEvents.BREEZE_INHALE, 1f, 1.2f);
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            Vec3 vorn = Vec3.directionFromRotation(0, yBodyRot);
            playSound(SoundEvents.BREEZE_SHOOT, 1f, 1.1f);
            for (int i = 0; i < 22; i++) {
                double a = Math.toRadians(random.nextDouble() * 70 - 35);
                Vec3 v = vorn.yRot((float) a).scale(0.45 + random.nextDouble() * 0.5);
                l.sendParticles(ParticleTypes.CLOUD, getX() + vorn.x, getY() + 0.7, getZ() + vorn.z, 0, v.x, 0.03, v.z, 1);
            }
            for (LivingEntity z : opferUm(l, position(), WEIT, 3)) {
                Vec3 weg = z.position().subtract(position()).multiply(1, 0, 1);
                if (weg.length() > 1 && cos(weg, vorn) < Math.cos(Math.toRadians(42))) continue;
                treffe(z, 1);
                weg = weg.lengthSqr() < 0.01 ? vorn : weg.normalize();
                double k = 1.25 * wucht() * (1 - z.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
                z.push(weg.x * k, 0.42 * Math.min(1, k), weg.z * k);
                z.hurtMarked = true;
            }
        }

        @Override
        public ProjectileDeflection deflection(Projectile p) {
            return aktion().isEmpty() && isAlive() ? ProjectileDeflection.REVERSE : super.deflection(p);
        }

        @Override
        public boolean causeFallDamage(float h, float f, DamageSource s) {
            return false;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (!level().isClientSide) return;
            double a = tickCount * 0.7;
            level().addParticle(ParticleTypes.WHITE_SMOKE, getX() + Math.cos(a) * 0.5, getY() + 0.1, getZ() + Math.sin(a) * 0.5, -Math.sin(a) * 0.05, 0.02, Math.cos(a) * 0.05);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.BREEZE_IDLE_GROUND;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return SoundEvents.BREEZE_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.BREEZE_DEATH;
        }

        @Override
        protected void playStepSound(BlockPos p, BlockState s) {}

        @Override
        public float getVoicePitch() {
            return 1.4f + random.nextFloat() * 0.2f;
        }
    }

    /** Scharrt, senkt den Kopf und rennt geradeaus. Trifft er dabei eine Wand, steht er benommen da und ist verwundbar. */
    public static class Donnerwidder extends Kreatur {
        private static final int LAUF = 28, BENOMMEN = 60;
        private Vec3 bahn = Vec3.ZERO;

        public Donnerwidder(EntityType<? extends Donnerwidder> t, Level l) {
            super(t, l);
            xpReward = 12;
        }

        @Override
        public EventType event() {
            return EventType.STURMFRONT;
        }

        @Override
        protected double reichweite() {
            return 13;
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            if (zielIn(2.2) != null) {
                beginne("stoss");
                pause = 30;
                return;
            }
            if (distanceTo(z) < 5) {
                getNavigation().moveTo(z, 1.1);
                pause = 6;
                return;
            }
            beginne("scharrt");
            pause = 130;
            bahn = richtung();
            zeichen(l, KampfEffekt.Art.STREIFEN, 0x93D8FF, position(), 16, 1.1, getYRot(), 24);
            playSound(SoundEvents.GOAT_PREPARE_RAM, 1.4f, 0.6f);
        }

        @Override
        protected void waehrend(ServerLevel l, String clip, int t) {
            if (clip.equals("stoss") || clip.equals("benommen")) return;
            setYRot((float) (Math.atan2(bahn.z, bahn.x) * 180 / Math.PI) - 90f);
            yBodyRot = yHeadRot = getYRot();
            if (!clip.equals("anlauf")) return;
            setDeltaMovement(bahn.x * 0.62, getDeltaMovement().y, bahn.z * 0.62);
            hasImpulse = true;
            if (t % 2 == 0) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.4, getZ(), 5, 0.6, 0.3, 0.6, 0.1);
            if (t % 4 == 0) playSound(SoundEvents.GOAT_STEP, 1.2f, 0.6f);
            for (LivingEntity z : opferUm(l, vor(1.1), 1.1, 2)) {
                stoss(l, z, 1.4, 1.5);
                beginne("stoss");
                setDeltaMovement(getDeltaMovement().scale(0.2));
                return;
            }
            if (t > 3 && horizontalCollision) {
                beginne("benommen", BENOMMEN);
                playSound(SoundEvents.GOAT_RAM_IMPACT, 1.5f, 0.6f);
                l.sendParticles(ParticleTypes.CRIT, getX() + bahn.x, getY() + 1.2, getZ() + bahn.z, 16, 0.4, 0.4, 0.4, 0.2);
            }
        }

        private void stoss(ServerLevel l, LivingEntity z, double faktor, double kraft) {
            if (!treffe(z, faktor)) return;
            z.knockback(kraft * wucht(), -bahn.x, -bahn.z);
            z.hurtMarked = true;
            Vec3 o = z.position();
            playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.6f);
            for (int i = 0; i < 10; i++) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.x + (i % 3 - 1) * 0.25, o.y + i * 0.4, o.z + (i % 2) * 0.3, 2, 0.05, 0.1, 0.05, 0.05);
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            // nach dem Anlauf spielt dieselbe Bewegung den Stoss, getroffen ist dann schon
            LivingEntity z = zielIn(2.6);
            if (z == null || pause > 100) return;
            bahn = richtung();
            stoss(l, z, 0.8, 0.7);
        }

        @Override
        protected void ende(ServerLevel l, String clip) {
            if (clip.equals("scharrt")) beginne("anlauf", LAUF);
        }

        @Override
        public boolean hurt(DamageSource s, float menge) {
            return super.hurt(s, aktion().equals("benommen") ? menge * 1.5f : menge);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.GOAT_SCREAMING_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return SoundEvents.GOAT_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.GOAT_DEATH;
        }

        @Override
        protected void playStepSound(BlockPos p, BlockState s) {
            playSound(SoundEvents.GOAT_STEP, 0.6f, 0.6f);
        }

        @Override
        public float getVoicePitch() {
            return 0.55f + random.nextFloat() * 0.1f;
        }
    }
}
