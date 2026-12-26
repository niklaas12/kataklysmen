package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Der Urwuchs (Abschnitt 17.4): Koloss aus verflochtenen Staemmen, Wurzeln und Moos, Arme aus dornigen Ranken, in der
 * Brust eine geschlossene Bluete. Schule Natur, resistent gegen Natur, schwach gegen Feuer.
 * <ul>
 * <li>Basisangriffe: Wurzelbruch (der Boden hebt sich vorher), Dornenwuerfe, Pollenwolken (Debuff Pollen, Sicht).</li>
 * <li>Phase 1: Wurzelknoten mit eigenem Leben; solange sie stehen, regeneriert der Boss (Leuchtadern pulsieren zum
 * Boss). Gekappt werden sie mit jedem Schaden (Nahkampf, Fernkampf, Feuer).</li>
 * <li>Phase 2: Der Boss waechst, ein Ring aus Dornenranken verengt die Arena, die Pollenwolken werden groesser,
 * Samenkapseln entlassen Setzlinge (hoechstens {@code setzlingeMax}).</li>
 * <li>Phase 3: Die Bluete ist offen und ein Schwachpunkt (Fernkampf-Treffer auf Hoehe der Bluete), Sporenstoesse.</li>
 * </ul>
 * Aufgaben: Wurzelhieb (Blocken), Rindenpanzer bricht durch Gift (Debuffen, stoppt kurz die Regeneration), das
 * Wurzelnetz haelt einen Spieler fest (Buffen: Wurzel kappen, {@code cleanse}, Milch), die Bluete oeffnet sich kurz
 * (Fernkampf), der Wurzelstock liegt offen, wenn der Wurzelhieb ins Leere schlaegt (Nahkampf).
 */
public class UrwuchsEntity extends AufgabenBoss {
    private static final RawAnimation STEHEN = RawAnimation.begin().thenLoop("animation.urwuchs.stehen");
    private static final RawAnimation HIEB = RawAnimation.begin().thenPlay("animation.urwuchs.hieb");
    /** Zusatz-Flags: Wurzelstock offen (Nahkampf), Hieb laeuft (Animation), Bluete ganz offen (Vollbluete). */
    public static final int STOCK = 8, HIEB_FLAG = 16, VOLLBLUETE = 32;
    /** Farbe der Leuchtadern zwischen Wurzelknoten und Boss. */
    static final int FARBE_ADER = 0xB8FF7A;

    record Wolke(Vec3 mitte, double radius, long bis) {}

    record Kapsel(Vec3 ort, long platztAb) {}

    private final List<UUID> knoten = new ArrayList<>();
    private final List<UUID> ring = new ArrayList<>();
    private final List<UUID> setzlinge = new ArrayList<>();
    private final Map<AufgabeFenster, UUID> wurzeln = new IdentityHashMap<>();
    private final List<Wolke> wolken = new ArrayList<>();
    private final List<Kapsel> kapseln = new ArrayList<>();
    private long regenStopBis, naechsterRing, naechsteKapsel, hiebBis;
    private double ringRadius = -1;
    private float geheilt;

    public UrwuchsEntity(EntityType<? extends UrwuchsEntity> type, Level level) {
        super(type, level, Component.translatable("entity.kataklysmen.urwuchs"), BossEvent.BossBarColor.GREEN,
                Component.translatable("kataklysmen.boss.rindenpanzer"));
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    public static void registriere() {
        BossFight.SPAWNER.put(EventType.WUCHERUNG, UrwuchsEntity::spawn);
    }

    @Nullable
    public static UrwuchsEntity spawn(ServerLevel level, BossFight f) {
        UrwuchsEntity b = ModRegistry.URWUCHS.get().create(level);
        if (b == null) return null;
        b.setKampf(f);
        b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1024.0, KataklysmenConfig.URWUCHS_LEBEN.get()));
        b.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(KataklysmenConfig.URWUCHS_SCHADEN.get());
        b.setHealth(b.getMaxHealth());
        Vec3 p = b.mitte();
        b.moveTo(p.x, p.y, p.z, 0f, 0f);
        level.addFreshEntity(b);
        if (f.layout instanceof UrwuchsArena a) {
            for (Vec3 k : a.knoten()) {
                RankeEntity t = b.teil(level, ModRegistry.WURZELKNOTEN.get(), k, KataklysmenConfig.KNOTEN_LEBEN.get());
                if (t != null) b.knoten.add(t.getUUID());
            }
        }
        level.playSound(null, p.x, p.y, p.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
        return b;
    }

