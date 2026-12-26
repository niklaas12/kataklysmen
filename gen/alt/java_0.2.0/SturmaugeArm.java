package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.boss.BossTeil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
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
 * Wolkenarm des Sturmauges (Abschnitt 17.3): Teil-Entity, nicht gespeichert, endet mit dem Boss. Er schwebt um den
 * Boss, schlaegt zu (Basisangriff) oder liegt auf einer Insel (Aufgabe Nahkampf) und laesst sich dort zerschlagen.
 * Treffer zaehlen ueber die Aufgaben-Erkennung, das Leben bleibt voll.
 */
public class SturmaugeArm extends Mob implements GeoEntity, BossTeil {
    private static final EntityDataAccessor<Boolean> LIEGT = SynchedEntityData.defineId(SturmaugeArm.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation SCHWEBEN = RawAnimation.begin().thenLoop("animation.sturmauge_arm.schweben");
    private static final RawAnimation LIEGEN = RawAnimation.begin().thenLoop("animation.sturmauge_arm.liegen");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable private Vec3 ziel;
    private double tempo = 0.45;
    @Nullable UUID boss;

    public SturmaugeArm(EntityType<? extends SturmaugeArm> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attribute() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1000.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LIEGT, false);
    }

    public boolean liegt() {
        return entityData.get(LIEGT);
    }

    public void setLiegt(boolean v) {
        entityData.set(LIEGT, v);
    }

    /** Ziel, zu dem sich der Arm bewegt (Bloecke pro Tick). */
    public void bewege(Vec3 ziel, double tempo) {
        this.ziel = ziel;
        this.tempo = tempo;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (ziel != null) {
            Vec3 d = ziel.subtract(position());
            double len = d.length();
            if (len > tempo) d = d.scale(tempo / len);
            setPos(position().add(d));
        }
        setDeltaMovement(Vec3.ZERO);
        if (boss == null || ((net.minecraft.server.level.ServerLevel) level()).getEntity(boss) == null) discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return false;
        boolean r = super.hurt(source, amount);
        setHealth(getMaxHealth());
        return r;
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

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "arm", 5, s -> s.setAndContinue(liegt() ? LIEGEN : SCHWEBEN)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
