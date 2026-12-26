package de.fantasyserver.kataklysmen.winter;

import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
 * Teil-Entities des Winterherzens (Abschnitt 17.1), nicht gespeichert, enden mit dem Boss. Drei Arten, je ein
 * Entity-Typ:
 * <ul>
 * <li>Frostsaeule (Phase 1): steht in einer Ecke, erzeugt eine Frostzone, schmilzt nur durch Feuer.</li>
 * <li>Eisader: steckt nur waehrend der Aufgabe Nahkampf sichtbar im Boden und laesst sich dann zerschlagen. Ihr Leben bleibt
 * voll, Treffer zaehlen ueber die Aufgaben-Erkennung.</li>
 * <li>Kernsplitter (Phase 3): leuchten in einer gezeigten Reihenfolge und muessen in dieser zerstoert werden.</li>
 * </ul>
 * Treffer meldet das Teil dem Boss, der entscheidet ({@link WinterherzEntity#teilGetroffen}).
 */
public class WinterherzTeil extends Mob implements GeoEntity, BossTeil {
    public enum Art { SAEULE, ADER, SPLITTER }

    private static final EntityDataAccessor<Boolean> LEUCHTET = SynchedEntityData.defineId(WinterherzTeil.class, EntityDataSerializers.BOOLEAN);
    /** Eine Ader schiesst in so vielen Ticks aus dem Boden (animation.winterherz_ader.wachsen). */
    private static final int WACHSEN = 12;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable private Vec3 ziel;
    private double tempo = 0.4;
    @Nullable UUID boss;
    /** Reihenfolge eines Kernsplitters (0 = zuerst). */
    int nummer;
    /** Nur Client: seit wann das Teil leuchtet. */
    private int leuchtetSeit = -1;

    public WinterherzTeil(EntityType<? extends WinterherzTeil> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attribute() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1000.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    public Art art() {
        if (getType() == ModRegistry.WINTERHERZ_SAEULE.get()) return Art.SAEULE;
        if (getType() == ModRegistry.WINTERHERZ_SPLITTER.get()) return Art.SPLITTER;
        return Art.ADER;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LEUCHTET, false);
    }

    /** Ader: liegt frei. Splitter: leuchtet in der Reihenfolge. */
    public boolean leuchtet() {
        return entityData.get(LEUCHTET);
    }

    public void setLeuchtet(boolean v) {
        entityData.set(LEUCHTET, v);
    }

    public int nummer() {
        return nummer;
    }

    /** Ziel, zu dem sich das Teil bewegt (Bloecke pro Tick). */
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
        if (boss == null || !(((ServerLevel) level()).getEntity(boss) instanceof WinterherzEntity)) discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isInvulnerableTo(source)) return false;
        if (!(((ServerLevel) level()).getEntity(boss) instanceof WinterherzEntity b)) return false;
        float erlaubt = b.teilGetroffen(this, source, amount);
        if (art() == Art.ADER) {
            // Die Ader nimmt keinen Schaden; der Treffer laeuft trotzdem durch, damit die Aufgaben-Erkennung ihn sieht.
            boolean r = super.hurt(source, amount);
            setHealth(getMaxHealth());
            return r;
        }
        if (erlaubt <= 0f) return false;
        return super.hurt(source, erlaubt);
    }

    /** Die Adern des Modells sind nur Bild, treffen kann man sie erst, wenn sie im Boden stecken. */
    @Override
    public boolean isPickable() {
        return super.isPickable() && (art() != Art.ADER || leuchtet());
    }

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (level() instanceof ServerLevel l && boss != null && l.getEntity(boss) instanceof WinterherzEntity b) b.teilZerstoert(this);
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

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String n = "animation." + net.minecraft.world.entity.EntityType.getKey(getType()).getPath() + ".";
        RawAnimation ruhe = RawAnimation.begin().thenLoop(n + "ruhe"), leuchten = RawAnimation.begin().thenLoop(n + "leuchten"),
                wachsen = RawAnimation.begin().thenPlayAndHold(n + "wachsen"), treffer = RawAnimation.begin().thenPlayAndHold(n + "treffer");
        controllers.add(new AnimationController<>(this, "teil", 3, s -> {
            if (!leuchtet()) leuchtetSeit = -1;
            else if (leuchtetSeit < 0) leuchtetSeit = tickCount;
            if (art() == Art.SPLITTER) return s.setAndContinue(leuchtet() ? leuchten : ruhe);
            if (hurtTime > 0) return s.setAndContinue(treffer);
            return s.setAndContinue(art() == Art.ADER && tickCount - leuchtetSeit < WACHSEN ? wachsen : ruhe);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