    @Nullable
    private RankeEntity teil(ServerLevel l, EntityType<RankeEntity> type, Vec3 pos, double leben) {
        RankeEntity t = RankeEntity.erzeuge(l, type, pos, getUUID(), leben);
        if (t == null) return null;
        teile.add(t.getUUID());
        if (kampf != null) kampf.registriereTeil(t);
        return t;
    }

    @Override
    protected double phase2Ab() {
        return KataklysmenConfig.URWUCHS_PHASE2_AB.get();
    }

    @Override
    protected double phase3Ab() {
        return KataklysmenConfig.URWUCHS_PHASE3_AB.get();
    }

    @Override
    protected String schule() {
        return "nature";
    }

    @Override
    protected boolean resistent(DamageSource s) {
        return schule(s, "nature");
    }

    @Override
    protected boolean schwach(DamageSource s) {
        return feuer(s);
    }

    /** Phase 3: Die offene Bluete ist ein Schwachpunkt fuer Geschosse auf ihrer Hoehe. */
    @Override
    protected float schadenFaktor(DamageSource s) {
        return phase() == 3 && blueteGetroffen(s) ? KataklysmenConfig.BLUETE_FAKTOR.get().floatValue() : 1f;
    }

    boolean blueteGetroffen(DamageSource s) {
        if (!(s.getDirectEntity() instanceof Projectile pr) || pr == s.getEntity()) return false;
        double h = (pr.getY() - getY()) / Math.max(0.1, getBbHeight());
        return h >= 0.45 && h <= 0.8;
    }

    @Nullable
    UrwuchsArena arena() {
        return kampf != null && kampf.layout instanceof UrwuchsArena a ? a : null;
    }

    private Vec3 mitte() {
        BlockPos o = kampf != null ? kampf.origin : blockPosition().below();
        return Vec3.atBottomCenterOf(o).add(0, 1, 0);
    }

    private double arenaRadius() {
        UrwuchsArena a = arena();
        return a != null ? a.radius() : 20;
    }

    // ------------------------------------------------------------------ Zustand fuer Tests und Anzeige

    public List<UUID> knoten() {
        return knoten;
    }

    public List<UUID> setzlinge() {
        return setzlinge;
    }

    public List<UUID> ring() {
        return ring;
    }

    public double ringRadius() {
        return ringRadius;
    }

    public int wolken() {
        return wolken.size();
    }

    /** Regeneriert der Boss gerade (Phase 1, Knoten stehen, nicht durch Gift gestoppt)? */
    public boolean regeneriert() {
        return phase() == 1 && !knoten.isEmpty() && jetzt >= regenStopBis;
    }

    public float geheilt() {
        return geheilt;
    }

    @Nullable
    public UUID wurzel(AufgabeFenster f) {
        return wurzeln.get(f);
    }

    // ------------------------------------------------------------------ Bewegung, Teile

    @Override
    protected void bewegen(ServerLevel l) {
        gleite(mitte(), 0.1);
        blickeZumNaechsten(l);
    }

