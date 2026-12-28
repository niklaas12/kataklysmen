package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.net.AufgabeAnzeige;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import java.util.function.IntConsumer;

/**
 * Gemeinsames Geruest der Kataklysmus-Bosse (Abschnitt 16 und 17): Abschnitte des Kampfes (Auftritt, Kampf,
 * Phasenwechsel, Sterben), Phasen nach Lebensanteil, Angriffsauswahl (Basisangriffe, Auspraegungen einzeln,
 * Koop-Angriffe ab Stufe 2), Fuehrung der Aufgaben-Fenster, Bossleisten (Leben und Schutzwert), Schulen (resistent,
 * schwach), Lebensfaktor aus N, Verwundbarkeit nach einer erfuellten Aufgabe und das Aufraeumen der Teil-Entities.
 * Die Bosse liefern Bewegung, Basisangriffe, die Auspraegungen der Aufgaben und ihre Koop-Reihenfolgen.
 */
public abstract class AufgabenBoss extends Monster implements GeoEntity, KataklysmusBoss {
    /** Abschnitte eines Bosskampfs. Nur im KAMPF ist der Boss angreifbar und greift selbst an. */
    public enum Ablauf { AUFTRITT, KAMPF, WECHSEL, STERBEN }

    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(AufgabenBoss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAGS = SynchedEntityData.defineId(AufgabenBoss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ABLAUF = SynchedEntityData.defineId(AufgabenBoss.class, EntityDataSerializers.INT);
    /** Laufende Animation: name#nummer#tempo in Prozent, leer = Grundhaltung. */
    private static final EntityDataAccessor<String> AKTION = SynchedEntityData.defineId(AufgabenBoss.class, EntityDataSerializers.STRING);
    /** So viele Ticks gleitet der Koerper aus der letzten Haltung in eine neue Animation. */
    public static final int UEBERGANG = 4;
    /** FLAGS: Schwachpunkt leuchtet (Fernkampf), Panzer steht (Debuffen), verwundbar. Hoehere Bits je Boss. */
    public static final int LEUCHTET = 1, PANZER = 2, VERWUNDBAR = 4;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    protected final ServerBossEvent leiste;
    protected final ServerBossEvent panzerLeiste;

    @Nullable protected BossFight kampf;
    /** Teil-Entities (Arme, Saeulen ...), enden mit dem Boss. */
    protected final List<UUID> teile = new ArrayList<>();
    private final Map<AufgabeFenster, Boolean> gestartet = new IdentityHashMap<>();
    /** Was die Spieler zuletzt ueber eine laufende Aufgabe erfahren haben. */
    private final Map<AufgabeFenster, AufgabeAnzeige> anzeigen = new IdentityHashMap<>();
    private int anzeigeNr;
    /** Fuer GameTests: alles, was an die Anzeige ging (nur mit {@link #angriffeAus} oder Protokoll). */
    public final List<AufgabeAnzeige> anzeigeProtokoll = new ArrayList<>();
    protected final List<Geplant> geplant = new ArrayList<>();
    @Nullable protected Angriff laufend;
    private String letzterAngriff = "";
    /** Die wievielte Wahl das war, je Angriff: Was lange nicht kam, wird wahrscheinlicher. */
    private final Map<String, Integer> gewaehlt = new HashMap<>();
    private int wahlen, letzterKoop;
    /** Zuletzt mit einem Angriff den Ort gewechselt ({@link #wandert}). */
    private long gewandert;
    /** pauseBis: bis dahin keine eigenen Angriffe (Auftritt, Phasenwechsel), auch nicht aus den Zeitplaenen der Bosse. */
    protected long jetzt, pauseBis, naechsteAuswahl, verwundbarBis;
    /** So viel haelt der Panzer noch aus, der nach einer verfehlten Aufgabe ausgehaertet ist (1 = ganz, 0 = keiner da). */
    private double hart;
    private long abschnittBis, abpraller;
    @Nullable protected AufgabeFenster panzerFenster;
    private double lebenFaktor = 1.0;
    /** Weltstufe des Kampfes (0 Haven bis 4 Pinnacle). */
    private int stufe;
    /** Der naechste Treffer kommt aus einer Regel des Kampfes und darf mehr als {@code trefferHoechstAnteil} nehmen. */
    private boolean ohneGrenze;
    /** Trefferpause je Angreifer ({@link #mitEigenerPause}) und das Ende der Pause im gemeinsamen Vanilla-Feld. */
    private final Map<UUID, Trefferpause> pausen = new HashMap<>();
    private int pauseEnde;

    private record Trefferpause(int ende, float staerke) {}

    /** So viel Leben darf der Boss gerade verlieren ({@link Skalierung#kampfMindestSek}); fuellt sich jeden Tick, -1 = noch voll. */
    private double vorrat = -1;
    /** Mehr als dieser Anteil am Leben sammelt sich nicht an. */
    private static final double VORRAT = 0.04;
    /** Wo ein Spieler gerade steht und seit wann, {@link #stehenbleiben}. */
    private record Standort(Vec3 ort, long seit) {}
    private final Map<UUID, Standort> standorte = new HashMap<>();
    private static final double STEHEN_RADIUS = 2.2;
    private static final int STEHEN_WARNUNG = 24, WUNDE_TICKS = 80;
    /** So oft hat ihn der Einschlag schon hintereinander getroffen; einmal ausgewichen, faengt es von vorn an. */
    private final Map<UUID, Integer> stehenGetroffen = new HashMap<>();
    /** Verwundete Spieler: bis wann und wie viel Heilung gerade noch durchgeht. */
    private static final class Wunde {
        long bis;
        double frei;
    }
    /** Schutzherzen seit dem ersten Treffer: so viele sind uebrig, bis dahin kommt keins dazu, so viele duerfen gerade nachwachsen. */
    private static final class Schutz {
        long sperreBis;
        float da;
        double frei;
    }
    private final Map<UUID, Schutz> schutz = new HashMap<>();
    private final Map<UUID, Wunde> wunden = new HashMap<>();
    public static final ResourceKey<DamageType> BEDRAENGT = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Kataklysmen.MODID, "bedraengt"));
    /** Der Rest auf {@link Skalierung#mindestTreffer}. */
    /** Schaden eines Bodens unter Spannung: ein fester Anteil am Leben, nichts schuetzt davor ausser wegzugehen. */
    public static final ResourceKey<DamageType> SPANNUNG = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Kataklysmen.MODID, "spannung"));
    public static final ResourceKey<DamageType> ZERMALMT = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Kataklysmen.MODID, "zermalmt"));
    private static final ResourceLocation PROZENT_SCHADEN = ResourceLocation.fromNamespaceAndPath("apothic_attributes", "current_hp_damage");

    /** Nur fuer GameTests: keine eigene Angriffsauswahl, die Tests starten Auspraegungen selbst. */
    public boolean angriffeAus;
    /** Fuer Tests: {@link #stehenbleiben} auch ohne Angriffe. */
    public boolean stehenTesten;
    /**
     * Nur fuer GameTests: Der Boss bleibt stehen. Die Testumgebung haelt nur die Chunks der Teststruktur geladen,
     * ein Boss auf seiner Bahn wuerde sie verlassen und dort nicht mehr ticken.
     */
    public boolean ortsfest;
    /** Nur fuer GameTests: kein Auftritt und kein unangreifbarer Phasenwechsel, der Boss ist sofort im Kampf. */
    public boolean abschnitteAus;

    /** @param verfaellt gehoert zu einem Angriff und entfaellt, wenn der Boss die Phase wechselt */
    protected record Geplant(long tick, Runnable aktion, boolean verfaellt, String ursache) {}

    /** Was gerade geschieht, fuer den Kampfbericht. Geplante Schritte, Wellen und Bahnen behalten die Ursache, unter der sie begannen. */
    private String ursache = "";

    /** Name des Angriffs (oder der Regel), dem ein Treffer in diesem Augenblick gehoert. */
    String ursache() {
        return !ursache.isEmpty() ? ursache : laufend != null ? laufend.name() : "sonst";
    }

    protected void unter(String name, Runnable r) {
        String vorher = ursache;
        ursache = name;
        try {
            r.run();
        } finally {
            ursache = vorher;
        }
    }

    @Nullable private Takt.Clip clip;
    private long clipBis;
    private float clipTempo = 1f;
    private int clipNr;
    /** Nur Client: die zuletzt gelesene Aktion. */
    private String aktionRoh = "", aktionName = "";
    private float aktionTempo = 1f;
    private boolean aktionNeu;

    /** Eine feste Bahn (Sprung, Sturz, Auftauchen); solange sie laeuft, ruht {@link #bewegen}. */
    private record Bahn(Vec3 von, Vec3 nach, double bogen, DoubleUnaryOperator verlauf, long ab, long bis, Runnable danach, String ursache) {}
    @Nullable private Bahn bahn;
    /** Verlauf einer Bahn: gleichmaessig, abbremsend (Aufstieg), beschleunigend (Sturz), weich an beiden Enden. */
    protected static final DoubleUnaryOperator GLEICH = t -> t, BREMSEND = t -> 1 - (1 - t) * (1 - t), STUERZEND = t -> t * t, WEICH = t -> t * t * (3 - 2 * t);

    /** Ein Ring laeuft ueber den Boden seiner Ebene. Wer springt oder hoeher steht, dem tut er nichts. */
    private static final class Welle {
        final Vec3 mitte;
        final double tempo, weit;
        final Consumer<ServerPlayer> treffer;
        final Set<UUID> getroffen = new HashSet<>();
        final String ursache;
        double radius = 1;

        Welle(Vec3 mitte, double tempo, double weit, Consumer<ServerPlayer> treffer, String ursache) {
            this.ursache = ursache;
            this.mitte = mitte;
            this.tempo = tempo;
            this.weit = weit;
            this.treffer = treffer;
        }
    }
    private final List<Welle> wellen = new ArrayList<>();
    private Vec3 schwung = Vec3.ZERO;
    private long blickFestBis;
    @Nullable private UUID blickZiel;
    private final Map<String, Long> gesperrtBis = new HashMap<>();
    /** Nur fuer GameTests: Bodenzeichen auch im freien Kampf aufschreiben. */
    public boolean protokoll;
    /** Nur fuer GameTests: alle Bodenzeichen dieses Kampfes mit ihrem Zeitpunkt. */
    public final List<Map.Entry<Long, KampfEffekt>> zeichenProtokoll = new ArrayList<>();

    /** Ein laufender Angriff: fertig, wenn seine Zeit um ist und alle seine Fenster beendet sind. */
    protected record Angriff(String name, List<AufgabeFenster> fenster, long ende) {
        boolean fertig(long jetzt) {
            if (jetzt < ende) return false;
            for (AufgabeFenster f : fenster) if (!f.beendet()) return false;
            return true;
        }
    }

    /** Auswahlliste fuer {@link #angriffe}: Name, Gewicht, Abklingzeit, Aktion. */
    protected final class Optionen {
        final List<String> namen = new ArrayList<>();
        final List<Double> gewicht = new ArrayList<>();
        final List<Integer> pause = new ArrayList<>();
        final List<Runnable> aktion = new ArrayList<>();
        /** Gegen wen: ein zufaelliger lebender Spieler, der Boss wendet sich ihm zu. */
        public ServerPlayer ziel;

        public void add(String name, double w, Runnable r) {
            add(name, w, 0, r);
        }

        /** Ein Angriff aus {@link #angriffsNamen}. @param sekunden so lange kommt er danach nicht wieder */
        public void add(String name, double w, int sekunden) {
            ServerPlayer t = ziel;
            add(name, w, sekunden, () -> starteAngriff((ServerLevel) level(), name, t));
        }

        /** @param sekunden so lange kommt der Angriff danach nicht wieder */
        public void add(String name, double w, int sekunden, Runnable r) {
            if (w <= 0 || gesperrtBis.getOrDefault(name, 0L) > jetzt) return;
            namen.add(name);
            double lange = Math.min(3, 0.25 * (wahlen + 1 - gewaehlt.getOrDefault(name, wahlen - 5)));
            gewicht.add(w * lange * (wandert().contains(name) ? Math.min(5, 1 + (jetzt - gewandert) / 150.0) : 1));
            pause.add(sekunden * 20);
            aktion.add(r);
        }
    }

    protected AufgabenBoss(EntityType<? extends AufgabenBoss> type, Level level, Component name, BossEvent.BossBarColor farbe, Component panzerName) {
        super(type, level);
        xpReward = 0;
        leiste = new ServerBossEvent(name, farbe, BossEvent.BossBarOverlay.PROGRESS);
        panzerLeiste = new ServerBossEvent(panzerName, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
        panzerLeiste.setVisible(false);
    }

    // ------------------------------------------------------------------ je Boss

    /** Name der Figur aus gen/figur.py (Modell, Animationen, Zeiten). */
    protected abstract String figur();

    /** Leben, Schaden und Ruestung aus der Config, vor Teilnehmern und Weltstufe. */
    protected abstract KataklysmenConfig.BossWerte werte();

    protected abstract double phase2Ab();

    protected abstract double phase3Ab();

    /** Koop-Angriff der Stufe k (2..5): Reihenfolge der Aufgaben. */
    protected abstract List<Aufgabe> koopFolge(int stufe);

    /** Basisangriffe der Phase in die Auswahl legen. */
    protected abstract void angriffe(ServerLevel l, int phase, Optionen o);

    /** Die eigenen Angriffe des Bosses, jeder laesst sich mit {@link #starteAngriff} einzeln beginnen (Tests, Vorschau). */
    public List<String> angriffsNamen() {
        return List.of();
    }

    public void starteAngriff(ServerLevel l, String name, ServerPlayer ziel) {
        throw new IllegalArgumentException(name);
    }

    /** Liegt von einem Angriff noch etwas Gefaehrliches am Boden (Feuerstelle, Wolke)? Fuer GameTests. */
    public boolean nachwirkung() {
        return false;
    }

    protected abstract void bewegen(ServerLevel l);

    /** Auspraegung einer Aufgabe beginnt (das Fenster wird offen). */
    protected abstract void start(ServerLevel l, AufgabeFenster f);

    /** Telegraph eines offenen Fensters, alle 4 Ticks. */
    protected abstract void telegraph(ServerLevel l, AufgabeFenster f, long now);

    /** Misserfolg einer Aufgabe: Gruppenschaden und Debuff-Stufen, nie ein sofortiger Tod. */
    protected abstract void misserfolg(AufgabeFenster f);

    /** Schaden der Schule des Bosses (resistent). */
    protected abstract boolean resistent(DamageSource s);

    /** Schaden der Schule, gegen die der Boss schwach ist. */
    protected abstract boolean schwach(DamageSource s);

    /** Iron's-Schule des Bosses fuer {@link #schulSchaden} (z. B. "lightning", "ice"). */
    protected abstract String schule();

    /** Partikel des Bosses fuer Auftritt, Phasenwechsel und Tod. */
    protected abstract ParticleOptions abschnittPartikel();

    // ------------------------------------------------------------------ Hooks mit Vorgabe

    /** Animation, wenn nichts anderes laeuft (auf dem Client gefragt). */
    protected String grundhaltung() {
        return "ruhe";
    }

    /** Animation eines Abschnitts. Beim Phasenwechsel ist {@link #phase} schon die neue. */
    protected String abschnittClip(Ablauf a) {
        return a.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Zeigt das Modell diesen Knochen gerade (z. B. die Waffe, solange sie im Boden steckt)? Nur Client. */
    @Override
    public boolean zeigt(String knochen) {
        return true;
    }

    /** Haengt er kopfueber? Dann schaut der Kopf im Modell andersherum. Nur Client. */
    public boolean kopfueber() {
        return false;
    }

    /** So hoch ueber den Fuessen sind die Augen. */
    protected double augen() {
        return getBbHeight() * 0.85;
    }

    /** Steckt er gerade im Boden oder in einem Schatten? Dann ist nichts von ihm zu sehen, auch kein Schattenfleck. Nur Client. */
    public boolean verborgen() {
        return false;
    }

    /** So weit reicht das Modell ueber die Trefferflaeche hinaus (Bloecke), sonst verschwindet es am Bildrand. Nur Client. */
    public double sichtWeite() {
        return 5;
    }

    /** Tempo der Angriffe: Spaeter holt der Boss schneller aus. Schaden und Bild bleiben dabei zusammen. */
    protected float tempo() {
        return phase() == 1 ? 1f : phase() == 2 ? 1.1f : 1.22f;
    }

    /** Tempo der Grundhaltung: Wer schneller geht, bewegt auch die Beine schneller. Auf dem Client gefragt. */
    protected float grundTempo() {
        return 1f;
    }

    /** Hoechstens so viele Grad dreht sich der Koerper je Tick. */
    protected float drehTempo() {
        return 8f;
    }

    /** Jeden Tick fuer jedes offene Fenster (z. B. Lanze kurz vor Ende, Kontakt mit einem Blitzableiter). */
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {}

    /** Teil-Entities fuehren (jeden Tick). */
    protected void teileFuehren(ServerLevel l) {}

    /** Einmal pro Sekunde, nach den Bossleisten. */
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {}

    protected void phaseGewechselt(ServerLevel l, int neu) {}

    /** Erfolg einer Aufgabe, nach der Vorgabe (Fernkampf, Nahkampf, Debuffen machen verwundbar). */
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {}

    /** Zustand einer Auspraegung aufheben (nach Erfolg und Misserfolg). */
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {}

    /** Das Sterben beginnt: Wer schwebt, stuerzt jetzt ab ({@link #fahre}). */
    protected void stirbt(ServerLevel l) {}

    /** Weitere Schadensfaktoren des Bosses (z. B. Eishuelle mit Saeulen). */
    protected float schadenFaktor(DamageSource s) {
        return 1f;
    }

    /** So schnell darf sein Leben hoechstens sinken, als Vielfaches der Vorgabe {@code stufeKampfMindestSek}. */
    protected double vorratFaktor() {
        return 1;
    }

    /** Faktor auf den Schaden, den ein Treffer mindestens macht. */
    protected double mindestFaktor() {
        return 1;
    }

    /** Darf die Angriffsauswahl gerade laufen (z. B. nur auf einen Herzschlag)? */
    protected boolean auswahlErlaubt() {
        return true;
    }

    /** Ein Angriff, der jetzt vor allem anderen kommen muss, auch wenn er noch gesperrt ist; {@code null} = freie Auswahl. */
    @Nullable
    protected String muss() {
        return null;
    }

    /** Fuer GameTests: Was haelt ihn gerade davon ab, anzugreifen? */
    public String lage() {
        return ablauf() != Ablauf.KAMPF ? ablauf().name() : jetzt < pauseBis ? "pause" : laufend != null ? "laufend" : jetzt < naechsteAuswahl ? "warten" : !auswahlErlaubt() ? "nicht bereit" : "keine Wahl";
    }

    /** Angriffe, mit denen er Ort und Ebene wechselt: Je laenger der letzte her ist, desto eher kommt der naechste. */
    protected Set<String> wandert() {
        return Set.of();
    }

    protected double koopGewicht(int phase) {
        return phase == 1 ? 1.0 : phase == 2 ? 1.5 : 2.0;
    }

    protected double einzelGewicht(int phase) {
        return 0.8;
    }

    // ------------------------------------------------------------------ Zustand

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(PHASE, 1);
        b.define(FLAGS, 0);
        b.define(ABLAUF, Ablauf.AUFTRITT.ordinal());
        b.define(AKTION, "");
    }

    public Ablauf ablauf() {
        return Ablauf.values()[Mth.clamp(entityData.get(ABLAUF), 0, Ablauf.values().length - 1)];
    }

    /** Beginnt einen Abschnitt; {@code ticks} ist seine Dauer (im KAMPF ohne Bedeutung). */
    private void beginne(Ablauf a, long ticks) {
        entityData.set(ABLAUF, a.ordinal());
        abschnittBis = jetzt + ticks;
        if (a == Ablauf.KAMPF || ticks <= 0) return;
        String name = abschnittClip(a);
        // Die Animation dauert genau so lange wie der Abschnitt; der Auftritt beginnt ohne Uebergang
        aktion(name, (takt().clip(name).dauer() + (a == Ablauf.AUFTRITT ? 0 : UEBERGANG)) / (float) ticks);
    }

    /** Kann der Boss gerade getroffen werden und selbst angreifen? Nicht im Auftritt, im Phasenwechsel und im Sterben. */
    public boolean angreifbar() {
        return ablauf() == Ablauf.KAMPF || abschnitteAus && ablauf() != Ablauf.STERBEN;
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    public int flags() {
        return entityData.get(FLAGS);
    }

    protected void flag(int f, boolean an) {
        int v = flags();
        entityData.set(FLAGS, an ? v | f : v & ~f);
    }

    public boolean hat(int f) {
        return (flags() & f) != 0;
    }

    @Override
    @Nullable
    public BossFight kampf() {
        return kampf;
    }

    private final Diener diener = new Diener(this);

    /** Die Wesen, die ihm beistehen. */
    public Diener diener() {
        return diener;
    }

    int stufe() {
        return stufe;
    }

    /** Ordnet den Boss seinem Kampf zu und beginnt den Auftritt. Bis zu dessen Ende greift er nicht an. */
    public void setKampf(BossFight f) {
        kampf = f;
        beginne(Ablauf.AUFTRITT, Math.round(KataklysmenConfig.AUFTRITT_SEK.get() * 20));
        pauseBis = abschnittBis;
    }

    @Override
    public double lebenFaktor() {
        return lebenFaktor;
    }

    @Override
    public void skaliere(int n, int stufe) {
        this.stufe = stufe;
        KataklysmenConfig.BossWerte w = werte();
        double leben = w.leben().get() * Skalierung.lebenFaktor(n) * Skalierung.stufeLeben(stufe),
                grenze = Attributes.MAX_HEALTH.value() instanceof RangedAttribute r ? r.getMaxValue() : 1024.0;
        float anteil = getHealth() / getMaxHealth();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(grenze, leben));
        lebenFaktor = leben / Math.min(grenze, leben);
        setHealth(getMaxHealth() * anteil);
        AttributeInstance a = getAttribute(Attributes.ATTACK_DAMAGE);
        a.setBaseValue(w.schaden().get());
        a.addOrReplacePermanentModifier(new AttributeModifier(SKALIERUNG, Skalierung.schadenFaktor(n) * Skalierung.stufeSchaden(stufe) * mehrSchaden() - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        getAttribute(Attributes.ARMOR).setBaseValue(w.ruestung().get());
        getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(w.haerte().get());
        durchschlag("armor_pierce", Skalierung.stufeRuestungsdurchschlag(stufe));
        durchschlag("prot_pierce", Skalierung.stufeSchutzdurchschlag(stufe));
        durchschlag("armor_shred", Skalierung.schaerfeRuestung(stufe) * w.schaerfe().get());
        durchschlag("prot_shred", Skalierung.schaerfeSchutz(stufe) * w.schaerfe().get());
    }

    /** Faktor auf allen Schaden dieses Bosses aus seiner Schaerfe. */
    private double mehrSchaden() {
        return 1 + Skalierung.schaerfeSchaden(stufe) * werte().schaerfe().get();
    }

    /** Durchschlag aus Apothic Attributes; ohne den Mod gibt es ihn nicht. */
    private void durchschlag(String attribut, double wert) {
        BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("apothic_attributes", attribut)).ifPresent(h -> {
            AttributeInstance a = getAttribute(h);
            if (a != null) a.addOrReplacePermanentModifier(new AttributeModifier(SKALIERUNG, wert, AttributeModifier.Operation.ADD_VALUE));
        });
    }

    /** Leben eines Teils (Saeule, Knoten, Hand ...) auf der Weltstufe des Kampfes. */
    public double teilLeben(ModConfigSpec.DoubleValue grund) {
        return grund.get() * Skalierung.stufeLeben(stufe);
    }

    /** Schaden, der nicht aus einem Schlag des Bosses kommt (Zonen, Dornen, Setzlinge), auf der Weltstufe des Kampfes. */
    public float nebenSchaden(ModConfigSpec.DoubleValue grund) {
        return (float) (grund.get() * Skalierung.stufeNebenSchaden(stufe) * mehrSchaden());
    }

    /** Eine Regel des Kampfes schlaegt auf den Boss zurueck: Schaden als Anteil an seinem Leben, ohne die Grenze je Treffer. */
    protected void rueckschlag(double anteil) {
        ohneGrenze = true;
        hurt(damageSources().magic(), (float) (getMaxHealth() * lebenFaktor * anteil));
        ohneGrenze = false;
    }

    public void verwundbarMachen() {
        verwundbarBis = jetzt + Math.round(KataklysmenConfig.VERWUNDBAR_SEK.get() * 20);
    }

    public boolean verwundbar() {
        return jetzt < verwundbarBis;
    }

    @Override
    protected void registerGoals() {
        // Keine KI-Ziele: Bewegung und Angriffe steuert der Kampf.
    }

    // ------------------------------------------------------------------ Tick

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (kampf == null) {
            discard();
            return;
        }
        jetzt++;
        // Leben auf 0, ohne dass die() lief (ein anderer Mod hat es direkt gesetzt): trotzdem ein Sieg
        if (isDeadOrDying() && !dead) die(damageSources().generic());
        if (ablauf() == Ablauf.STERBEN) {
            if (bahn != null) bahnFuehren();
            sterben(l);
            return;
        }
        if (kampf.istBesiegt()) {
            discard();
            return;
        }
        if (clip != null && jetzt >= clipBis) aktionAus();
        abschnittFuehren(l);
        if (bahn != null) bahnFuehren();
        else if (!ortsfest) bewegen(l);
        teileFuehren(l);
        wellenFuehren(l);
        // Faellige Aktionen erst sammeln: eine Aktion darf selbst wieder etwas planen
        List<Geplant> faellig = new ArrayList<>();
        for (Iterator<Geplant> it = geplant.iterator(); it.hasNext(); ) {
            Geplant g = it.next();
            if (jetzt >= g.tick) {
                it.remove();
                faellig.add(g);
            }
        }
        for (Geplant g : faellig) unter(g.ursache, g.aktion);
        if (angreifbar()) {
            vorratFuellen();
            wundenTicken(l);
            if (ebenen() != null) ebenen().tick(l);
            if (jetzt % STURM_TAKT == 0) sturmZeigen(l);
            fensterFuehren(l);
            if (!angriffeAus && !abschnitteAus || stehenTesten) unter("stehenbleiben", () -> stehenbleiben(l));
            unter("nachsetzen", () -> nachsetzen(l));
            luecke(l);
            if (!angriffeAus && !abschnitteAus) diener.tick(l, jetzt, ruht());
        } else standorte.clear();
        if (jetzt % 20 == 0) sekundeIntern(l);
        if (laufend != null && laufend.fertig(jetzt)) {
            laufend = null;
            naechsteAuswahl = jetzt + Math.round(Skalierung.angriffPause(stufe) * 20 / werte().druck().get());
        }
        if (!angriffeAus && angreifbar() && laufend == null && jetzt >= naechsteAuswahl && jetzt >= pauseBis && auswahlErlaubt() && !lebende(l).isEmpty())
            waehleAngriff(l);
        flag(VERWUNDBAR, verwundbar());
        float leben = Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f);
        // Im Auftritt fuellt sich die Leiste wie beim Wither
        if (!angreifbar() && ablauf() == Ablauf.AUFTRITT && pauseBis > 0) leben *= Mth.clamp(jetzt / (float) pauseBis, 0f, 1f);
        leiste.setProgress(leben);
    }

    /** Auftritt und Phasenwechsel laufen ab, im Kampf wird die naechste Phase geprueft. */
    private void abschnittFuehren(ServerLevel l) {
        if (ablauf() != Ablauf.KAMPF) {
            if (jetzt < abschnittBis && !abschnitteAus) {
                if (jetzt % 2 == 0) wirbel(l, ablauf() == Ablauf.AUFTRITT ? (abschnittBis - jetzt) / 20f : 1.5f);
                return;
            }
            beginne(Ablauf.KAMPF, 0);
            if (kampf.bericht() != null) kampf.bericht().phase(phase());
        }
        phasePruefen(l);
    }

    /** Ein Ring aus Partikeln um den Boss, {@code abstand} Bloecke ausserhalb seiner Breite. */
    private void wirbel(ServerLevel l, float abstand) {
        double r = getBbWidth() / 2 + Mth.clamp(abstand, 0f, 6f);
        for (int i = 0; i < 6; i++) {
            double a = jetzt * 0.25 + Math.PI * i / 3;
            l.sendParticles(abschnittPartikel(), getX() + Math.cos(a) * r, getY() + getBbHeight() * (0.1 + 0.15 * i), getZ() + Math.sin(a) * r, 2, 0.15, 0.2, 0.15, 0.01);
        }
    }

    /** Leben, ab dem die Phase beginnt. */
    private float schwelle(int phase) {
        return (float) (getMaxHealth() * (phase == 2 ? phase2Ab() : phase3Ab()));
    }

    /** Immer nur eine Phase weiter: Auch wenn das Leben direkt gesetzt wird, sieht man jeden Wechsel. */
    private void phasePruefen(ServerLevel l) {
        int neu = phase() + 1;
        if (neu > 3 || getHealth() > schwelle(neu) + 0.01f) return;
        entityData.set(PHASE, neu);
        verwundbarBis = jetzt;
        pauseBis = jetzt + KataklysmenConfig.PHASEN_PAUSE_SEKUNDEN.get() * 20L;
        if (!abschnitteAus) {
            fensterAbbrechen(l);
            // Angekuendigte Schlaege entfallen: Der Boss ist jetzt unangreifbar und bruellt. Einen Sprung beendet er ohne Einschlag.
            geplant.removeIf(Geplant::verfaellt);
            wellen.clear();
            if (bahn != null) bahn = new Bahn(bahn.von, bahn.nach, bahn.bogen, bahn.verlauf, bahn.ab, bahn.bis, () -> {}, bahn.ursache);
            beginne(Ablauf.WECHSEL, pauseBis - jetzt);
        } else if (kampf.bericht() != null) kampf.bericht().phase(neu);
        phaseGewechselt(l, neu);
        if (ebenen() != null) ebenen().phase(l, neu, abschnitteAus ? 1 : Math.max(1, abschnittMarke("platzt")));
        Kataklysmen.LOGGER.info("Kataklysmen: {} Phase {}", getType().getDescriptionId(), neu);
    }

    /** Laufende Aufgaben neutral beenden: Solange der Boss nicht angreifbar ist, waeren sie nicht zu schaffen. */
    private void fensterAbbrechen(ServerLevel l) {
        for (AufgabeFenster f : kampf.alleFenster()) {
            if (f.beendet()) continue;
            f.abbrechen();
            anzeigen(l, f, AufgabeAnzeige.Stand.ABGEBROCHEN);
            if (gestartet.remove(f) == null) continue;
            zielZeichen(l, f, false);
            Grossangriff g = grossangriffe.remove(f);
            if (g != null) g.raeumen();
            aufraeumen(l, f);
            if (kampf.bericht() != null) kampf.bericht().aufgabeAbgebrochen(f.aufgabe);
        }
        laufend = null;
    }

    private void sekundeIntern(ServerLevel l) {
        List<ServerPlayer> lebende = lebende(l);
        for (ServerPlayer p : List.copyOf(leiste.getPlayers())) if (!lebende.contains(p)) {
            leiste.removePlayer(p);
            panzerLeiste.removePlayer(p);
        }
        for (ServerPlayer p : lebende) {
            leiste.addPlayer(p);
            panzerLeiste.addPlayer(p);
        }
        pausen.values().removeIf(p -> p.ende <= tickCount);
        // Gefahrenzonen ruhen, solange der Boss nicht angreifbar ist
        if (angreifbar()) unter("zone", () -> sekunde(l, lebende));
    }

    // ------------------------------------------------------------------ Angriffsauswahl

    private void waehleAngriff(ServerLevel l) {
        Optionen o = new Optionen();
        int ph = phase();
        List<ServerPlayer> alle = lebende(l);
        o.ziel = alle.get(random.nextInt(alle.size()));
        blickZiel(o.ziel);
        String eigen = muss(), muss = eigen == null && ebenen() != null && !gleitet() && ebenen().faellig() ? Ebenen.NAME : eigen;
        if (muss != null) {
            letzterAngriff = muss;
            gewaehlt.put(muss, ++wahlen);
            if (wandert().contains(muss)) gewandert = jetzt;
            if (kampf.bericht() != null) kampf.bericht().angriff(muss);
            unter(muss, () -> {
                if (muss.equals(Ebenen.NAME)) ebenen().loese(l);
                else starteAngriff(l, muss, o.ziel);
            });
            return;
        }
        angriffe(l, ph, o);
        // Auf eine unbrauchbare Ebene geht er niemandem nach
        if (ebenen() != null && ebenen().meidet(o.ziel.position())) for (int i = 0; i < o.namen.size(); i++) if (wandert().contains(o.namen.get(i))) o.gewicht.set(i, 0.0);
        boolean aufgaben = ebenen() == null || !ebenen().sperrtAufgaben();
        // Sein Leuchten zeigt er nur, wenn es jemand sieht
        Vec3 mitte = position().add(0, getBbHeight() * 0.6, 0);
        boolean gesehen = alle.stream().anyMatch(p -> freieSicht(mitte, p));
        for (Aufgabe a : Aufgabe.values()) o.add("einzeln_" + a.id(), !aufgaben || a == Aufgabe.FERNKAMPF && !gesehen || a == Aufgabe.DEBUFFEN && panzerIstHart() ? 0 : einzelGewicht(ph), () -> einzeln(l, a));
        // In der Gruppe kommt der naechste gemeinsame Angriff immer eher, je laenger der letzte her ist
        int hs = kampf.hoechsteStufe();
        double koop = koopGewicht(ph) * Math.min(6, 1 + 0.25 * (wahlen - letzterKoop));
        for (int k = 2; k <= hs; k++) {
            int stufe = k;
            if (aufgaben && (gesehen || !koopFolge(k).contains(Aufgabe.FERNKAMPF))) o.add("koop" + k, koop, () -> koop(l, stufe));
        }
        int i = o.namen.indexOf(letzterAngriff);
        if (i >= 0 && o.namen.size() > 1) {
            o.namen.remove(i);
            o.gewicht.remove(i);
            o.pause.remove(i);
            o.aktion.remove(i);
        }
        double sum = 0;
        for (double w : o.gewicht) sum += w;
        double r = random.nextDouble() * sum;
        for (int k = 0; k < o.namen.size(); k++) {
            r -= o.gewicht.get(k);
            if (r <= 0 || k == o.namen.size() - 1) {
                letzterAngriff = o.namen.get(k);
                gewaehlt.put(letzterAngriff, ++wahlen);
                if (wandert().contains(letzterAngriff)) gewandert = jetzt;
                if (letzterAngriff.startsWith("koop") || hs < 2) letzterKoop = wahlen;
                gesperrtBis.put(letzterAngriff, jetzt + o.pause.get(k));
                if (kampf.bericht() != null) kampf.bericht().angriff(letzterAngriff);
                unter(letzterAngriff, o.aktion.get(k));
                return;
            }
        }
    }

    /** Laeuft gerade ein Angriff oder eine Aufgabe? */
    public boolean angriffLaeuft() {
        return laufend != null;
    }

    /** Name des laufenden Angriffs, leer = Pause. */
    public String angriffName() {
        return laufend == null ? "" : laufend.name();
    }

    /** Alter in Ticks, dieselbe Uhr wie im {@link #zeichenProtokoll}. */
    public long uhr() {
        return jetzt;
    }

    /** Ein Basisangriff ohne Aufgabe ist vorbei, wenn {@code dauer} Ticks um sind. */
    protected void basisangriff(String name, int dauer) {
        laufend = new Angriff(name, List.of(), jetzt + dauer);
    }

    /** Teil eines Angriffs: entfaellt, wenn der Boss vorher die Phase wechselt. */
    protected void spaeter(int ticks, Runnable r) {
        geplant.add(new Geplant(jetzt + ticks, r, true, ursache()));
    }

    /** Laeuft auf jeden Fall (Aufraeumen), ausser der Boss stirbt. */
    protected void spaeterFest(int ticks, Runnable r) {
        geplant.add(new Geplant(jetzt + ticks, r, false, ursache()));
    }

    // ------------------------------------------------------------------ Animation

    protected Takt takt() {
        return Takt.von(figur());
    }

    /** Beginnt eine Animation des Koerpers. @return Ticks bis zu ihrem Ende */
    public int aktion(String name) {
        return aktion(name, tempo());
    }

    public int aktion(String name, float tempo) {
        clip = takt().clip(name);
        clipTempo = tempo;
        clipNr++;
        int d = Math.round((UEBERGANG + clip.dauer()) / tempo);
        clipBis = clip.schleife() ? Long.MAX_VALUE : jetzt + d;
        entityData.set(AKTION, name + "#" + clipNr + "#" + Math.round(tempo * 100));
        return d;
    }

    /** Zurueck in die Grundhaltung. */
    protected void aktionAus() {
        clip = null;
        entityData.set(AKTION, "");
    }

    /** Name der laufenden Animation, leer = Grundhaltung. */
    public String aktionName() {
        String s = entityData.get(AKTION);
        int i = s.indexOf('#');
        return i < 0 ? "" : s.substring(0, i);
    }

    /** Ticks vom Beginn der laufenden Animation bis zu ihrer Marke. */
    protected int marke(String m) {
        return Math.round((UEBERGANG + clip.marke(m)) / clipTempo);
    }

    /** Ticks bis zu einer Marke des Abschnitts, der gerade begonnen hat (Phasenwechsel, Sterben). Hat er die Dauer 0, gibt es keine Animation: sofort. */
    protected int abschnittMarke(String m) {
        return clip != null && clip.name().equals(abschnittClip(ablauf())) ? marke(m) : 1;
    }

    /** Wo die Waffe zur Marke der laufenden Animation ist (in der Welt, bei der jetzigen Drehung). */
    protected Vec3 ort(String m) {
        return ort(clip.orte().get(m));
    }

    /** Ein Punkt am Koerper (x rechts, y oben, z hinten, in Bloecken bei Groesse 1) in der Welt. */
    public Vec3 ort(Vec3 k) {
        Vec3 p = k.scale(getScale());
        double a = Math.toRadians(getYRot()), c = Math.cos(a), s = Math.sin(a);
        return position().add(-c * p.x + s * p.z, p.y, -s * p.x - c * p.z);
    }

    /** Fuer Fenster: so viele Ticks vor dem Treffer muss die Animation beginnen. */
    protected int vorlauf(String name, String m) {
        return Math.round((UEBERGANG + takt().clip(name).marke(m)) / tempo());
    }

    /** Bei der Marke der laufenden Animation. Entfaellt, wenn vorher eine andere beginnt. */
    protected void bei(String m, Runnable r) {
        int nr = clipNr;
        spaeter(marke(m), () -> {
            if (nr == clipNr) r.run();
        });
    }

    /** Alle {@code schritt} Ticks zwischen zwei Marken der laufenden Animation (bekommt die Ticks seit der ersten). */
    protected void zwischen(String von, String bis, int schritt, IntConsumer r) {
        int nr = clipNr, ab = marke(von), ende = marke(bis);
        for (int t = ab; t <= ende; t += schritt) {
            int n = t - ab;
            spaeter(t, () -> {
                if (nr == clipNr) r.accept(n);
            });
        }
    }

    /** Ein Basisangriff mit eigener Animation: vorbei, wenn sie zu Ende ist und {@code nachlauf} Ticks um sind. */
    protected void schlage(String name, int nachlauf) {
        basisangriff(name, aktion(name) + nachlauf);
    }

    /** Regler fuer den ganzen Koerper: Grundhaltung, Angriffe, Auftritt, Phasenwechsel und Sterben mit weichem Uebergang. */
    protected AnimationController<AufgabenBoss> koerperRegler() {
        Map<String, RawAnimation> roh = new HashMap<>();
        return new AnimationController<AufgabenBoss>(this, "koerper", UEBERGANG, s -> {
            String a = entityData.get(AKTION);
            if (!a.equals(aktionRoh)) {
                aktionRoh = a;
                String[] t = a.split("#");
                aktionName = t[0];
                aktionTempo = t.length < 3 ? 1f : Integer.parseInt(t[2]) / 100f;
                aktionNeu = !aktionName.isEmpty();
            }
            String soll = aktionName.isEmpty() ? grundhaltung() : aktionName;
            if (aktionNeu) s.getController().forceAnimationReset();
            aktionNeu = false;
            s.getController().transitionLength(soll.equals("auftritt") ? 0 : UEBERGANG);
            return s.setAndContinue(roh.computeIfAbsent(soll, n -> RawAnimation.begin().thenPlay("animation." + figur() + "." + n)));
        }).setAnimationSpeedHandler(b -> (double) (aktionName.isEmpty() ? grundTempo() : aktionTempo));
    }

    // ------------------------------------------------------------------ Bodenzeichen und Beben

    protected void zeichen(KampfEffekt.Art art, int farbe, Vec3 ort, double a, double b, float yaw, int ticks) {
        if (farbe == Telegraph.ROT || farbe == Telegraph.WEISS) drohtBis = Math.max(drohtBis, jetzt + ticks);
        KampfEffekt e = new KampfEffekt(art, farbe, (float) ort.x, (float) ort.y, (float) ort.z, (float) a, (float) b, yaw, Math.max(1, ticks));
        if (angriffeAus || protokoll) zeichenProtokoll.add(Map.entry(jetzt, e));
        if (level() instanceof ServerLevel l) e.an(lebende(l));
    }

    /** So oft (Ticks) erneuert {@link #ebeneZeigen} den Belag einer Ebene; bleibt es aus, verblasst er. */
    protected static final int BELAG_TAKT = 5;

    /** Der ganze Boden zwischen diesen Hoehen zeigt, dass er unbrauchbar ist oder wird. @param staerke 0 bis 1 */
    protected void ebeneZeigen(ServerLevel l, Vec3 mitte, double ab, double bis, double staerke) {
        new KampfEffekt(KampfEffekt.Art.EBENE, kampf.type.ordinal(), (float) mitte.x, (float) (mitte.y + ab), (float) mitte.z, (float) (bis - ab), (float) staerke, 0, 3 * BELAG_TAKT).an(lebende(l));
    }

    /** Warnkreis auf dem Boden, der sich in {@code ticks} fuellt. */
    protected void kreis(Vec3 ort, double r, int farbe, int ticks) {
        zeichen(KampfEffekt.Art.KREIS, farbe, ort, r, 0, 0, ticks);
    }

    /** Violette Flaeche eines Angriffs, der ueberall trifft. */
    private record Gefahr(Vec3 mitte, double radius, long seit) {
        boolean deckt(ServerPlayer p, double rand) {
            return Math.abs(p.getY() - mitte.y) < 2 && Math.hypot(p.getX() - mitte.x, p.getZ() - mitte.z) <= radius - rand;
        }
    }

    private final List<Gefahr> gefahren = new ArrayList<>();

    /** Ein Angriff ueberall, dem man nur an bestimmten Orten entgeht: Wo immer ein Spieler steht oder hinlaeuft, liegt bis zum Treffer Violett. */
    protected void gefahrUeberall(ServerLevel l, int treffer) {
        gefahren.clear();
        for (int t = 0; t + 5 < treffer; t += 5) {
            int rest = treffer - t;
            spaeter(t, () -> {
                for (ServerPlayer p : lebende(l)) {
                    if (gefahren.stream().anyMatch(g -> g.deckt(p, 3))) continue;
                    Gefahr g = new Gefahr(Boden.auf(l, p.position()), 14, jetzt);
                    gefahren.add(g);
                    kreis(g.mitte, g.radius, Telegraph.VIOLETT, rest);
                }
            });
        }
    }

    /** Lag die Flaeche lange genug unter ihm? Wer eben erst auf diese Ebene kam, wird verschont. */
    protected boolean gewarnt(ServerPlayer p) {
        return gefahren.stream().anyMatch(g -> g.deckt(p, 0) && jetzt - g.seit >= 12);
    }

    /** Ein Platz auf der Ebene des Spielers, drei bis fuenf Schritte weg und auf geradem Weg zu erreichen. */
    @Nullable
    protected Vec3 sichererOrt(ServerLevel l, ServerPlayer p) {
        Vec3 da = Boden.auf(l, p.position());
        double w = random.nextDouble() * Math.PI * 2;
        for (double weit : new double[]{5, 4, 3}) for (int i = 0; i < 12; i++) {
            Vec3 v = new Vec3(Math.cos(w + i * 0.52), 0, Math.sin(w + i * 0.52));
            Vec3 q = null;
            // Der ganze Weg muss begehbar sein
            for (double r = 1; r <= weit; r++) {
                double y = Boden.unter(l, da.x + v.x * r, (q == null ? da.y : q.y) + 1.2, da.z + v.z * r, 2);
                q = Double.isNaN(y) ? null : new Vec3(da.x + v.x * r, y, da.z + v.z * r);
                if (q == null || Boden.lava(l, q) || !l.noCollision(new AABB(q.x - 0.3, q.y + 0.1, q.z - 0.3, q.x + 0.3, q.y + 1.8, q.z + 0.3))) {
                    q = null;
                    break;
                }
            }
            if (q != null && Math.abs(q.y - da.y) < 1.5) return q;
        }
        return null;
    }

    /** Rote Streifen auf allem, was gleich einstuerzt (Kaesten dieses Namens): laengs der laengeren Seite. */
    protected void einsturzZeichen(PlanArena a, String name, int ticks) {
        for (int[] k : a.plan().kaesten().getOrDefault(name, List.of())) einsturzZeichen(a, k, ticks);
    }

    protected void einsturzZeichen(PlanArena a, int[] k, int ticks) {
        Vec3 o = Vec3.atLowerCornerOf(a.ursprung());
        double x = k[3] - k[0] + 1, z = k[5] - k[2] + 1;
        boolean ost = x > z;
        Vec3 ab = Boden.auf(level(), o.add(ost ? k[0] + 0.5 : k[0] + x / 2, k[4] - 0.5, ost ? k[2] + z / 2 : k[2] + 0.5));
        zeichen(KampfEffekt.Art.STREIFEN, Telegraph.ROT, ab, ost ? x : z, (ost ? z : x) / 2, ost ? -90 : 0, ticks);
    }

    /** Ein Ring um seine Fuesse, der mit ihm wandert. */
    protected void ringAnMir(int farbe, double aussen, double innen, int ticks) {
        KampfEffekt e = new KampfEffekt(KampfEffekt.Art.RING, farbe, (float) getX(), (float) getY(), (float) getZ(), (float) aussen, (float) innen, 0f, ticks, getId());
        if (angriffeAus || protokoll) zeichenProtokoll.add(Map.entry(jetzt, e));
        if (level() instanceof ServerLevel l) e.an(lebende(l));
    }

    /** Wackeln der Kamera, nach aussen schwaecher. */
    protected void beben(double staerke, double weite, int ticks) {
        zeichen(KampfEffekt.Art.BEBEN, 0, position(), staerke, weite, 0, ticks);
    }

    /**
     * Schickt eine Welle ueber den Boden: springen hilft, eine Stufe hoeher stehen auch.
     * @param tempo Bloecke je Tick
     */
    protected void welle(Vec3 mitte, double tempo, double weit, int farbe, Consumer<ServerPlayer> treffer) {
        wellen.add(new Welle(mitte, tempo, weit, treffer, ursache()));
        zeichen(KampfEffekt.Art.WELLE, farbe, mitte, tempo, weit, 0, 1);
    }

    private void wellenFuehren(ServerLevel l) {
        for (Iterator<Welle> it = wellen.iterator(); it.hasNext(); ) {
            Welle w = it.next();
            w.radius += w.tempo;
            for (ServerPlayer p : lebende(l)) {
                if (w.getroffen.contains(p.getUUID()) || !p.onGround() || Math.abs(p.getY() - w.mitte.y) > 0.7) continue;
                if (Math.abs(Math.hypot(p.getX() - w.mitte.x, p.getZ() - w.mitte.z) - w.radius) > 0.7) continue;
                w.getroffen.add(p.getUUID());
                unter(w.ursache, () -> w.treffer.accept(p));
                stosse(p, w.mitte, 0.6, 0.35);
            }
            if (w.radius > w.weit) it.remove();
        }
    }

    /** Stoesst den Spieler von dieser Stelle weg und nach oben. */
    protected static void stosse(ServerPlayer p, Vec3 von, double weg, double hoch) {
        Vec3 d = new Vec3(p.getX() - von.x, 0, p.getZ() - von.z).normalize();
        p.push(d.x * weg, hoch, d.z * weg);
        p.hurtMarked = true;
    }

    /** Ist zwischen dieser Stelle und dem Spieler nichts im Weg? Hinter Pfeilern und Mauern hat man Deckung. */
    protected boolean freieSicht(Vec3 von, ServerPlayer p) {
        return level().clip(new ClipContext(von, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Hat der Boss hier Platz (Fuesse an dieser Stelle)? */
    protected boolean frei(Vec3 p) {
        return level().noCollision(this, getDimensions(getPose()).makeBoundingBox(p.x, p.y + 0.2, p.z).deflate(0.3, 0, 0.3));
    }

    /** Steht der Spieler auf dieser Ebene (oder springt dort)? */
    protected static boolean aufEbene(ServerPlayer p, double bodenY) {
        double d = p.getY() - bodenY;
        return d > -1.7 && d < 2.3;
    }

    protected List<ServerPlayer> imKreis(ServerLevel l, Vec3 m, double r) {
        return lebende(l).stream().filter(p -> aufEbene(p, m.y) && Math.hypot(p.getX() - m.x, p.getZ() - m.z) <= r + 0.2).toList();
    }

    /** @param halb halber Winkel in Grad */
    protected List<ServerPlayer> imKegel(ServerLevel l, Vec3 m, double weit, double halb, float yaw) {
        Vec3 v = Vec3.directionFromRotation(0, yaw);
        return lebende(l).stream().filter(p -> {
            double x = p.getX() - m.x, z = p.getZ() - m.z, r = Math.hypot(x, z);
            return aufEbene(p, m.y) && r <= weit + 0.2 && (r < 0.8 || (x * v.x + z * v.z) / r >= Math.cos(Math.toRadians(halb + 3)));
        }).toList();
    }

    /** @param breit halbe Breite */
    protected List<ServerPlayer> imStreifen(ServerLevel l, Vec3 m, double lang, double breit, float yaw) {
        Vec3 v = Vec3.directionFromRotation(0, yaw);
        return lebende(l).stream().filter(p -> {
            double x = p.getX() - m.x, z = p.getZ() - m.z, f = x * v.x + z * v.z;
            return aufEbene(p, m.y) && f >= -0.2 && f <= lang + 0.2 && Math.abs(x * v.z - z * v.x) <= breit + 0.2;
        }).toList();
    }

    // ------------------------------------------------------------------ Aufgaben

    /** Fuer GameTests: startet die Auspraegung einer Aufgabe wie ein Basisangriff. */
    public AufgabeFenster starteEinzeln(Aufgabe a) {
        einzeln((ServerLevel) level(), a);
        return laufend.fenster().get(0);
    }

    /** Fuer GameTests: startet einen Koop-Angriff der Stufe k. */
    public List<AufgabeFenster> starteKoop(int stufe) {
        koop((ServerLevel) level(), stufe);
        return laufend.fenster();
    }

    /** Der Angriff, den der Boss hinter jeder offenen Aufgabe auflaedt. */
    private final Map<AufgabeFenster, Grossangriff> grossangriffe = new IdentityHashMap<>();

    /** Woraus dieser Boss seine Angriffe macht. */
    protected abstract Grossangriff.Stoff stoff();

    /** Wie der Angriff hinter dieser Aufgabe aussieht. Beim Blocken (eigene Lanze) und beim Panzer waechst keine Ladung. */
    protected Grossangriff.Bild grossangriff(ServerLevel l, AufgabeFenster f) {
        if (f.aufgabe != Aufgabe.BUFFEN) return new Grossangriff.Bild(null, null, 0, null, null, "", 0);
        ServerPlayer t = ziel(l, f);
        return new Grossangriff.Bild(t, new Vec3(0, 3.6, 0), 1f, null, null, "", 4);
    }

    /** Eine Ladung am Koerper. */
    protected Grossangriff.Bild ladungAnMir(double y, double vor, double groesse, String clip, String marke, int flug) {
        return new Grossangriff.Bild(this, new Vec3(0, y, -vor), (float) (groesse * getScale()), null, clip, marke, flug);
    }

    /** Er bricht seinen grossen Angriff ab. */
    protected String abbruchClip() {
        return "abbruch";
    }

    /** Was beim Einschlag bei jedem Getroffenen noch zu sehen ist. */
    protected void schlaegtEin(ServerLevel l, AufgabeFenster f, ServerPlayer p) {}

    private void geschafft(AufgabeFenster f) {
        if (kampf.bericht() != null) kampf.bericht().aufgabe(f.aufgabe, true);
        Grossangriff g = grossangriffe.remove(f);
        if (g != null) g.abbruch((ServerLevel) level());
        erfolg(f);
    }

    private void verfehlt(AufgabeFenster f) {
        if (kampf.bericht() != null) kampf.bericht().aufgabe(f.aufgabe, false);
        Grossangriff g = grossangriffe.remove(f);
        if (f.aufgabe == Aufgabe.DEBUFFEN) {
            // Kein Schaden: Der Panzer bleibt stehen und haertet aus
            aufraeumen((ServerLevel) level(), f);
            panzerHart();
            return;
        }
        if (g != null) g.einschlag((ServerLevel) level());
        unter("verfehlt_" + f.aufgabe.id(), () -> {
            ServerLevel l = (ServerLevel) level();
            Map<ServerPlayer, Float> vorher = new HashMap<>();
            for (ServerPlayer p : lebende(l)) vorher.put(p, p.getHealth() + p.getAbsorptionAmount());
            // Blocken und Buffen gehen einen Spieler an, alles andere die ganze Gruppe
            ServerPlayer t = ziel(l, f);
            boolean einer = f.aufgabe == Aufgabe.BLOCKEN || f.aufgabe == Aufgabe.BUFFEN;
            misserfolg(f);
            vorher.forEach((p, v) -> {
                if (!einer || p == t) strafe(p, v + (f.aufgabe == Aufgabe.BLOCKEN ? lanzenVerlust : 0), f.stufe);
            });
        });
        lanzenVerlust = 0;
    }

    /** So viel nahm die Blitz-, Eis- oder Feuerlanze ihrem Ziel gerade selbst: Es zaehlt auf die Strafe. */
    private float lanzenVerlust;

    /** Eine verfehlte Aufgabe tut jedem weh, egal wie gut er geruestet ist, toetet aber nie. */
    private void strafe(ServerPlayer p, float vorher, int koop) {
        if (!p.isAlive()) return;
        double anteil = Skalierung.fehlschlag(stufe) * (1 + 0.35 * (Math.max(1, koop) - 1)) / Math.max(1, koop);
        double fehlt = anteil * p.getMaxHealth() - (vorher - p.getHealth() - p.getAbsorptionAmount());
        fehlt = Math.min(fehlt, p.getHealth() + p.getAbsorptionAmount() - KataklysmenConfig.DEBUFF_MIN_LEBEN.get());
        if (fehlt > 0) ohneSchutz(p, fehlt / p.getMaxHealth(), ZERMALMT);
    }

    private final Map<UUID, Long> gestuerzt = new HashMap<>();

    /** Wer aus der Arena faellt, zahlt so viel wie fuer eine verfehlte Aufgabe; hoechstens alle drei Sekunden, und es toetet nie. */
    public void sturzStrafe(ServerPlayer p) {
        if (!angreifbar() || jetzt - gestuerzt.getOrDefault(p.getUUID(), -100L) < 60) return;
        gestuerzt.put(p.getUUID(), jetzt);
        unter("absturz", () -> strafe(p, p.getHealth() + p.getAbsorptionAmount(), 1));
    }

    /** Basisangriff mit genau einer Aufgabe (Stufe 1). */
    protected void einzeln(ServerLevel l, Aufgabe a) {
        AufgabeFenster f = kampf.oeffne(l, a, 1, 10, KataklysmenConfig.anforderung(a, 1), this::geschafft, this::verfehlt);
        laufend = new Angriff("einzeln_" + a.id(), List.of(f), jetzt + 10);
    }

    /** Ziel-Vorgabe im Koop-Angriff: z. B. Lanze und Ladung auf denselben Spieler. null = rotieren. */
    @Nullable
    protected UUID koopZiel(int stufe, Aufgabe a, List<AufgabeFenster> bisher) {
        return null;
    }

    /** Koop-Angriff Stufe 2 bis 5, gestaffelt mit dem Versatz der Stufe. */
    protected void koop(ServerLevel l, int stufe) {
        List<Aufgabe> folge = koopFolge(stufe);
        int versatz = KataklysmenConfig.aufgabeVersatzTicks(stufe);
        List<AufgabeFenster> fs = new ArrayList<>();
        for (int i = 0; i < folge.size(); i++) {
            Aufgabe a = folge.get(i);
            AufgabeFenster f = kampf.oeffne(l, a, stufe, 10 + i * versatz, KataklysmenConfig.anforderung(a, stufe), koopZiel(stufe, a, fs),
                    this::geschafft, this::verfehlt);
            fs.add(f);
        }
        koopBeginnt(l, stufe);
        laufend = new Angriff("koop" + stufe, fs, jetzt + 10);
    }

    protected void koopBeginnt(ServerLevel l, int stufe) {}

    /** Fenster, die gerade offen werden, starten ihre Auspraegung; offene Fenster zeigen ihren Telegraph. */
    private void fensterFuehren(ServerLevel l) {
        long now = kampf.now();
        for (AufgabeFenster f : kampf.alleFenster()) {
            if (!f.offen(now)) continue;
            unter("aufgabe_" + f.aufgabe.id(), () -> {
                if (!gestartet.containsKey(f)) {
                    gestartet.put(f, true);
                    zielZeichen(l, f, true);
                    start(l, f);
                    grossangriffe.put(f, new Grossangriff(l, this, f));
                }
                if (jetzt % 4 == 0) {
                    telegraph(l, f, now);
                    if (f == panzerFenster) panzerLeiste.setProgress(1f - f.fortschritt / (float) f.benoetigt);
                }
                fensterTick(l, f, now);
                Grossangriff g = grossangriffe.get(f);
                if (g != null) g.tick(l, now);
            });
            if (!f.beendet()) anzeigen(l, f, AufgabeAnzeige.Stand.LAEUFT);
        }
        for (Iterator<AufgabeFenster> it = gestartet.keySet().iterator(); it.hasNext(); ) {
            AufgabeFenster f = it.next();
            if (!f.beendet()) continue;
            if (f.erfuellt()) zielZeichen(l, f, false);
            anzeigen(l, f, f.erfuellt() ? AufgabeAnzeige.Stand.GESCHAFFT : AufgabeAnzeige.Stand.VERFEHLT);
            it.remove();
        }
    }

    /** Sagt den Spielern am Bildschirm, was zu tun ist und wie lange noch. Schickt nur, wenn sich etwas geaendert hat. */
    private void anzeigen(ServerLevel l, AufgabeFenster f, AufgabeAnzeige.Stand stand) {
        AufgabeAnzeige alt = anzeigen.get(f);
        boolean laeuft = stand == AufgabeAnzeige.Stand.LAEUFT;
        if (alt == null && !laeuft) return;
        List<Integer> orte = laeuft && f.aufgabe == Aufgabe.NAHKAMPF ? nahkampfOrte(l, f).stream().map(Entity::getId).toList() : List.of();
        if (alt != null && laeuft && alt.fortschritt() == f.fortschritt && alt.orte().equals(orte)) return;
        ServerPlayer t = ziel(l, f);
        AufgabeAnzeige a = new AufgabeAnzeige(alt == null ? ++anzeigeNr : alt.nr(), f.aufgabe, kampf.type.boss, alt != null ? alt.ziel() : t == null ? -1 : t.getId(),
                (int) Math.max(0, f.ende - kampf.now()), (int) (f.ende - f.start), f.fortschritt, f.benoetigt, stand, orte);
        if (laeuft) anzeigen.put(f, a);
        else anzeigen.remove(f);
        if (angriffeAus || protokoll) anzeigeProtokoll.add(a);
        a.an(lebende(l));
    }

    /** Worauf man bei der Aufgabe Nahkampf schlagen muss: der Boss selbst oder einzelne Teile. */
    protected List<? extends Entity> nahkampfOrte(ServerLevel l, AufgabeFenster f) {
        return List.of(this);
    }

    /** So weit um das Ziel trifft ein ungeblockter Schlag auch die anderen. */
    protected static final double MITGERISSEN = 6;

    /** Zeigt allen, wer das Ziel dieser Aufgabe ist und wie lange noch (client/BodenZeichen), ihm selbst auch am Bildschirm. */
    private void zielZeichen(ServerLevel l, AufgabeFenster f, boolean an) {
        ServerPlayer t = ziel(l, f);
        if (t == null) return;
        boolean blocken = f.aufgabe == Aufgabe.BLOCKEN;
        KampfEffekt e = new KampfEffekt(KampfEffekt.Art.ZIEL, blocken ? Telegraph.ROT : Telegraph.VIOLETT, (float) t.getX(), (float) t.getY(), (float) t.getZ(), 1.5f, blocken ? (float) MITGERISSEN : 0f, 0f,
                an ? (int) Math.max(1, f.ende - 1 - kampf.now()) : 0, t.getId());
        if (angriffeAus || protokoll) zeichenProtokoll.add(Map.entry(jetzt, e));
        e.an(lebende(l));
    }

    /** Ungeblockt trifft es auch, wer dicht beim Ziel steht. */
    protected void mitreissen(ServerLevel l, @Nullable ServerPlayer t, float menge) {
        if (t != null) for (ServerPlayer p : lebende(l)) if (p != t && p.distanceTo(t) <= MITGERISSEN) treffeSicher(p, menge);
    }

    /** Debuffen-Auspraegung: Der Panzer steht mit Anzeige des Schutzwerts. */
    protected void panzerAn(AufgabeFenster f) {
        panzerWeich();
        flag(PANZER, true);
        panzerFenster = f;
        panzerLeiste.setProgress(1f);
        panzerLeiste.setVisible(true);
    }

    private void panzerHart() {
        if (KataklysmenConfig.PANZER_HART_LEBEN.get() <= 0) return;
        hart = 1;
        flag(PANZER, true);
        panzerLeiste.setColor(BossEvent.BossBarColor.RED);
        panzerLeiste.setProgress(1f);
        panzerLeiste.setVisible(true);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_USE, SoundSource.HOSTILE, 4f, 0.5f);
    }

    /** Ist der Panzer nach einer verfehlten Aufgabe ausgehaertet? */
    public boolean panzerIstHart() {
        return hart > 0;
    }

    private static final double PASST = 3;

    /** Jeder Treffer nutzt den harten Panzer ab, einer, der auch die Aufgabe loesen wuerde, dreifach. */
    private void panzerAbnutzen(DamageSource s, double menge) {
        hart -= menge * (zaehltDebuffTreffer(s) ? PASST : 1) / (getMaxHealth() * lebenFaktor * KataklysmenConfig.PANZER_HART_LEBEN.get());
        if (hart > 0) {
            panzerLeiste.setProgress((float) hart);
            return;
        }
        panzerWeich();
        if (!(level() instanceof ServerLevel l)) return;
        EffektEntity.truemmer(l, position().add(0, getBbHeight() * 0.5, 0), 14, 0.5, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 4f, 0.6f);
    }

    private void panzerWeich() {
        if (hart == 0) return;
        hart = 0;
        flag(PANZER, false);
        panzerLeiste.setColor(BossEvent.BossBarColor.WHITE);
        panzerLeiste.setVisible(false);
    }

    protected void erfolg(AufgabeFenster f) {
        ServerLevel l = (ServerLevel) level();
        if (f.aufgabe == Aufgabe.FERNKAMPF || f.aufgabe == Aufgabe.NAHKAMPF || f.aufgabe == Aufgabe.DEBUFFEN) verwundbarMachen();
        erfolgExtra(l, f);
        aufraeumen(l, f);
    }

    protected void aufraeumen(ServerLevel l, AufgabeFenster f) {
        if (f.aufgabe == Aufgabe.FERNKAMPF) flag(LEUCHTET, false);
        if (f.aufgabe == Aufgabe.DEBUFFEN && panzerFenster == f) {
            flag(PANZER, false);
            panzerLeiste.setVisible(false);
            panzerFenster = null;
        }
        aufraeumenExtra(l, f);
    }

    /**
     * Lanze (Blocken), kurz vor Fensterende: trifft das Ziel mit einer Schadensquelle, die waagrecht vom Boss her
     * kommt, damit ein Schild in Blickrichtung des Bosses blockt. Iron's {@code enchanted_ward} zaehlt als geblockt.
     * @return das getroffene Ziel, null wenn geblockt oder kein Ziel
     */
    @Nullable
    protected ServerPlayer lanze(ServerLevel l, AufgabeFenster f, float faktor) {
        ServerPlayer t = ziel(l, f);
        if (t == null) return null;
        if (hatEffekt(t, "enchanted_ward")) {
            kampf.beitrag(Aufgabe.BLOCKEN, t);
            return null;
        }
        Holder<DamageType> typ = l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.MOB_ATTACK);
        float vorher = t.getHealth() + t.getAbsorptionAmount();
        t.hurt(new DamageSource(typ, null, this, lanzenUrsprung(t)), schaden() * faktor);
        lanzenVerlust = Math.max(0, vorher - t.getHealth() - t.getAbsorptionAmount());
        return f.erfuellt() ? null : t;
    }

    /** Woher die Lanze kommt: waagrecht zum Boss hin. */
    protected Vec3 lanzenUrsprung(ServerPlayer t) {
        Vec3 d = new Vec3(getX() - t.getX(), 0, getZ() - t.getZ());
        if (d.lengthSqr() < 0.25) d = new Vec3(t.getLookAngle().x, 0, t.getLookAngle().z);
        if (d.lengthSqr() < 1e-4) d = new Vec3(0, 0, 1);
        return t.position().add(d.normalize().scale(3)).add(0, 1.5, 0);
    }

    // ------------------------------------------------------------------ Schaden

    /**
     * Schule (resistent), Schwaeche, Panzer und Verwundbarkeit wirken auf jeden Schaden, danach zaehlt die Ruestung.
     */
    @Override
    public boolean hurt(DamageSource s, float amount) {
        if (level().isClientSide) return false;
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return echt(s, amount);
        if (!angreifbar()) {
            abprallen();
            return false;
        }
        float f = 1f;
        if (resistent(s)) f *= KataklysmenConfig.SCHULE_RESISTENZ.get().floatValue();
        if (schwach(s)) f *= KataklysmenConfig.SCHULE_SCHWAECHE.get().floatValue();
        if (hat(PANZER)) f *= (panzerIstHart() ? KataklysmenConfig.PANZER_HART_FAKTOR : KataklysmenConfig.PANZER_SCHADEN_FAKTOR).get().floatValue();
        if (verwundbar()) f *= KataklysmenConfig.VERWUNDBAR_FAKTOR.get().floatValue();
        f *= schadenFaktor(s);
        // Anteil am aktuellen Leben: Sonst waere es gleich, wie viel Leben der Boss hat
        if (s.typeHolder().is(PROZENT_SCHADEN)) f *= (float) Math.min(1, Skalierung.prozentSchadenLeben(stufe) / (getMaxHealth() * lebenFaktor));
        boolean getroffen = mitEigenerPause(s, amount * f);
        if (getroffen && panzerIstHart()) panzerAbnutzen(s, amount * f / Math.max(0.01, KataklysmenConfig.PANZER_HART_FAKTOR.get()));
        return getroffen;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return super.isInvulnerableTo(s) || !angreifbar() && !s.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** Treffer im Auftritt oder Phasenwechsel: hoerbar ohne Wirkung. */
    private void abprallen() {
        if (ablauf() == Ablauf.STERBEN || jetzt < abpraller) return;
        abpraller = jetzt + 6;
        level().playSound(null, getX(), getY() + getBbHeight() / 2, getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.2f, 0.6f);
    }

    /**
     * Treffer mit eigener Trefferpause je Angreifer. In Vanilla zaehlt nach einem Treffer eine halbe Sekunde lang nur,
     * was staerker ist, egal von wem: Schlagen mehrere Spieler zugleich zu, gingen die meisten Treffer verloren,
     * waehrend das Leben des Bosses mit jedem Spieler waechst. Hat jemand die Pause seit dem letzten Treffer geloescht
     * (Zauber mit mehreren schnellen Treffern machen das), bleibt sie geloescht.
     */
    private boolean mitEigenerPause(DamageSource s, float amount) {
        UUID wer = s.getEntity() == null ? Util.NIL_UUID : s.getEntity().getUUID();
        if (invulnerableTime >= Math.max(0, pauseEnde - tickCount) - 1) {
            Trefferpause p = pausen.get(wer);
            invulnerableTime = p == null ? 0 : Math.max(0, p.ende - tickCount);
            lastHurt = p == null ? 0f : p.staerke;
        }
        boolean getroffen = echt(s, amount);
        pauseEnde = tickCount + invulnerableTime;
        pausen.put(wer, new Trefferpause(pauseEnde, lastHurt));
        return getroffen;
    }

    /**
     * Hoechstens {@code trefferHoechstAnteil} des Lebens je Treffer und nie ueber die Schwelle zur naechsten Phase hinaus.
     * Aufruf aus {@link Kampfregeln}, wenn alle Mods ihre Faktoren angewandt haben.
     */
    float begrenze(float menge) {
        float m = menge;
        if (!ohneGrenze) {
            m = Math.min(m, (float) (getMaxHealth() * KataklysmenConfig.TREFFER_MAX_ANTEIL.get()));
            if (vorrat >= 0) m = Math.min(m, (float) vorrat);
        }
        if (phase() < 3) m = Math.min(m, getHealth() - schwelle(phase() + 1));
        m = Math.max(0f, m);
        if (!ohneGrenze && vorrat >= 0) vorrat = Math.max(0, vorrat - m);
        return m;
    }

    private void vorratFuellen() {
        double sek = Skalierung.kampfMindestSek(stufe), voll = getMaxHealth() * VORRAT;
        if (sek <= 0) vorrat = -1;
        else vorrat = vorrat < 0 ? voll : Math.min(voll, vorrat + getMaxHealth() / (sek * 20) * vorratFaktor() * (verwundbar() ? KataklysmenConfig.VERWUNDBAR_FAKTOR.get() : 1));
    }

    /**
     * Wer auf einem Fleck stehen bleibt, bekommt dort einen Einschlag ab, angekuendigt mit einem roten Kreis unter den Fuessen.
     * Aufgaben und das Finale verlangen manchmal, an einer Stelle zu bleiben, dann zaehlt es nicht.
     */
    private void stehenbleiben(ServerLevel l) {
        int lange = (int) Math.round(KataklysmenConfig.STEHEN_SEK.get() * 20);
        if (lange <= 0 || ruht()) {
            standorte.clear();
            return;
        }
        List<ServerPlayer> alle = lebende(l);
        standorte.keySet().removeIf(id -> alle.stream().noneMatch(p -> p.getUUID().equals(id)));
        for (ServerPlayer p : alle) {
            Standort s = standorte.get(p.getUUID());
            if (s == null || Math.hypot(p.getX() - s.ort.x, p.getZ() - s.ort.z) > STEHEN_RADIUS || Math.abs(p.getY() - s.ort.y) > 2.4) {
                standorte.put(p.getUUID(), new Standort(p.position(), jetzt));
                // Jeder eigene Schritt weg nimmt eine Stufe zurueck
                stehenGetroffen.computeIfPresent(p.getUUID(), (id, n) -> n > 1 ? n - 1 : null);
                continue;
            }
            if (jetzt - s.seit < lange) continue;
            // Der naechste Einschlag am selben Fleck zaehlt ab diesem
            standorte.put(p.getUUID(), new Standort(p.position(), jetzt + STEHEN_WARNUNG));
            Vec3 m = Boden.auf(l, p.position());
            kreis(m, STEHEN_RADIUS, Telegraph.ROT, STEHEN_WARNUNG);
            spaeter(STEHEN_WARNUNG, () -> {
                l.sendParticles(ParticleTypes.EXPLOSION, m.x, m.y + 0.6, m.z, 3, 0.6, 0.3, 0.6, 0);
                l.sendParticles(abschnittPartikel(), m.x, m.y + 0.5, m.z, 40, 1, 0.5, 1, 0.1);
                l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 1.3f);
                for (ServerPlayer q : lebende(l)) {
                    if (Math.abs(q.getY() - m.y) < 2.4 && Math.hypot(q.getX() - m.x, q.getZ() - m.z) <= STEHEN_RADIUS) {
                        int mal = stehenGetroffen.merge(q.getUUID(), 1, Integer::sum);
                        ohneSchutz(q, Skalierung.stehenSchaden(stufe) * (1 + 0.5 * (mal - 1)), BEDRAENGT);
                        if (kampf.bericht() != null) kampf.bericht().stehenGeblieben(q);
                    } else if (q == p) stehenGetroffen.remove(q.getUUID());
                }
            });
        }
    }

    /** Muessen die Spieler gerade aus eigenem Grund weit laufen? Dann ruhen Nachsetzen und Stehenbleiben. */
    protected boolean nichtsObendrauf() {
        return ebenen() != null && ebenen().warnt();
    }

    /** Wechselt er mit {@link Ebenen} die Ebene? {@code null} = nein. */
    @Nullable
    public Ebenen ebenen() {
        return null;
    }

    private static final int STURM_TAKT = 10;

    /** Der Sturm seines Events zieht in die Arena: ab Phase 2 schwach, in Phase 3 mit voller Kraft. Bleibt das Zeichen aus, legt er sich. */
    private void sturmZeigen(ServerLevel l) {
        double k = sturmStaerke();
        if (k <= 0) return;
        net.minecraft.core.BlockPos o = kampf.origin;
        new KampfEffekt(KampfEffekt.Art.STURM, kampf.type.ordinal(), o.getX() + 0.5f, o.getY(), o.getZ() + 0.5f, (float) k, (float) schwarzerNebel(), 0, 3 * STURM_TAKT).an(lebende(l));
    }

    public double sturmStaerke() {
        return phase() == 3 ? 1 : phase() == 2 ? 0.4 : 0;
    }

    /** So hoch (Bloecke ueber dem Ursprung) steht undurchsichtiger Nebel, {@link #KEIN_NEBEL} = keiner. */
    protected double schwarzerNebel() {
        return KEIN_NEBEL;
    }

    public static final double KEIN_NEBEL = -99;

    /** Er hat diese Ebene gesperrt, nach {@code ticks} schadet sie: Hier kann Teil fuer Teil von ihr wegbrechen. */
    protected void ebeneBricht(ServerLevel l, PlanArena a, Ebenen.Stock s, int ticks) {}

    /** Kann dort gerade niemand bleiben, obwohl die Ebene nicht gesperrt ist? Dann wirft auch kein Sprungfeld dorthin. */
    protected boolean unbrauchbar(Vec3 q) {
        return false;
    }

    /** Sperrt er den Hallenboden, dann auch die Grube darunter? */
    protected boolean grubeMit() {
        return false;
    }

    /** Steht dort schon jemand? Wer daneben auftaucht, laesst ihm keinen Raum mehr. */
    protected boolean bedraengt(Vec3 q, double weit) {
        return level() instanceof ServerLevel l && lebende(l).stream().anyMatch(p -> Math.abs(p.getY() - q.y) < 4 && Math.hypot(p.getX() - q.x, p.getZ() - q.z) < weit);
    }

    /** Ein kleiner Platz aus Phase 3 (Scholle, Hand, Kristall, Bluete), auf dem schon jemand steht? Von selbst geht er nicht dorthin. */
    protected boolean kleinUndBesetzt(Vec3 q) {
        return kampf.layout instanceof PlanArena a && a.gebilde() != null && a.gebilde().darauf(q) && bedraengt(q, 8);
    }

    /** So kommt er an einen Ort auf einer anderen Ebene. */
    protected void geheZu(ServerLevel l, Vec3 ort) {}

    /** Schwebt er durch alles hindurch, statt zu stehen? */
    protected boolean gleitet() {
        return false;
    }

    /** Passt er an diesen Ort, und kommt er ohne Umweg hin? */
    protected boolean kommtHin(Vec3 ort) {
        return frei(ort);
    }

    boolean aufgabeLaeuft() {
        return kampf.alleFenster().stream().anyMatch(w -> !w.beendet());
    }

    /** Aufgaben, Atempause und Finale: Der Boss legt nichts obendrauf. */
    private boolean ruht() {
        return jetzt < pauseBis || nichtsObendrauf() || kampf.alleFenster().stream().anyMatch(w -> !w.beendet()) || gefahren.stream().anyMatch(g -> jetzt - g.seit < 100);
    }

    /** Wohin ein Spieler laeuft: letzter Ort und geglaettete Geschwindigkeit in Bloecken je Tick. */
    private static final class Lauf {
        Vec3 ort, tempo = Vec3.ZERO;

        Lauf(Vec3 ort) {
            this.ort = ort;
        }
    }
    private final Map<UUID, Lauf> laeufe = new HashMap<>();
    private long nachsetzenAb;
    private static final int NACH_WARNUNG = 18, NACH_TAKT = 10;
    private static final double NACH_RADIUS = 2.4;

    /**
     * Zusaetzlich zum laufenden Angriff schlaegt er bei den Spielern ein: dreimal kurz nacheinander, abwechselnd dort,
     * wohin sie laufen, und dort, wo sie gerade sind. Immer nur geradeaus zu laufen hilft also nicht.
     */
    private void nachsetzen(ServerLevel l) {
        List<ServerPlayer> alle = lebende(l);
        laeufe.keySet().removeIf(id -> alle.stream().noneMatch(p -> p.getUUID().equals(id)));
        for (ServerPlayer p : alle) {
            Lauf w = laeufe.computeIfAbsent(p.getUUID(), id -> new Lauf(p.position()));
            Vec3 d = p.position().subtract(w.ort).multiply(1, 0, 1);
            // Teleport oder Perle: kein Lauf
            w.tempo = d.length() > 2 ? Vec3.ZERO : w.tempo.scale(0.7).add(d.scale(0.3));
            w.ort = p.position();
        }
        int abstand = (int) Math.round(Skalierung.nachsetzenSek(stufe) * 20 / werte().druck().get());
        if (abstand <= 0 || angriffeAus || abschnitteAus) return;
        if (ruht()) {
            nachsetzenAb = Math.max(nachsetzenAb, jetzt + 40);
            return;
        }
        if (jetzt < nachsetzenAb || alle.isEmpty()) return;
        nachsetzenAb = jetzt + abstand;
        if (kampf.bericht() != null) kampf.bericht().angriff("nachsetzen");
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.5f, 1.4f);
        for (int i = 0; i < 3; i++) {
            boolean voraus = i != 1;
            spaeter(1 + i * NACH_TAKT, () -> {
                for (ServerPlayer p : lebende(l)) nachschlag(l, p, voraus);
            });
        }
    }

    /** Bis dahin droht laut Zeichen noch etwas. */
    private long drohtBis;

    /** Drohte eine Weile nichts, legt der Boss etwas Kleines nach. Beim Klettern trifft es nur die, die schon oben sind. */
    private void luecke(ServerLevel l) {
        double sek = werte().lueckeSek().get();
        if (sek <= 0 || angriffeAus || abschnitteAus) return;
        if (jetzt < pauseBis || aufgabeLaeuft() || gefahren.stream().anyMatch(g -> jetzt - g.seit < 100)) {
            drohtBis = Math.max(drohtBis, jetzt);
            return;
        }
        if (jetzt - drohtBis < sek * 20 * Skalierung.angriffPause(stufe) / 0.8) return;
        List<ServerPlayer> alle = new ArrayList<>(lebende(l));
        if (ebenen() != null) alle.removeIf(p -> ebenen().meidet(p.position()));
        if (alle.isEmpty()) return;
        drohtBis = jetzt;
        if (kampf.bericht() != null) kampf.bericht().angriff("luecke");
        unter("luecke", () -> fuelleLuecke(l, alle));
    }

    /** Ein kleiner Angriff zwischen den grossen, je Boss ein anderer. */
    protected void fuelleLuecke(ServerLevel l, List<ServerPlayer> ziele) {}

    /** Wo dieser Spieler in so vielen Ticks ist, wenn er weiterlaeuft, auf dem Boden dort. */
    protected Vec3 voraus(ServerLevel l, ServerPlayer p, int ticks) {
        Lauf w = laeufe.get(p.getUUID());
        Vec3 v = w == null ? Vec3.ZERO : w.tempo.scale(ticks), m = Boden.auf(l, p.position().add(v.length() > 7 ? v.normalize().scale(7) : v));
        return Math.abs(m.y - p.getY()) > 4 ? Boden.auf(l, p.position()) : m;
    }

    private void nachschlag(ServerLevel l, ServerPlayer p, boolean voraus) {
        Lauf w = laeufe.get(p.getUUID());
        Vec3 ziel = p.position();
        if (voraus && w != null) {
            Vec3 v = w.tempo.scale(NACH_WARNUNG);
            ziel = ziel.add(v.length() > 8 ? v.normalize().scale(8) : v);
        }
        Vec3 m = Boden.auf(l, ziel);
        // Hinter einer Wand oder tief unter ihm bringt der Einschlag nichts
        if (Math.abs(m.y - p.getY()) > 4) m = Boden.auf(l, p.position());
        Vec3 ort = m;
        kreis(ort, NACH_RADIUS, Telegraph.WEISS, NACH_WARNUNG);
        spaeter(NACH_WARNUNG, () -> {
            l.sendParticles(abschnittPartikel(), ort.x, ort.y + 0.4, ort.z, 30, 1.1, 0.4, 1.1, 0.08);
            l.sendParticles(ParticleTypes.POOF, ort.x, ort.y + 0.3, ort.z, 8, 0.9, 0.2, 0.9, 0.03);
            l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.7f, 1.6f);
            for (ServerPlayer q : lebende(l))
                if (Math.abs(q.getY() - ort.y) < 2.4 && Math.hypot(q.getX() - ort.x, q.getZ() - ort.z) <= NACH_RADIUS) treffe(q, schaden() * 0.35f);
        });
    }

    /** Ein Treffer des Bosses oder eines Helfers kam an: Die Wunde heilt eine Weile nur langsam, und Schutzherzen kommen erst spaet wieder. */
    void verwundet(ServerPlayer p, boolean helfer) {
        if (Skalierung.schutzNachwuchs(stufe) < 1) {
            Schutz s = schutz.computeIfAbsent(p.getUUID(), id -> new Schutz());
            // Beim ersten Mal zaehlt, was der Treffer uebrig liess
            s.da = s.sperreBis == 0 ? p.getAbsorptionAmount() : Math.min(s.da, p.getAbsorptionAmount());
            s.sperreBis = Math.max(1, jetzt + Math.round(Skalierung.schutzSperreSek(stufe) * 20));
            s.frei = 0;
        }
        if (helfer || Skalierung.wundeHeilung(stufe) >= 1) return;
        wunden.computeIfAbsent(p.getUUID(), id -> new Wunde()).bis = jetzt + WUNDE_TICKS;
    }

    /** So viel von dieser Heilung geht durch. Bei vollem Leben verbraucht sie nichts. */
    float heilt(ServerPlayer p, float menge) {
        Wunde w = wunden.get(p.getUUID());
        if (w == null || menge <= 0) return menge;
        float m = (float) Math.min(menge, w.frei);
        w.frei = Math.max(0, w.frei - Math.min(m, p.getMaxHealth() - p.getHealth()));
        return m;
    }

    /** Schutzherzen, die schneller nachwuchsen als erlaubt, verfallen; was noch da war, bleibt. */
    public void schutzHalten(ServerPlayer p) {
        Schutz s = schutz.get(p.getUUID());
        if (s == null) return;
        float ist = p.getAbsorptionAmount(), darf = s.da + (jetzt < s.sperreBis ? 0 : (float) s.frei);
        if (ist > darf) p.setAbsorptionAmount(ist = darf);
        if (ist > s.da) s.frei = Math.max(0, s.frei - (ist - s.da));
        s.da = ist;
    }

    /** Jeden Tick: Grenzen fuer Heilung und Schutzherzen auffuellen (hoechstens eine Sekunde voraus). */
    private void wundenTicken(ServerLevel l) {
        if (wunden.isEmpty() && schutz.isEmpty()) return;
        List<ServerPlayer> alle = lebende(l);
        wunden.entrySet().removeIf(e -> jetzt >= e.getValue().bis || alle.stream().noneMatch(p -> p.getUUID().equals(e.getKey())));
        double je = Skalierung.wundeHeilung(stufe), nach = Skalierung.schutzNachwuchs(stufe);
        for (ServerPlayer p : alle) {
            Schutz s = schutz.get(p.getUUID());
            if (s != null) {
                if (jetzt >= s.sperreBis) s.frei = Math.min(p.getMaxHealth() * nach, s.frei + p.getMaxHealth() * nach / 20);
                schutzHalten(p);
            }
            Wunde w = wunden.get(p.getUUID());
            if (w != null) w.frei = Math.min(p.getMaxHealth() * je, w.frei + p.getMaxHealth() * je / 20);
        }
    }

    /** Schaden als Anteil am Leben des Spielers, gegen den weder Ruestung noch Verzauberungen helfen. */
    protected void ohneSchutz(ServerPlayer p, double anteil, ResourceKey<DamageType> art) {
        p.invulnerableTime = 0;
        p.hurt(new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(art), this), (float) (p.getMaxHealth() * anteil));
    }

    /**
     * Entfernt einen Effekt vom Ziel einer Aufgabe, ausser er wird gerade entfernt (der Erfolg kam aus Milch oder
     * cleanse heraus: ein zweites removeEffect wuerde die Effekt-Schleife des Spielers abbrechen).
     */
    protected static void effektWeg(LivingEntity t, Holder<MobEffect> effekt) {
        if (!AufgabenErkennung.wirdEntfernt(t, effekt)) t.removeEffect(effekt);
    }

    /** Ist der Schaden ein Zauber der Iron's-Schule {@code schule} (z. B. "fire", "ice")? */
    public static boolean schule(DamageSource s, String schule) {
        return s.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals("irons_spellbooks")
                && k.location().getPath().equals(schule + "_magic")).orElse(false);
    }

    /** Feuer-Treffer: Feuerschaden, brennende Projektile (Feuerpfeil) oder Iron's Feuer-Schule. */
    public static boolean feuer(DamageSource s) {
        return s.is(DamageTypeTags.IS_FIRE) || schule(s, "fire") || (s.getDirectEntity() != null && s.getDirectEntity() != s.getEntity() && s.getDirectEntity().isOnFire());
    }

    /** Eis-Treffer: Frostschaden oder Iron's Eis-Schule. */
    public static boolean eis(DamageSource s) {
        return s.is(DamageTypeTags.IS_FREEZING) || schule(s, "ice");
    }

    /** Schaden ueber die Schule des Bosses (Iron's), damit dessen Resistenzen helfen; sonst Mob-Angriff. */
    public DamageSource schulSchaden() {
        ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", schule() + "_magic"));
        return level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(key)
                .<DamageSource>map(h -> new DamageSource(h, this))
                .orElseGet(() -> damageSources().mobAttack(this));
    }

    /** Schaden mit magischem Anteil: Eine Immunitaet gegen die Schule des Bosses hilft nur gegen den Rest. */
    public void treffe(ServerPlayer p, float menge) {
        float m = KataklysmenConfig.MAGIE_ANTEIL.get().floatValue(), vorher = p.getHealth() + p.getAbsorptionAmount();
        if (menge * (1 - m) > 0) p.hurt(schulSchaden(), menge * (1 - m));
        p.invulnerableTime = 0;
        if (menge * m > 0) p.hurt(damageSources().indirectMagic(this, this), menge * m);
        // Kam etwas an, dann wenigstens so viel, dass man es merkt
        double verlust = vorher - p.getHealth() - p.getAbsorptionAmount(), soll = Skalierung.mindestTreffer(stufe) * mehrSchaden() * mindestFaktor() * Math.min(1.2, menge / Math.max(1f, schaden()));
        if (verlust > 0 && p.isAlive() && verlust < soll * p.getMaxHealth()) ohneSchutz(p, soll - verlust / p.getMaxHealth(), ZERMALMT);
    }

    /** Wie {@link #treffe}, aber nie toedlich (Misserfolg, Zonen: stoppt bei debuffMinLeben). */
    public void treffeSicher(ServerPlayer p, float menge) {
        float m = KataklysmenConfig.MAGIE_ANTEIL.get().floatValue();
        Debuffs.hurt(p, schulSchaden(), menge * (1 - m));
        p.invulnerableTime = 0;
        Debuffs.hurt(p, damageSources().indirectMagic(this, this), menge * m);
    }

    public float schaden() {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    /** Laeuft gerade ein echter Treffer? Nur er darf den Boss toeten. */
    private boolean imTreffer;
    private int abgewehrt = -1;

    private boolean echt(DamageSource s, float menge) {
        boolean vorher = imTreffer;
        imTreffer = true;
        try {
            return super.hurt(s, menge);
        } finally {
            imTreffer = vorher;
        }
    }

    /**
     * Manche Effekte toeten ohne Treffer: "Executing" aus Apotheosis setzt das Leben unter 15 bis 25 Prozent auf 0 und
     * ruft {@link #die}. Beim Boss waere damit die ganze letzte Phase weg, deshalb wirkt es bei ihm nicht.
     */
    @Override
    public void setHealth(float leben) {
        if (leben <= 0 && kampf != null && !imTreffer && !level().isClientSide && getHealth() > 0) {
            abgewehrt = tickCount;
            return;
        }
        super.setHealth(leben);
    }

    /** Sieg nur beim ersten echten Tod: nicht, wenn ein anderer Mod den Tod abbricht, und nicht zweimal (Beute). */
    @Override
    public void die(DamageSource s) {
        if (abgewehrt == tickCount && getHealth() > 0 && !imTreffer) return;
        boolean schonTot = dead;
        super.die(s);
        if (schonTot || !dead || !(level() instanceof ServerLevel l)) return;
        bahn = null;
        beginne(Ablauf.STERBEN, Math.round(KataklysmenConfig.STERBEN_SEK.get() * 20));
        geplant.clear();
        wellen.clear();
        teileWeg(l);
        stirbt(l);
        if (kampf != null && !kampf.istBesiegt()) {
            fensterAbbrechen(l);
            kampf.berichten(l, KampfBericht.Ausgang.SIEG);
            kampf.besiegt();
            de.fantasyserver.kataklysmen.item.EventMaterial.bossBeute(l.getServer(), kampf);
        }
        leiste.setProgress(0f);
        panzerLeiste.setVisible(false);
        Kataklysmen.LOGGER.info("Kataklysmen: {} besiegt", getType().getDescriptionId());
    }

    /** Das Sterben fuehrt {@link #sterben}: Vanilla wuerde den Boss kippen, rot faerben und nach einer Sekunde entfernen. */
    @Override
    protected void tickDeath() {}

    /** Der Boss zerfaellt (animation.&lt;boss&gt;.sterben), danach verschwindet er. */
    private void sterben(ServerLevel l) {
        double h = getBbHeight();
        if (jetzt < abschnittBis) {
            if (jetzt % 3 == 0) l.sendParticles(abschnittPartikel(), getX(), getY() + h / 2, getZ(), 10, getBbWidth() / 2, h / 4, getBbWidth() / 2, 0.05);
            if (jetzt % 10 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3f, 0.5f + random.nextFloat() * 0.2f);
            return;
        }
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + h / 2, getZ(), 1, 0, 0, 0, 0);
        l.sendParticles(abschnittPartikel(), getX(), getY() + h / 2, getZ(), 120, getBbWidth(), h / 3, getBbWidth(), 0.2);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5f, 0.5f);
        remove(RemovalReason.KILLED);
    }

    private void teileWeg(ServerLevel l) {
        if (ebenen() != null) ebenen().ende();
        diener.alleWeg(l);
        for (UUID id : teile) {
            Entity a = l.getEntity(id);
            if (a == null) continue;
            if (ablauf() == Ablauf.STERBEN) l.sendParticles(ParticleTypes.POOF, a.getX(), a.getY() + a.getBbHeight() / 2, a.getZ(), 8, a.getBbWidth() / 2, a.getBbHeight() / 4, a.getBbWidth() / 2, 0.02);
            a.discard();
        }
        teile.clear();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel l) teileWeg(l);
        leiste.removeAllPlayers();
        panzerLeiste.removeAllPlayers();
        super.remove(reason);
    }

    // ------------------------------------------------------------------ Hilfen

    public List<ServerPlayer> lebende(ServerLevel l) {
        return kampf == null ? List.of() : Arena.spielerImSlot(l, kampf);
    }

    @Nullable
    protected ServerPlayer naechster(ServerLevel l) {
        ServerPlayer best = null;
        double bd = Double.MAX_VALUE;
        for (ServerPlayer p : lebende(l)) {
            double d = p.distanceToSqr(this);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    /** Der Koerper dreht sich mit begrenztem Tempo zu dieser Stelle, der Kopf schaut voraus. Bei einem Schlag bleibt er stehen. */
    protected void blicke(@Nullable Vec3 ort) {
        if (ort == null) return;
        Vec3 d = ort.subtract(getX(), getY() + augen(), getZ());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f, tempo = jetzt < blickFestBis ? 0f : drehTempo();
        setYRot(Mth.approachDegrees(getYRot(), yaw, tempo));
        yBodyRot = getYRot();
        float kopf = getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -65f, 65f);
        yHeadRot = Mth.approachDegrees(yHeadRot, kopf, 14f);
        setXRot(Mth.approachDegrees(getXRot(), Mth.clamp((float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG), -50f, 50f), 6f));
    }

    /** Dieser Spieler wird angesehen, bis ein anderes Ziel gilt (null = immer der naechste). */
    protected void blickZiel(@Nullable ServerPlayer p) {
        blickZiel = p == null ? null : p.getUUID();
    }

    /** Der Spieler, dem der Boss gerade zugewandt ist. */
    @Nullable
    protected ServerPlayer gegenueber(ServerLevel l) {
        if (blickZiel != null && l.getEntity(blickZiel) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator()) return p;
        return naechster(l);
    }

    /** Sofort zu dieser Stelle gedreht (fuer den Beginn eines gerichteten Schlags). */
    protected void wende(Vec3 ort) {
        float yaw = (float) (Mth.atan2(ort.z - getZ(), ort.x - getX()) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        yBodyRot = yaw;
    }

    /** Solange dreht sich der Koerper nicht: Ein Schlag trifft dort, wo die Warnung liegt. */
    protected void blickFest(int ticks) {
        blickFestBis = Math.max(blickFestBis, jetzt + ticks);
    }

    protected boolean blickIstFest() {
        return jetzt < blickFestBis;
    }

    /** Der Koerper folgt der Drehung des Servers; Vanilla liesse ihn dem Kopf hinterherlaufen. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = getYRot();
            }
        };
    }

    // ------------------------------------------------------------------ Bewegung

    /** Sprung oder Sturz: in {@code ticks} auf einem Bogen zum Ziel, dann {@code danach}. */
    protected void springe(Vec3 nach, double bogen, int ticks, Runnable danach) {
        bahn = new Bahn(position(), nach, bogen, GLEICH, jetzt, jetzt + Math.max(1, ticks), danach, ursache());
        schwung = Vec3.ZERO;
    }

    /** Geradewegs zum Ziel mit diesem Verlauf (Aufstieg, Sturz), dann {@code danach}. */
    protected void fahre(Vec3 nach, int ticks, DoubleUnaryOperator verlauf, Runnable danach) {
        bahn = new Bahn(position(), nach, 0, verlauf, jetzt, jetzt + Math.max(1, ticks), danach, ursache());
        schwung = Vec3.ZERO;
    }

    /** Laeuft gerade ein Sprung? */
    public boolean unterwegs() {
        return bahn != null;
    }

    private void bahnFuehren() {
        Bahn b = bahn;
        double t = Mth.clamp((jetzt - b.ab) / (double) (b.bis - b.ab), 0, 1);
        setPos(b.von.lerp(b.nach, b.verlauf.applyAsDouble(t)).add(0, b.bogen * 4 * t * (1 - t), 0));
        setDeltaMovement(Vec3.ZERO);
        if (t < 1) return;
        bahn = null;
        unter(b.ursache, b.danach);
    }

    /** Schwebt mit Traegheit zum Ziel: beschleunigt, bremst vor dem Ziel ab und zieht Kurven statt Ecken. */
    protected void fliege(Vec3 ziel, double hoechstens, double beschleunigung) {
        Vec3 d = ziel.subtract(position());
        double weit = d.length();
        Vec3 soll = weit < 0.05 ? Vec3.ZERO : d.scale(Math.min(hoechstens, weit * 0.14) / weit), diff = soll.subtract(schwung);
        double k = diff.length();
        schwung = k <= beschleunigung ? soll : schwung.add(diff.scale(beschleunigung / k));
        setPos(position().add(schwung));
        setDeltaMovement(Vec3.ZERO);
    }

    /** Momentane Geschwindigkeit aus {@link #fliege}. */
    protected Vec3 schwung() {
        return schwung;
    }

    /**
     * Ein Schritt am Boden zum Ziel: hoechstens einen Block hoch oder tief, nicht durch Mauern, an Hindernissen entlang.
     * @param watet laeuft durch Lava (die Fuesse stehen dann auf ihrem Grund)
     * @return false = es geht nicht weiter
     */
    protected boolean gehe(Vec3 ziel, double tempo, boolean watet) {
        double x = ziel.x - getX(), z = ziel.z - getZ(), weit = Math.hypot(x, z);
        if (weit < 0.2) return true;
        if (Double.isNaN(stand(getX(), getZ(), watet))) return false;
        double s = Math.min(tempo, weit), richtung = Math.atan2(z, x);
        for (double w : new double[]{0, 0.6, -0.6, 1.2, -1.2}) {
            double nx = getX() + Math.cos(richtung + w) * s, nz = getZ() + Math.sin(richtung + w) * s, y = stand(nx, nz, watet);
            if (Double.isNaN(y)) continue;
            setPos(nx, getY() + Mth.clamp(y - getY(), -0.35, 0.3), nz);
            setDeltaMovement(Vec3.ZERO);
            return true;
        }
        return false;
    }

    /**
     * Ein gerader Weg am Boden. @param prallt an seinem Ende steht etwas im Weg (Pfeiler, Mauer), sonst hoert der Boden auf oder
     * die Strecke ist um
     */
    protected record Strecke(double weit, Vec3 ende, boolean prallt) {}

    /** Wie weit er von hier in dieser Richtung auf derselben Ebene rennen kann, hoechstens {@code weit} Bloecke. */
    protected Strecke strecke(Vec3 richtung, double weit, boolean watet) {
        Vec3 v = richtung.multiply(1, 0, 1).normalize(), ende = position();
        double w = 0;
        while (w + 0.5 <= weit) {
            double x = getX() + v.x * (w + 0.5), z = getZ() + v.z * (w + 0.5), y = stand(x, z, watet);
            if (Double.isNaN(y)) {
                AABB vorn = getDimensions(getPose()).makeBoundingBox(x, getY(), z).deflate(0.35, 0, 0.35);
                return new Strecke(w, ende, !level().noCollision(this, new AABB(vorn.minX, getY() + 1.3, vorn.minZ, vorn.maxX, vorn.maxY, vorn.maxZ)));
            }
            ende = new Vec3(x, y, z);
            w += 0.5;
        }
        return new Strecke(w, ende, false);
    }

    /**
     * Steht still: Die Fuesse folgen dem Boden, falls er sich unter ihm aendert (Lava wird wieder Stein, eine Bruecke bricht weg).
     * Steckt der Koerper in etwas fest, weil er gewachsen oder etwas eingestuerzt ist, rueckt er ausserhalb seiner Schlaege langsam heraus.
     */
    protected void stehe(boolean watet) {
        double x = getX(), z = getZ(), y = stand(x, z, watet);
        if (Double.isNaN(y)) {
            double unten = Boden.unter(level(), x, getY() + 1.2, z, 40), tief = getY() - unten;
            if (tief > 1.3) {
                Vec3 ab = new Vec3(x, watet && Boden.lava(level(), new Vec3(x, unten, z)) ? unten - 0.9 : unten, z);
                fahre(ab, Math.max(4, (int) Math.round(Math.sqrt(tief) * 5)), STUERZEND, () -> gelandet(tief));
                return;
            }
            if (angreifbar() && !aktionName().isEmpty()) return;
            Vec3 q = ausweg(watet);
            if (q == null) return;
            double weit = Math.hypot(q.x - x, q.z - z), s = Math.min(1, 0.14 / Math.max(0.01, weit));
            x += (q.x - x) * s;
            z += (q.z - z) * s;
            y = boden(x, z, watet);
            if (Double.isNaN(y)) y = getY();
        }
        if (x != getX() || z != getZ() || Math.abs(y - getY()) > 0.01) setPos(x, getY() + Mth.clamp(y - getY(), -0.35, 0.3), z);
    }

    /** Er ist mit dem Boden unter sich abgestuerzt und schlaegt auf. */
    private void gelandet(double tief) {
        if (!(level() instanceof ServerLevel l)) return;
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 4f, 0.4f);
        l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 24, 1.5, 0.1, 1.5, 0.06);
        beben(Math.min(1.4, 0.4 + tief * 0.12), 30, 14);
    }

    /** Die naechste Stelle, an der er stehen kann. */
    @Nullable
    private Vec3 ausweg(boolean watet) {
        for (double r = 0.4; r <= 6; r += 0.4) for (int i = 0; i < 16; i++) {
            double x = getX() + Math.cos(i * Math.PI / 8) * r, z = getZ() + Math.sin(i * Math.PI / 8) * r, y = stand(x, z, watet);
            if (!Double.isNaN(y)) return new Vec3(x, y, z);
        }
        return null;
    }

    /** Standhoehe an dieser Stelle, {@code NaN} = der Boss kann dort nicht stehen. */
    protected double stand(double x, double z, boolean watet) {
        double y = boden(x, z, watet);
        if (Double.isNaN(y)) return y;
        AABB raum = getDimensions(getPose()).makeBoundingBox(x, y, z).deflate(0.35, 0, 0.35);
        return level().noCollision(this, new AABB(raum.minX, y + 1.1, raum.minZ, raum.maxX, raum.maxY, raum.maxZ)) ? y : Double.NaN;
    }

    /** Der hoechste Boden unter seinen Fuessen, hoechstens einen Schritt hoch oder tief. */
    private double boden(double x, double z, boolean watet) {
        double r = getBbWidth() * 0.35, y = Double.NaN;
        for (int i = 0; i < 5; i++) {
            double px = x + (i == 1 ? r : i == 2 ? -r : 0), pz = z + (i == 3 ? r : i == 4 ? -r : 0), b = Boden.unter(level(), px, getY() + 1.2, pz, 3);
            if (!Double.isNaN(b) && Boden.lava(level(), new Vec3(px, b, pz))) b = watet ? b - 0.9 : Double.NaN;
            if (Double.isNaN(b) || b < getY() - 1.3) {
                if (i == 0) return Double.NaN;
                continue;
            }
            y = Double.isNaN(y) ? b : Math.max(y, b);
        }
        return y;
    }

    /** Der Boden unter dem Boss. */
    protected Vec3 fuss() {
        double y = Boden.unter(level(), getX(), getY() + 1.2, getZ(), 40);
        return new Vec3(getX(), Double.isNaN(y) ? getY() : y, getZ());
    }

    @Nullable
    protected ServerPlayer ziel(ServerLevel l, AufgabeFenster f) {
        if (f.ziel == null) return null;
        return l.getEntity(f.ziel) instanceof ServerPlayer p && p.isAlive() ? p : null;
    }

    protected double kampfBodenY() {
        return kampf != null ? kampf.origin.getY() + 1 : getY() - 8;
    }

    public static boolean hatEffekt(LivingEntity e, String irons) {
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", irons))
                .map(e::hasEffect).orElse(false);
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
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
