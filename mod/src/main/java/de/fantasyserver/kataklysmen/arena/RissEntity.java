package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Der Riss in der Oberwelt (Abschnitt 6): Rechtsklick teleportiert in die Arena. Nach dem Sieg steht einer in der
 * Arena und fuehrt zurueck. Wird nie gespeichert (EntityType mit noSave), unverwundbar, ohne Physik. Jeder Kataklysmus hat
 * seinen eigenen Riss: Form, Rand und Innenwelt zeichnet client/RissZeichner, Partikel und Geraeusche macht {@link #tick}.
 */
public class RissEntity extends Entity {
    /** Nummer des Kataklysmus, -1 = noch nicht bekannt. */
    private static final EntityDataAccessor<Integer> EVENT = SynchedEntityData.defineId(RissEntity.class, EntityDataSerializers.INT);
    /** Nur Client: Blickrichtung des Risses, er dreht sich langsam zum Betrachter. */
    public float dreh, drehAlt;
    public boolean gedreht;

    public RissEntity(EntityType<? extends RissEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(EVENT, -1);
    }

    /** Der Kataklysmus, zu dem der Riss gehoert (ohne Angabe die Ewige Nacht). */
    public EventType event() {
        int i = entityData.get(EVENT);
        return i < 0 || i >= EventType.values().length ? EventType.EWIGE_NACHT : EventType.values()[i];
    }

    public void event(EventType t) {
        entityData.set(EVENT, t.ordinal());
    }

    /** In der Arena zaehlt der Kampf (nach dem Sieg ist das Event schon vorbei), sonst das laufende Event. */
    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!(level() instanceof ServerLevel l) || entityData.get(EVENT) >= 0) return;
        BossFight k = l.dimension() == Arena.DIMENSION ? Arena.kampf() : null;
        EventType t = k != null ? k.type : CataclysmData.get(l.getServer()).eventType;
        if (t != null) event(t);
    }

    /** Nur fuer {@code /summon ... {event:"wucherung"}}. */
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        EventType t = EventType.byId(tag.getString("event"));
        if (t != null) event(t);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            if (level().dimension() == Arena.DIMENSION) Arena.verlassen(sp);
            else Arena.enter(sp);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        EventType e = event();
        double b = random.nextGaussian() * 0.55, h = 0.4 + random.nextDouble() * 3.8;
        switch (e) {
            case EWIGER_WINTER -> {
                teil(ParticleTypes.SNOWFLAKE, b, h, b * 0.1, -0.02, 0.06);
                if (tickCount % 6 == 0) teil(ParticleTypes.CLOUD, b * 1.5, 0.1, b * 0.06, 0, 0.03);
            }
            case ASCHESOMMER -> {
                teil(ParticleTypes.SMALL_FLAME, b * 0.5, h, 0, 0.03, 0);
                if (tickCount % 3 == 0) teil(ParticleTypes.ASH, b * 2, h, 0, 0, 0);
                if (tickCount % 9 == 0) teil(ParticleTypes.DRIPPING_LAVA, b * 0.5, 0.9 + random.nextDouble() * 2, 0, 0, 0);
                if (tickCount % 12 == 0) teil(ParticleTypes.CAMPFIRE_COSY_SMOKE, b * 0.4, 4.4, 0, 0.05, 0);
            }
            case STURMFRONT -> {
                double a = tickCount * 0.35, r = 1.9;
                teil(ParticleTypes.CLOUD, Math.cos(a) * r, 2.5 + Math.sin(a) * r, -Math.sin(a) * 0.12, Math.cos(a) * 0.12, 0);
                if (random.nextInt(3) == 0) teil(ParticleTypes.ELECTRIC_SPARK, Math.cos(-a) * r, 2.5 + Math.sin(-a) * r, 0, 0, 0);
            }
            case WUCHERUNG -> {
                if (tickCount % 2 == 0) teil(ModRegistry.POLLEN.get(), b * 1.6, h, 0, 0.01, 0);
                if (tickCount % 5 == 0) teil(ParticleTypes.SPORE_BLOSSOM_AIR, b * 2.4, h, 0, 0, 0);
                if (tickCount % 14 == 0) teil(ParticleTypes.CHERRY_LEAVES, b * 1.6, 4.2, 0, 0, 0);
            }
            case EWIGE_NACHT -> {
                // Portal-Partikel fliegen zu ihrem Startpunkt: Der Riss saugt an
                double a = random.nextDouble() * Math.PI * 2, r = 2.5 + random.nextDouble() * 2;
                level().addParticle(ParticleTypes.PORTAL, getX(), getY() + 2, getZ(), Math.cos(a) * r, (random.nextDouble() - 0.4) * 2.5, Math.sin(a) * r);
                if (tickCount % 4 == 0) teil(ParticleTypes.SQUID_INK, b, 1.2 + random.nextDouble() * 2.4, 0, 0, 0);
            }
        }
        if (tickCount == 2) laut(SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1.2f, 0.6f);
        if (tickCount % 70 == 10) switch (e) {
            case EWIGER_WINTER -> laut(random.nextBoolean() ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.POWDER_SNOW_STEP, 1f, 0.5f);
            case ASCHESOMMER -> laut(random.nextBoolean() ? SoundEvents.LAVA_AMBIENT : SoundEvents.FIRE_AMBIENT, 1f, 0.6f);
            case STURMFRONT -> laut(random.nextInt(3) == 0 ? SoundEvents.TRIDENT_THUNDER.value() : SoundEvents.BREEZE_IDLE_AIR, 0.6f, 0.6f);
            case WUCHERUNG -> laut(random.nextBoolean() ? SoundEvents.AZALEA_LEAVES_PLACE : SoundEvents.MANGROVE_ROOTS_STEP, 1f, 0.6f);
            case EWIGE_NACHT -> laut(random.nextBoolean() ? SoundEvents.SCULK_CATALYST_BLOOM : SoundEvents.WARDEN_HEARTBEAT, 1f, 0.6f);
        }
    }

    /** Partikel in der Flaeche des Risses: {@code seit} Bloecke zur Seite, {@code hoch} ueber dem Boden, ein Stueck davor. */
    private void teil(ParticleOptions p, double seit, double hoch, double vSeit, double vHoch, double vVor) {
        double a = Math.toRadians(dreh), rx = Math.cos(a), rz = -Math.sin(a), vx = Math.sin(a), vz = Math.cos(a);
        level().addParticle(p, getX() + rx * seit + vx * 0.35, getY() + hoch, getZ() + rz * seit + vz * 0.35, rx * vSeit + vx * vVor, vHoch, rz * vSeit + vz * vVor);
    }

    private void laut(SoundEvent s, float laut, float hoch) {
        level().playLocalSound(getX(), getY() + 1.5, getZ(), s, SoundSource.AMBIENT, laut, hoch + random.nextFloat() * 0.2f, false);
    }
}
