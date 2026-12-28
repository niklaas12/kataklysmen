package de.fantasyserver.kataklysmen.winter;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Boden;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Ebenen;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.boss.Grossangriff;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.net.KampfEffekt.Art;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Das Winterherz (Abschnitt 17.1). Ein Herz aus Gletschereis, dessen Schale sich wie eine Geode oeffnet, mit Rippen als
 * Krallen. Es gleitet durch den Gletscherdom von Ebene zu Ebene, am liebsten dorthin, wo sein Ziel steht, und rammt sich in
 * den Boden. Schule Eis: resistent gegen Eis, schwach gegen Feuer.
 * <ul>
 * <li>Phase 1 (geschlossene Schale): vier Frostsaeulen auf vier Ebenen erzeugen Frostzonen und schmelzen nur durch Feuer.
 * Jede geschmolzene Saeule oeffnet die Schale ein Stueck (weniger Schadensminderung). Steckt das Herz nach einem Absturz im
 * Boden, steht die Schale offen und mindert nichts.</li>
 * <li>Phase 2 (die Schale bricht, der Boden ueber der Grotte auch): Blizzard mit Boeen, vor denen Pfeiler schuetzen. Die
 * Waermebecken erloeschen reihum, wer ausserhalb eines brennenden Beckens steht, kuehlt schneller aus. Spieler entzuenden die
 * Becken mit Feuerstein und Stahl neu.</li>
 * <li>Phase 3 (blanker Kern, die Fenster bersten): Der Kern verliert Splitter, die in einer gezeigten Reihenfolge leuchten. Sie
 * muessen in dieser Reihenfolge innerhalb von {@code splitterZeitSek} zerstoert werden, sonst fuegen sie sich
 * zusammen und heilen den Boss. Gelingt es, ist der Boss kurz verwundbar.</li>
 * </ul>
 * Der Herzschlag gibt den Takt vor: Angriffe beginnen auf einem Schlag. Er wird mit sinkendem Leben langsamer und
 * stolpert in Phase 3. Beim Koop-Angriff Stufe 5 (Herzstillstand) setzt er aus.
 */
public class WinterherzEntity extends AufgabenBoss {
    /** Zusatz-Flags: Die Adern stecken im Boden (Nahkampf), es fliegt. */
    public static final int WURZELT = 8, FLIEGT = 16;
    /** Zaehlt die Herzschlaege, damit das Modell im selben Tick schlaegt. */
    private static final EntityDataAccessor<Integer> SCHLAG = SynchedEntityData.defineId(WinterherzEntity.class, EntityDataSerializers.INT);
    static final int ADERN = 3;
    /** So hoch schwebt es ueber dem Boden seines Ortes. */
    private static final double SCHWEBE = 2;
    private static final int EIS = 0x9FE6FF;
    private static final BlockState BLAUEIS = Blocks.BLUE_ICE.defaultBlockState(), PACKEIS = Blocks.PACKED_ICE.defaultBlockState(), SCHNEE = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState[] SCHERBEN = {BLAUEIS, PACKEIS, PACKEIS, SCHNEE};

    private final List<UUID> saeulen = new ArrayList<>();
    private final List<UUID> adern = new ArrayList<>();
    private final List<UUID> splitter = new ArrayList<>();
    private int geschmolzen;
    private long naechsterSchlag, schlagZaehler;
    private boolean schlagJetzt, herzstillstand;
    /** Ort, ueber dem es schwebt, und wann es den naechsten sucht. */
    @Nullable private Vec3 platz;
    private long naechsterPlatz;
    /** Nach einem Absturz steckt es in dieser Zeit im Boden, die Schale steht offen. */
    private long steckt = -1, stecktBis = -1;
    private float windYaw;
    private long boeAb = -1000, naechsteBoe;
    private int beckenIndex;
    private long naechstesErloeschen;
    /** Phase 3: Splitter-Runde. */
    private int splitterNaechster;
    private long splitterJagdBis = -1, naechsteSplitterRunde;

