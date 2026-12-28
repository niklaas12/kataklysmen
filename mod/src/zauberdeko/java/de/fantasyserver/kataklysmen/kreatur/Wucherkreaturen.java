package de.fantasyserver.kataklysmen.kreatur;

import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Diener;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Wucherung: der Dornenlauerer tarnt sich als Strauch, der Sporenspeier vergiftet die Luft. Beide fuerchten Feuer. */
public final class Wucherkreaturen {
    private Wucherkreaturen() {}

    abstract static class Pflanze extends Kreatur {
        Pflanze(EntityType<? extends Pflanze> t, Level l) {
            super(t, l);
        }

        @Override
        public EventType event() {
            return EventType.WUCHERUNG;
        }

        @Override
        public boolean hurt(DamageSource s, float menge) {
            return super.hurt(s, AufgabenBoss.feuer(s) ? menge * 1.5f : menge);
        }

        /** Ranken und Straeucher halten sie nicht auf. */
        @Override
        public void makeStuckInBlock(BlockState s, Vec3 bremse) {
            if (!s.is(Blocks.SWEET_BERRY_BUSH)) super.makeStuckInBlock(s, bremse);
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return SoundEvents.AZALEA_LEAVES_BREAK;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.BIG_DRIPLEAF_BREAK;
        }

        @Override
        protected void playStepSound(BlockPos p, BlockState s) {
            playSound(SoundEvents.AZALEA_LEAVES_STEP, 0.5f, 0.9f);
        }
    }

    /** Zustand true = steht als Strauch da und ruehrt sich nicht. */
    public static class Dornenlauerer extends Pflanze {
        private static final double WECKT = 4.5;
        private int ohneZiel;

        public Dornenlauerer(EntityType<? extends Dornenlauerer> t, Level l) {
            super(t, l);
            zustand(true);
        }

        @Override
        protected double reichweite() {
            return 4;
        }

        @Override
        protected boolean darfJagen() {
            return !zustand();
        }

        @Override
        protected boolean isImmobile() {
            return super.isImmobile() || zustand();
        }

        @Override
        public void tick() {
            super.tick();
            if (level().isClientSide || !isAlive()) return;
            LivingEntity z = getTarget();
            // Beim Boss tarnt er sich nicht
            if (Diener.ist(this)) {
                if (zustand()) zustand(false);
                return;
            }
            if (!zustand()) {
                ohneZiel = z == null ? ohneZiel + 1 : 0;
                if (ohneZiel > 200 && onGround()) zustand(true);
                return;
            }
            // Waehrend er sich tarnt, denkt er nicht (isImmobile): Er spuert nur, wer nah vorbeigeht
            if (tickCount % 5 != 0) return;
            var p = level().getNearestPlayer(getX(), getY(), getZ(), WECKT, e -> e instanceof LivingEntity x && canAttack(x) && !e.isSpectator() && !((net.minecraft.world.entity.player.Player) e).isCreative());
            if (p != null) wecken(p);
        }

        private void wecken(LivingEntity z) {
            zustand(false);
            ohneZiel = 0;
            pause = 0;
            setTarget(z);
            playSound(SoundEvents.AZALEA_LEAVES_BREAK, 1.2f, 0.7f);
            ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState()), getX(), getY() + 0.5, getZ(), 18, 0.4, 0.3, 0.4, 0.1);
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            beginne("sprung");
            pause = 50 + random.nextInt(20);
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            if (marke.equals("treffer")) {
                LivingEntity z = getTarget();
                double w = z == null ? 0.4 : Math.min(0.95, distanceTo(z) * 0.2);
                Vec3 r = richtung();
                setDeltaMovement(r.x * w, 0.34, r.z * w);
                hasImpulse = true;
                playSound(SoundEvents.FOX_AGGRO, 0.8f, 0.5f);
                return;
            }
            LivingEntity z = zielIn(1.3);
            playSound(SoundEvents.FOX_BITE, 1f, 0.7f);
            if (z != null && treffe(z, 1)) z.addEffect(new MobEffectInstance(ModRegistry.FESTGEHALTEN, 16, 0, false, true), this);
        }

        @Override
        public boolean hurt(DamageSource s, float menge) {
            boolean b = super.hurt(s, menge);
            if (b && zustand() && isAlive() && !level().isClientSide) {
                if (s.getEntity() instanceof LivingEntity z && canAttack(z)) wecken(z);
                else zustand(false);
            }
            return b;
        }

        @Override
        protected String schleife(boolean geht) {
            return zustand() ? "busch" : super.schleife(geht);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return zustand() ? null : SoundEvents.FOX_SNIFF;
        }
    }

    /** Spuckt Sporenballen im Bogen. Wo sie landen, haengt eine Weile eine Wolke. */
    public static class Sporenspeier extends Pflanze {
        public Sporenspeier(EntityType<? extends Sporenspeier> t, Level l) {
            super(t, l);
            xpReward = 8;
        }

        @Override
        protected double reichweite() {
            return 13;
        }

        @Override
        protected double abstand() {
            return 6;
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            beginne("speien");
            pause = 90 + random.nextInt(30);
            playSound(SoundEvents.LLAMA_ANGRY, 0.7f, 0.5f);
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            LivingEntity z = getTarget();
            if (z == null) return;
            Wurfgeschoss.wirf(this, z, ModRegistry.MATERIAL.get(EventType.WUCHERUNG).toStack(), 0.55, 2f);
            playSound(SoundEvents.LLAMA_SPIT, 1f, 0.7f);
            l.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getEyeY(), getZ(), 12, 0.3, 0.3, 0.3, 0.02);
        }
    }
}
