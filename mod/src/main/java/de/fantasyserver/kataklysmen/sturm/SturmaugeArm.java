package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.boss.BossTeil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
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
 * Wolkenarm des Sturmauges (Abschnitt 17.3): Teil-Entity, nicht gespeichert, endet mit dem Boss. Er schwebt um das Auge, holt
 * ueber einer Stelle aus, schlaegt zu und bleibt dann eine Weile liegen. Nur dort ist er zu treffen, auf jeder Ebene: Schaden
 * geht an das Auge weiter, fuer die Aufgabe Nahkampf zaehlen die Treffer. Sein eigenes Leben bleibt voll.
 */
public class SturmaugeArm extends Mob implements GeoEntity, BossTeil {
    public enum Zustand { SCHWEBT, HOLT_AUS, SCHLAEGT, LIEGT }

    private static final EntityDataAccessor<Integer> ZUSTAND = SynchedEntityData.defineId(SturmaugeArm.class, EntityDataSerializers.INT);
    /** So lange holt er aus, bis er aufschlaegt; davon faellt er die letzten Ticks (animation.sturmauge_arm.schlag). */
    public static final int AUSHOLEN = 29;
    private static final int FALL = 3, AUSLAUF = 11;
    private static final double HOCH = 4.5;
    /** So viel groesser als seine Vorlage ist der Arm. */
    static final double GROSS = 1.7;

    /** Ein Schlag auf diese Stelle, danach liegt er dort {@code liegt} Ticks. */
    private record Auftrag(Vec3 ort, int beginn, int liegt, Runnable treffer) {}

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable private Vec3 ziel;
    private double tempo = 0.45;
    @Nullable private Auftrag auftrag;
    @Nullable UUID boss;

    public SturmaugeArm(EntityType<? extends SturmaugeArm> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attribute() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1000.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.SCALE, GROSS);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ZUSTAND, 0);
    }

    public Zustand zustand() {
        return Zustand.values()[Mth.clamp(entityData.get(ZUSTAND), 0, Zustand.values().length - 1)];
    }

    private void zustand(Zustand z) {
        entityData.set(ZUSTAND, z.ordinal());
    }

    /** Liegt er am Boden, sodass man ihn treffen kann? */
    public boolean liegt() {
        return zustand() == Zustand.LIEGT || zustand() == Zustand.SCHLAEGT;
    }

    public boolean frei() {
        return auftrag == null;
    }

    /** Fliegt dorthin, holt aus und schlaegt nach {@link #AUSHOLEN} Ticks auf. */
    public void schlage(Vec3 ort, int liegt, Runnable treffer) {
        auftrag = new Auftrag(ort, tickCount, liegt, treffer);
    }

    /** Laesst los und kehrt zum Auge zurueck. */
    public void loslassen() {
        auftrag = null;
        zustand(Zustand.SCHWEBT);
    }

    /** Ziel, zu dem sich der Arm bewegt, solange er nichts zu tun hat (Bloecke pro Tick). */
    public void bewege(Vec3 ziel, double tempo) {
        this.ziel = ziel;
        this.tempo = tempo;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (boss == null || !(l.getEntity(boss) instanceof SturmaugeEntity b)) {
            discard();
            return;
        }
        if (auftrag != null) schlagFuehren(auftrag);
        if (ziel != null) {
            Vec3 d = ziel.subtract(position());
            double len = d.length();
            if (len > tempo) d = d.scale(tempo / len);
            setPos(position().add(d));
        }
        setDeltaMovement(Vec3.ZERO);
        // Die Hand zeigt immer vom Auge weg, liegend dreht sie sich nicht
        Vec3 weg = position().subtract(b.position());
        if (!liegt() && weg.horizontalDistance() > 1) {
            setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(weg.z, weg.x) * Mth.RAD_TO_DEG) - 90f, 14f));
            yBodyRot = yHeadRot = getYRot();
        }
        // Ein Wolkenband haelt ihn am Auge
        if (tickCount % 3 == 0) {
            Vec3 ell = position().subtract(Vec3.directionFromRotation(0, getYRot()).scale(4)).add(0, 1, 0), hin = b.position().add(0, 2.4, 0).subtract(ell);
            Vec3 p = ell.add(hin.scale(random.nextDouble()));
            l.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 1, 0.25, 0.25, 0.25, 0.005);
        }
    }

    private void schlagFuehren(Auftrag a) {
        int t = tickCount - a.beginn;
        if (t < AUSHOLEN - FALL) {
            zustand(Zustand.HOLT_AUS);
            Vec3 da = a.ort.add(0, HOCH, 0);
            bewege(da, Math.max(0.4, da.distanceTo(position()) / Math.max(1, AUSHOLEN - FALL - 8 - t)));
        } else if (t < AUSHOLEN) {
            zustand(Zustand.SCHLAEGT);
            bewege(a.ort, HOCH / FALL);
        } else if (t == AUSHOLEN) {
            bewege(a.ort, 100);
            a.treffer.run();
        } else if (t >= AUSHOLEN + a.liegt) loslassen();
        else if (t >= AUSHOLEN + AUSLAUF) zustand(Zustand.LIEGT);
    }

    /** Nur am Boden: In der Luft faengt er keine Pfeile ab, die dem Auge gelten. */
    @Override
    public boolean isPickable() {
        return super.isPickable() && liegt();
    }

    @Override
    public boolean zeigt(String knochen) {
        return !knochen.startsWith("schwach") || liegt();
    }

    /** Er nimmt selbst keinen Schaden. Der Treffer laeuft trotzdem durch, damit die Aufgaben-Erkennung ihn sieht. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel l) || !liegt()) return false;
        boolean r = super.hurt(source, amount);
        setHealth(getMaxHealth());
        if (r && boss != null && l.getEntity(boss) instanceof SturmaugeEntity b) b.armGetroffen(source, amount);
        return r;
    }

    /** Der Koerper folgt der Drehung des Servers. */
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

    private static final String N = "animation.sturmauge_arm.";
    private static final RawAnimation SCHWEBEN = RawAnimation.begin().thenLoop(N + "schweben"), HOLT = RawAnimation.begin().thenPlayAndHold(N + "ausholen"),
            SCHLAG = RawAnimation.begin().thenPlayAndHold(N + "schlag"), LIEGEN = RawAnimation.begin().thenLoop(N + "liegen"), TREFFER = RawAnimation.begin().thenPlayAndHold(N + "treffer");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "koerper", 3, s -> {
            // Der Schlag geht ohne Uebergang aus dem Ausholen hervor, sonst kaeme er zu spaet
            s.getController().transitionLength(zustand() == Zustand.SCHLAEGT ? 0 : 3);
            return s.setAndContinue(switch (zustand()) {
                case SCHWEBT -> SCHWEBEN;
                case HOLT_AUS -> HOLT;
                case SCHLAEGT -> SCHLAG;
                case LIEGT -> hurtTime > 0 ? TREFFER : LIEGEN;
            });
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
