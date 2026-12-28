package de.fantasyserver.kataklysmen.kreatur;

import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Ewige Nacht: der Lichtfresser sucht das Licht, der Finsterling meidet es. */
public final class Nachtkreaturen {
    private Nachtkreaturen() {}

    /** Nachtfalter: umkreist Lampen, greift zuerst an, wer Licht traegt, und bestaeubt ihn mit Dunkelheit. Loescht nichts. */
    public static class Lichtfresser extends Kreatur {
        public Lichtfresser(EntityType<? extends Lichtfresser> t, Level l) {
            super(t, l);
            moveControl = new FlyingMoveControl(this, 20, true);
        }

        @Override
        public EventType event() {
            return EventType.EWIGE_NACHT;
        }

        @Override
        protected PathNavigation createNavigation(Level l) {
            FlyingPathNavigation n = new FlyingPathNavigation(this, l);
            n.setCanOpenDoors(false);
            n.setCanFloat(true);
            return n;
        }

        @Override
        protected void umherziehen() {
            goalSelector.addGoal(5, new ZumLicht());
            goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        }

        @Override
        protected boolean bemerkt(LivingEntity e) {
            return haeltLicht(e) || distanceToSqr(e) < 11 * 11;
        }

        @Override
        protected double reichweite() {
            return 1.8;
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            beginne("stauben");
            pause = 60 + random.nextInt(30);
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            Vec3 o = vor(0.9).add(0, 0.4, 0);
            l.sendParticles(ParticleTypes.SQUID_INK, o.x, o.y, o.z, 10, 0.4, 0.3, 0.4, 0.02);
            playSound(SoundEvents.PHANTOM_FLAP, 1f, 1.6f);
            LivingEntity z = zielIn(2.4);
            if (z != null && treffe(z, 1)) z.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50), this);
        }

        @Override
        protected void ende(ServerLevel l, String clip) {
            // nach dem Angriff erst einmal weg und hoch
            Vec3 r = richtung().scale(-0.5);
            setDeltaMovement(r.x, 0.35, r.z);
        }

        @Override
        public boolean causeFallDamage(float h, float f, DamageSource s) {
            return false;
        }

        @Override
        protected void checkFallDamage(double y, boolean amBoden, BlockState s, BlockPos p) {}

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.BAT_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return SoundEvents.BAT_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.BAT_DEATH;
        }

        @Override
        public float getVoicePitch() {
            return 0.5f + random.nextFloat() * 0.1f;
        }

        /** Fliegt zur hellsten Stelle in der Naehe. */
        private final class ZumLicht extends Goal {
            private BlockPos ort = BlockPos.ZERO;

            ZumLicht() {
                setFlags(EnumSet.of(Flag.MOVE));
            }

            @Override
            public boolean canUse() {
                if (random.nextInt(reducedTickDelay(40)) != 0) return false;
                int hell = 7;
                boolean da = false;
                for (int i = 0; i < 14; i++) {
                    BlockPos p = blockPosition().offset(random.nextInt(21) - 10, random.nextInt(9) - 4, random.nextInt(21) - 10);
                    int h = level().isLoaded(p) && level().isEmptyBlock(p) ? level().getBrightness(LightLayer.BLOCK, p) : 0;
                    if (h <= hell) continue;
                    hell = h;
                    ort = p;
                    da = true;
                }
                return da;
            }

            @Override
            public void start() {
                getNavigation().moveTo(ort.getX() + 0.5, ort.getY() + 0.5, ort.getZ() + 0.5, 1.0);
            }

            @Override
            public boolean canContinueToUse() {
                return getNavigation().isInProgress();
            }
        }
    }

    /** Zustand true = steht im Licht: langsam, wehrlos, verwundbar. Im Dunkeln springt er hinter sein Opfer. */
    public static class Finsterling extends Kreatur {
        private static final int HELL = 9, DUNKEL = 6;
        private int sprung = 100;

        public Finsterling(EntityType<? extends Finsterling> t, Level l) {
            super(t, l);
            xpReward = 12;
        }

        @Override
        public EventType event() {
            return EventType.EWIGE_NACHT;
        }

        @Override
        protected double reichweite() {
            return 2.2;
        }

        private static int hell(Level l, BlockPos p) {
            return Math.max(l.getBrightness(LightLayer.BLOCK, p), l.getBrightness(LightLayer.SKY, p) - l.getSkyDarken());
        }

        @Override
        protected void angriff(ServerLevel l, LivingEntity z) {
            if (zustand()) return;
            beginne("griff");
            pause = 34;
        }

        @Override
        protected void marke(ServerLevel l, String clip, String marke) {
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f);
            for (LivingEntity z : opferUm(l, vor(1.5), 1.9, 2.5)) if (treffe(z, 1)) z.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60), this);
        }

        @Override
        public void tick() {
            super.tick();
            if (!(level() instanceof ServerLevel l) || !isAlive()) return;
            if (tickCount % 5 == 0) {
                boolean b = hell(l, BlockPos.containing(getX(), getY() + 1, getZ())) >= HELL;
                if (b != zustand()) {
                    zustand(b);
                    getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(b ? TEMPO * 0.4 : TEMPO);
                    if (b) {
                        abbrechen();
                        playSound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.5f, 1.7f);
                    }
                }
            }
            LivingEntity z = getTarget();
            if (sprung > 0) sprung--;
            if (sprung > 0 || zustand() || z == null || !aktion().isEmpty() || distanceTo(z) < 6) return;
            sprung = 40;
            Vec3 o = z.position().subtract(Vec3.directionFromRotation(0, z.getYRot()).scale(2.5));
            if (hell(l, BlockPos.containing(o.x, o.y + 1, o.z)) > DUNKEL) return;
            Vec3 alt = position();
            if (!randomTeleport(o.x, o.y, o.z, false)) return;
            sprung = 160;
            pause = Math.max(pause, 16);
            for (Vec3 p : new Vec3[]{alt, position()}) l.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1.2, p.z, 24, 0.3, 0.8, 0.3, 0.01);
            playSound(SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.5f);
        }

        static final double TEMPO = 0.29;

        @Override
        public boolean hurt(DamageSource s, float menge) {
            return super.hurt(s, zustand() ? menge * 1.5f : menge);
        }

        @Override
        protected String schleife(boolean geht) {
            return zustand() ? "geblendet" : super.schleife(geht);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.WARDEN_NEARBY_CLOSE;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource s) {
            return SoundEvents.SOUL_ESCAPE.value();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.SCULK_CATALYST_BREAK;
        }

        @Override
        public float getVoicePitch() {
            return 1.2f + random.nextFloat() * 0.2f;
        }
    }
}
