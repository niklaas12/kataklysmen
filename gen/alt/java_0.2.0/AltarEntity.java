package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.item.ItemStack;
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
 * Altar der Halle des Lichtschlingers (Abschnitt 17.5), Teil des Bosses, nie gespeichert. Ein brennender Altar haelt
 * den Boss schwach und leuchtet wirklich (unsichtbarer Lichtblock darueber, nur in der Arena). Der Boss frisst ihn,
 * dann ist er erloschen. Ein Spieler entzuendet ihn mit Licht neu (Rechtsklick mit einem Item aus dem Tag
 * {@code kataklysmen:licht}: Fackeln, Laternen), in jeder Phase. Nicht verletzbar.
 */
public class AltarEntity extends Mob implements GeoEntity, BossTeil {
    private static final EntityDataAccessor<Boolean> BRENNT = SynchedEntityData.defineId(AltarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation BRENNEN = RawAnimation.begin().thenLoop("animation.altar.brennen");
    private static final RawAnimation AUS = RawAnimation.begin().thenLoop("animation.altar.aus");
    public static final TagKey<Item> LICHT = TagKey.create(Registries.ITEM, Kataklysmen.id("licht"));

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable UUID besitzer;
    @Nullable private BlockPos lichtPos;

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

    @Nullable
    LichtschlingerEntity boss() {
        return besitzer != null && level() instanceof ServerLevel l && l.getEntity(besitzer) instanceof LichtschlingerEntity b ? b : null;
    }

    /** Erlischt (der Boss frisst ihn). */
    public void loeschen() {
        if (!brennt()) return;
        entityData.set(BRENNT, false);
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
            l.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.2, getZ(), 20, 0.2, 0.3, 0.2, 0.03);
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

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!s.is(LICHT) || brennt()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) entzuenden(sp);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) {
            if (brennt() && random.nextInt(3) == 0)
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX() + (random.nextDouble() - 0.5) * 0.4, getY() + 1.3, getZ() + (random.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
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
        controllers.add(new AnimationController<>(this, "altar", 5, s -> s.setAndContinue(brennt() ? BRENNEN : AUS)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
