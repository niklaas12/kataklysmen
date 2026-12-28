package de.fantasyserver.kataklysmen.zauberdeko;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Traeger eines Zaubers, der laenger als einen Moment dauert: ruft auf dem Server jeden Tick eine Funktion auf und zeigt auf
 * Wunsch einen Block, einen Gegenstand oder ein Wesen. Ohne Bild wirkt er nur ueber Partikel. Ohne Kollision, unverwundbar und
 * nie gespeichert: Wird der Chunk entladen oder der Server beendet, ist der Zauber vorbei.
 */
public class ZauberFeld extends Entity {
    /** Haltung des Bildes: STILL steht, KREISEL dreht sich, ROLLT rollt in Flugrichtung, SPITZE zeigt in Flugrichtung. */
    public enum Lage { STILL, KREISEL, ROLLT, SPITZE }

    private static final EntityDataAccessor<ItemStack> DING = SynchedEntityData.defineId(ZauberFeld.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(ZauberFeld.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<String> WESEN = SynchedEntityData.defineId(ZauberFeld.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> GROESSE = SynchedEntityData.defineId(ZauberFeld.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LAGE = SynchedEntityData.defineId(ZauberFeld.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DAUER = SynchedEntityData.defineId(ZauberFeld.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HELL = SynchedEntityData.defineId(ZauberFeld.class, EntityDataSerializers.BOOLEAN);

    @Nullable private Consumer<ZauberFeld> takt;
    /** Nur Client: das gezeigte Wesen, siehe ZauberFeldRenderer. */
    @Nullable public Entity puppe;

    public ZauberFeld(EntityType<? extends ZauberFeld> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static ZauberFeld neu(ServerLevel l, Vec3 ort, int dauer) {
        ZauberFeld f = new ZauberFeld(ZauberDeko.FELD.get(), l);
        f.moveTo(ort.x, ort.y, ort.z, 0f, 0f);
        f.entityData.set(DAUER, Math.max(1, dauer));
        return f;
    }

    public ZauberFeld block(BlockState b, float groesse) {
        entityData.set(BLOCK, b);
        entityData.set(GROESSE, groesse);
        return this;
    }

    public ZauberFeld ding(ItemStack s, float groesse) {
        entityData.set(DING, s);
        entityData.set(GROESSE, groesse);
        return this;
    }

    public ZauberFeld wesen(ResourceLocation typ, float groesse) {
        entityData.set(WESEN, typ.toString());
        entityData.set(GROESSE, groesse);
        return this;
    }

    public ZauberFeld lage(Lage l) {
        entityData.set(LAGE, l.ordinal());
        return this;
    }

    /** Leuchtet, auch im Dunkeln voll zu sehen. */
    public ZauberFeld hell() {
        entityData.set(HELL, true);
        return this;
    }

    public ZauberFeld yaw(float grad) {
        setYRot(grad);
        yRotO = grad;
        return this;
    }

    public ZauberFeld fliegt(Vec3 jeTick) {
        setDeltaMovement(jeTick);
        return this;
    }

    /** Laeuft jeden Tick auf dem Server, zum ersten Mal mit {@code tickCount} 1. */
    public ZauberFeld takt(Consumer<ZauberFeld> f) {
        takt = f;
        return this;
    }

    public ZauberFeld los() {
        level().addFreshEntity(this);
        return this;
    }

    public ServerLevel welt() {
        return (ServerLevel) level();
    }

    public ItemStack ding() {
        return entityData.get(DING);
    }

    public BlockState block() {
        return entityData.get(BLOCK);
    }

    public String wesen() {
        return entityData.get(WESEN);
    }

    public float groesse() {
        return entityData.get(GROESSE);
    }

    public int dauer() {
        return entityData.get(DAUER);
    }

    public boolean istHell() {
        return entityData.get(HELL);
    }

    public Lage lage() {
        return Lage.values()[Math.floorMod(entityData.get(LAGE), Lage.values().length)];
    }

    /** Lebt der Zauberer noch und ist er in derselben Welt? Sonst endet, was an ihm haengt. */
    public boolean da(@Nullable LivingEntity wer) {
        return wer != null && wer.isAlive() && wer.level() == level();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (tickCount > dauer()) {
            discard();
            return;
        }
        Vec3 v = getDeltaMovement();
        if (v.lengthSqr() > 1e-8) setPos(position().add(v));
        if (takt != null) takt.accept(this);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DING, ItemStack.EMPTY);
        b.define(BLOCK, Blocks.AIR.defaultBlockState());
        b.define(WESEN, "");
        b.define(GROESSE, 1f);
        b.define(LAGE, 0);
        b.define(DAUER, 20);
        b.define(HELL, false);
    }

    @Override
    public boolean hurt(DamageSource s, float menge) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 96 * 96;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
