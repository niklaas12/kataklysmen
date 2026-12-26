package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.player.Player;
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
 * Schattenhand des Lichtschlingers (Abschnitt 17.5), Teil des Bosses, nie gespeichert. Sie kommt auf jeder Ebene aus dem Boden:
 * <ul>
 * <li>Aufgabe Nahkampf: Sie waechst unter einem Spieler und haelt ihn fest (Effekt Festgehalten), solange sie steht. Zerschlagen
 * laesst sie sich nur im Nahkampf: Geschosse, Zauber aus der Ferne und Schaden ohne Spieler gehen ins Leere.</li>
 * <li>Angriff Schattenhaende: Sie lauert als Pfuetze und schnappt einmal zu, dann versinkt sie wieder. Treffen kann man sie nicht.</li>
 * </ul>
 */
public class SchattenhandEntity extends Mob implements GeoEntity, BossTeil {
    public enum Zustand { WAECHST, HAELT, LAUERT, SCHNAPPT, GEHT }

    private static final EntityDataAccessor<Integer> ZUSTAND = SynchedEntityData.defineId(SchattenhandEntity.class, EntityDataSerializers.INT);
    /** Dauer ihrer Animationen (gen/teile_lichtschlinger.py): wachsen, vom Hervorbrechen bis sie zu ist, danach versinken, loslassen. */
    private static final int WACHSEN = 16, ZU = 8, VERSINKEN = 22, LOSLASSEN = 12;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable UUID besitzer;
    /** Der festgehaltene Spieler. */
    @Nullable UUID ziel;
    /** Kurzer Griff: nach so vielen Ticks ist sie zu, -1 = sie haelt fest. Danach: seit wann sie loslaesst, -1 = noch nicht. */
    private int alter, schnapptUm = -1, gehtSeit = -1;
    @Nullable private Runnable treffer;

    public SchattenhandEntity(EntityType<? extends SchattenhandEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setNoAi(true);
    }

