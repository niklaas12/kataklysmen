package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * Schlagranke des Urwuchses (Abschnitt 17.4): bricht auf der Ebene ihres Ziels aus dem Boden, holt aus und schlaegt sich einmal
 * der Laenge nach hin. Wer sie vorher kappt, hat den Schlag verhindert. Nie gespeichert, endet mit dem Boss.
 */
public class UrwuchsRanke extends Mob implements GeoEntity, BossTeil {
    public enum Zustand { KOMMT, STEHT, SCHLAEGT, LIEGT, GEHT }

    private static final EntityDataAccessor<Integer> ZUSTAND = SynchedEntityData.defineId(UrwuchsRanke.class, EntityDataSerializers.INT);
    /** Dauer ihrer Animationen (gen/teile_urwuchs.py): hervorbrechen, ausholen bis zum Aufschlag, versinken. */
    private static final int AUF = 18, SCHLAG = 13, AB = 16;
    /** So viele Ticks vor dem Aufschlag muss sie mindestens entstehen. */
    public static final int VORLAUF = AUF + SCHLAG + 3;
    /** So lang ist sie, wenn sie liegt. */
    public static final double LANG = 7;
    private static final EntityDimensions LIEGEND = EntityDimensions.scalable(3.0f, 1.3f);
    static final BlockState ERDE = Blocks.ROOTED_DIRT.defaultBlockState();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int alter, aufschlag, liegt;
    @Nullable private Runnable treffer;
    @Nullable UUID boss;

    public UrwuchsRanke(EntityType<? extends UrwuchsRanke> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attribute() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 18.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    /**
     * @param yaw       dorthin schlaegt sie
     * @param aufschlag nach so vielen Ticks (mindestens {@link #VORLAUF})
     * @param liegt     so lange bleibt sie danach liegen
     */
    @Nullable
    static UrwuchsRanke erzeuge(ServerLevel l, UrwuchsEntity b, Vec3 ort, float yaw, int aufschlag, int liegt, Runnable treffer) {
        UrwuchsRanke r = ModRegistry.URWUCHS_RANKE.get().create(l);
        if (r == null) return null;
        r.boss = b.getUUID();
        r.aufschlag = Math.max(VORLAUF, aufschlag);
        r.liegt = liegt;
        r.treffer = treffer;
        r.getAttribute(Attributes.MAX_HEALTH).setBaseValue(b.teilLeben(KataklysmenConfig.PEITSCHE_LEBEN));
        r.setHealth(r.getMaxHealth());
        r.moveTo(ort.x, ort.y, ort.z, yaw, 0f);
        r.yBodyRot = r.yHeadRot = yaw;
        l.addFreshEntity(r);
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
        EffektEntity.truemmer(l, ort, 6, 0.4, ERDE);
        return r;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ZUSTAND, 0);
    }

    public Zustand zustand() {
        return Zustand.values()[Mth.clamp(entityData.get(ZUSTAND), 0, Zustand.values().length - 1)];
    }

    private boolean liegend() {
        return zustand() == Zustand.LIEGT || zustand() == Zustand.SCHLAEGT;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ZUSTAND.equals(key)) refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return liegend() ? LIEGEND : super.getDefaultDimensions(pose);
    }

    /** Zieht sich zurueck, ohne (noch) zuzuschlagen. */
    void einziehen() {
        treffer = null;
        aufschlag = Math.min(aufschlag, alter - liegt);
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel l)) return;
        if (boss == null || !(l.getEntity(boss) instanceof UrwuchsEntity b) || !b.isAlive()) {
            discard();
            return;
        }
        alter++;
        int t = alter - aufschlag;
        if (t >= liegt + AB) {
            discard();
            return;
        }
        Zustand z = t >= liegt ? Zustand.GEHT : t >= SCHLAG ? Zustand.LIEGT : t >= -SCHLAG ? Zustand.SCHLAEGT : alter >= AUF ? Zustand.STEHT : Zustand.KOMMT;
        if (z != zustand()) entityData.set(ZUSTAND, z.ordinal());
        if (z == Zustand.KOMMT && alter % 2 == 0 || z == Zustand.GEHT) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ERDE), getX(), getY() + 0.2, getZ(), 8, 0.6, 0.1, 0.6, 0.08);
        if (t == -SCHLAG) l.playSound(null, getX(), getY(), getZ(), SoundEvents.VINE_STEP, SoundSource.HOSTILE, 3f, 0.4f);
        if (t == 0 && treffer != null) treffer.run();
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        if (level().isClientSide || s.getEntity() != null && s.getEntity().getUUID().equals(boss)) return false;
        boolean r = super.hurt(s, amount);
        if (r) level().playSound(null, getX(), getY(), getZ(), SoundEvents.BAMBOO_BREAK, SoundSource.HOSTILE, 1.5f, 0.6f);
        return r;
    }

    /** Gekappt: Sie zerfaellt sofort, der Schlag kommt nicht mehr. */
    @Override
    protected void tickDeath() {
        if (!(level() instanceof ServerLevel l)) return;
        EffektEntity.truemmer(l, position().add(0, liegend() ? 0.4 : 2.5, 0), 10, 0.4, Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState());
        l.sendParticles(ParticleTypes.COMPOSTER, getX(), getY() + 1.5, getZ(), 30, 0.5, 1.5, 0.5, 0.05);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
        remove(RemovalReason.KILLED);
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = getYRot();
            }
        };
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity e) {}

    @Override
    protected void doPush(Entity e) {}

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    private static final String N = "animation.urwuchs_ranke.";
    private static final RawAnimation KOMMEN = RawAnimation.begin().thenPlayAndHold(N + "auf"), WIEGEN = RawAnimation.begin().thenLoop(N + "wiegen"), HIEB = RawAnimation.begin().thenPlayAndHold(N + "schlag"),
            LIEGEN = RawAnimation.begin().thenLoop(N + "liegen"), GEHEN = RawAnimation.begin().thenPlayAndHold(N + "ab");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "koerper", 0, s -> s.setAndContinue(switch (zustand()) {
            case KOMMT -> KOMMEN;
            case STEHT -> WIEGEN;
            case SCHLAEGT -> HIEB;
            case LIEGT -> LIEGEN;
            case GEHT -> GEHEN;
        })));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
