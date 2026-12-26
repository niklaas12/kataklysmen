package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.ModRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Supplier;

/**
 * Ein Strang zwischen zwei Stellen, die sich bewegen duerfen (Abschnitt 17.5): dunkel die Zunge aus dem Maul des Lichtschlingers zu
 * seinem Ziel, golden das Licht, das er aus Altaeren und dem Sonnenring saugt. Nur Bild, ohne Kollision und ohne Schaden. Er
 * schiesst in {@code lauf} Ticks zum Ende; danach faehrt die Zunge zurueck, das Licht dagegen wird verschluckt.
 */
public class SchattenstrangEntity extends Entity implements GeoEntity {
    private static final EntityDataAccessor<Vector3f> WEG = SynchedEntityData.defineId(SchattenstrangEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> LAUF = SynchedEntityData.defineId(SchattenstrangEntity.class, EntityDataSerializers.INT);
    /** Ab diesem Alter verschwindet er wieder. */
    private static final EntityDataAccessor<Integer> BIS = SynchedEntityData.defineId(SchattenstrangEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LICHT = SynchedEntityData.defineId(SchattenstrangEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DICKE = SynchedEntityData.defineId(SchattenstrangEntity.class, EntityDataSerializers.FLOAT);
    private static final int WEG_TICKS = 5;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable private Supplier<Vec3> von, nach;
    /** Nur Client: Ende im letzten und in diesem Tick. */
    private Vec3 alt = Vec3.ZERO, neu = Vec3.ZERO;

    public SchattenstrangEntity(EntityType<? extends SchattenstrangEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
    }

    static SchattenstrangEntity erzeuge(ServerLevel l, boolean licht, Supplier<Vec3> von, Supplier<Vec3> nach, int lauf, int steht, float dicke) {
        SchattenstrangEntity s = new SchattenstrangEntity(ModRegistry.SCHATTENSTRANG.get(), l);
        s.von = von;
        s.nach = nach;
        s.entityData.set(LICHT, licht);
        s.entityData.set(LAUF, Math.max(1, lauf));
        s.entityData.set(BIS, Math.max(1, lauf) + steht);
        s.entityData.set(DICKE, dicke);
        s.richten();
        l.addFreshEntity(s);
        return s;
    }

    private void richten() {
        if (von == null || nach == null) return;
        Vec3 a = von.get();
        setPos(a);
        entityData.set(WEG, nach.get().subtract(a).toVector3f());
    }

    /** Verschwindet jetzt schon. */
    void loslassen() {
        entityData.set(BIS, Math.min(entityData.get(BIS), tickCount));
    }

    public boolean licht() {
        return entityData.get(LICHT);
    }

    public float dicke() {
        return entityData.get(DICKE);
    }

    /** Vom Anfang zum Ende. */
    public Vec3 weg(float teil) {
        return alt.lerp(neu, teil);
    }

    /** Welcher Teil des Weges gerade zu sehen ist: von (x) bis (y), jeweils 0 bis 1. */
    public float[] stueck(float teil) {
        float t = tickCount + teil, da = Mth.clamp(t / entityData.get(LAUF), 0, 1), weg = Mth.clamp((t - entityData.get(BIS)) / WEG_TICKS, 0, 1);
        return licht() ? new float[]{weg, Math.max(da, weg)} : new float[]{0, da * (1 - weg)};
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            alt = tickCount <= 1 ? new Vec3(entityData.get(WEG)) : neu;
            neu = new Vec3(entityData.get(WEG));
        } else if (tickCount > entityData.get(BIS) + WEG_TICKS) discard();
        else richten();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(WEG, new Vector3f());
        b.define(LAUF, 1);
        b.define(BIS, 1);
        b.define(LICHT, false);
        b.define(DICKE, 1f);
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 128 * 128;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    private static final RawAnimation ZUNGE = RawAnimation.begin().thenLoop("animation.schattenstrang.windet"), STRAHL = RawAnimation.begin().thenLoop("animation.lichtstrang.windet");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "strang", 0, s -> s.setAndContinue(licht() ? STRAHL : ZUNGE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