    public static AttributeSupplier.Builder attribute() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ZUSTAND, 0);
    }

    /** Eine Hand, die ihr Ziel festhaelt. @param zu dorthin ist sie offen, damit das Opfer noch etwas sieht */
    @Nullable
    public static SchattenhandEntity haltend(ServerLevel l, Vec3 pos, Vec3 zu, UUID besitzer, @Nullable UUID ziel) {
        SchattenhandEntity h = neu(l, pos, zu, besitzer, Zustand.WAECHST);
        if (h == null) return null;
        h.ziel = ziel;
        l.sendParticles(ParticleTypes.SQUID_INK, pos.x, pos.y + 0.2, pos.z, 15, 0.5, 0.1, 0.5, 0.03);
        l.playSound(null, pos.x, pos.y, pos.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 0.8f, 1.6f);
        return h;
    }

    /** Eine Hand, die nach {@code warnung} Ticks einmal zuschnappt. */
    @Nullable
    static SchattenhandEntity schnappend(ServerLevel l, Vec3 pos, Vec3 zu, UUID besitzer, int warnung, Runnable treffer) {
        SchattenhandEntity h = neu(l, pos, zu, besitzer, Zustand.LAUERT);
        if (h == null) return null;
        h.schnapptUm = warnung;
        h.treffer = treffer;
        return h;
    }

    @Nullable
    private static SchattenhandEntity neu(ServerLevel l, Vec3 pos, Vec3 zu, UUID besitzer, Zustand z) {
        SchattenhandEntity h = ModRegistry.SCHATTENHAND.get().create(l);
        if (h == null) return null;
        h.besitzer = besitzer;
        double leben = l.getEntity(besitzer) instanceof LichtschlingerEntity b ? b.handLeben() : KataklysmenConfig.HAND_LEBEN.get();
        h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(leben);
        h.setHealth((float) leben);
        float yaw = (float) (Mth.atan2(zu.z - pos.z, zu.x - pos.x) * Mth.RAD_TO_DEG) - 90f;
        h.moveTo(pos.x, pos.y, pos.z, yaw, 0f);
        h.yBodyRot = h.yHeadRot = yaw;
        h.entityData.set(ZUSTAND, z.ordinal());
        l.addFreshEntity(h);
        return h;
    }

    public Zustand zustand() {
        return Zustand.values()[Mth.clamp(entityData.get(ZUSTAND), 0, Zustand.values().length - 1)];
    }

    private void zustand(Zustand z) {
        if (z != zustand()) entityData.set(ZUSTAND, z.ordinal());
    }

    @Nullable
    public UUID ziel() {
        return ziel;
    }

    /** Steht sie fest da und haelt jemanden? Nur dann kann man sie zerschlagen. */
    public boolean haelt() {
        return zustand() == Zustand.WAECHST || zustand() == Zustand.HAELT;
    }

    /** Oeffnet die Finger und versinkt. */
    void loslassen() {
        if (gehtSeit < 0) gehtSeit = alter;
        zustand(Zustand.GEHT);
    }

    @Nullable
    LichtschlingerEntity boss() {
        return besitzer != null && level() instanceof ServerLevel l && l.getEntity(besitzer) instanceof LichtschlingerEntity b ? b : null;
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel l)) return;
        alter++;
        if (alter % 10 == 0) {
            LichtschlingerEntity b = boss();
            if (b == null || !b.isAlive()) {
                discard();
                return;
            }
        }
        if (gehtSeit >= 0) {
            if (alter >= gehtSeit + LOSLASSEN) discard();
        } else if (schnapptUm >= 0) schnappen(l);
        else {
            if (alter >= WACHSEN) zustand(Zustand.HAELT);
            if (alter % 10 == 0 && ziel != null && l.getEntity(ziel) instanceof ServerPlayer p && p.isAlive() && p.position().distanceTo(position()) <= KataklysmenConfig.HAND_RADIUS.get() + 1.0)
                p.addEffect(new MobEffectInstance(ModRegistry.FESTGEHALTEN, 15, 0, false, false, true), this);
            if (alter % 4 == 0) l.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.3, getZ(), 2, 0.5, 0.1, 0.5, 0.01);
        }
    }

    private void schnappen(ServerLevel l) {
        int t = alter - schnapptUm;
        if (t >= VERSINKEN) {
            discard();
            return;
        }
        if (t < -ZU && alter % 4 == 0) l.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.1, getZ(), 2, 0.5, 0.03, 0.5, 0.01);
        if (t == -ZU) {
            zustand(Zustand.SCHNAPPT);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.HOSTILE, 1.6f, 1.5f);
        }
        if (t == 0 && treffer != null) treffer.run();
    }

    /** Nur Nahkampf: direkte Quelle ist ein Spieler, kein Geschoss, hoechstens nahkampfMaxAbstand entfernt. */
    public static boolean nahkampf(DamageSource s, Entity getroffen) {
        if (!(s.getEntity() instanceof Player p) || s.getDirectEntity() != p || s.is(DamageTypeTags.IS_PROJECTILE)) return false;
        return Math.sqrt(getroffen.getBoundingBox().distanceToSqr(p.position())) <= KataklysmenConfig.NAHKAMPF_MAX_ABSTAND.get();
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        if (level().isClientSide || !haelt() || !nahkampf(s, this)) return false;
        boolean r = super.hurt(s, amount);
        if (r && level() instanceof ServerLevel l) l.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_BLOCK_BREAK, SoundSource.HOSTILE, 1.2f, 0.7f);
        return r;
    }

    @Override
    public void die(DamageSource s) {
        super.die(s);
        LichtschlingerEntity b = boss();
        if (b != null) b.handZerschlagen(this);
    }

    /** Zerschlagen: Die Finger brechen auseinander. */
    @Override
    protected void tickDeath() {
        if (!(level() instanceof ServerLevel l)) return;
        EffektEntity.truemmer(l, position().add(0, 0.8, 0), 8, 0.35, LichtschlingerEntity.SCHWARZ);
        l.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.8, getZ(), 20, 0.4, 0.5, 0.4, 0.05);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_SHRIEKER_BREAK, SoundSource.HOSTILE, 1.5f, 0.8f);
        remove(RemovalReason.KILLED);
    }

    @Override
    public boolean isPickable() {
        return haelt() && super.isPickable();
    }

    /** Die Fingerspitzen haengen dem Opfer sonst direkt vor den Augen. */
    @Override
    public boolean verdeckt(String knochen) {
        return knochen.startsWith("s");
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

    private static final String N = "animation.schattenhand.";
    private static final RawAnimation KOMMEN = RawAnimation.begin().thenPlayAndHold(N + "waechst"), HALTEN = RawAnimation.begin().thenLoop(N + "haelt"), LAUERN = RawAnimation.begin().thenLoop(N + "lauert"),
            SCHNAPPEN = RawAnimation.begin().thenPlayAndHold(N + "schnappt"), GEHEN = RawAnimation.begin().thenPlayAndHold(N + "weg");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "koerper", 0, s -> s.setAndContinue(switch (zustand()) {
            case WAECHST -> KOMMEN;
            case HAELT -> HALTEN;
            case LAUERT -> LAUERN;
            case SCHNAPPT -> SCHNAPPEN;
            case GEHT -> GEHEN;
        })));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
