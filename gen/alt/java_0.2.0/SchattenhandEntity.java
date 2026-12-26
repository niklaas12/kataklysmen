package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
 * Schattenhand des Lichtschlingers (Abschnitt 17.5, Aufgabe Nahkampf), Teil des Bosses, nie gespeichert. Sie waechst
 * unter einem Spieler aus dem Boden und haelt ihn fest (Effekt Festgehalten), solange sie steht. Zerschlagen laesst
 * sie sich nur im Nahkampf: Geschosse, Zauber aus der Ferne und Schaden ohne Spieler gehen ins Leere.
 */
public class SchattenhandEntity extends Mob implements GeoEntity, BossTeil {
    private static final RawAnimation GREIFEN = RawAnimation.begin().thenLoop("animation.schattenhand.greifen");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable UUID besitzer;
    /** Der festgehaltene Spieler. */
    @Nullable UUID ziel;

    public SchattenhandEntity(EntityType<? extends SchattenhandEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setNoAi(true);
    }

    public static AttributeSupplier.Builder attribute() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Nullable
    public static SchattenhandEntity erzeuge(ServerLevel l, Vec3 pos, UUID besitzer, @Nullable UUID ziel) {
        SchattenhandEntity h = ModRegistry.SCHATTENHAND.get().create(l);
        if (h == null) return null;
        h.besitzer = besitzer;
        h.ziel = ziel;
        double leben = KataklysmenConfig.HAND_LEBEN.get();
        h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(leben);
        h.setHealth((float) leben);
        h.moveTo(pos.x, pos.y, pos.z, l.random.nextFloat() * 360f, 0f);
        l.addFreshEntity(h);
        l.sendParticles(ParticleTypes.SQUID_INK, pos.x, pos.y + 0.3, pos.z, 15, 0.4, 0.2, 0.4, 0.02);
        l.playSound(null, pos.x, pos.y, pos.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 0.8f, 1.6f);
        return h;
    }

    @Nullable
    public UUID ziel() {
        return ziel;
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
        if (tickCount % 10 == 0) {
            LichtschlingerEntity b = boss();
            if (b == null || !b.isAlive()) {
                discard();
                return;
            }
            if (ziel != null && l.getEntity(ziel) instanceof ServerPlayer p && p.isAlive()
                    && p.position().distanceTo(position()) <= KataklysmenConfig.HAND_RADIUS.get() + 1.0) {
                p.addEffect(new MobEffectInstance(ModRegistry.FESTGEHALTEN, 15, 0, false, false, true), this);
            }
        }
        if (tickCount % 4 == 0) l.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.0, getZ(), 2, 0.25, 0.5, 0.25, 0.01);
    }

    /** Nur Nahkampf: direkte Quelle ist ein Spieler, kein Geschoss, hoechstens nahkampfMaxAbstand entfernt. */
    public static boolean nahkampf(DamageSource s, Entity getroffen) {
        if (!(s.getEntity() instanceof Player p) || s.getDirectEntity() != p || s.is(DamageTypeTags.IS_PROJECTILE)) return false;
        return Math.sqrt(getroffen.getBoundingBox().distanceToSqr(p.position())) <= KataklysmenConfig.NAHKAMPF_MAX_ABSTAND.get();
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        if (level().isClientSide || !nahkampf(s, this)) return false;
        boolean r = super.hurt(s, amount);
        if (r && level() instanceof ServerLevel l) l.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_BLOCK_BREAK, SoundSource.HOSTILE, 1.2f, 0.7f);
        return r;
    }

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.8, getZ(), 20, 0.3, 0.5, 0.3, 0.05);
            LichtschlingerEntity b = boss();
            if (b != null) b.handZerschlagen(this);
        }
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
        controllers.add(new AnimationController<>(this, "hand", 5, s -> s.setAndContinue(GREIFEN)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
