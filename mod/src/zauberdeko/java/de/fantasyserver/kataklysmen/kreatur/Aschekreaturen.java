package de.fantasyserver.kataklysmen.kreatur;

import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import de.fantasyserver.kataklysmen.zauberdeko.ZauberFeld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Aschesommer: der Schlackenkrabbler ist gepanzert, bis ihn etwas abkuehlt, der Aschengeist stuerzt durch seine Opfer. */
public final class Aschekreaturen {
    private Aschekreaturen() {}

    /** Wasser, Schneebaelle und Eiszauber sprengen den Panzer: Dampf verbrueht, wer daneben steht, danach ist er weich. */
    public static class Schlackenkrabbler extends Kreatur {
        public Schlackenkrabbler(EntityType<? extends Schlackenkrabbler> t, Level l) {
            super(t, l);
        }

        @Override
        public EventType event() {
            return EventType.ASCHESOMMER;
        }

        @Override
        protected double reichweite() {
            return 1.4;
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            beginne("biss");
            pause = 26;
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            if (clip.equals("biss")) {
                LivingEntity z = zielIn(1.9);
                if (z != null && treffe(z, 1)) z.igniteForSeconds(3);
                playSound(SoundEvents.CRAFTER_CRAFT, 0.8f, 0.7f);
                return;
            }
            weich();
            Vec3 o = position();
            playSound(SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.8f);
            playSound(SoundEvents.DEEPSLATE_BREAK, 1.2f, 0.7f);
            l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, o.x, o.y + 0.6, o.z, 14, 0.6, 0.2, 0.6, 0.03);
            EffektEntity.truemmer(l, o.add(0, 0.5, 0), 6, 0.5, Blocks.BLACKSTONE.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState());
            for (LivingEntity z : opferUm(l, o, 2.4, 2)) treffe(z, 0.75);
        }

        private void weich() {
            zustand(true);
            getAttribute(Attributes.ARMOR).setBaseValue(0);
        }

        @Override
        public void readAdditionalSaveData(CompoundTag t) {
            super.readAdditionalSaveData(t);
            if (zustand()) weich();
        }

        private void platzen() {
            if (zustand() || aktion().equals("platzt")) return;
            beginne("platzt");
            pause = 30;
        }

        @Override
        public void tick() {
            super.tick();
            if (!level().isClientSide && isAlive() && isInWaterRainOrBubble()) platzen();
        }

        @Override
        public boolean hurt(DamageSource s, float menge) {
            if (!level().isClientSide && (AufgabenBoss.eis(s) || s.getDirectEntity() instanceof Snowball)) platzen();
            return super.hurt(s, menge);
        }

        @Override
        public boolean zeigt(String knochen) {
            return !zustand() || !knochen.startsWith("platte") && !knochen.equals("panzer") || aktion().equals("platzt");
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.MAGMA_CUBE_SQUISH_SMALL;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return zustand() ? SoundEvents.MAGMA_CUBE_HURT : SoundEvents.DEEPSLATE_HIT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.MAGMA_CUBE_DEATH;
        }

        @Override
        protected void playStepSound(BlockPos p, BlockState s) {
            playSound(SoundEvents.DEEPSLATE_STEP, 0.4f, 1.5f);
        }
    }

    /** Holt aus, stuerzt geradeaus und laesst eine Spur aus Glut zurueck. */
    public static class Aschengeist extends Kreatur {
        private Vec3 bahn = Vec3.ZERO;
        private final Set<UUID> getroffen = new HashSet<>();

        public Aschengeist(EntityType<? extends Aschengeist> t, Level l) {
            super(t, l);
            xpReward = 8;
        }

        @Override
        public EventType event() {
            return EventType.ASCHESOMMER;
        }

        @Override
        protected double reichweite() {
            return 8;
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            beginne("sturz");
            pause = 70 + random.nextInt(30);
            getroffen.clear();
            bahn = richtung();
            zeichen(l, KampfEffekt.Art.STREIFEN, 0xEC6A14, position(), 9, 0.9, getYRot(), 14);
            playSound(SoundEvents.BLAZE_AMBIENT, 1f, 0.5f);
        }

        @Override
        protected void waehrend(ServerLevel l, String clip, int t) {
            setYRot((float) (Math.atan2(bahn.z, bahn.x) * 180 / Math.PI) - 90f);
            yBodyRot = yHeadRot = getYRot();
            if (t < 14 || t > 24) return;
            setDeltaMovement(bahn.x * 0.85, getDeltaMovement().y, bahn.z * 0.85);
            hasImpulse = true;
            if (t % 3 == 0) glut(l, position());
            for (LivingEntity z : opferUm(l, position(), 1.2, 2)) if (getroffen.add(z.getUUID()) && treffe(z, 1)) z.igniteForSeconds(2);
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            if (marke.equals("treffer")) playSound(SoundEvents.BLAZE_SHOOT, 1f, 0.7f);
            else setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
        }

        /** Glimmende Stelle: setzt an, wer hindurchgeht. Kein echtes Feuer, es brennt nichts ab. */
        private void glut(ServerLevel l, Vec3 o) {
            ZauberFeld.neu(l, o, 60).takt(f -> {
                if (f.tickCount % 4 == 0) l.sendParticles(ParticleTypes.SMALL_FLAME, o.x, o.y + 0.1, o.z, 3, 0.35, 0.05, 0.35, 0.005);
                if (f.tickCount % 10 != 0) return;
                for (LivingEntity z : opferUm(l, o, 0.8, 0.8)) if (!z.isOnFire()) z.igniteForSeconds(2);
            }).los();
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide && random.nextInt(3) == 0)
                level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.ASH, getRandomX(0.6), getY() + 0.4 + random.nextDouble() * 1.2, getRandomZ(0.6), 0, 0.01, 0);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.SOUL_ESCAPE.value();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return SoundEvents.BLAZE_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.FIRE_EXTINGUISH;
        }

        @Override
        protected void playStepSound(BlockPos p, BlockState s) {}

        @Override
        public float getVoicePitch() {
            return 0.7f + random.nextFloat() * 0.15f;
        }
    }
}
