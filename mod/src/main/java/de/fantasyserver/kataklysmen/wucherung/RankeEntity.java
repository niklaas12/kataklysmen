package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.compat.Colonies;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ranken und Wurzeln der Wucherung (Abschnitt 9 und 17.4), nie gespeichert. Vier Arten, je ein Entity-Typ:
 * <ul>
 * <li>Ranke (Event): haelt Spieler in Reichweite fest (Effekt Festgehalten, hoechstens {@code rankenHaltSek}, danach
 * kurz frei) und verletzt sie, solange sie festhaelt.</li>
 * <li>Dornenranke (Event): verletzt bei Beruehrung und verlangsamt. Im Kampf stehen sie in den ueberwucherten Zonen;
 * dort macht der Boss den Schaden.</li>
 * <li>Wurzel (Urwuchs, Aufgabe Buffen): haelt das Ziel fest, bis sie gekappt wird.</li>
 * <li>Wurzelknoten (Urwuchs, Phase 1): eigenes Leben, solange er steht, regeneriert der Boss.</li>
 * </ul>
 * Ranken im Event entstehen nur ausserhalb von Kolonien, verschwinden nach {@code rankenLebensdauerSek} von selbst
 * und sofort, wenn kein Spieler in der Naehe ist. Teile des Urwuchses enden mit dem Boss.
 */
public class RankeEntity extends Mob implements GeoEntity, BossTeil {
    public enum Art { RANKE, DORNEN, WURZEL, KNOTEN }

    /** Modell, Textur und Animationen heissen wie der Entity-Typ (gen/teile_urwuchs.py). */
    private static final int FREI_TICKS = 60, WAECHST = 14;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable UUID besitzer;
    /** Wurzel: das festgehaltene Ziel. */
    @Nullable UUID ziel;
    private int alter;
    /** Ranke: je Spieler {haltBis, freiBis} in Ticks des Alters. */
    private final Map<UUID, int[]> halt = new HashMap<>();