    public WinterherzEntity(EntityType<? extends WinterherzEntity> type, Level level) {
        super(type, level, Component.translatable("entity.kataklysmen.winterherz"), BossEvent.BossBarColor.BLUE,
                Component.translatable("kataklysmen.boss.eishuelle"));
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected String figur() {
        return "winterherz";
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(SCHLAG, 0);
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ATTACK_DAMAGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    public static void registriere() {
        BossFight.SPAWNER.put(EventType.EWIGER_WINTER, WinterherzEntity::spawn);
    }

    /** Es krallt sich aus der Gletscherspalte herauf. */
    @Nullable
    public static WinterherzEntity spawn(ServerLevel level, BossFight f) {
        WinterherzEntity b = ModRegistry.WINTERHERZ.get().create(level);
        if (b == null) return null;
        b.setKampf(f);
        b.skaliere(f.n(), f.weltstufe());
        WinterherzArena a = b.arena();
        Vec3 p = a == null ? Vec3.atBottomCenterOf(f.origin.above()) : a.ort("auftritt");
        b.platz = p;
        b.moveTo(p.x, p.y + SCHWEBE, p.z, 180f, 0f);
        level.addFreshEntity(b);
        if (a != null) {
            for (Vec3 s : a.saeulen()) {
                WinterherzTeil t = b.teil(level, ModRegistry.WINTERHERZ_SAEULE.get(), s);
                if (t == null) continue;
                t.getAttribute(Attributes.MAX_HEALTH).setBaseValue(b.teilLeben(KataklysmenConfig.SAEULEN_LEBEN));
                t.setHealth(t.getMaxHealth());
                b.saeulen.add(t.getUUID());
            }
        }
        for (int i = 0; i < ADERN; i++) {
            WinterherzTeil t = b.teil(level, ModRegistry.WINTERHERZ_ADER.get(), b.position());
            if (t != null) b.adern.add(t.getUUID());
        }
        level.playSound(null, p.x, p.y, p.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
        return b;
    }

    @Nullable
    private WinterherzTeil teil(ServerLevel level, EntityType<WinterherzTeil> type, Vec3 pos) {
        WinterherzTeil t = type.create(level);
        if (t == null) return null;
        t.boss = getUUID();
        t.moveTo(pos.x, pos.y, pos.z, 0f, 0f);
        t.bewege(pos, 0.4);
        level.addFreshEntity(t);
        teile.add(t.getUUID());
        if (kampf != null) kampf.registriereTeil(t);
        return t;
    }

    @Override
    protected KataklysmenConfig.BossWerte werte() {
        return KataklysmenConfig.WINTERHERZ_WERTE;
    }

    @Override
    protected double phase2Ab() {
        return KataklysmenConfig.WINTERHERZ_PHASE2_AB.get();
    }

    @Override
    protected double phase3Ab() {
        return KataklysmenConfig.WINTERHERZ_PHASE3_AB.get();
    }

    @Override
    protected String schule() {
        return "ice";
    }

    @Override
    protected boolean resistent(DamageSource s) {
        return eis(s);
    }

    @Override
    protected boolean schwach(DamageSource s) {
        return feuer(s);
    }

    @Nullable
    WinterherzArena arena() {
        return kampf != null && kampf.layout instanceof WinterherzArena a ? a : null;
    }

    /** Phase 1: Die Eisschale mindert den Schaden, jede geschmolzene Saeule oeffnet sie ein Stueck. Im Boden steckend steht sie offen. */
    @Override
    protected float schadenFaktor(DamageSource s) {
        if (phase() != 1 || saeulen.isEmpty() && geschmolzen == 0 || steckt()) return 1f;
        float h = KataklysmenConfig.HUELLE_SCHADEN_FAKTOR.get().floatValue();
        return h + (1f - h) * Math.min(1f, geschmolzen / 4f);
    }

    /** Steckt es nach einem Absturz im Boden? */
    public boolean steckt() {
        return jetzt >= steckt && jetzt < stecktBis;
    }

    public int geschmolzen() {
        return geschmolzen;
    }

    public int saeulenUebrig() {
        return saeulen.size();
    }

    // ------------------------------------------------------------------ Bewegung, Herzschlag

    /** Alle paar Sekunden gleitet es zu einem anderen Ort des Doms. Waehrend eines Angriffs und der Splitterjagd bleibt es dort. */
    @Override
    protected void bewegen(ServerLevel l) {
        ServerPlayer p = gegenueber(l);
        if (jetzt < stecktBis) return;
        if (platz == null) platz = Vec3.atBottomCenterOf(blockPosition().below(2));
        if (p != null && jetzt >= naechsterPlatz && jetzt >= pauseBis && angreifbar() && laufend == null && aktionName().isEmpty() && splitter.isEmpty()) {
            naechsterPlatz = jetzt + 110 + random.nextInt(70);
            // Wechselt es die Ebene, dann statt eines gewoehnlichen Ortswechsels
            if (!angriffeAus && ebenen.faellig()) ebenen.loese(l);
            else platz = neuerPlatz(p);
        }
        Vec3 ziel = platz.add(0, SCHWEBE + Math.sin(jetzt * 0.05) * 0.2, 0);
        // Quer durch den Dom eilt es, sonst waere es lange unterwegs, ohne anzugreifen
        fliege(ziel, (phase() == 3 ? 0.78 : 0.62) * Mth.clamp(position().distanceTo(ziel) / 18, 1, 1.7), 0.04);
        boolean fliegt = schwung().length() > 0.14;
        // Erst ankommen und wenigstens einen Herzschlag lang bleiben, dann der naechste Ort
        if (fliegt) naechsterPlatz = Math.max(naechsterPlatz, jetzt + 60);
        if (fliegt != hat(FLIEGT)) flag(FLIEGT, fliegt);
        // Auf langen Strecken schaut es voraus, sonst zu seinem Ziel
        if (fliegt && position().distanceTo(ziel) > 5) blicke(ziel.add(0, 3, 0));
        else if (p != null) blicke(p.getEyePosition());
    }

    @Override
    protected float drehTempo() {
        return 7f;
    }

    /** Ein anderer Ort, zufaellig: bevorzugt auf der Ebene des Ziels, in mittlerem Abstand und ohne Mauer auf dem Weg. */
    private Vec3 neuerPlatz(ServerPlayer p) {
        WinterherzArena a = arena();
        Vec3 wahl = platz;
        double bester = -1;
        for (Vec3 q : a == null ? List.<Vec3>of() : a.orte("schwebe")) {
            if (q.distanceToSqr(platz) < 1 || ebenen.meidet(q)) continue;
            double weit = Math.hypot(q.x - p.getX(), q.z - p.getZ()), w = 1;
            if (Math.abs(q.y - p.getY()) < 2.5) w *= 3;
            if (weit > 4 && weit < 18) w *= 3;
            else if (weit > 30) w *= 0.3;
            if (!wegFrei(q.add(0, SCHWEBE, 0))) w *= 0.05;
            if (kleinUndBesetzt(q)) w *= 0.01;
            double los = Math.pow(random.nextDouble(), 1 / w);
            if (los > bester) {
                bester = los;
                wahl = q;
            }
        }
        return wahl;
    }

    /** Kommt der Kern geradewegs dorthin, ohne durch eine Mauer zu gleiten? */
    private boolean wegFrei(Vec3 ziel) {
        Vec3 weg = ziel.subtract(position());
        int n = Mth.ceil(weg.length());
        for (int i = 1; i <= n; i++) {
            Vec3 q = position().add(weg.scale(i / (double) n)).add(0, 2.8, 0);
            if (!level().noCollision(this, AABB.ofSize(q, 2.2, 3.4, 2.2))) return false;
        }
        return true;
    }

    /** Abstand zwischen zwei Herzschlaegen: langsamer mit sinkendem Leben, in Phase 3 stolpernd. */
    public int herzschlagTicks() {
        int min = KataklysmenConfig.HERZSCHLAG_MIN_TICKS.get(), max = Math.max(min, KataklysmenConfig.HERZSCHLAG_MAX_TICKS.get());
        float verlust = 1f - Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f);
        int t = Math.round(Mth.lerp(verlust, min, max));
        if (phase() == 3) t = Math.max(4, Math.round(t * (0.6f + random.nextFloat() * 0.8f)));
        return t;
    }

    /** Angriffe beginnen auf einem Herzschlag und erst, wenn es angekommen ist. */
    @Override
    protected boolean auswahlErlaubt() {
        return schlagJetzt && !hat(FLIEGT);
    }

    @Override
    protected String grundhaltung() {
        return hat(LEUCHTET) ? "offen" : hat(WURZELT) ? "wurzel" : hat(FLIEGT) ? "fliegen" : "ruhe";
    }

    @Override
    protected void teileFuehren(ServerLevel l) {
        schlagJetzt = false;
        if (!herzstillstand && jetzt >= naechsterSchlag) {
            schlagJetzt = true;
            schlagZaehler++;
            entityData.set(SCHLAG, (int) schlagZaehler);
            naechsterSchlag = jetzt + herzschlagTicks();
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3f, phase() == 3 ? 0.7f : 0.9f);
            // Kaelte steigt aus dem Aortenstumpf
            Vec3 v = ort(new Vec3(-0.25, 5.3, 0.6));
            l.sendParticles(ParticleTypes.CLOUD, v.x, v.y, v.z, 5, 0.2, 0.1, 0.2, 0.03);
        }
        // Verborgene Adern bleiben beim Herzen
        if (!hat(WURZELT)) for (WinterherzTeil a : teile(l, adern)) a.bewege(position(), 100);
        if (phase() == 3) splitterFuehren(l);
        blizzard(l);
    }

    private static List<WinterherzTeil> teile(ServerLevel l, List<UUID> ids) {
        List<WinterherzTeil> r = new ArrayList<>();
        for (UUID id : ids) if (l.getEntity(id) instanceof WinterherzTeil t) r.add(t);
        return r;
    }

    @Override
    protected void phaseGewechselt(ServerLevel l, int neu) {
        steckt = stecktBis = -1;
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 5f, neu == 3 ? 0.5f : 0.7f);
        l.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 2, getZ(), 80, 2, 2, 2, 0.2);
        // Die Schale bricht: uebrige Saeulen zerspringen
        for (WinterherzTeil t : teile(l, saeulen)) {
            EffektEntity.truemmer(l, t.position().add(0, 1.5, 0), 6, 0.4, SCHERBEN);
            t.discard();
        }
        saeulen.clear();
        naechstesErloeschen = Math.max(jetzt + 40, pauseBis);
        naechsteBoe = Math.max(naechsteBoe, pauseBis + 60);
        if (neu == 3) naechsteSplitterRunde = pauseBis;
        if (abschnitteAus) return;
        WinterherzArena a = arena();
        // Was gleich einstuerzt, ist rot, bis die Schale platzt: der Boden ueber Hoehle und Herzkammer, zuletzt der Leuchter
        if (a != null) einsturzZeichen(a, neu == 2 ? "boden" : "leuchter", abschnittMarke("platzt"));
        spaeterFest(abschnittMarke("platzt"), () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 6f, 0.4f);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3f, 1.4f);
            EffektEntity.truemmer(l, position().add(0, 3, 0), neu == 3 ? 28 : 16, 0.7, SCHERBEN);
            beben(1.3, 60, 26);
            if (a == null) return;
            Vec3 m = a.ort("mitte");
            if ((neu == 2 ? a.einsturz(l, "boden") : a.einsturz(l, "leuchter")) > 0) l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.6f);
            if (neu == 3 && a.einsturz(l, "fenster") > 0) for (Vec3 p : a.orte("becken")) l.playSound(null, p.x, p.y + 4, p.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3f, 0.7f);
        });
    }

    // ------------------------------------------------------------------ Frostzonen, Becken, Blizzard

    @Override
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {
        double r = KataklysmenConfig.FROSTZONE_RADIUS.get();
        float frost = KataklysmenConfig.FROSTZONE_PRO_SEK.get().floatValue();
        List<WinterherzTeil> zonen = new ArrayList<>(teile(l, saeulen));
        if (hat(WURZELT)) zonen.addAll(teile(l, adern));
        for (ServerPlayer p : lebende) {
            for (Entity z : zonen) {
                if (aufEbene(p, z.getY()) && Math.hypot(p.getX() - z.getX(), p.getZ() - z.getZ()) <= r) {
                    Debuffs.add(p, DebuffType.UNTERKUEHLUNG, frost);
                    l.sendParticles(p, ParticleTypes.SNOWFLAKE, true, p.getX(), p.getY() + 1, p.getZ(), 6, 0.4, 0.6, 0.4, 0.01);
                    break;
                }
            }
        }
        for (WinterherzTeil z : teile(l, saeulen)) zeichen(Art.RING, EIS, z.position(), r, r - 0.3, 0, 22);
        if (phase() >= 2 && arena() != null) becken(l, arena(), lebende);
    }

    /** Phase 2: Becken erloeschen reihum; nahe einem brennenden Becken ist es warm, sonst kuehlt man schneller aus. */
    private void becken(ServerLevel l, WinterherzArena a, List<ServerPlayer> lebende) {
        List<BlockPos> becken = a.becken();
        if (becken.isEmpty()) return;
        if (jetzt >= naechstesErloeschen) {
            naechstesErloeschen = jetzt + Math.round(KataklysmenConfig.BECKEN_ERLOESCHEN_SEK.get() * 20);
            for (int k = 0; k < becken.size(); k++) {
                BlockPos b = becken.get((beckenIndex + k) % becken.size());
                if (WinterherzArena.brennt(l, b)) {
                    WinterherzArena.loeschen(l, b);
                    beckenIndex = (beckenIndex + k + 1) % becken.size();
                    break;
                }
            }
        }
        double br = KataklysmenConfig.BECKEN_RADIUS.get();
        float kalt = KataklysmenConfig.AUSSERHALB_BECKEN_PRO_SEK.get().floatValue();
        float abbau = KataklysmenConfig.DEBUFF_ABBAU.get().floatValue() / 60f;
        for (ServerPlayer p : lebende) {
            boolean warm = false;
            for (BlockPos b : becken) {
                if (WinterherzArena.brennt(l, b) && p.position().distanceTo(Vec3.atCenterOf(b)) <= br) {
                    warm = true;
                    break;
                }
            }
            float v = Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG);
            if (warm) Debuffs.set(p, DebuffType.UNTERKUEHLUNG, v - abbau);
            else Debuffs.add(p, DebuffType.UNTERKUEHLUNG, phase() == 3 ? kalt * STURM_KAELTE : kalt);
        }
    }

    /** Ist die Kathedrale zerfallen, kuehlt man abseits der Becken so viel schneller aus. */
    private static final float STURM_KAELTE = 1.5f;

    private static final int BOE_WARNUNG = 30, BOE_DAUER = 20;

    /** Boeen ab Phase 2: Erst heult der Wind auf und treibt Schnee in seine Richtung, dann drueckt er. Hinter Pfeilern ist Windschatten. */
    private void blizzard(ServerLevel l) {
        if (phase() < 2 || angriffeAus || !angreifbar()) return;
        if (jetzt >= naechsteBoe) {
            // Ohne Dach kommt der Wind oefter durch
            naechsteBoe = jetzt + (phase() == 3 ? 120 : 180) + random.nextInt(80);
            boeAb = jetzt + BOE_WARNUNG;
            windYaw = random.nextFloat() * 360f;
            for (ServerPlayer p : lebende(l)) p.playNotifySound(SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 0.5f, 0.7f);
        }
        long t = jetzt - boeAb;
        if (t < -BOE_WARNUNG || t >= BOE_DAUER) return;
        Vec3 w = Vec3.directionFromRotation(0, windYaw);
        double k = KataklysmenConfig.BLIZZARD_BOEE.get() * 0.5;
        for (ServerPlayer p : lebende(l)) {
            for (int i = 0; i < (t < 0 ? 2 : 6); i++)
                l.sendParticles(p, i % 2 == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.CLOUD, true, p.getX() - w.x * 5 + random.nextDouble() * 8 - 4, p.getY() + random.nextDouble() * 3, p.getZ() - w.z * 5 + random.nextDouble() * 8 - 4,
                        0, w.x, 0, w.z, t < 0 ? 0.35 : 0.9);
            if (t < 0 || t % 5 != 0 || !freieSicht(p.getEyePosition().subtract(w.scale(5)), p)) continue;
            p.push(w.x * k, 0.05, w.z * k);
            p.hurtMarked = true;
        }
    }

    // ------------------------------------------------------------------ Phase 3: Kernsplitter

    private void splitterFuehren(ServerLevel l) {
        if (!angriffeAus && splitter.isEmpty() && splitterJagdBis < 0 && jetzt >= naechsteSplitterRunde && jetzt >= pauseBis && !hat(FLIEGT) && aktionName().isEmpty()) splitterRunde(l);
        if (splitterJagdBis >= 0 && jetzt >= splitterJagdBis) splitterVereinen(l);
        if (splitter.isEmpty()) return;
        // Sie kreisen dicht ueber dem Boden, vor Mauern enger
        double boden = fuss().y;
        boolean eilt = splitterJagdBis - jetzt < 60;
        for (WinterherzTeil s : teile(l, splitter)) {
            double a = Math.PI * 2 * s.nummer() / Math.max(1, KataklysmenConfig.SPLITTER_ANZAHL.get()) + jetzt * 0.02;
            Vec3 ort = null;
            for (double r = 5.5; r >= 2.5; r -= 1) {
                ort = new Vec3(getX() + Math.cos(a) * r, boden + 1.2 + s.nummer() % 2, getZ() + Math.sin(a) * r);
                if (l.noCollision(AABB.ofSize(ort.add(0, 0.5, 0), 0.9, 0.9, 0.9))) break;
            }
            s.bewege(ort, 0.45);
            // Kurz vor Schluss zieht der Kern sie schon zu sich
            if (eilt && jetzt % 5 == 0) {
                Vec3 weg = position().add(0, 2.8, 0).subtract(s.position());
                l.sendParticles(ParticleTypes.END_ROD, s.getX(), s.getY() + 0.5, s.getZ(), 0, weg.x, weg.y, weg.z, 0.06);
            }
        }
    }

    /** Neue Runde: Splitter erscheinen, leuchten nacheinander in der Reihenfolge, dann beginnt die Jagd. */
    public void splitterRunde(ServerLevel l) {
        if (aktionName().isEmpty()) aktion("splittern");
        int n = KataklysmenConfig.SPLITTER_ANZAHL.get();
        List<Integer> folge = new ArrayList<>();
        for (int i = 0; i < n; i++) folge.add(i);
        Collections.shuffle(folge, new Random(random.nextLong()));
        List<WinterherzTeil> neu = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            WinterherzTeil s = teil(l, ModRegistry.WINTERHERZ_SPLITTER.get(), position().add(0, 2.4, 0));
            if (s == null) continue;
            s.nummer = folge.get(i);
            s.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1.0);
            s.setHealth(1f);
            splitter.add(s.getUUID());
            neu.add(s);
        }
        neu.sort(Comparator.comparingInt(WinterherzTeil::nummer));
        int zeigen = 16, vor = 30;
        for (int i = 0; i < neu.size(); i++) {
            WinterherzTeil s = neu.get(i);
            spaeter(vor + i * zeigen, () -> {
                s.setLeuchtet(true);
                l.playSound(null, s.getX(), s.getY(), s.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3f, 0.8f + 0.15f * s.nummer());
            });
            spaeter(vor + i * zeigen + zeigen - 2, () -> s.setLeuchtet(false));
        }
        splitterNaechster = 0;
        splitterJagdBis = jetzt + vor + neu.size() * zeigen + Math.round(KataklysmenConfig.SPLITTER_ZEIT_SEK.get() * 20);
    }

    /** Zeit um: die uebrigen Splitter fuegen sich zusammen und heilen den Boss. */
    private void splitterVereinen(ServerLevel l) {
        if (!splitter.isEmpty()) {
            heal(getMaxHealth() * KataklysmenConfig.SPLITTER_HEILUNG.get().floatValue());
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 4f, 0.6f);
            l.sendParticles(ParticleTypes.HEART, getX(), getY() + 3, getZ(), 8, 1.5, 1.5, 1.5, 0);
            for (WinterherzTeil s : teile(l, splitter)) {
                l.sendParticles(ParticleTypes.SNOWFLAKE, s.getX(), s.getY(), s.getZ(), 10, 0.2, 0.2, 0.2, 0.1);
                s.discard();
            }
        }
        splitter.clear();
        splitterJagdBis = -1;
        naechsteSplitterRunde = jetzt + 200;
    }

    public List<UUID> splitter() {
        return splitter;
    }

    public boolean splitterJagd() {
        return splitterJagdBis >= 0;
    }

    /** Test-Haken: die Zeit der laufenden Splitter-Jagd ist sofort um. */
    public void splitterZeitUm() {
        if (splitterJagdBis >= 0) splitterJagdBis = jetzt;
    }

    public List<UUID> adern() {
        return adern;
    }

    public List<UUID> saeulen() {
        return saeulen;
    }

    // ------------------------------------------------------------------ Teile

    /** Ein Teil wird getroffen: wie viel Schaden es nimmt (Saeule nur Feuer, Splitter nur in der Reihenfolge). */
    float teilGetroffen(WinterherzTeil t, DamageSource s, float amount) {
        ServerLevel l = (ServerLevel) level();
        switch (t.art()) {
            case SAEULE -> {
                if (feuer(s)) return amount;
                // Ohne Feuer prallt alles ab, man hoert und sieht es
                l.playSound(null, t.getX(), t.getY() + 1.5, t.getZ(), SoundEvents.GLASS_HIT, SoundSource.HOSTILE, 1.5f, 0.6f);
                l.sendParticles(ParticleTypes.ITEM_SNOWBALL, t.getX(), t.getY() + 1.5, t.getZ(), 8, 0.6, 0.6, 0.6, 0.05);
                return 0f;
            }
            case SPLITTER -> {
                if (!splitterJagd() || !(s.getEntity() instanceof ServerPlayer)) return 0f;
                if (t.nummer() != splitterNaechster) {
                    l.sendParticles(Telegraph.farbe(Telegraph.ROT, 1f), t.getX(), t.getY() + 0.5, t.getZ(), 6, 0.3, 0.3, 0.3, 0);
                    return 0f;
                }
                return Math.max(amount, t.getHealth() + 1f);
            }
            default -> {
                return amount;
            }
        }
    }

    void teilZerstoert(WinterherzTeil t) {
        ServerLevel l = (ServerLevel) level();
        switch (t.art()) {
            case SAEULE -> {
                if (saeulen.remove(t.getUUID())) {
                    geschmolzen++;
                    l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 3f, 0.6f);
                    l.sendParticles(ParticleTypes.CLOUD, t.getX(), t.getY() + 2, t.getZ(), 30, 0.6, 1.5, 0.6, 0.05);
                    EffektEntity.truemmer(l, t.position().add(0, 1.5, 0), 10, 0.45, SCHERBEN);
                }
            }
            case SPLITTER -> {
                if (splitter.remove(t.getUUID())) {
                    splitterNaechster++;
                    l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2f, 1.2f);
                    if (splitter.isEmpty()) {
                        splitterJagdBis = -1;
                        naechsteSplitterRunde = jetzt + 200;
                        verwundbarMachen();
                        l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 5f, 0.5f);
                    }
                }
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ Basisangriffe

    @Override
    public List<String> angriffsNamen() {
        return List.of("salve", "atem", "absturz", "stacheln", "puls", "krallen", "zapfen", "kiefer", "kranzhieb", "frost");
    }

    @Override
    public void starteAngriff(ServerLevel l, String name, ServerPlayer t) {
        switch (name) {
            case "salve" -> salve(l);
            case "atem" -> atem(l, t);
            case "absturz" -> absturz(l, t);
            case "stacheln" -> stacheln(l, t);
            case "puls" -> puls(l);
            case "krallen" -> krallen(l, t);
            case "zapfen" -> zapfen(l);
            case "kiefer" -> kiefer(l);
            case "kranzhieb" -> splitterkranz(l);
            case "frost" -> grosserFrost(l);
            default -> super.starteAngriff(l, name, t);
        }
    }

    private final Ebenen ebenen = new Ebenen(this, ParticleTypes.SNOWFLAKE, SoundEvents.PLAYER_HURT_FREEZE);

    @Override
    public Ebenen ebenen() {
        return ebenen;
    }

    @Override
    protected void geheZu(ServerLevel l, Vec3 ort) {
        platz = ort;
        naechsterPlatz = jetzt + 160;
    }

    @Override
    protected boolean kommtHin(Vec3 ort) {
        return wegFrei(ort.add(0, SCHWEBE, 0));
    }

    @Override
    protected boolean gleitet() {
        return true;
    }

    @Override
    protected Set<String> wandert() {
        return Set.of("absturz", "krallen");
    }

    /** Atem, Puls, Krallen und Splitterkranz treffen nur seine Ebene, die anderen erreichen jede. */
    @Override
    protected void angriffe(ServerLevel l, int ph, Optionen o) {
        ServerPlayer t = o.ziel;
        double weit = Math.hypot(t.getX() - getX(), t.getZ() - getZ());
        boolean eben = Math.abs(t.getY() - fuss().y) < 2.5;
        o.add("salve", weit > 5 || !eben ? 3 : 1, 3);
        o.add("atem", eben && weit < ATEM_WEIT - 2 ? 3 : 0, 6);
        o.add("absturz", splitter.isEmpty() ? eben ? 2 : 3 : 0, 11);
        o.add("stacheln", weit < REIHE_LANG ? 2.5 : 1, 5);
        o.add("puls", eben && weit < 12 ? 2.5 : 0, 8);
        o.add("krallen", eben && weit < 9 ? 4 : 0, 5);
        o.add("zapfen", 2.5, 9);
        o.add("kiefer", 2.5, 8);
        o.add("kranzhieb", ph >= 2 && eben && weit < KRANZ_R ? 3 : 0, 10);
        o.add("frost", ph == 3 && splitter.isEmpty() && arena() != null ? 5 : 0, 45);
    }

    private static final int SPEER_FLUG = 9, SPEER_WARNUNG = 27;
    private static final double SPEER_R = 1.6;

    /** Splittersalve: Drei Krallenpaare schleudern nacheinander Eisspeere, jedes Mal dorthin, wo die Ziele gerade stehen. */
    public void salve(ServerLevel l) {
        schlage("salve", 8);
        List<ServerPlayer> alle = new ArrayList<>(lebende(l));
        Collections.shuffle(alle, new Random(random.nextLong()));
        List<ServerPlayer> ziele = List.copyOf(alle.subList(0, Math.min(alle.size(), Skalierung.maxZiele(alle.size()))));
        for (int i = 1; i <= 3; i++) {
            String paar = "los" + i;
            int ab = Math.max(0, marke(paar) + SPEER_FLUG - SPEER_WARNUNG), los = marke(paar) - ab;
            spaeter(ab, () -> {
                for (ServerPlayer t : ziele) {
                    if (!t.isAlive()) continue;
                    double w = random.nextDouble() * Math.PI * 2;
                    speer(l, paar + "r", Boden.auf(l, t.position()), los);
                    speer(l, paar + "l", Boden.auf(l, t.position().add(Math.cos(w) * 2.8, 0.5, Math.sin(w) * 2.8)), los);
                }
            });
        }
    }

    private void speer(ServerLevel l, String kralle, Vec3 ort, int los) {
        kreis(ort, SPEER_R, Telegraph.WEISS, los + SPEER_FLUG);
        Vec3 spitze = takt().clip("salve").orte().get(kralle);
        spaeter(los, () -> {
            Vec3 von = ort(spitze);
            EffektEntity.speer(l, von, ort.add(0, 0.2, 0), SPEER_FLUG, 0.5, BLAUEIS, 0.75f);
            l.playSound(null, von.x, von.y, von.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 1.6f, 1.3f);
        });
        spaeter(los + SPEER_FLUG, () -> {
            l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6f, 1.3f);
            l.sendParticles(ParticleTypes.SNOWFLAKE, ort.x, ort.y + 0.4, ort.z, 12, 0.4, 0.4, 0.4, 0.06);
            EffektEntity.stachel(l, ort, 0, 24, PACKEIS, 0.9f);
            for (ServerPlayer p : imKreis(l, ort, SPEER_R)) {
                treffe(p, schaden() * 0.5f);
                Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.2f);
            }
        });
    }

    private static final double ATEM_WEIT = 15, ATEM_HALB = 26;

    /** Frostatem: Die Schale klappt auf, es saugt Luft ein und blaest lange in einen festen Kegel. Hinter Pfeilern ist Deckung. */
    public void atem(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("atem", 0);
        blickFest(marke("ende"));
        Vec3 m = fuss(), mund = ort("treffer");
        float yaw = getYRot();
        zeichen(Art.KEGEL, Telegraph.WEISS, m, ATEM_WEIT, ATEM_HALB, yaw, marke("treffer"));
        zwischen("saugt", "treffer", 2, n -> {
            for (int i = 0; i < 3; i++) {
                Vec3 v = Vec3.directionFromRotation(random.nextFloat() * 40 - 10, yaw + random.nextFloat() * 70 - 35).scale(5);
                l.sendParticles(ParticleTypes.SNOWFLAKE, mund.x + v.x, mund.y + v.y, mund.z + v.z, 0, -v.x, -v.y, -v.z, 0.09);
            }
            if (n == 0) l.playSound(null, mund.x, mund.y, mund.z, SoundEvents.PHANTOM_AMBIENT, SoundSource.HOSTILE, 3f, 0.5f);
        });
        zwischen("treffer", "ende", 2, n -> {
            for (int i = 0; i < 9; i++) {
                Vec3 v = Vec3.directionFromRotation(4 + random.nextFloat() * 14, yaw + (random.nextFloat() * 2 - 1) * (float) ATEM_HALB);
                l.sendParticles(i % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, mund.x, mund.y, mund.z, 0, v.x, v.y, v.z, 0.7 + random.nextDouble() * 0.35);
            }
            if (n % 6 == 0) l.playSound(null, mund.x, mund.y, mund.z, SoundEvents.POWDER_SNOW_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
            if (n % 10 != 0) return;
            for (ServerPlayer p : imKegel(l, m, ATEM_WEIT, ATEM_HALB, yaw)) {
                if (!freieSicht(mund, p)) continue;
                treffe(p, schaden() * 0.35f);
                Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.25f);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1), this);
            }
        });
    }

    private static final double ABSTURZ_R = 3.6;

    /** Es steigt auf, faltet sich zum Dorn und rammt sich dort in den Boden, wo das Ziel stand. Danach haengt es fest, die Schale steht offen. */
    public void absturz(ServerLevel l, ServerPlayer t) {
        Vec3 ziel = landeplatz(l, t);
        wende(ziel);
        schlage("absturz", 0);
        int steigt = marke("steigt"), oben = marke("oben"), treffer = marke("treffer"), los = marke("frei");
        blickFest(los);
        flag(FLIEGT, false);
        steckt = jetzt + treffer;
        stecktBis = jetzt + los;
        kreis(ziel, ABSTURZ_R, Telegraph.ROT, treffer);
        bei("steigt", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 1.5f, 1.6f);
            fahre(ziel.add(0, 9, 0), oben - steigt, BREMSEND, () -> {});
        });
        bei("oben", () -> fahre(ziel.add(0, 0.3, 0), treffer - oben, STUERZEND, () -> aufprall(l, ziel)));
        zwischen("treffer", "frei", 12, n -> zeichen(Art.RING, Telegraph.GRUEN, ziel, 3.3, 2.7, 0, 12));
        zwischen("zerrt", "frei", 9, n -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_HIT, SoundSource.HOSTILE, 3f, 0.5f);
            l.sendParticles(ParticleTypes.ITEM_SNOWBALL, ziel.x, ziel.y + 0.3, ziel.z, 14, 1, 0.2, 1, 0.05);
        });
        bei("frei", () -> {
            WinterherzArena a = arena();
            if (a != null && a.naechster("schwebe", ziel) != null) platz = a.naechster("schwebe", ziel);
            naechsterPlatz = jetzt + 60;
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3f, 0.7f);
        });
    }

    /** Wo das Ziel steht, sonst der naechste Fleck auf seiner Ebene, an dem es Platz hat. */
    private Vec3 landeplatz(ServerLevel l, ServerPlayer t) {
        Vec3 da = Boden.auf(l, t.position());
        if (frei(da)) return da;
        for (double r = 1.5; r <= 4.5; r += 1.5) for (int i = 0; i < 8; i++) {
            Vec3 q = da.add(Math.cos(i * Math.PI / 4) * r, 0, Math.sin(i * Math.PI / 4) * r);
            double y = Boden.unter(l, q.x, da.y + 1.2, q.z, 2);
            if (!Double.isNaN(y) && frei(new Vec3(q.x, y, q.z))) return new Vec3(q.x, y, q.z);
        }
        WinterherzArena a = arena();
        Vec3 ort = a == null ? null : a.naechster("schwebe", da);
        return Boden.auf(l, ort == null ? position() : ort);
    }

    private void aufprall(ServerLevel l, Vec3 m) {
        l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3f, 0.7f);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
        l.sendParticles(ParticleTypes.CLOUD, m.x, m.y + 0.3, m.z, 30, 2, 0.2, 2, 0.08);
        EffektEntity.truemmer(l, m, 14, 0.6, SCHERBEN);
        beben(1.4, 40, 18);
        for (int i = 0; i < 10; i++) {
            Vec3 q = m.add(Math.cos(i * Math.PI / 5) * 3.1, 0, Math.sin(i * Math.PI / 5) * 3.1);
            double y = Boden.unter(l, q.x, m.y + 1.2, q.z, 2);
            if (!Double.isNaN(y)) EffektEntity.stachel(l, new Vec3(q.x, y, q.z), 1 + i % 3, 44, i % 2 == 0 ? BLAUEIS : PACKEIS, 1.1f + random.nextFloat() * 0.8f);
        }
        for (ServerPlayer p : imKreis(l, m, ABSTURZ_R)) {
            treffe(p, schaden());
            Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.4f);
            stosse(p, m, 0.8, 0.5);
        }
        frostwelle(m);
    }

    private void frostwelle(Vec3 m) {
        welle(m, 0.45, 20, EIS, p -> {
            treffe(p, schaden() * 0.5f);
            Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.25f);
        });
    }

    private static final double REIHE_LANG = 16, REIHE_BREIT = 1.3;

    /** Eisstacheln brechen in einer Reihe zum Ziel hin auf, ab Phase 2 als Faecher. Steht das Ziel auf einer anderen Ebene, dort. */
    public void stacheln(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("stacheln", 14);
        blickFest(marke("treffer") + 8);
        float yaw = getYRot();
        Vec3 v = Vec3.directionFromRotation(0, yaw), m = fuss();
        boolean eben = Math.abs(t.getY() - m.y) < 2.5;
        if (eben) m = m.add(v.scale(1.5));
        else m = Boden.auf(l, t.position()).subtract(v.scale(REIHE_LANG / 2));
        // Dicht vor ihm liegen die Reihen uebereinander: Jeden trifft der Angriff nur einmal
        Set<UUID> getroffen = new HashSet<>();
        for (int w : phase() >= 2 && eben ? new int[]{-28, 0, 28} : new int[]{0}) reihe(l, m, yaw + w, marke("treffer"), getroffen);
    }

    private void reihe(ServerLevel l, Vec3 m, float yaw, int warten, Set<UUID> getroffen) {
        zeichen(Art.STREIFEN, Telegraph.WEISS, m, REIHE_LANG, REIHE_BREIT, yaw, warten);
        Vec3 v = Vec3.directionFromRotation(0, yaw);
        for (int i = 0; i * 1.3 <= REIHE_LANG; i++) {
            Vec3 q = m.add(v.scale(i * 1.3));
            double y = Boden.unter(l, q.x, m.y + 1.6, q.z, 3);
            if (Double.isNaN(y)) continue;
            Vec3 ort = new Vec3(q.x, y, q.z);
            int nr = i;
            spaeter(warten + i, () -> {
                double seite = (random.nextDouble() - 0.5) * 1.6;
                EffektEntity.stachel(l, ort.add(-v.z * seite, 0, v.x * seite), 0, 28, nr % 3 == 0 ? BLAUEIS : PACKEIS, 1.5f + random.nextFloat() * 0.9f);
                if (nr % 3 == 0) l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.HOSTILE, 2f, 0.7f);
                for (ServerPlayer p : imKreis(l, ort, REIHE_BREIT)) {
                    // Nur auf dem Streifen, nicht dahinter
                    if ((p.getX() - m.x) * v.x + (p.getZ() - m.z) * v.z < -0.2 || !getroffen.add(p.getUUID())) continue;
                    treffe(p, schaden() * 0.75f);
                    Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.25f);
                    stosse(p, m, 0.2, 0.6);
                }
            });
        }
    }

    private static final double PULS_R = 4.2;

    /** Frostpuls: Es zieht sich zusammen und reisst auf, eine Welle laeuft ueber seine Ebene (ab Phase 2 zwei). */
    public void puls(ServerLevel l) {
        schlage("puls", 16);
        blickFest(marke("treffer"));
        Vec3 m = fuss();
        kreis(m, PULS_R, Telegraph.WEISS, marke("treffer"));
        bei("treffer", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.5f, 1.5f);
            l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2.5, getZ(), 40, 0.5, 0.5, 0.5, 0.4);
            beben(0.9, 30, 12);
            for (ServerPlayer p : imKreis(l, m, PULS_R)) {
                treffe(p, schaden() * 0.6f);
                Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.25f);
                stosse(p, m, 1.0, 0.4);
            }
            frostwelle(m);
            if (phase() >= 2) spaeter(13, () -> frostwelle(m));
        });
    }

    private static final double KRALLEN_WEIT = 6.5, KRALLEN_HALB = 65;

    /** Krallenhiebe: rechts, links, dann beide zugleich. Vor jedem Hieb zielt es neu und setzt ein Stueck nach. */
    public void krallen(ServerLevel l, ServerPlayer t) {
        schlage("krallen", 0);
        String[] hiebe = {"eins", "zwei", "drei"};
        for (int i = 0; i < 3; i++) {
            int nr = i, ab = i == 0 ? 0 : marke(hiebe[i - 1]) + 1, vor = marke(hiebe[i]) - ab;
            spaeter(ab, () -> {
                if (!t.isAlive()) return;
                wende(t.position());
                blickFest(vor + 6);
                float yaw = getYRot();
                Vec3 v = Vec3.directionFromRotation(0, yaw), von = fuss(), m = von;
                double weg = Mth.clamp(Math.hypot(t.getX() - getX(), t.getZ() - getZ()) - 3, 0, 4.5);
                for (double d = 0.5; d <= weg; d += 0.5) {
                    double y = Boden.unter(l, von.x + v.x * d, von.y + 1.2, von.z + v.z * d, 2);
                    if (Double.isNaN(y) || !frei(new Vec3(von.x + v.x * d, y, von.z + v.z * d))) break;
                    m = new Vec3(von.x + v.x * d, y, von.z + v.z * d);
                }
                Vec3 ziel = m;
                boolean schwer = nr == 2;
                zeichen(Art.KEGEL, schwer ? Telegraph.ROT : Telegraph.WEISS, ziel, KRALLEN_WEIT, KRALLEN_HALB, yaw, vor);
                platz = ziel;
                naechsterPlatz = Math.max(naechsterPlatz, jetzt + 60);
                fahre(ziel.add(0, SCHWEBE, 0), vor, WEICH, () -> {});
                spaeter(vor, () -> {
                    l.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 3f, schwer ? 0.5f : 0.7f);
                    l.sendParticles(ParticleTypes.SNOWFLAKE, ziel.x + v.x * 3, ziel.y + 1.2, ziel.z + v.z * 3, 24, 1.6, 0.5, 1.6, 0.1);
                    if (schwer) EffektEntity.truemmer(l, ziel.add(v.scale(3)), 8, 0.5, SCHERBEN);
                    for (ServerPlayer p : imKegel(l, ziel, KRALLEN_WEIT, KRALLEN_HALB, yaw)) {
                        treffe(p, schaden() * (schwer ? 0.8f : 0.55f));
                        Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.15f);
                        if (schwer) stosse(p, ziel, 0.8, 0.45);
                    }
                });
            });
        }
    }

    private static final int ZAPFEN_WARNUNG = 26, ZAPFEN_STECKT = 46;
    private static final double ZAPFEN_R = 2.2, ZAPFEN_SPRENGT = 3.6;

    /** Eiszapfen brechen aus dem Gewoelbe, bleiben stecken und zerspringen einen Herzschlag spaeter (violett). */
    public void zapfen(ServerLevel l) {
        schlage("zapfen", 20);
        bei("reisst", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.POINTED_DRIPSTONE_BREAK, SoundSource.HOSTILE, 5f, 0.5f);
            beben(0.9, 50, 16);
        });
        int los = Math.max(0, marke("reisst") - 10);
        for (int i = 0; i < 3; i++) {
            int nr = i;
            spaeter(los + i * 11, () -> {
                for (ServerPlayer p : lebende(l)) {
                    double w = random.nextDouble() * Math.PI * 2, r = nr == 0 ? 0 : 2 + random.nextDouble() * 3;
                    Vec3 q = p.position().add(Math.cos(w) * r, 0, Math.sin(w) * r);
                    double y = Boden.unter(l, q.x, p.getY() + 1.5, q.z, 14);
                    if (!Double.isNaN(y)) zapfen(l, new Vec3(q.x, y, q.z));
                }
            });
        }
    }

    private void zapfen(ServerLevel l, Vec3 m) {
        kreis(m, ZAPFEN_R, Telegraph.WEISS, ZAPFEN_WARNUNG);
        spaeter(ZAPFEN_WARNUNG - 9, () -> EffektEntity.speer(l, m.add(0, 15, 0), m.add(0, 0.6, 0), 9, 0, BLAUEIS, 1.5f));
        spaeter(ZAPFEN_WARNUNG, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.HOSTILE, 2.5f, 0.6f);
            EffektEntity.stachel(l, m, 0, ZAPFEN_STECKT, BLAUEIS, 2.8f);
            EffektEntity.truemmer(l, m, 3, 0.35, SCHERBEN);
            for (ServerPlayer p : imKreis(l, m, ZAPFEN_R)) {
                treffe(p, schaden() * 0.55f);
                Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.2f);
            }
            kreis(m, ZAPFEN_SPRENGT, Telegraph.VIOLETT, ZAPFEN_STECKT);
        });
        spaeter(ZAPFEN_WARNUNG + ZAPFEN_STECKT, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
            EffektEntity.truemmer(l, m.add(0, 1, 0), 8, 0.6, SCHERBEN);
            for (ServerPlayer p : imKreis(l, m, ZAPFEN_SPRENGT)) {
                treffe(p, schaden() * 0.45f);
                Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.2f);
                stosse(p, m, 0.5, 0.35);
            }
        });
    }

    private static final double KIEFER_LANG = 13, KIEFER_BREIT = 2.6;

    /** Eiskiefer: Links und rechts des Ziels wachsen zwei Zahnreihen aus dem Boden und schlagen zusammen, ab Phase 2 ueber Kreuz. */
    public void kiefer(ServerLevel l) {
        schlage("kiefer", 10);
        List<ServerPlayer> alle = new ArrayList<>(lebende(l));
        Collections.shuffle(alle, new Random(random.nextLong()));
        int treffer = marke("treffer");
        for (ServerPlayer t : alle.subList(0, Math.min(alle.size(), Skalierung.maxZiele(alle.size())))) {
            Vec3 m = Boden.auf(l, t.position());
            float yaw = random.nextInt(8) * 45f;
            Set<UUID> getroffen = new HashSet<>();
            for (float w : phase() >= 2 ? new float[]{yaw, yaw + 90} : new float[]{yaw}) kieferReihe(l, m, w, treffer, getroffen);
        }
        bei("treffer", () -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 4f, 0.5f));
    }

    private void kieferReihe(ServerLevel l, Vec3 m, float yaw, int treffer, Set<UUID> getroffen) {
        Vec3 v = Vec3.directionFromRotation(0, yaw), quer = new Vec3(-v.z, 0, v.x), ab = m.subtract(v.scale(KIEFER_LANG / 2));
        zeichen(Art.STREIFEN, Telegraph.ROT, ab, KIEFER_LANG, KIEFER_BREIT, yaw, treffer);
        for (double d = 0.6; d < KIEFER_LANG; d += 1.7) for (int s = -1; s <= 1; s++) {
            Vec3 q = ab.add(v.scale(d)).add(quer.scale(s * (KIEFER_BREIT + 0.3)));
            double y = Boden.unter(l, q.x, m.y + 1.6, q.z, 3);
            if (Double.isNaN(y)) continue;
            Vec3 ort = new Vec3(q.x, y, q.z);
            // Aussen stehen die Zaehne als Warnung, in der Mitte treffen sie sich
            EffektEntity.stachel(l, ort, s == 0 ? treffer : 8, s == 0 ? 22 : treffer - 8, s == 0 ? BLAUEIS : PACKEIS, s == 0 ? 3.2f : 2.1f);
        }
        spaeter(treffer, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
            EffektEntity.truemmer(l, m, 5, 0.4, SCHERBEN);
            for (ServerPlayer p : imStreifen(l, ab, KIEFER_LANG, KIEFER_BREIT, yaw)) {
                if (!getroffen.add(p.getUUID())) continue;
                treffe(p, schaden() * 0.9f);
                Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.35f);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), this);
            }
        });
    }

    private static final double KRANZ_R = 12, KRANZ_INNEN = 5;

    /** Splitterkranz: Erst fegen die Splitter aussen herum (sicher ist man dicht am Herzen), dann schlagen sie innen ein. */
    public void splitterkranz(ServerLevel l) {
        schlage("kranzhieb", 0);
        blickFest(marke("aus"));
        Vec3 m = fuss();
        int aussen = marke("aussen"), innen = marke("innen");
        zeichen(Art.RING, Telegraph.WEISS, m, KRANZ_R, KRANZ_INNEN, 0, aussen);
        zwischen("dreht", "innen", 2, n -> {
            double r = jetzt < marke("aussen") ? 4 : 8, w = n * 0.7;
            for (int i = 0; i < 4; i++) l.sendParticles(ParticleTypes.SNOWFLAKE, m.x + Math.cos(w + i * Math.PI / 2) * r, m.y + 1.5, m.z + Math.sin(w + i * Math.PI / 2) * r, 3, 0.3, 0.6, 0.3, 0.02);
            if (n % 10 == 0) l.playSound(null, m.x, m.y, m.z, SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 1f, 1.8f);
        });
        spaeter(aussen, () -> {
            kranzSchlag(l, m, 24, KRANZ_INNEN + 1, KRANZ_R);
            for (ServerPlayer p : imKreis(l, m, KRANZ_R)) if (Math.hypot(p.getX() - m.x, p.getZ() - m.z) > KRANZ_INNEN) kranzTreffer(p);
            kreis(m, KRANZ_INNEN, Telegraph.WEISS, innen - aussen);
        });
        spaeter(innen, () -> {
            kranzSchlag(l, m, 10, 1.5, KRANZ_INNEN);
            for (ServerPlayer p : imKreis(l, m, KRANZ_INNEN)) kranzTreffer(p);
        });
    }

    private void kranzTreffer(ServerPlayer p) {
        treffe(p, schaden() * 0.65f);
        Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.25f);
    }

    private void kranzSchlag(ServerLevel l, Vec3 m, int zahl, double innen, double aussen) {
        l.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 4f, 0.7f);
        beben(0.8, 30, 10);
        for (int i = 0; i < zahl; i++) {
            double w = Math.PI * 2 * i / zahl, r = innen + random.nextDouble() * (aussen - innen);
            Vec3 q = m.add(Math.cos(w) * r, 0, Math.sin(w) * r);
            double y = Boden.unter(l, q.x, m.y + 1.6, q.z, 3);
            if (!Double.isNaN(y)) EffektEntity.stachel(l, new Vec3(q.x, y, q.z), 0, 16, i % 2 == 0 ? BLAUEIS : PACKEIS, 1.2f + random.nextFloat());
        }
    }

    /** So nah muss man beim Grossen Frost an einem brennenden Becken stehen. */
    private static final double FROST_SICHER = 4.5;
    private static final int BLEIBEN = 3;

    /**
     * Grosser Frost (Phase 3): Das Herz steht still und zieht alle Waerme an sich. Die Becken lodern noch einmal auf, dann erlischt eins
     * nach dem anderen; nur die gruen umrandeten halten stand. Wer am Ende an keinem brennenden Becken steht, erfriert beinahe.
     * Ein erloschenes Becken neu zu entzuenden hilft genauso. Danach ist das Herz erschoepft.
     */
    public void grosserFrost(ServerLevel l) {
        WinterherzArena a = arena();
        if (a == null || a.becken().isEmpty()) {
            puls(l);
            return;
        }
        schlage("frost", 0);
        int treffer = marke("treffer"), still = marke("still");
        herzstillstand = true;
        spaeterFest(treffer + 4, () -> herzstillstand = false);
        naechstesErloeschen = Math.max(naechstesErloeschen, jetzt + treffer + 60);
        naechsteBoe = Math.max(naechsteBoe, jetzt + treffer + 40);
        naechsteSplitterRunde = Math.max(naechsteSplitterRunde, jetzt + treffer + 100);
        List<BlockPos> bleiben = haltbar(a.becken(), lebende(l)), rest = new ArrayList<>(a.becken());
        rest.removeAll(bleiben);
        Collections.shuffle(rest, new Random(random.nextLong()));
        for (BlockPos b : a.becken()) WinterherzArena.entzuenden(l, b);
        for (int i = 0; i < rest.size(); i++) {
            BlockPos b = rest.get(i);
            spaeterFest(still + i * (treffer - still) / 2 / Math.max(1, rest.size()), () -> WinterherzArena.loeschen(l, b));
        }
        for (BlockPos b : bleiben) zeichen(Art.RING, Telegraph.GRUEN, Vec3.atBottomCenterOf(b), FROST_SICHER, FROST_SICHER - 0.6, 0, treffer);
        for (ServerPlayer p : lebende(l)) p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2f, 0.4f);
        gefahrUeberall(l, treffer);
        zwischen("still", "treffer", 2, n -> {
            // Die Waerme stroemt zu ihm
            Vec3 k = position().add(0, 3, 0);
            for (ServerPlayer p : lebende(l)) {
                Vec3 weg = k.subtract(p.position()).normalize();
                l.sendParticles(p, ParticleTypes.SNOWFLAKE, true, p.getX() + random.nextDouble() * 6 - 3, p.getY() + random.nextDouble() * 2.5, p.getZ() + random.nextDouble() * 6 - 3, 0, weg.x, weg.y, weg.z, 0.5);
            }
            if (n % 20 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_AMBIENT, SoundSource.HOSTILE, 6f, 0.3f);
        });
        bei("treffer", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 8f, 0.5f);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 8f, 0.4f);
            l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 3, getZ(), 80, 1, 1, 1, 0.9);
            EffektEntity.truemmer(l, position().add(0, 3, 0), 20, 0.9, SCHERBEN);
            beben(2.0, 90, 40);
            for (ServerPlayer p : lebende(l)) {
                if (a.becken().stream().anyMatch(b -> WinterherzArena.brennt(l, b) && p.position().distanceTo(Vec3.atBottomCenterOf(b)) <= FROST_SICHER + 0.3) || !gewarnt(p)) continue;
                treffe(p, schaden() * 1.2f);
                Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 1f);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3), this);
                EffektEntity.stachel(l, Boden.auf(l, p.position()), 0, 30, BLAUEIS, 2.4f);
            }
        });
        bei("frei", this::verwundbarMachen);
    }

    /** Die Becken, die den Grossen Frost ueberstehen: fuer jeden Spieler das naechste (Hoehe zaehlt mehr), hoechstens so viele wie noetig. */
    private static List<BlockPos> haltbar(List<BlockPos> alle, List<ServerPlayer> spieler) {
        List<BlockPos> out = new ArrayList<>();
        for (ServerPlayer p : spieler) {
            BlockPos b = alle.stream().min(Comparator.comparingDouble(q -> Math.hypot(q.getX() + 0.5 - p.getX(), q.getZ() + 0.5 - p.getZ()) + 2.5 * Math.abs(q.getY() - p.getY()))).orElseThrow();
            if (out.size() < BLEIBEN && !out.contains(b)) out.add(b);
        }
        return out;
    }

    // ------------------------------------------------------------------ Aufgaben (Abschnitt 17.1)

    /** So lange ist die Frostlanze unterwegs. */
    private static final int LANZE_FLUG = 5;

    /**
     * 2 Frostlanze (Blocken + Fernkampf), 3 Frostfesseln (Buffen + Debuffen + Nahkampf), 4 Eissturm (Blocken + Buffen +
     * Fernkampf + Nahkampf), 5 Herzstillstand (alle fuenf, zuletzt der Kern).
     */
    @Override
    protected List<Aufgabe> koopFolge(int stufe) {
        return switch (stufe) {
            case 2 -> List.of(Aufgabe.BLOCKEN, Aufgabe.FERNKAMPF);
            case 3 -> List.of(Aufgabe.BUFFEN, Aufgabe.DEBUFFEN, Aufgabe.NAHKAMPF);
            case 4 -> List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
            default -> List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN, Aufgabe.DEBUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF);
        };
    }

    @Override
    protected void koopBeginnt(ServerLevel l, int stufe) {
        if (stufe < 5) return;
        // Herzstillstand: der Herzschlag setzt aus, bis der Angriff vorbei ist
        herzstillstand = true;
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 4f, 0.4f);
        long ende = 0;
        for (AufgabeFenster f : kampf.alleFenster()) ende = Math.max(ende, f.ende);
        long dauer = Math.max(40, ende - kampf.now());
        spaeterFest((int) dauer + 10, () -> herzstillstand = false);
    }

    @Override
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {
        if (f.aufgabe != Aufgabe.BLOCKEN) return;
        ServerPlayer t = ziel(l, f);
        if (t == null) return;
        // Die Lanze verlaesst die Krallen so, dass sie mit dem Fensterende ankommt
        long los = f.ende - 1 - LANZE_FLUG;
        if (now == Math.max(f.start + 1, los - vorlauf("lanze", "los"))) {
            blickZiel(t);
            aktion("lanze");
        }
        if (now == los) {
            Vec3 von = ort(takt().clip("lanze").orte().get("los"));
            EffektEntity.speer(l, von, t.getEyePosition().add(t.getDeltaMovement().multiply(3, 0, 3)).add(0, -0.4, 0), LANZE_FLUG, 0.2, BLAUEIS, 1.4f);
            l.playSound(null, von.x, von.y, von.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 4f, 0.6f);
        }
        if (now != f.ende - 1) return;
        l.sendParticles(ParticleTypes.SNOWFLAKE, t.getX(), t.getY() + 1, t.getZ(), 20, 0.3, 0.6, 0.3, 0.1);
        ServerPlayer getroffen = lanze(l, f, 1.2f);
        if (getroffen != null) {
            Debuffs.add(getroffen, DebuffType.UNTERKUEHLUNG, 1f);
            getroffen.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), this);
        }
    }

    @Override
    protected Grossangriff.Stoff stoff() {
        return new Grossangriff.Stoff(BLAUEIS, SCHERBEN, PACKEIS, ParticleTypes.SNOWFLAKE, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundEvents.PLAYER_HURT_FREEZE, SoundEvents.GLASS_BREAK);
    }

    @Override
    protected Grossangriff.Bild grossangriff(ServerLevel l, AufgabeFenster f) {
        return switch (f.aufgabe) {
            // Ein Eiskomet ueber den Rippen, Eisstacheln durch die Adern, ein Zapfen ueber dem Gefangenen
            case FERNKAMPF -> ladungAnMir(7.2, 0.4, 1.8, "schleudern", "los", 7);
            case NAHKAMPF -> new Grossangriff.Bild(null, null, 0, null, "puls", "treffer", 0);
            case BUFFEN -> new Grossangriff.Bild(ziel(l, f), new Vec3(0, 3.8, 0), 1.2f, null, "puls", "treffer", 4);
            default -> super.grossangriff(l, f);
        };
    }

    @Override
    protected void start(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 2f, 0.6f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) {
                    t.addEffect(new MobEffectInstance(ModRegistry.EINGEFROREN, (int) (f.ende - f.start) + 20, 0), this);
                    l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.HOSTILE, 2f, 0.8f);
                }
            }
            case FERNKAMPF -> {
                // Die Schale klappt auf, der Kern strahlt
                flag(LEUCHTET, true);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3f, 1.4f);
            }
            case NAHKAMPF -> wurzeln(l);
            case DEBUFFEN -> {
                panzerAn(f);
                if (f.stufe == 1 || aktionName().isEmpty()) aktion("panzer");
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_PLACE, SoundSource.HOSTILE, 3f, 0.5f);
            }
        }
    }

    /** Die Adern bohren sich rund um das Herz in den Boden. */
    private void wurzeln(ServerLevel l) {
        flag(WURZELT, true);
        Vec3 m = Boden.auf(l, platz == null ? fuss() : platz);
        List<WinterherzTeil> alle = teile(l, adern);
        for (int i = 0; i < alle.size(); i++) {
            double w = Math.PI * 2 * i / alle.size() + 0.5;
            Vec3 ort = m;
            for (double r : new double[]{2.6, 1.7, 0.9}) {
                double x = m.x + Math.cos(w) * r, z = m.z + Math.sin(w) * r, y = Boden.unter(l, x, m.y + 1.2, z, 2);
                if (Double.isNaN(y)) continue;
                ort = new Vec3(x, y, z);
                break;
            }
            WinterherzTeil a = alle.get(i);
            a.moveTo(ort.x, ort.y, ort.z, 0f, 0f);
            a.bewege(ort, 1);
            a.setLeuchtet(true);
            EffektEntity.truemmer(l, ort, 3, 0.3, SCHERBEN);
        }
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.POINTED_DRIPSTONE_FALL, SoundSource.HOSTILE, 3f, 0.6f);
    }

    @Override
    protected List<? extends Entity> nahkampfOrte(ServerLevel l, AufgabeFenster f) {
        return teile(l, adern);
    }

    @Override
    protected void telegraph(ServerLevel l, AufgabeFenster f, long now) {
        switch (f.aufgabe) {
            case BLOCKEN -> {}
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                l.sendParticles(ParticleTypes.SNOWFLAKE, t.getX(), t.getY() + t.getBbHeight() + 0.6, t.getZ(), 3, 0.2, 0.1, 0.2, 0.01);
            }
            case FERNKAMPF -> {
                Vec3 k = ort(new Vec3(0, 2.8, -0.9));
                l.sendParticles(ParticleTypes.END_ROD, k.x, k.y, k.z, 6, 0.5, 0.7, 0.5, 0.03);
                if (jetzt % 8 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 3f, 2f);
            }
            case NAHKAMPF -> {
                if (jetzt % 12 == 0) for (WinterherzTeil a : teile(l, adern)) zeichen(Art.RING, Telegraph.GRUEN, a.position(), 1.6, 1.1, 0, 12);
            }
            case DEBUFFEN -> l.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + getBbHeight() / 2, getZ(), 6, 1.8, 2.2, 1.8, 0.01);
        }
    }

    @Override
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2f, 0.8f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) effektWeg(t, ModRegistry.EINGEFROREN);
            }
            case DEBUFFEN -> {
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 3f, 0.8f);
                EffektEntity.truemmer(l, position().add(0, 3, 0), 14, 0.5, SCHNEE, PACKEIS);
            }
            case NAHKAMPF -> {
                for (WinterherzTeil a : teile(l, adern)) EffektEntity.truemmer(l, a.position().add(0, 1, 0), 5, 0.4, SCHERBEN);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3f, 0.8f);
            }
            default -> {}
        }
    }

    /** Misserfolg: Gruppenschaden und Unterkuehlung, nie ein sofortiger Tod (Schaden stoppt bei debuffMinLeben). */
    @Override
    protected void misserfolg(AufgabeFenster f) {
        ServerLevel l = (ServerLevel) level();
        float dmg = schaden() * 0.5f;
        switch (f.aufgabe) {
            case BLOCKEN -> {
                ServerPlayer t = ziel(l, f);
                mitreissen(l, t, dmg);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) {
                    effektWeg(t, ModRegistry.EINGEFROREN);
                    treffeSicher(t, dmg * 1.5f);
                    Debuffs.add(t, DebuffType.UNTERKUEHLUNG, 1f);
                }
            }
            default -> {
                for (ServerPlayer p : lebende(l)) {
                    treffeSicher(p, dmg);
                    Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 0.5f);
                }
            }
        }
        aufraeumen(l, f);
    }

    @Override
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {
        if (f.aufgabe != Aufgabe.NAHKAMPF) return;
        flag(WURZELT, false);
        for (WinterherzTeil a : teile(l, adern)) a.setLeuchtet(false);
    }

    // ------------------------------------------------------------------ Was zaehlt (KataklysmusBoss)

    @Override
    public boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        if (a == Aufgabe.FERNKAMPF) return getroffen == this;
        return getroffen instanceof WinterherzTeil t && t.art() == WinterherzTeil.Art.ADER && t.leuchtet();
    }

    /** Der Eispanzer schmilzt nur durch Feuer-Treffer, Effekte zaehlen nicht. */
    @Override
    public boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        return false;
    }

    @Override
    public boolean zaehltDebuffTreffer(DamageSource s) {
        return feuer(s);
    }

    @Override
    public boolean zaehltHeilung() {
        return false;
    }

    /** Waerme fuer Eingefrorene: Feuerresistenz-Trank (warme Mahlzeit zaehlt ueber EwigerWinter). */
    @Override
    public boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(MobEffects.FIRE_RESISTANCE);
    }

    @Override
    public boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(ModRegistry.EINGEFROREN);
    }

    // ------------------------------------------------------------------ Rest

    /** Es stuerzt aus der Luft und zerbricht am Boden. */
    @Override
    protected void stirbt(ServerLevel l) {
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 6f, 0.4f);
        l.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 2, getZ(), 120, 3, 3, 3, 0.3);
        Vec3 unten = fuss();
        fahre(unten, abschnittMarke("boden"), STUERZEND, () -> {
            l.playSound(null, unten.x, unten.y, unten.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.6f);
            EffektEntity.truemmer(l, unten, 20, 0.6, SCHERBEN);
            beben(1.3, 60, 20);
        });
    }

    public long herzschlaege() {
        return schlagZaehler;
    }

    private static final RawAnimation SCHLAEGT = RawAnimation.begin().thenPlayAndHold("animation.winterherz.schlag");
    private static final RawAnimation KRANZ = RawAnimation.begin().thenLoop("animation.winterherz.kranz");
    /** Nur Client: der letzte gezeigte Herzschlag. */
    private int gezeigt;

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(koerperRegler());
        controllers.add(new AnimationController<>(this, "schlag", 0, s -> {
            int n = entityData.get(SCHLAG);
            if (n != gezeigt) s.getController().forceAnimationReset();
            gezeigt = n;
            return s.setAndContinue(SCHLAEGT);
        }));
        controllers.add(new AnimationController<>(this, "kranz", 0, s -> s.setAndContinue(KRANZ)));
    }

    @Override
    protected ParticleOptions abschnittPartikel() {
        return ParticleTypes.SNOWFLAKE;
    }
}
