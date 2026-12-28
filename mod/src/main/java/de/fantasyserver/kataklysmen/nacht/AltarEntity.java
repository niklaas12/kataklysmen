package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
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
 * Altar im Tempel des Lichtschlingers (Abschnitt 17.5), Teil des Bosses, nie gespeichert. Ueber einem brennenden Altar schwebt
 * eine kleine Sonne: Sie haelt den Boss schwach und leuchtet wirklich (unsichtbarer Lichtblock, nur in der Arena). Der Boss
 * saugt sie aus, dann ist er erloschen. Ein Spieler entzuendet ihn mit Licht neu (Rechtsklick, dabei genuegt ein Item aus dem
 * Tag {@code kataklysmen:licht} im Inventar: Fackeln, Laternen), in jeder Phase. Nicht verletzbar.
 */
public class AltarEntity extends Mob implements GeoEntity, BossTeil {
    private static final EntityDataAccessor<Boolean> BRENNT = SynchedEntityData.defineId(AltarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GESAUGT = SynchedEntityData.defineId(AltarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final String N = "animation.altar.";
    private static final RawAnimation BRENNEN = RawAnimation.begin().thenLoop(N + "brennen"), AUS = RawAnimation.begin().thenLoop(N + "aus"), SAUGEN = RawAnimation.begin().thenLoop(N + "gesaugt"),
            ENTZUENDET = RawAnimation.begin().thenPlay(N + "entzuendet").thenLoop(N + "brennen");
    public static final TagKey<Item> LICHT = TagKey.create(Registries.ITEM, Kataklysmen.id("licht"));

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable UUID besitzer;
    /** Der wievielte Altar der Arena (Platz des Bosses: {@link LichtschlingerArena#frassOrt}). */
    int nr;
    @Nullable private BlockPos lichtPos;
    /** Nur Client: War er seit dem Beginn schon einmal aus oder angesaugt? Dann flammt er neu auf. */
    private boolean warAus;

    public AltarEntity(EntityType<? extends AltarEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setNoAi(true);
    }

    public static AttributeSupplier.Builder attribute() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(BRENNT, true);
        b.define(GESAUGT, false);
    }

    @Nullable
    public static AltarEntity erzeuge(ServerLevel l, Vec3 pos, UUID besitzer) {
        AltarEntity a = de.fantasyserver.kataklysmen.ModRegistry.ALTAR.get().create(l);
        if (a == null) return null;
        a.besitzer = besitzer;
        a.moveTo(pos.x, pos.y, pos.z, 0f, 0f);
        l.addFreshEntity(a);
        a.licht(true);
        return a;
    }

    public boolean brennt() {
        return entityData.get(BRENNT);
    }

    /** Die kleine Sonne ueber der Schale. */
    public Vec3 sonne() {
        return position().add(0, 1.75, 0);
    }

    /** Der Boss saugt gerade an ihm. */
    void saugen(boolean an) {
        entityData.set(GESAUGT, an);
    }

    /** Die Sonne und ihre Schale oder die angebissene, schwarze Schale. */
    @Override
    public boolean zeigt(String knochen) {
        return knochen.startsWith("an_") ? brennt() : !knochen.startsWith("aus_") || !brennt();
    }

    @Nullable
    LichtschlingerEntity boss() {
        return besitzer != null && level() instanceof ServerLevel l && l.getEntity(besitzer) instanceof LichtschlingerEntity b ? b : null;
    }

    /** Erlischt (der Boss frisst ihn). */
    public void loeschen() {
        if (!brennt()) return;
        entityData.set(BRENNT, false);
        saugen(false);
        licht(false);
        if (level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.2, getZ(), 20, 0.3, 0.3, 0.3, 0.02);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 2f, 0.6f);
        }
    }

    /** Ein Spieler bringt Licht zurueck. */
    public boolean entzuenden(ServerPlayer p) {
        if (brennt()) return false;
        entityData.set(BRENNT, true);
        licht(true);
        if (level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.6, getZ(), 24, 0.2, 0.2, 0.2, 0.06);
            l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.7, getZ(), 12, 0.1, 0.1, 0.1, 0.12);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.5f, 1f);
        }
        LichtschlingerEntity b = boss();
        if (b != null) b.altarEntzuendet(this, p);
        return true;
    }

    /** Echtes Licht ueber dem Altar (Lichtblock, nur wo Luft ist). */
    private void licht(boolean an) {
        if (!(level() instanceof ServerLevel l)) return;
        BlockPos pos = BlockPos.containing(getX(), getY() + 1.6, getZ());
        if (an) {
            if (l.getBlockState(pos).isAir()) {
                l.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
                lichtPos = pos;
            }
        } else if (lichtPos != null) {
            if (l.getBlockState(lichtPos).is(Blocks.LIGHT)) l.setBlock(lichtPos, Blocks.AIR.defaultBlockState(), 3);
            lichtPos = null;
        }
    }

    /** Hat er Licht in der Hand oder irgendwo im Inventar? Die Waffe darf in der Hand bleiben. */
    static boolean hatLicht(Player p) {
        return p.getInventory().contains(LICHT);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (brennt()) return InteractionResult.PASS;
        if (!hatLicht(player)) {
            if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) sp.displayClientMessage(Component.translatable("kataklysmen.altar.kein_licht").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer sp) entzuenden(sp);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) {
            if (brennt() && random.nextInt(4) == 0)
                level().addParticle(ParticleTypes.SMALL_FLAME, getX() + (random.nextDouble() - 0.5) * 0.7, getY() + 1.5 + random.nextDouble() * 0.5, getZ() + (random.nextDouble() - 0.5) * 0.7, 0, 0.02, 0);
            return;
        }
        if (besitzer != null && tickCount % 10 == 0) {
            LichtschlingerEntity b = boss();
            if (b == null || !b.isAlive()) discard();
        }
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        return false;
    }

    @Override
    public boolean isInvulnerable() {
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        licht(false);
        super.remove(reason);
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
        controllers.add(new AnimationController<>(this, "altar", 4, s -> {
            boolean saugt = entityData.get(GESAUGT);
            if (saugt || !brennt()) warAus = true;
            return s.setAndContinue(!brennt() ? AUS : saugt ? SAUGEN : warAus ? ENTZUENDET : BRENNEN);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
