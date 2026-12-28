package de.fantasyserver.kataklysmen.kreatur;

import de.fantasyserver.kataklysmen.boss.Diener;
import de.fantasyserver.kataklysmen.boss.Takt;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gemeinsames Geruest der Kreaturen, zwei je Kataklysmus. Ein Angriff ist eine Animation aus gen/kreaturen.py: Der Server startet
 * sie mit {@link #beginne}, zaehlt mit und ruft an den Marken {@link #marke} auf, Bild und Schaden passen also zusammen.
 * Sie erscheinen ueber den Tag {@code event_mobs/<event>} nur im laufenden Kataklysmus und nie in Kolonien (core/EventMobs).
 */
public abstract class Kreatur extends Monster implements GeoEntity {
    private static final EntityDataAccessor<String> AKTION = SynchedEntityData.defineId(Kreatur.class, EntityDataSerializers.STRING);
    /** Ein Zustand je Art: Panzer geplatzt, versteckt, geblendet. */
    private static final EntityDataAccessor<Boolean> ZUSTAND = SynchedEntityData.defineId(Kreatur.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Map<String, RawAnimation> bilder = new HashMap<>();
    private final Takt takt;
    public final String figur;
    private int zeit, dauer;
    /** So lange kein neuer Angriff. */
    protected int pause = 20;

    protected Kreatur(EntityType<? extends Kreatur> type, Level level) {
        super(type, level);
        figur = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        takt = Takt.von(figur);
    }

    static AttributeSupplier.Builder werte(double leben, double schaden, double tempo, double ruestung) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, leben).add(Attributes.ATTACK_DAMAGE, schaden).add(Attributes.MOVEMENT_SPEED, tempo)
                .add(Attributes.ARMOR, ruestung).add(Attributes.FOLLOW_RANGE, 28);
    }

    // ------------------------------------------------------------------ Was jede Art selbst sagt

    public abstract EventType event();

    /** Abstand zum Ziel, ab dem {@link #angriff} gefragt wird. */
    protected abstract double reichweite();

    /** Naeher kommt sie nicht von selbst (Werfer). */
    protected double abstand() {
        return 0;
    }

    /** Beginnt einen Angriff gegen das Ziel in Reichweite und setzt {@link #pause}. */
    protected abstract void angriff(ServerLevel l, LivingEntity ziel);

    /** Ein Zeitpunkt der Animation ist erreicht. */
    protected abstract void marke(ServerLevel l, String clip, String marke);

    protected void waehrend(ServerLevel l, String clip, int t) {}

    protected void ende(ServerLevel l, String clip) {}

    protected boolean darfJagen() {
        return true;
    }

    /** Animation, wenn kein Angriff laeuft. */
    protected String schleife(boolean geht) {
        return geht ? "gehen" : "ruhe";
    }

    /** Nur Bild: Ist dieser Knochen zu sehen? */
    public boolean zeigt(String knochen) {
        return true;
    }

    // ------------------------------------------------------------------ Ablauf

    protected final void beginne(String clip) {
        beginne(clip, takt.clip(clip).dauer());
    }

    protected final void beginne(String clip, int ticks) {
        entityData.set(AKTION, clip);
        zeit = 0;
        dauer = ticks;
    }

    public final String aktion() {
        return entityData.get(AKTION);
    }

    public final boolean zustand() {
        return entityData.get(ZUSTAND);
    }

    protected final void zustand(boolean b) {
        entityData.set(ZUSTAND, b);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l) || !isAlive()) return;
        if (pause > 0) pause--;
        String clip = aktion();
        if (clip.isEmpty()) return;
        zeit++;
        waehrend(l, clip, zeit);
        for (Map.Entry<String, Integer> m : takt.clip(clip).marken().entrySet()) if (m.getValue() == zeit && aktion().equals(clip)) marke(l, clip, m.getKey());
        if (zeit >= dauer && aktion().equals(clip)) {
            entityData.set(AKTION, "");
            ende(l, clip);
        }
    }

    /** Beendet den Angriff vorzeitig, ohne {@link #ende}. */
    protected final void abbrechen() {
        entityData.set(AKTION, "");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new Jagd());
        umherziehen();
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Kreatur.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::bemerkt));
    }

    protected void umherziehen() {
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
    }

    protected boolean bemerkt(LivingEntity e) {
        return true;
    }

    /** Laeuft zum Ziel, haelt den Abstand und greift an, sobald sie darf. */
    private final class Jagd extends Goal {
        private int neuerWeg;

        Jagd() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() != null && getTarget().isAlive() && darfJagen();
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity z = getTarget();
            if (z == null || !(level() instanceof ServerLevel l)) return;
            if (!aktion().isEmpty()) {
                getNavigation().stop();
                return;
            }
            getLookControl().setLookAt(z, 30, 30);
            double d = distanceTo(z) - (z.getBbWidth() + getBbWidth()) / 2;
            boolean sieht = getSensing().hasLineOfSight(z);
            if (d <= reichweite() && sieht && pause <= 0 && Math.abs(z.getY() - getY()) < 6) {
                getNavigation().stop();
                setYRot(zu(z));
                yBodyRot = getYRot();
                angriff(l, z);
                return;
            }
            if (--neuerWeg > 0) return;
            neuerWeg = 8 + random.nextInt(6);
            if (d > Math.max(abstand(), reichweite() * 0.75) || !sieht) getNavigation().moveTo(z, 1.0);
            else if (d < abstand() * 0.6) {
                Vec3 weg = position().subtract(z.position()).multiply(1, 0, 1).normalize().scale(6).add(position());
                getNavigation().moveTo(weg.x, weg.y, weg.z, 1.15);
            } else getNavigation().stop();
        }
    }

    // ------------------------------------------------------------------ Werkzeuge

    protected final float zu(LivingEntity z) {
        return (float) (Math.atan2(z.getZ() - getZ(), z.getX() - getX()) * 180 / Math.PI) - 90f;
    }

    /** Waagrechte Richtung zum Ziel, ohne Ziel nach vorn. */
    protected final Vec3 richtung() {
        LivingEntity z = getTarget();
        Vec3 v = z == null ? Vec3.ZERO : z.position().subtract(position()).multiply(1, 0, 1);
        return v.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, getYRot()) : v.normalize();
    }

    protected final Vec3 vor(double weit) {
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(weit));
    }

    /** Spieler und das eigene Ziel, sonst niemand: Tiere und andere Monster bleiben verschont. */
    protected final List<LivingEntity> opferUm(ServerLevel l, Vec3 o, double radius, double hoehe) {
        return l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(o, o).inflate(radius, hoehe, radius),
                e -> e != this && (e instanceof Player || e == getTarget()) && canAttack(e) && e.position().subtract(o).horizontalDistance() <= radius + e.getBbWidth() / 2);
    }

    /** So weit stoesst sie jemanden um. Beim Boss nur halb so weit, sonst fliegt man staendig von den Plattformen. */
    protected final double wucht() {
        return Diener.ist(this) ? 0.5 : 1;
    }

    protected final boolean treffe(LivingEntity z, double faktor) {
        if (!z.hurt(damageSources().mobAttack(this), (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * faktor))) return false;
        zustandVomEvent(z, 0.08f);
        return true;
    }

    /** Naehrt den Zustand des Kataklysmus (Unterkuehlung, Hitzschlag ...), aber nur, solange dieser auch laeuft. */
    protected final void zustandVomEvent(LivingEntity z, float stufen) {
        if (!(z instanceof ServerPlayer p) || p.isCreative()) return;
        CataclysmData d = CataclysmData.get(p.server);
        if (d.phase == Phase.ACTIVE && d.eventType == event()) Debuffs.add(p, event().debuff, stufen);
    }

    protected final void zeichen(ServerLevel l, KampfEffekt.Art art, int farbe, Vec3 o, double a, double b, float yaw, int ticks) {
        new KampfEffekt(art, farbe, (float) o.x, (float) o.y + 0.05f, (float) o.z, (float) a, (float) b, yaw, ticks).an(l.getPlayers(p -> p.distanceToSqr(o) < 40 * 40));
    }

    protected static boolean haeltLicht(LivingEntity e) {
        return licht(e.getMainHandItem()) || licht(e.getOffhandItem());
    }

    private static boolean licht(ItemStack s) {
        return s.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().getLightEmission() > 5;
    }

    // ------------------------------------------------------------------ Daten und Bild

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(AKTION, "");
        b.define(ZUSTAND, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putBoolean("zustand", zustand());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.contains("zustand")) zustand(t.getBoolean("zustand"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "koerper", 3, s -> {
            String clip = aktion().isEmpty() ? schleife(s.isMoving()) : aktion();
            return s.setAndContinue(bilder.computeIfAbsent(clip, n -> {
                String id = "animation." + figur + "." + n;
                return takt.clip(n).schleife() ? RawAnimation.begin().thenLoop(id) : RawAnimation.begin().thenPlayAndHold(id);
            }));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    protected static double cos(Vec3 a, Vec3 b) {
        return a.dot(b) / Math.max(1e-6, a.length() * b.length());
    }

    @Nullable
    protected final LivingEntity zielIn(double weit) {
        LivingEntity z = getTarget();
        return z != null && z.isAlive() && distanceTo(z) - (z.getBbWidth() + getBbWidth()) / 2 <= weit ? z : null;
    }
}
