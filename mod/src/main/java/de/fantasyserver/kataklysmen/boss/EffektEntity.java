package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.ModRegistry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Sichtbare Teile der Boss-Angriffe aus Bloecken: Brocken und Speere im Flug, Stacheln aus dem Boden, Truemmer. Nur Bild,
 * ohne Kollision und ohne Schaden: Den macht der Boss im selben Tick, in dem das Teil ankommt. Server und Client rechnen
 * den Ort aus dem Alter, es muss also nichts laufend gesendet werden.
 */
public class EffektEntity extends Entity {
    public enum Art { WURF, SPEER, STACHEL, TRUEMMER, STRANG }

    private static final EntityDataAccessor<Integer> ART = SynchedEntityData.defineId(EffektEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DAUER = SynchedEntityData.defineId(EffektEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(EffektEntity.class, EntityDataSerializers.BLOCK_STATE);
    /** Wurf, Speer: Weg zum Ziel; Truemmer: Geschwindigkeit; Stachel: Neigung (x, z) und Ticks bis zum Austritt (y). */
    private static final EntityDataAccessor<Vector3f> WEG = SynchedEntityData.defineId(EffektEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> BOGEN = SynchedEntityData.defineId(EffektEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> GROESSE = SynchedEntityData.defineId(EffektEntity.class, EntityDataSerializers.FLOAT);
    /** Strang: Ticks, bis er ausgestreckt ist, und (mal 256) so lange zieht er sich am Ende zurueck. */
    private static final EntityDataAccessor<Integer> ZEIT = SynchedEntityData.defineId(EffektEntity.class, EntityDataSerializers.INT);
    private static final double FALL = 0.05;

    @org.jetbrains.annotations.Nullable private Vec3 start;

    public EffektEntity(EntityType<? extends EffektEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
    }

    private static EffektEntity neu(ServerLevel l, Art art, Vec3 ort, Vec3 weg, int dauer, BlockState b, float groesse, float bogen) {
        return neu(l, art, ort, weg, dauer, b, groesse, bogen, 0);
    }

    private static EffektEntity neu(ServerLevel l, Art art, Vec3 ort, Vec3 weg, int dauer, BlockState b, float groesse, float bogen, int zeit) {
        EffektEntity e = new EffektEntity(ModRegistry.EFFEKT.get(), l);
        e.moveTo(ort.x, ort.y, ort.z, l.random.nextFloat() * 360f, 0f);
        e.entityData.set(ART, art.ordinal());
        e.entityData.set(DAUER, Math.max(1, dauer));
        e.entityData.set(BLOCK, b);
        e.entityData.set(WEG, weg.toVector3f());
        e.entityData.set(BOGEN, bogen);
        e.entityData.set(GROESSE, groesse);
        e.entityData.set(ZEIT, zeit);
        l.addFreshEntity(e);
        return e;
    }

    /** Ein Brocken fliegt im Bogen und kommt nach {@code ticks} an. */
    public static EffektEntity wurf(ServerLevel l, Vec3 von, Vec3 nach, int ticks, double bogen, BlockState b, float groesse) {
        return neu(l, Art.WURF, von, nach.subtract(von), ticks, b, groesse, (float) bogen);
    }

    /** Ein laengliches Geschoss, das in Flugrichtung zeigt. */
    public static EffektEntity speer(ServerLevel l, Vec3 von, Vec3 nach, int ticks, double bogen, BlockState b, float groesse) {
        return neu(l, Art.SPEER, von, nach.subtract(von), ticks, b, groesse, (float) bogen);
    }

    /** Ein Stachel schiesst nach {@code warten} Ticks aus dem Boden, bleibt {@code steht} Ticks und versinkt wieder. */
    public static EffektEntity stachel(ServerLevel l, Vec3 ort, int warten, int steht, BlockState b, float hoehe) {
        RandomSource r = l.random;
        return neu(l, Art.STACHEL, ort, new Vec3(r.nextFloat() * 24 - 12, warten, r.nextFloat() * 24 - 12), warten + steht, b, hoehe, 0);
    }

    /**
     * Ein Strang (Kette, Ranke, Arm, Strahl) schiesst in {@code aus} Ticks von einer Stelle zur anderen, bleibt {@code haelt} Ticks
     * gespannt und zieht sich in {@code ein} Ticks zurueck. @param bogen so hoch steht er in der Mitte ueber der Geraden
     */
    public static EffektEntity strang(ServerLevel l, Vec3 von, Vec3 nach, int aus, int haelt, int ein, double bogen, BlockState b, float dicke) {
        return neu(l, Art.STRANG, von, nach.subtract(von), aus + haelt + ein, b, dicke, (float) bogen, Math.min(255, Math.max(1, aus)) | Math.max(1, ein) << 8);
    }

    /** Truemmer spritzen nach oben und zur Seite. */
    public static void truemmer(ServerLevel l, Vec3 ort, int zahl, double kraft, BlockState... b) {
        RandomSource r = l.random;
        for (int i = 0; i < zahl; i++) {
            double a = r.nextDouble() * Math.PI * 2, w = (0.3 + r.nextDouble() * 0.7) * kraft;
            neu(l, Art.TRUEMMER, ort.add(Math.cos(a) * 0.6, 0.1, Math.sin(a) * 0.6), new Vec3(Math.cos(a) * w * 0.4, 0.25 + r.nextDouble() * kraft, Math.sin(a) * w * 0.4),
                    16 + r.nextInt(12), b[r.nextInt(b.length)], 0.22f + r.nextFloat() * 0.3f, 0);
        }
    }

    public Art art() {
        return Art.values()[Mth.clamp(entityData.get(ART), 0, Art.values().length - 1)];
    }

    public int dauer() {
        return entityData.get(DAUER);
    }

    public BlockState block() {
        return entityData.get(BLOCK);
    }

    public Vector3f weg() {
        return entityData.get(WEG);
    }

    public float bogen() {
        return entityData.get(BOGEN);
    }

    public float groesse() {
        return entityData.get(GROESSE);
    }

    /** Strang: So viel von ihm (0-1) ist zu diesem Zeitpunkt ausgestreckt. */
    public float gestreckt(float t) {
        int z = entityData.get(ZEIT);
        return Mth.clamp(Math.min(t / (z & 255), (dauer() - t) / (z >> 8)), 0, 1);
    }

    /** Ort nach {@code t} Ticks, vom Start aus. */
    public Vec3 nach(double t) {
        Vector3f w = weg();
        return switch (art()) {
            case WURF, SPEER -> {
                double k = Mth.clamp(t / dauer(), 0, 1);
                yield new Vec3(w.x * k, w.y * k + bogen() * 4 * k * (1 - k), w.z * k);
            }
            case TRUEMMER -> new Vec3(w.x * t, w.y * t - FALL * t * t / 2, w.z * t);
            case STACHEL, STRANG -> Vec3.ZERO;
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (start == null) start = position();
        if (!level().isClientSide && tickCount > dauer()) {
            discard();
            return;
        }
        if (art() == Art.STACHEL || art() == Art.STRANG) return;
        setPos(start.add(nach(tickCount)));
        if (level().isClientSide && art() != Art.TRUEMMER) {
            ParticleOptions p = spur(block());
            if (p != null) for (int i = 0; i < 2; i++) level().addParticle(p, getX() + (random.nextDouble() - 0.5) * groesse(), getY() + (random.nextDouble() - 0.5) * groesse(), getZ() + (random.nextDouble() - 0.5) * groesse(), 0, 0, 0);
        }
    }

    /** Spur im Flug, passend zum Material. */
    @org.jetbrains.annotations.Nullable
    private static ParticleOptions spur(BlockState b) {
        if (b.is(Blocks.MAGMA_BLOCK)) return net.minecraft.core.particles.ParticleTypes.FLAME;
        if (b.is(Blocks.BLUE_ICE) || b.is(Blocks.PACKED_ICE)) return net.minecraft.core.particles.ParticleTypes.SNOWFLAKE;
        if (b.is(Blocks.SEA_LANTERN)) return net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
        if (b.is(Blocks.CRYING_OBSIDIAN) || b.is(Blocks.SCULK)) return net.minecraft.core.particles.ParticleTypes.SCULK_SOUL;
        return null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(ART, 0);
        b.define(DAUER, 20);
        b.define(BLOCK, Blocks.STONE.defaultBlockState());
        b.define(WEG, new Vector3f());
        b.define(BOGEN, 0f);
        b.define(GROESSE, 1f);
        b.define(ZEIT, 257);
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
}
