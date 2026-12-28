package de.fantasyserver.kataklysmen.kreatur;

import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Ewiger Winter: der Frostling wirft und haelt Abstand, der Eiskoloss kommt langsam und schlaegt zu. */
public final class Winterkreaturen {
    private Winterkreaturen() {}

    /** Kleiner Kobold mit Schneebaellen, die auskuehlen. */
    public static class Frostling extends Kreatur {
        public Frostling(EntityType<? extends Frostling> t, Level l) {
            super(t, l);
        }

        @Override
        public EventType event() {
            return EventType.EWIGER_WINTER;
        }

        @Override
        protected double reichweite() {
            return 12;
        }

        @Override
        protected double abstand() {
            return 7;
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            beginne("wurf");
            pause = 34 + random.nextInt(20);
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            LivingEntity z = getTarget();
            if (z == null) return;
            Wurfgeschoss.wirf(this, z, Items.SNOWBALL.getDefaultInstance(), 1.25, 3f);
            playSound(SoundEvents.SNOW_GOLEM_SHOOT, 1f, 1.5f);
        }

        @Override
        public boolean canFreeze() {
            return false;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.SNOW_GOLEM_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return SoundEvents.PLAYER_HURT_FREEZE;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.GLASS_BREAK;
        }

        @Override
        public float getVoicePitch() {
            return 1.5f + random.nextFloat() * 0.3f;
        }
    }

    /** Wandelnder Gletscher. Feuer tut ihm besonders weh. */
    public static class Eiskoloss extends Kreatur {
        private static final double RADIUS = 3.2, VOR = 2.6;

        public Eiskoloss(EntityType<? extends Eiskoloss> t, Level l) {
            super(t, l);
            xpReward = 15;
        }

        @Override
        public EventType event() {
            return EventType.EWIGER_WINTER;
        }

        @Override
        protected double reichweite() {
            return 2.6;
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            beginne("schlag");
            pause = 70;
            zeichen(l, KampfEffekt.Art.KREIS, 0x9CEEF7, vor(VOR), RADIUS, 0, 0, 20);
            playSound(SoundEvents.IRON_GOLEM_REPAIR, 1f, 0.5f);
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            Vec3 o = vor(VOR);
            playSound(SoundEvents.GLASS_BREAK, 1.5f, 0.5f);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.3f);
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), o.x, o.y + 0.3, o.z, 50, 1.4, 0.2, 1.4, 0.2);
            for (int i = 0; i < 7; i++) {
                double a = i * Math.PI * 2 / 7 + random.nextDouble();
                EffektEntity.stachel(l, o.add(Math.cos(a) * 2, -0.1, Math.sin(a) * 2), i % 3, 22, (i % 2 == 0 ? Blocks.PACKED_ICE : Blocks.BLUE_ICE).defaultBlockState(), 1f + random.nextFloat() * 0.6f);
            }
            for (LivingEntity z : opferUm(l, o, RADIUS, 2.5)) {
                if (!treffe(z, 1)) continue;
                z.push(0, 0.45, 0);
                z.hurtMarked = true;
                z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
                z.setTicksFrozen(Math.min(z.getTicksRequiredToFreeze() + 60, z.getTicksFrozen() + 90));
            }
        }

        @Override
        public boolean hurt(DamageSource s, float menge) {
            return super.hurt(s, AufgabenBoss.feuer(s) ? menge * 1.5f : menge);
        }

        @Override
        public boolean canFreeze() {
            return false;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return SoundEvents.GLASS_HIT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.GLASS_BREAK;
        }

        @Override
        protected void playStepSound(BlockPos p, BlockState s) {
            playSound(SoundEvents.SNOW_STEP, 1.2f, 0.5f);
        }

        @Override
        public float getVoicePitch() {
            return 0.5f + random.nextFloat() * 0.1f;
        }
    }
}
