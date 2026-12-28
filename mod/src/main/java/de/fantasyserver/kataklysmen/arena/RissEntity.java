package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.client.ClientState;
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
        ClientState.riss(this);
        EventType e = event();
        // Alles kommt aus dem Riss heraus und stroemt nach allen Seiten weg: Er ist die Quelle des Kataklysmus
        switch (e) {
            case EWIGER_WINTER -> {
                for (int i = 0; i < 4; i++) stoss(ModRegistry.SCHNEE.get(), 0.25 + random.nextDouble() * 0.3, -0.03 + random.nextGaussian() * 0.03);
                if (tickCount % 4 == 0) stoss(ParticleTypes.CLOUD, 0.25, 0);
            }
            case ASCHESOMMER -> {
                for (int i = 0; i < 2; i++) stoss(ModRegistry.ASCHE.get(), 0.08 + random.nextDouble() * 0.12, random.nextDouble() * 0.03);
                if (tickCount % 2 == 0) stoss(ParticleTypes.SMALL_FLAME, 0.06 + random.nextDouble() * 0.06, 0.03);
                if (tickCount % 12 == 0) teil(ParticleTypes.CAMPFIRE_COSY_SMOKE, random.nextGaussian() * 0.3, 7.8, 0, 0.05, 0);
            }
            case STURMFRONT -> {
                // Boeen loesen sich in Spiralen vom Rand
                double a = tickCount * 0.35, r = 3.1;
                teil(ParticleTypes.CLOUD, Math.cos(a) * r, 4.4 + Math.sin(a) * r, Math.cos(a - 0.9) * 0.3, Math.sin(a - 0.9) * 0.3, random.nextGaussian() * 0.15);
                if (tickCount % 2 == 0) stoss(ParticleTypes.CLOUD, 0.35 + random.nextDouble() * 0.25, 0.02);
                if (random.nextInt(3) == 0) teil(ParticleTypes.ELECTRIC_SPARK, Math.cos(-a) * r, 4.4 + Math.sin(-a) * r, 0, 0, 0);
            }
            case WUCHERUNG -> {
                for (int i = 0; i < 2; i++) stoss(ModRegistry.SPOREN.get(), 0.05 + random.nextDouble() * 0.08, 0.012);
                if (tickCount % 3 == 0) stoss(ModRegistry.POLLEN.get(), 0.08, 0.01);
                if (tickCount % 14 == 0) teil(ParticleTypes.CHERRY_LEAVES, random.nextGaussian() * 1.6, 7, 0, 0, 0);
            }
            case EWIGE_NACHT -> {
                for (int i = 0; i < 2; i++) stoss(ParticleTypes.REVERSE_PORTAL, 0.12 + random.nextDouble() * 0.12, random.nextGaussian() * 0.03);
                // Schatten laufen am Boden davon
                if (tickCount % 2 == 0) {
                    double a = random.nextDouble() * Math.PI * 2;
                    level().addParticle(ModRegistry.SCHATTEN.get(), getX() + Math.cos(a), getY() + 0.06, getZ() + Math.sin(a), Math.cos(a) * 0.12, 0, Math.sin(a) * 0.12);
                }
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

    /** Ein Partikel fliegt aus der Oeffnung nach aussen, in eine gewuerfelte Richtung. */
    private void stoss(ParticleOptions p, double tempo, double hoch) {
        double a = random.nextDouble() * Math.PI * 2, x = Math.cos(a), z = Math.sin(a);
        level().addParticle(p, getX() + x * 0.7, getY() + 1.5 + random.nextDouble() * 5.5, getZ() + z * 0.7, x * tempo, hoch, z * tempo);
    }

    /** Partikel in der Flaeche des Risses: {@code seit} Bloecke zur Seite, {@code hoch} ueber dem Boden, ein Stueck davor. */
    private void teil(ParticleOptions p, double seit, double hoch, double vSeit, double vHoch, double vVor) {
        double a = Math.toRadians(dreh), rx = Math.cos(a), rz = -Math.sin(a), vx = Math.sin(a), vz = Math.cos(a);
        level().addParticle(p, getX() + rx * seit + vx * 0.35, getY() + hoch, getZ() + rz * seit + vz * 0.35, rx * vSeit + vx * vVor, vHoch, rz * vSeit + vz * vVor);
    }

    private void laut(SoundEvent s, float laut, float hoch) {
        level().playLocalSound(getX(), getY() + 3, getZ(), s, SoundSource.AMBIENT, laut, hoch + random.nextFloat() * 0.2f, false);
    }
}
