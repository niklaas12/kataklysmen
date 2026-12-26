package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * Setzling des Urwuchses (Abschnitt 17.4): kleines Pflanzenwesen mit wenig Leben, greift im Nahkampf an und brennt
 * leicht (Feuer wirkt besonders: {@code setzlingFeuerFaktor}, jeder Feuertreffer setzt laenger in Brand). Zaehlt nicht
 * fuer N, darf Aggro ziehen und ersetzt keine Aufgabe (die Aufgaben-Erkennung zaehlt nur Spieler). Nie gespeichert,
 * endet mit dem Boss.
 */
public class SetzlingEntity extends Monster implements GeoEntity {
    private static final RawAnimation LAUFEN = RawAnimation.begin().thenLoop("animation.setzling.laufen");
    private static final RawAnimation STEHEN = RawAnimation.begin().thenLoop("animation.setzling.stehen");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable UUID besitzer;

    public SetzlingEntity(EntityType<? extends SetzlingEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void werte() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(KataklysmenConfig.SETZLING_LEBEN.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(KataklysmenConfig.SETZLING_SCHADEN.get());
        setHealth(getMaxHealth());
    }

    @Nullable
    public UUID besitzer() {
        return besitzer;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel l && tickCount % 20 == 0
                && (besitzer == null || !(l.getEntity(besitzer) instanceof UrwuchsEntity b) || !b.isAlive())) discard();
    }

    /** Feuer wirkt besonders: mehr Schaden, und jeder Feuertreffer setzt laenger in Brand. */
    @Override
    public boolean hurt(DamageSource s, float amount) {
        if (AufgabenBoss.feuer(s)) {
            amount *= KataklysmenConfig.SETZLING_FEUER_FAKTOR.get().floatValue();
            setRemainingFireTicks(Math.max(getRemainingFireTicks(), 160));
        }
        return super.hurt(s, amount);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.AZALEA_LEAVES_STEP;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return SoundEvents.AZALEA_LEAVES_BREAK;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BIG_DRIPLEAF_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.AZALEA_LEAVES_STEP, 0.3f, 1.3f);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "setzling", 4, s -> s.setAndContinue(s.isMoving() ? LAUFEN : STEHEN)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