    public RankeEntity(EntityType<? extends RankeEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attribute() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    /** Wer in der Wurzel steckt, sieht nicht deren Spitzen vor seinen Augen. */
    @Override
    public boolean verdeckt(String knochen) {
        return art() == Art.WURZEL && knochen.startsWith("s");
    }

    public Art art() {
        EntityType<?> t = getType();
        if (t == ModRegistry.DORNEN.get()) return Art.DORNEN;
        if (t == ModRegistry.WURZEL.get()) return Art.WURZEL;
        if (t == ModRegistry.WURZELKNOTEN.get()) return Art.KNOTEN;
        return Art.RANKE;
    }

    /** Neue Ranke an einer Stelle; {@code besitzer} = Urwuchs oder null (Event). */
    @Nullable
    public static RankeEntity erzeuge(ServerLevel l, EntityType<RankeEntity> type, Vec3 pos, @Nullable UUID besitzer, double leben) {
        RankeEntity r = type.create(l);
        if (r == null) return null;
        r.besitzer = besitzer;
        r.getAttribute(Attributes.MAX_HEALTH).setBaseValue(leben);
        r.setHealth((float) leben);
        r.moveTo(pos.x, pos.y, pos.z, l.random.nextFloat() * 360f, 0f);
        l.addFreshEntity(r);
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), pos.x, pos.y + 0.2, pos.z, 12, 0.4, 0.2, 0.4, 0.05);
        l.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1f, 0.7f);
        return r;
    }

    @Nullable
    public UUID besitzer() {
        return besitzer;
    }

    public int alter() {
        return alter;
    }

    /** Fuer GameTests: Alter setzen (Lebensdauer pruefen). */
    public void setAlter(int a) {
        alter = a;
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel l)) return;
        alter++;
        if (besitzer != null) {
            if (!(l.getEntity(besitzer) instanceof UrwuchsEntity b) || !b.isAlive()) {
                discard();
                return;
            }
        } else if (alter >= KataklysmenConfig.RANKEN_LEBENSDAUER_SEK.get() * 20 || (alter % 40 == 0 && niemandDa(l))) {
            verschwinden(l);
            return;
        }
        switch (art()) {
            case RANKE -> festhalten(l);
            case DORNEN -> {
                if (besitzer == null && alter % 20 == 0) dornen(l);
            }
            default -> {}
        }
    }

    private boolean niemandDa(ServerLevel l) {
        return l.getNearestPlayer(this, 48) == null || Colonies.isProtected(l, blockPosition());
    }

    private void verschwinden(ServerLevel l) {
        l.sendParticles(ParticleTypes.COMPOSTER, getX(), getY() + 0.8, getZ(), 10, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    private List<ServerPlayer> inReichweite(ServerLevel l) {
        double r = KataklysmenConfig.RANKEN_REICHWEITE.get();
        return l.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(r, 1.5, r),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && Math.hypot(p.getX() - getX(), p.getZ() - getZ()) <= r);
    }

    /** Ranke: haelt fest, hoechstens rankenHaltSek, danach kurz frei; Schaden pro Sekunde, solange sie haelt. */
    private void festhalten(ServerLevel l) {
        int haltTicks = KataklysmenConfig.RANKEN_HALT_SEK.get() * 20;
        if (alter % 5 == 0) {
            for (ServerPlayer p : inReichweite(l)) {
                int[] h = halt.get(p.getUUID());
                if (h != null && alter < h[1]) continue;
                halt.put(p.getUUID(), new int[]{alter + haltTicks, alter + haltTicks + FREI_TICKS});
                p.addEffect(new MobEffectInstance(ModRegistry.FESTGEHALTEN, haltTicks, 0), this);
                l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.VINE_STEP, SoundSource.HOSTILE, 1.5f, 0.6f);
            }
        }
        if (alter % 20 == 0) {
            for (Map.Entry<UUID, int[]> e : halt.entrySet()) {
                if (alter >= e.getValue()[0]) continue;
                if (l.getEntity(e.getKey()) instanceof ServerPlayer p && p.isAlive() && p.hasEffect(ModRegistry.FESTGEHALTEN))
                    p.hurt(damageSources().thorns(this), KataklysmenConfig.RANKEN_SCHADEN.get().floatValue());
            }
        }
    }

    /** Dornenranke (Event): Schaden und Verlangsamung bei Beruehrung. */
    private void dornen(ServerLevel l) {
        for (ServerPlayer p : inReichweite(l)) {
            p.hurt(damageSources().thorns(this), KataklysmenConfig.DORNEN_SCHADEN.get().floatValue());
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), this);
        }
    }

    /** Haelt diese Ranke den Spieler gerade fest? */
    public boolean haelt(ServerPlayer p) {
        int[] h = halt.get(p.getUUID());
        return h != null && alter < h[0];
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        if (level().isClientSide || isInvulnerableTo(s)) return false;
        if (besitzer != null && s.getEntity() != null && besitzer.equals(s.getEntity().getUUID())) return false;
        boolean r = super.hurt(s, amount);
        if (r && level() instanceof ServerLevel l)
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.BAMBOO_BREAK, SoundSource.HOSTILE, 1f, 0.8f);
        return r;
    }

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (level() instanceof ServerLevel l && besitzer != null && l.getEntity(besitzer) instanceof UrwuchsEntity b) b.teilZerstoert(this, s);
    }

    /** Gekappt zerfaellt sie sofort; das Umkippen von Vanilla passt nicht zu etwas, das im Boden wurzelt. */
    @Override
    protected void tickDeath() {
        if (!(level() instanceof ServerLevel l)) return;
        double h = getBbHeight() / 2;
        l.sendParticles(ParticleTypes.COMPOSTER, getX(), getY() + h, getZ(), 16, 0.4, h * 0.6, 0.4, 0.04);
        EffektEntity.truemmer(l, position().add(0, h, 0), art() == Art.KNOTEN ? 12 : 5, 0.4, Blocks.MANGROVE_WOOD.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState());
        remove(RemovalReason.KILLED);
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
        String n = "animation." + BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath() + ".";
        RawAnimation ruhe = RawAnimation.begin().thenLoop(n + "ruhe"), treffer = RawAnimation.begin().thenPlayAndHold(n + "treffer"),
                auf = RawAnimation.begin().thenPlayAndHold(n + (art() == Art.WURZEL ? "greift" : "auf"));
        controllers.add(new AnimationController<>(this, "koerper", 2, s -> s.setAndContinue(
                art() != Art.KNOTEN && tickCount < WAECHST ? auf : art() != Art.DORNEN && hurtTime > 0 ? treffer : ruhe)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
