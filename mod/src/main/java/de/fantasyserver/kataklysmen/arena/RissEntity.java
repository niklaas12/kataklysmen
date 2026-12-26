package de.fantasyserver.kataklysmen.arena;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Der Riss in der Oberwelt (Abschnitt 6): Rechtsklick teleportiert in die Arena. Nach dem Sieg steht einer in der
 * Arena und fuehrt zurueck. Wird nie gespeichert (EntityType mit noSave), unverwundbar, ohne Physik. Aussehen ist ein
 * Platzhalter aus Partikeln, bis das Modell entsteht.
 */
public class RissEntity extends Entity {
    public RissEntity(EntityType<? extends RissEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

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
        if (level().isClientSide) {
            // Platzhalter-Optik: ein senkrechter Spalt aus Partikeln
            for (int i = 0; i < 4; i++) {
                double y = getY() + random.nextDouble() * getBbHeight();
                double off = (random.nextDouble() - 0.5) * 0.3;
                level().addParticle(ParticleTypes.REVERSE_PORTAL, getX() + off, y, getZ() + off * 0.2, 0, 0.02, 0);
            }
            if (random.nextInt(4) == 0)
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + random.nextDouble() * getBbHeight(), getZ(), 0, 0, 0);
        }
    }
}