    @Override
    protected void teileFuehren(ServerLevel l) {
        if (hat(HIEB_FLAG) && jetzt >= hiebBis) flag(HIEB_FLAG, false);
        // Leuchtadern: pulsieren von den Knoten zum Boss, solange er regeneriert
        if (jetzt % 2 == 0 && regeneriert()) {
            float t = (jetzt % 20) / 20f;
            for (UUID id : knoten) {
                if (!(l.getEntity(id) instanceof RankeEntity k)) continue;
                Vec3 von = k.position().add(0, 0.3, 0), nach = new Vec3(getX(), kampfBodenY() + 0.3, getZ());
                Vec3 p = von.lerp(nach, t);
                l.sendParticles(Telegraph.farbe(FARBE_ADER, 1.4f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
        wolken.removeIf(w -> jetzt >= w.bis);
        if (jetzt % 4 == 0) for (Wolke w : wolken) {
            int n = (int) Math.min(40, Math.max(6, w.radius * w.radius));
            l.sendParticles(ModRegistry.POLLEN.get(), w.mitte.x, w.mitte.y + 1.2, w.mitte.z, n, w.radius * 0.5, 0.8, w.radius * 0.5, 0.01);
        }
        for (Iterator<Kapsel> it = kapseln.iterator(); it.hasNext(); ) {
            Kapsel k = it.next();
            if (jetzt < k.platztAb) {
                if (jetzt % 4 == 0) Telegraph.warnung(l, k.ort, 1.2);
                continue;
            }
            it.remove();
            platzen(l, k.ort);
        }
        if (angriffeAus) return;
        if (phase() >= 2 && jetzt >= naechsterRing && jetzt >= pauseBis) {
            naechsterRing = jetzt + 20L * KataklysmenConfig.DORNENRING_SEK.get();
            ringEnger(l);
        }
        if (phase() >= 2 && jetzt >= naechsteKapsel && jetzt >= pauseBis) {
            naechsteKapsel = jetzt + 20L * KataklysmenConfig.SAMENKAPSEL_SEK.get();
            samenkapsel(l);
        }
    }

    /** Der Dornenring rueckt zwei Bloecke nach innen (hoechstens bis dornenringMin x Radius). */
    public void ringEnger(ServerLevel l) {
        double r = arenaRadius();
        double neu = ringRadius < 0 ? r - 1 : Math.max(r * KataklysmenConfig.DORNENRING_MIN.get(), ringRadius - 2);
        setzeRing(l, neu);
    }

    /** Baut den Ring aus Dornenranken (nur Optik; den Schaden macht der Boss) neu auf. */
    public void setzeRing(ServerLevel l, double radius) {
        for (UUID id : ring) if (l.getEntity(id) instanceof RankeEntity d) d.discard();
        ring.clear();
        ringRadius = radius;
        BlockPos o = kampf != null ? kampf.origin : blockPosition();
        int n = Math.max(8, (int) Math.round(Math.PI * 2 * radius / 3));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            Vec3 p = new Vec3(o.getX() + 0.5 + Math.cos(a) * radius, kampfBodenY(), o.getZ() + 0.5 + Math.sin(a) * radius);
            RankeEntity d = teil(l, ModRegistry.DORNEN.get(), p, KataklysmenConfig.RANKEN_LEBEN.get());
            if (d != null) ring.add(d.getUUID());
        }
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.SWEET_BERRY_BUSH_PLACE, SoundSource.HOSTILE, 3f, 0.5f);
    }

    /** Samenkapsel: landet bei einem Spieler, platzt nach kurzer Warnung und entlaesst Setzlinge. */
    public void samenkapsel(ServerLevel l) {
        setzlinge.removeIf(id -> !(l.getEntity(id) instanceof SetzlingEntity s) || !s.isAlive());
        if (setzlinge.size() >= KataklysmenConfig.SETZLINGE_MAX.get()) return;
        List<ServerPlayer> ls = lebende(l);
        Vec3 ort;
        if (ls.isEmpty()) ort = new Vec3(getX() + random.nextDouble() * 6 - 3, kampfBodenY(), getZ() + random.nextDouble() * 6 - 3);
        else {
            ServerPlayer p = ls.get(random.nextInt(ls.size()));
            ort = new Vec3(p.getX() + random.nextDouble() * 4 - 2, kampfBodenY(), p.getZ() + random.nextDouble() * 4 - 2);
        }
        kapseln.add(new Kapsel(ort, jetzt + 30));
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.SNIFFER_EGG_PLOP, SoundSource.HOSTILE, 3f, 0.6f);
    }

    private void platzen(ServerLevel l, Vec3 ort) {
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.HOSTILE, 2f, 0.6f);
        l.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, ort.x, ort.y + 0.5, ort.z, 20, 0.6, 0.4, 0.6, 0.02);
        int n = 1 + random.nextInt(2);
        for (int i = 0; i < n; i++) {
            setzlinge.removeIf(id -> !(l.getEntity(id) instanceof SetzlingEntity s) || !s.isAlive());
            if (setzlinge.size() >= KataklysmenConfig.SETZLINGE_MAX.get()) break;
            SetzlingEntity s = ModRegistry.SETZLING.get().create(l);
            if (s == null) break;
            s.besitzer = getUUID();
            s.werte();
            s.moveTo(ort.x + random.nextDouble() - 0.5, ort.y, ort.z + random.nextDouble() - 0.5, random.nextFloat() * 360f, 0f);
            l.addFreshEntity(s);
            setzlinge.add(s.getUUID());
            teile.add(s.getUUID());
        }
    }

    /** Test-Haken: laesst sofort eine Kapsel am Ort platzen. */
    public void kapselPlatzt(Vec3 ort) {
        if (level() instanceof ServerLevel l) platzen(l, ort);
    }

    // ------------------------------------------------------------------ Phasen, Sekunde

    @Override
    protected void phaseGewechselt(ServerLevel l, int neu) {
        if (neu >= 2) {
            // Das Wurzelnetz verwelkt, der Boss waechst
            for (UUID id : List.copyOf(knoten)) if (l.getEntity(id) instanceof RankeEntity k) {
                l.sendParticles(ParticleTypes.COMPOSTER, k.getX(), k.getY() + 0.5, k.getZ(), 12, 0.4, 0.4, 0.4, 0.02);
                k.discard();
            }
            knoten.clear();
            getAttribute(Attributes.SCALE).setBaseValue(KataklysmenConfig.URWUCHS_WACHSTUM.get());
            naechsterRing = Math.max(naechsterRing, pauseBis);
            naechsteKapsel = Math.max(naechsteKapsel, pauseBis + 40);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 5f, 0.4f);
        }
        if (neu == 3) {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.HOSTILE, 5f, 0.5f);
            l.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + getBbHeight() * 0.6, getZ(), 80, 1.5, 1.5, 1.5, 0.05);
        }
    }

    @Override
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {
        if (regeneriert()) {
            float h = (float) (getMaxHealth() * KataklysmenConfig.REGEN_PRO_KNOTEN.get() * knoten.size());
            float vor = getHealth();
            heal(h);
            geheilt += getHealth() - vor;
        }
        float pollen = KataklysmenConfig.POLLENWOLKE_PRO_SEK.get().floatValue();
        for (ServerPlayer p : lebende) {
            for (Wolke w : wolken) {
                if (Math.hypot(p.getX() - w.mitte.x, p.getZ() - w.mitte.z) <= w.radius) {
                    Pollen.belasten(p, pollen);
                    break;
                }
            }
            if (ringRadius > 0 && phase() >= 2 && kampf != null) {
                double d = Math.hypot(p.getX() - (kampf.origin.getX() + 0.5), p.getZ() - (kampf.origin.getZ() + 0.5));
                if (d > ringRadius - 0.5) {
                    p.invulnerableTime = 0;
                    Debuffs.hurt(p, damageSources().thorns(this), KataklysmenConfig.DORNEN_SCHADEN.get().floatValue());
                    Vec3 rein = new Vec3(kampf.origin.getX() + 0.5 - p.getX(), 0, kampf.origin.getZ() + 0.5 - p.getZ()).normalize();
                    p.push(rein.x * 0.5, 0.2, rein.z * 0.5);
                    p.hurtMarked = true;
                }
            }
        }
        setzlinge.removeIf(id -> !(l.getEntity(id) instanceof SetzlingEntity s) || !s.isAlive());
    }

    // ------------------------------------------------------------------ Basisangriffe

    @Override
    protected void angriffe(ServerLevel l, int ph, Optionen o) {
        o.add("wurzelbruch", 3, () -> wurzelbruch(l));
        o.add("dornenwurf", 2, () -> dornenwurf(l));
        o.add("pollenwolke", ph == 1 ? 2 : 3, () -> pollenwolke(l));
        o.add("sporenstoss", ph == 3 ? 3 : 0, () -> sporenstoss(l));
    }

    private List<ServerPlayer> ziele(ServerLevel l) {
        List<ServerPlayer> z = new ArrayList<>(lebende(l));
        Collections.shuffle(z, new Random(random.nextLong()));
        return z.subList(0, Math.min(Skalierung.maxZiele(z.size()), z.size()));
    }

    /** Wurzelbruch: Unter den Zielen hebt sich der Boden, dann brechen Wurzeln heraus (Schaden, Hochschleudern). */
    public void wurzelbruch(ServerLevel l) {
        int warn = KataklysmenConfig.WURZELBRUCH_WARNUNG_TICKS.get();
        BlockParticleOption erde = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState());
        for (ServerPlayer t : ziele(l)) {
            Vec3 ort = new Vec3(t.getX(), kampfBodenY(), t.getZ());
            for (int i = 0; i < warn; i += 4) spaeter(i, () -> {
                l.sendParticles(erde, ort.x, ort.y + 0.1, ort.z, 6, 0.6, 0.05, 0.6, 0.05);
                Telegraph.warnung(l, ort, 1.5);
            });
            spaeter(warn, () -> {
                l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
                l.sendParticles(erde, ort.x, ort.y + 0.5, ort.z, 30, 0.6, 0.8, 0.6, 0.2);
                for (ServerPlayer p : lebende(l)) {
                    if (Math.hypot(p.getX() - ort.x, p.getZ() - ort.z) > 1.5) continue;
                    p.hurt(schulSchaden(), schaden() * 0.7f);
                    p.push(0, 0.7, 0);
                    p.hurtMarked = true;
                }
            });
        }
        basisangriff("wurzelbruch", warn + 10);
    }

    /** Dornenwurf: Linien vom Boss zu den Zielen, kurz danach schlagen Dornen an den markierten Stellen ein. */
    public void dornenwurf(ServerLevel l) {
        int warn = 20;
        for (ServerPlayer t : ziele(l)) {
            Vec3 ort = t.position();
            Vec3 von = position().add(0, getBbHeight() * 0.6, 0);
            for (int i = 0; i < warn; i += 4) spaeter(i, () -> {
                Vec3 d = ort.add(0, 1, 0).subtract(von);
                for (int k = 0; k < 8; k++) Telegraph.punkt(l, von.x + d.x * k / 8, von.y + d.y * k / 8, von.z + d.z * k / 8, k);
                Telegraph.warnung(l, ort, 1.2);
            });
            spaeter(warn, () -> {
                l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.SWEET_BERRY_BUSH_BREAK, SoundSource.HOSTILE, 2f, 0.7f);
                l.sendParticles(ParticleTypes.CRIT, ort.x, ort.y + 0.5, ort.z, 12, 0.4, 0.3, 0.4, 0.1);
                for (ServerPlayer p : lebende(l)) if (p.position().distanceTo(ort) <= 1.2) p.hurt(schulSchaden(), schaden() * 0.5f);
            });
        }
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 2f, 0.5f);
        basisangriff("dornenwurf", warn + 10);
    }

    /** Pollenwolke bei einem Spieler: Pollen steigen darin (Maske und Raeucherwerk helfen), dichte Pollen nehmen Sicht. */
    public void pollenwolke(ServerLevel l) {
        List<ServerPlayer> z = ziele(l);
        Vec3 ort = z.isEmpty() ? position() : z.get(0).position();
        pollenwolke(l, new Vec3(ort.x, kampfBodenY(), ort.z), KataklysmenConfig.POLLENWOLKE_RADIUS.get() * (phase() >= 2 ? 1.5 : 1.0),
                KataklysmenConfig.POLLENWOLKE_TICKS.get());
        basisangriff("pollenwolke", 20);
    }

    public void pollenwolke(ServerLevel l, Vec3 ort, double radius, int dauer) {
        wolken.add(new Wolke(ort, radius, jetzt + dauer));
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.SPORE_BLOSSOM_BREAK, SoundSource.HOSTILE, 2f, 0.6f);
    }

    /** Phase 3: Sporenstoss um den Boss, stoesst weg und laesst die Pollen steigen. */
    public void sporenstoss(ServerLevel l) {
        double r = KataklysmenConfig.SPORENSTOSS_RADIUS.get();
        Vec3 m = new Vec3(getX(), kampfBodenY(), getZ());
        for (int i = 0; i < 24; i += 4) spaeter(i, () -> Telegraph.warnung(l, m, r));
        spaeter(24, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.HOSTILE, 3f, 0.5f);
            l.sendParticles(ModRegistry.POLLEN.get(), m.x, m.y + 1, m.z, 60, r * 0.5, 1, r * 0.5, 0.05);
            for (ServerPlayer p : lebende(l)) {
                if (Math.hypot(p.getX() - m.x, p.getZ() - m.z) > r) continue;
                p.hurt(schulSchaden(), schaden() * 0.4f);
                Pollen.belasten(p, 0.5f);
                Vec3 weg = new Vec3(p.getX() - m.x, 0, p.getZ() - m.z);
                if (weg.lengthSqr() < 1e-4) weg = new Vec3(1, 0, 0);
                weg = weg.normalize();
                p.push(weg.x, 0.4, weg.z);
                p.hurtMarked = true;
            }
        });
        basisangriff("sporenstoss", 32);
    }

    private void hieb() {
        hiebBis = jetzt + 15;
        flag(HIEB_FLAG, true);
    }

    // ------------------------------------------------------------------ Aufgaben

    /**
     * 2 Wurzelhieb (Blocken + Debuffen), 3 Wurzelnetz (Buffen + Nahkampf + Fernkampf), 4 Dornenbluete (Blocken + Debuffen
     * + Fernkampf + Nahkampf), 5 Vollbluete (alle fuenf, Reihenfolge wie in der Aufgaben-Tabelle).
     */
    @Override
    protected List<Aufgabe> koopFolge(int stufe) {
        return switch (stufe) {
            case 2 -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN);
            case 3 -> List.of(Aufgabe.BUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF);
            case 4 -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
            default -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
        };
    }

    /** Vollbluete (5): Die Bluete steht ganz offen, eine Pollenwolke liegt ueber der Arena, Wurzeln brechen unter allen. */
    @Override
    protected void koopBeginnt(ServerLevel l, int stufe) {
        if (stufe < 5) return;
        flag(VOLLBLUETE, true);
        long ende = 0;
        for (AufgabeFenster f : kampf.alleFenster()) ende = Math.max(ende, f.ende);
        int dauer = (int) Math.max(40, ende - kampf.now());
        BlockPos o = kampf.origin;
        pollenwolke(l, new Vec3(o.getX() + 0.5, kampfBodenY(), o.getZ() + 0.5), arenaRadius(), dauer);
        int warn = KataklysmenConfig.WURZELBRUCH_WARNUNG_TICKS.get();
        BlockParticleOption erde = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState());
        for (ServerPlayer t : lebende(l)) {
            Vec3 ort = new Vec3(t.getX(), kampfBodenY(), t.getZ());
            for (int i = 0; i < warn; i += 4) spaeter(i, () -> l.sendParticles(erde, ort.x, ort.y + 0.1, ort.z, 6, 0.6, 0.05, 0.6, 0.05));
            spaeter(warn, () -> {
                for (ServerPlayer p : lebende(l)) if (Math.hypot(p.getX() - ort.x, p.getZ() - ort.z) <= 1.5) {
                    p.hurt(schulSchaden(), schaden() * 0.5f);
                    p.push(0, 0.6, 0);
                    p.hurtMarked = true;
                }
            });
        }
        spaeter(dauer + 10, () -> flag(VOLLBLUETE, false));
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.HOSTILE, 5f, 0.4f);
    }

    @Override
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {
        if (f.aufgabe == Aufgabe.BLOCKEN && now == f.ende - 1) {
            hieb();
            ServerPlayer t = ziel(l, f);
            if (t != null) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), t.getX(), t.getY() + 0.3, t.getZ(), 25, 0.5, 0.6, 0.5, 0.2);
            ServerPlayer getroffen = lanze(l, f, 1.2f);
            if (getroffen != null) {
                getroffen.push(0, 0.6, 0);
                getroffen.hurtMarked = true;
            }
        }
    }

    @Override
    protected void start(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 1.1f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                t.addEffect(new MobEffectInstance(ModRegistry.FESTGEHALTEN, (int) (f.ende - f.start) + 20, 0), this);
                RankeEntity w = teil(l, ModRegistry.WURZEL.get(), t.position(), KataklysmenConfig.RANKEN_LEBEN.get());
                if (w != null) {
                    w.ziel = t.getUUID();
                    wurzeln.put(f, w.getUUID());
                }
                l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 2f, 0.6f);
            }
            case FERNKAMPF -> {
                flag(LEUCHTET, true);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.HOSTILE, 3f, 1.2f);
            }
            case NAHKAMPF -> {
                // Der Wurzelhieb schlaegt ins Leere, der Wurzelstock liegt offen
                hieb();
                Vec3 v = getLookAngle();
                Vec3 ort = new Vec3(getX() + v.x * 3, kampfBodenY(), getZ() + v.z * 3);
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), ort.x, ort.y + 0.3, ort.z, 30, 0.8, 0.4, 0.8, 0.2);
                l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
                flag(STOCK, true);
            }
            case DEBUFFEN -> {
                panzerAn(f);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.WOOD_PLACE, SoundSource.HOSTILE, 3f, 0.5f);
            }
        }
    }

    @Override
    protected void telegraph(ServerLevel l, AufgabeFenster f, long now) {
        float rest = (f.ende - now) / (float) Math.max(1, f.ende - f.start);
        switch (f.aufgabe) {
            case BLOCKEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                Telegraph.ring(l, t.position(), 1.5, Telegraph.ROT);
                Telegraph.marker(l, t, Telegraph.ROT);
                if (f.stufe == 4) {
                    // Dornenwurf auf den Markierten
                    Vec3 von = position().add(0, getBbHeight() * 0.6, 0), d = t.position().add(0, 1, 0).subtract(von);
                    for (int i = 0; i < 6; i++) l.sendParticles(Telegraph.farbe(Telegraph.ROT, 0.8f), von.x + d.x * i / 6, von.y + d.y * i / 6, von.z + d.z * i / 6, 1, 0, 0, 0, 0);
                } else {
                    // Eine Wurzel hebt sich unter dem Markierten
                    l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), t.getX(), t.getY() + 0.1, t.getZ(), 4, 0.4, 0.05, 0.4, 0.05);
                }
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                l.sendParticles(ParticleTypes.COMPOSTER, t.getX(), t.getY() + 0.5, t.getZ(), 3, 0.4, 0.4, 0.4, 0.01);
                Telegraph.fortschritt(l, t, rest, Telegraph.VIOLETT);
            }
            case FERNKAMPF -> {
                l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() * 0.62, getZ(), 6, 0.5, 0.3, 0.5, 0.02);
                if (jetzt % 8 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 3f, 2f);
            }
            case NAHKAMPF -> Telegraph.ring(l, new Vec3(getX(), kampfBodenY(), getZ()), 1.8 + 0.3 * Mth.sin(jetzt * 0.6f), Telegraph.GRUEN);
            case DEBUFFEN -> l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LOG.defaultBlockState()), getX(), getY() + getBbHeight() / 2, getZ(), 4, 1, 1.5, 1, 0.01);
        }
    }

    @Override
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2f, 0.8f);
            case DEBUFFEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.WOOD_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
            default -> {}
        }
    }

    /** Misserfolg: Gruppenschaden und Pollen, nie ein sofortiger Tod. */
    @Override
    protected void misserfolg(AufgabeFenster f) {
        ServerLevel l = (ServerLevel) level();
        float dmg = schaden() * 0.5f;
        switch (f.aufgabe) {
            case BLOCKEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) for (ServerPlayer p : lebende(l)) if (p != t && p.distanceTo(t) <= 6) Debuffs.hurt(p, schulSchaden(), dmg);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) {
                    Debuffs.hurt(t, schulSchaden(), dmg * 1.5f);
                    Pollen.belasten(t, 1f);
                }
            }
            default -> {
                for (ServerPlayer p : lebende(l)) {
                    Debuffs.hurt(p, schulSchaden(), dmg);
                    Pollen.belasten(p, 0.5f);
                }
            }
        }
        aufraeumen(l, f);
    }

    @Override
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {
        if (f.aufgabe == Aufgabe.NAHKAMPF) flag(STOCK, false);
        if (f.aufgabe == Aufgabe.BUFFEN) {
            UUID w = wurzeln.remove(f);
            if (w != null && l.getEntity(w) instanceof RankeEntity r) r.discard();
            ServerPlayer t = ziel(l, f);
            if (t != null) effektWeg(t, ModRegistry.FESTGEHALTEN);
        }
    }

    /** Ein Teil wurde zerstoert: Wurzelknoten gekappt, Wurzel gekappt (befreit das Ziel, zaehlt fuer Buffen). */
    void teilZerstoert(RankeEntity t, DamageSource s) {
        ServerLevel l = (ServerLevel) level();
        switch (t.art()) {
            case KNOTEN -> {
                if (knoten.remove(t.getUUID())) {
                    l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 3f, 0.4f);
                    l.sendParticles(ParticleTypes.COMPOSTER, t.getX(), t.getY() + 0.5, t.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
                }
            }
            case WURZEL -> {
                if (!(s.getEntity() instanceof ServerPlayer) || t.ziel == null || kampf == null) return;
                if (l.getEntity(t.ziel) instanceof ServerPlayer ziel) kampf.beitrag(Aufgabe.BUFFEN, ziel);
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ Was zaehlt (KataklysmusBoss)

    @Override
    public boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        return getroffen == this;
    }

    /** Gift-Treffer: Gift (Wurftrank) und Iron's {@code blight}. Jeder stoppt kurz die Regeneration. */
    @Override
    public boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        boolean gift = effekt.is(MobEffects.POISON)
                || effekt.unwrapKey().map(k -> k.location().toString().equals("irons_spellbooks:blight")).orElse(false);
        if (gift) giftTreffer();
        return gift;
    }

    /** Gift stoppt die Regeneration fuer {@code regenStopSek}. */
    public void giftTreffer() {
        regenStopBis = jetzt + 20L * KataklysmenConfig.REGEN_STOP_SEK.get();
        if (level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY() + getBbHeight() / 2, getZ(), 10, 1, 1.5, 1, 0.02);
    }

    @Override
    public boolean zaehltHeilung() {
        return false;
    }

    @Override
    public boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return false;
    }

    /** Befreit: Festgehalten entfernt (cleanse, Milch). */
    @Override
    public boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(ModRegistry.FESTGEHALTEN);
    }

    // ------------------------------------------------------------------ Rest

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (level() instanceof ServerLevel l) {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.HOSTILE, 6f, 0.4f);
            l.sendParticles(ParticleTypes.COMPOSTER, getX(), getY() + 3, getZ(), 150, 2, 3, 2, 0.1);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "koerper", 4, s -> s.setAndContinue(hat(HIEB_FLAG) ? HIEB : STEHEN)));
        controllers.add(abschnittRegler("urwuchs"));
    }

    @Override
    protected ParticleOptions abschnittPartikel() {
        return ModRegistry.POLLEN.get();
    }
}
