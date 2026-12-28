package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Boden;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.boss.Grossangriff;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.net.KampfEffekt.Art;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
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
import net.minecraft.world.damagesource.DamageTypes;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Das Sturmauge (Abschnitt 17.3). Ein Auge in einem Wirbel aus Wolken mit vier Wolkenarmen als Teil-Entities. Es kreist im
 * freien Luftraum zwischen den Wrackteilen auf der Hoehe seines Ziels, steigt und sinkt mit ihm und stuerzt sich auf jede Ebene.
 * Schule Blitz: resistent gegen Blitz, schwach gegen Eis.
 * <ul>
 * <li>Phase 1: Blitze (nur unter freiem Himmel), Windstoesse, Schlaege eines Arms, Sturzflug. Nach dem Sturz haengt es benommen
 * am Boden, ein Arm bleibt nach dem Schlag liegen: Dann erreicht man es mit dem Schwert.</li>
 * <li>Phase 2: Es reisst das Dach vom Haus, die Truemmer kreisen um es. Dazu Blitzketten, zwei Arme, mehr Blitze.</li>
 * <li>In allen Phasen sucht es sich ein Stockwerk der Arena, haelt neben einem Wrack und laedt das verlassene auf ({@link #spannung}).</li>
 * <li>Phase 3: Die Steinbruecke und die Mitte des Platzes brechen, vier Schollen steigen auf. Ein Strahl streicht ueber eine ganze Ebene, der Boden laedt die Spieler auf, und Ladung
 * an einem Blitzableiter schlaegt in den Boss zurueck.</li>
 * </ul>
 */
public class SturmaugeEntity extends AufgabenBoss {
    /** Zusatz-Flag: Es fliegt zu einem anderen Platz. */
    public static final int FLIEGT = 8;
    static final int ARME = 4;
    /** Die Pupille ueber den Fuessen. */
    private static final double AUGE = 2.75;
    private static final BlockState[] SPLITTER = {Blocks.SEA_LANTERN.defaultBlockState(), Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState(), Blocks.CYAN_TERRACOTTA.defaultBlockState()};
    private static final int WIND = 0xDDEBEA, FUNKE = 0xFFE27A;
    private static final BlockState BLITZSTEIN = Blocks.SEA_LANTERN.defaultBlockState();

    /** Ort, um den es kreist, und wann es den naechsten sucht. */
    @Nullable private Vec3 platz;
    private long naechsterPlatz;
    /** Hier steht es waehrend eines gerichteten Angriffs still. */
    @Nullable private Vec3 halt;
    /** Nach dem Sturzflug haengt es bis dahin am Boden. */
    private long stecktBis = -1;
    /** Im Phasenwechsel schaut es dorthin, wo gleich etwas bricht. */
    @Nullable private Vec3 schauplatz;
    @Nullable private UUID nahArm;
    /** Ein Treffer auf einen Arm wird gerade weitergegeben: Er zaehlt nicht als Treffer ins Auge. */
    private boolean weitergegeben;

    public SturmaugeEntity(EntityType<? extends SturmaugeEntity> type, Level level) {
        super(type, level, Component.translatable("entity.kataklysmen.sturmauge"), BossEvent.BossBarColor.GREEN,
                Component.translatable("kataklysmen.boss.wolkenpanzer"));
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected String figur() {
        return "sturmauge";
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ATTACK_DAMAGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    /** Erzeugt den Boss am Slot (BossFight.SPAWNER). */
    public static void registriere() {
        BossFight.SPAWNER.put(EventType.STURMFRONT, SturmaugeEntity::spawn);
    }

    /** Es senkt sich aus den Wolken in die Mitte des Wrackfelds. */
    @Nullable
    public static SturmaugeEntity spawn(ServerLevel level, BossFight f) {
        SturmaugeEntity b = ModRegistry.STURMAUGE.get().create(level);
        if (b == null) return null;
        b.setKampf(f);
        b.skaliere(f.n(), f.weltstufe());
        SturmaugeArena ar = b.arena();
        Vec3 p = ar == null ? Vec3.atBottomCenterOf(f.origin.above()) : ar.ort("auftritt"), unten = ar == null ? p : ar.ort("mitte");
        b.platz = unten;
        b.moveTo(p.x, p.y, p.z, 180f, 0f);
        level.addFreshEntity(b);
        if (p.distanceTo(unten) > 1) b.fahre(unten, b.abschnittMarke("oben"), BREMSEND, () -> {});
        for (int i = 0; i < ARME; i++) {
            SturmaugeArm a = ModRegistry.STURMAUGE_ARM.get().create(level);
            if (a == null) continue;
            a.boss = b.getUUID();
            a.moveTo(p.x, p.y + 1, p.z, i * 90f, 0f);
            level.addFreshEntity(a);
            b.teile.add(a.getUUID());
            f.registriereTeil(a);
        }
        level.playSound(null, unten.x, unten.y, unten.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 4f, 0.6f);
        if (ar != null) b.spaeterFest(b.abschnittMarke("bruellt"), () -> {
            level.playSound(null, b.getX(), b.getY(), b.getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4f, 1.5f);
            for (Vec3 q : ar.orte("arm")) if (b.random.nextInt(2) == 0) Blitz.sichtbar(level, q);
            b.beben(1.0, 60, 24);
        });
        return b;
    }

    @Override
    protected KataklysmenConfig.BossWerte werte() {
        return KataklysmenConfig.STURMAUGE_WERTE;
    }

    @Override
    protected double phase2Ab() {
        return KataklysmenConfig.STURMAUGE_PHASE2_AB.get();
    }

    @Override
    protected double phase3Ab() {
        return KataklysmenConfig.STURMAUGE_PHASE3_AB.get();
    }

    @Override
    protected String schule() {
        return "lightning";
    }

    @Override
    protected boolean resistent(DamageSource s) {
        return s.is(DamageTypes.LIGHTNING_BOLT) || schule(s, "lightning");
    }

    @Override
    protected boolean schwach(DamageSource s) {
        return eis(s);
    }

    @Nullable
    SturmaugeArena arena() {
        return kampf != null && kampf.layout instanceof SturmaugeArena a ? a : null;
    }

    /** Die Pupille in der Welt. */
    private Vec3 auge() {
        return position().add(0, AUGE, 0);
    }

    // ------------------------------------------------------------------ Bewegung

    /** Es kreist um seinen Platz und sucht sich alle paar Sekunden einen neuen auf der Hoehe seines Ziels. */
    @Override
    protected void bewegen(ServerLevel l) {
        ServerPlayer p = gegenueber(l);
        if (jetzt < stecktBis) return;
        if (platz == null) platz = position();
        // Von einer gesperrten Ebene muss es weg, auch mitten in einer Aufgabe
        SturmaugeArena hier = arena();
        if (blickIstFest() && !(hier != null && jetzt >= geladenAb - 60 && !geladen.isEmpty() && aufGesperrter(hier))) {
            // Steigt ihm beim Umbau eine Scholle in den Leib, weicht es auf den naechsten freien Platz aus
            if (halt == null || stock != null && jetzt % 5 == 0 && !bahnFrei(l, halt, halt)) {
                Vec3 w = stock == null || bahnFrei(l, position(), position()) ? position() : wegpunkt(l);
                halt = w != null ? w : platz;
            }
        } else halt = null;
        stockwerkeFuehren(l);
        if (p != null && jetzt >= naechsterPlatz && jetzt >= pauseBis && angreifbar() && halt == null) {
            platz = neuerPlatz(p);
            naechsterPlatz = jetzt + 100 + random.nextInt(70);
        }
        int ph = phase();
        double w = jetzt * (0.03 + 0.012 * ph), r = angelegt ? 0.35 : 1.0 + 0.5 * ph;
        Vec3 naechster = halt != null ? halt : wegpunkt(l);
        fliege(naechster != null ? naechster : platz.add(Math.cos(w) * r, Math.sin(w * 0.7) * (angelegt ? 0.3 : 0.6), Math.sin(w) * r), 0.5 + 0.12 * ph, 0.045);
        boolean fliegt = schwung().length() > 0.26;
        if (fliegt != hat(FLIEGT)) {
            flag(FLIEGT, fliegt);
            fliegtSeit = jetzt;
        }
        if (ablauf() == Ablauf.WECHSEL && schauplatz != null) blicke(schauplatz);
        else if (p != null) blicke(p.getEyePosition());
    }

    private long fliegtSeit;

    /** Zwischenstationen zum Platz, damit es um die Wracks herum fliegt und nicht hindurch. */
    private final List<Vec3> weg = new ArrayList<>();
    @Nullable private Vec3 wegZu;

    /** Die naechste Zwischenstation, {@code null} = freie Bahn zum Platz. */
    @Nullable
    private Vec3 wegpunkt(ServerLevel l) {
        SturmaugeArena a = arena();
        if (a == null || stock == null || platz == null) return null;
        if (!platz.equals(wegZu)) {
            wegZu = platz;
            weg.clear();
            long ab = System.nanoTime();
            weg.addAll(route(l, a, position(), platz));
            long ms = (System.nanoTime() - ab) / 1_000_000;
            if (ms > 15) de.fantasyserver.kataklysmen.Kataklysmen.LOGGER.debug("Sturmauge: Wegsuche {} ms", ms);
        }
        // Von weitem anfliegen und in der Kurve schon zum uebernaechsten Punkt
        while (!weg.isEmpty() && position().distanceTo(weg.get(0)) < 1.2) weg.remove(0);
        return weg.isEmpty() ? null : weg.get(0);
    }

    /** Passt es auf der geraden Strecke ueberall durch? Unten darf es etwas streifen. */
    private boolean bahnFrei(ServerLevel l, Vec3 von, Vec3 nach) {
        int n = Math.max(1, (int) Math.ceil(von.distanceTo(nach)));
        for (int i = 1; i <= n; i++) {
            Vec3 p = von.lerp(nach, i / (double) n);
            if (!l.noCollision(getDimensions(getPose()).makeBoundingBox(p.x, p.y, p.z).deflate(0.3, 0, 0.3).contract(0, -1, 0))) return false;
        }
        return true;
    }

    /** Kuerzester Weg ueber die freien Plaetze der Arena, ein grobes Raster und die Luft darueber (A*), leer = geradeaus. */
    private List<Vec3> route(ServerLevel l, SturmaugeArena a, Vec3 von, Vec3 nach) {
        if (bahnFrei(l, von, nach)) return List.of();
        List<Vec3> k = new ArrayList<>(List.of(von, nach));
        k.addAll(a.orte("schwebe"));
        for (SturmaugeArena.Stock s : SturmaugeArena.Stock.values()) k.addAll(a.orte((a.umgebaut() ? "anlege3_" : "anlege_") + s.id()));
        Vec3 o = Vec3.atBottomCenterOf(a.ursprung());
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y : new int[]{6, 13}) k.add(o.add(x * 11, y, z * 11));
        double hoch = a.ursprung().getY() + 24;
        k.add(new Vec3(von.x, hoch, von.z));
        k.add(new Vec3(nach.x, hoch, nach.z));
        double[] weit = new double[k.size()];
        int[] vor = new int[k.size()];
        boolean[] fertig = new boolean[k.size()];
        java.util.Arrays.fill(weit, Double.MAX_VALUE);
        weit[0] = 0;
        while (true) {
            int i = -1;
            for (int j = 0; j < weit.length; j++) if (!fertig[j] && weit[j] < Double.MAX_VALUE && (i < 0 || weit[j] + k.get(j).distanceTo(nach) < weit[i] + k.get(i).distanceTo(nach))) i = j;
            if (i < 0) return List.of();
            if (i == 1) break;
            fertig[i] = true;
            for (int j = 1; j < weit.length; j++) {
                double d = weit[i] + k.get(i).distanceTo(k.get(j));
                if (fertig[j] || d >= weit[j] || !bahnFrei(l, k.get(i), k.get(j))) continue;
                weit[j] = d;
                vor[j] = i;
            }
        }
        List<Vec3> r = new ArrayList<>();
        for (int i = vor[1]; i != 0; i = vor[i]) r.add(0, k.get(i));
        return r;
    }

    @Override
    protected float drehTempo() {
        return 9f;
    }

    /** Ein anderer Platz im freien Luftraum, bevorzugt auf Augenhoehe mit dem Ziel. */
    private Vec3 neuerPlatz(ServerPlayer p) {
        SturmaugeArena a = arena();
        Vec3 wahl = platz;
        double bester = -1;
        if (a != null && stock != null) return anlegeplatz(a, p.position());
        for (Vec3 q : a == null ? List.<Vec3>of() : a.orte("schwebe")) {
            if (q.distanceToSqr(platz) < 1) continue;
            double hoch = Math.abs(q.y - p.getY() - 1), w = hoch < 2.6 ? 5 : hoch < 5 ? 1.5 : 0.15;
            if (Math.hypot(q.x - p.getX(), q.z - p.getZ()) > 5) w *= 1.6;
            double los = Math.pow(random.nextDouble(), 1 / w);
            if (los > bester) {
                bester = los;
                wahl = q;
            }
        }
        return wahl;
    }

    // ------------------------------------------------------------------ Stockwerke

    /** So lange warnt es, bevor ein Stockwerk unter Spannung steht; so lange haelt es sich auf einem auf (Phase 1 bis 3). */
    private static final int SPANNUNG_WARNUNG = 120, FELD_TAKT = 10;
    private static final int[] BLEIBT = {380, 330, 300};
    private static final double FELD_R = 12;

    /** Sein Stockwerk; {@code null} = diese Arena hat keine. */
    @Nullable private SturmaugeArena.Stock stock;
    private long wechselAb;
    /** Haelt es neben einem Wrack? Dann kreist es kaum, damit es nicht hineinragt. */
    private boolean angelegt;
    /** Stockwerke unter Spannung (oder kurz davor) und ab wann. */
    private final Set<SturmaugeArena.Stock> geladen = EnumSet.noneOf(SturmaugeArena.Stock.class);
    private long geladenAb;

    /** Eine Flaeche mit Zeichen: Nur wer lange genug auf einer stand, nimmt Schaden. */
    private record Feld(Vec3 mitte, long seit, long bis) {
        boolean deckt(Vec3 p, double rand) {
            return Math.abs(p.y - mitte.y) < 2.2 && Math.hypot(p.x - mitte.x, p.z - mitte.z) <= FELD_R - rand;
        }
    }
    private final List<Feld> felder = new ArrayList<>();

    /** Das Stockwerk, auf dem es sich gerade aufhaelt, {@code null} = keine Stockwerke. Fuer Tests. */
    @Nullable
    public SturmaugeArena.Stock stockwerk() {
        return stock;
    }

    /** Steht dieses Stockwerk gerade unter Spannung? */
    public boolean geladen(SturmaugeArena.Stock s) {
        return geladen.contains(s) && jetzt >= geladenAb;
    }

    /** Ist dieses Stockwerk gesperrt, auch wenn erst gewarnt wird? */
    public boolean gesperrt(SturmaugeArena.Stock s) {
        return geladen.contains(s);
    }

    /** Darf es jetzt die Ebene wechseln? Nicht im Sturzflug, beim Umbau oder im Himmelssturz. Fuer Tests. */
    public boolean wechseltJetzt() {
        return angreifbar() && jetzt >= stecktBis && jetzt >= pauseBis && himmelBis < jetzt;
    }

    @Override
    @Nullable
    protected String muss() {
        return stock != null && jetzt >= wechselAb && himmelBis < jetzt ? "spannung" : null;
    }

    /** Solange alle klettern muessen, legt es nichts obendrauf. */
    @Override
    protected boolean nichtsObendrauf() {
        return !geladen.isEmpty() && jetzt < geladenAb + 30;
    }

    /** Ist es selbst noch auf einer Ebene, die es gesperrt hat? Schwebt es an seinem Platz, zaehlt der, nicht das Schaukeln. */
    private boolean aufGesperrter(SturmaugeArena a) {
        double y = platz != null && position().distanceTo(platz) < 3 ? platz.y : getY();
        return geladen.contains(a.stock(y));
    }

    /**
     * Plaetze auf seinem Stockwerk. Unten schwebt es wirklich dicht ueber dem Platz: Haelt es sich hoeher, sieht es aus, als waere es noch auf der
     * mittleren Ebene.
     */
    private List<Vec3> plaetze(SturmaugeArena a) {
        String vor = a.umgebaut() ? "anlege3_" : "anlege_";
        List<Vec3> r = new ArrayList<>(a.orte(vor + stock.id()));
        if (stock == SturmaugeArena.Stock.UNTEN) {
            r.addAll(a.orte("schwebe"));
            r.removeIf(q -> q.y - a.ursprung().getY() > UNTEN_HOCH);
        }
        r.removeIf(q -> a.stock(q.y) != stock);
        return r;
    }

    private static final double UNTEN_HOCH = 4.5;

    private Vec3 anlegeplatz(SturmaugeArena a, Vec3 beim) {
        List<Vec3> orte = plaetze(a);
        if (orte.isEmpty()) return platz;
        Vec3 wahl = platz;
        double bester = -1;
        for (Vec3 q : orte) {
            if (q.distanceToSqr(platz) < 1 && orte.size() > 1) continue;
            double weit = Math.hypot(q.x - beim.x, q.z - beim.z), w = weit < 4 ? 1.2 : weit < 16 ? 3 : weit < 28 ? 1.2 : 0.4, los = Math.pow(random.nextDouble(), 1 / w);
            if (los > bester) {
                bester = los;
                wahl = q;
            }
        }
        return wahl;
    }

    /**
     * Das Auge wechselt das Stockwerk und laedt das verlassene auf: Nach der Warnung steht dort alles unter Spannung, bis es wieder
     * wechselt. Die Sprungfelder werfen dann die Spieler hinauf oder hinunter zu ihm. Ab Phase 3 bleibt der Rand unten immer geladen.
     */
    public void spannung(ServerLevel l) {
        SturmaugeArena a = arena();
        if (a == null || stock == null) return;
        SturmaugeArena.Stock alt = stock;
        feldAus();
        stock = switch (phase()) {
            case 1 -> alt == SturmaugeArena.Stock.UNTEN ? SturmaugeArena.Stock.MITTE : SturmaugeArena.Stock.UNTEN;
            case 2 -> alt == SturmaugeArena.Stock.OBEN ? random.nextInt(3) == 0 ? SturmaugeArena.Stock.UNTEN : SturmaugeArena.Stock.MITTE : SturmaugeArena.Stock.OBEN;
            default -> alt == SturmaugeArena.Stock.MITTE ? SturmaugeArena.Stock.OBEN : SturmaugeArena.Stock.MITTE;
        };
        // Gibt es dort keinen Platz fuer es, bleibt es und sperrt nichts
        if (plaetze(a).isEmpty()) {
            stock = alt;
            wechselAb = jetzt + 200;
            return;
        }
        geladen.add(alt);
        if (phase() >= 3) geladen.add(SturmaugeArena.Stock.UNTEN);
        geladenAb = jetzt + SPANNUNG_WARNUNG;
        wechselAb = geladenAb + BLEIBT[phase() - 1];
        List<ServerPlayer> alle = lebende(l);
        platz = anlegeplatz(a, alle.isEmpty() ? position() : alle.get(random.nextInt(alle.size())).position());
        angelegt = true;
        naechsterPlatz = geladenAb + 60;
        schlage("ladung", 12);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 6f, 0.5f);
        for (ServerPlayer p : alle) {
            p.playNotifySound(SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.2f, 0.7f);
            p.displayClientMessage(Component.translatable("kataklysmen.sturm.spannung." + alt.id() + "." + stock.id()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
        }
    }

    private void feldAus() {
        geladen.clear();
        felder.clear();
        SturmaugeArena a = arena();
        if (a != null) a.felderEntladen();
    }

    /** Der Boden, auf oder dicht ueber dem ein Spieler gerade ist. Ein Huepfer hilft nicht, ein Aufwind schon. */
    @Nullable
    private Vec3 bodenVon(ServerLevel l, ServerPlayer p) {
        double y = Boden.unter(l, p.getX(), p.getY() + 0.6, p.getZ(), 2);
        return Double.isNaN(y) || p.getY() - y > 1.4 ? null : new Vec3(p.getX(), y, p.getZ());
    }

    private void stockwerkeFuehren(ServerLevel l) {
        SturmaugeArena a = arena();
        if (a == null || !a.mitStockwerken() || !angreifbar()) return;
        if (stock == null) {
            stock = SturmaugeArena.Stock.UNTEN;
            wechselAb = jetzt + BLEIBT[0];
            angelegt = true;
        }
        if (geladen.isEmpty()) return;
        // Es bleibt nie auf einer Ebene, die es sperrt: Solange es noch dort ist, schadet sie nicht, und es muss weg
        boolean selbst = aufGesperrter(a);
        if (geladen.contains(a.stock(platz.y))) platz = anlegeplatz(a, position());
        if (selbst && geladenAb - jetzt <= 1) geladenAb++;
        boolean an = jetzt >= geladenAb && !selbst;
        if (!a.umgebaut() || jetzt >= pauseBis) {
            Vec3 auge = platz;
            a.felderLaden(l, q -> geladen.contains(a.stock(q.y)), (von, q) -> Math.hypot(q.x - von.x, q.z - von.z) + 0.7 * Math.hypot(q.x - auge.x, q.z - auge.z) + (a.stock(q.y) == stock ? 0 : 40));
            if (jetzt % 20 == 0) for (SturmaugeArena.Wurf w : a.geladeneFelder()) zeichen(Art.RING, Telegraph.GRUEN, w.ort(), SturmaugeArena.FELD_R + 0.4, 0.9, 0, 20);
        }
        double staerke = Math.clamp(1 - (geladenAb - jetzt) / (double) SPANNUNG_WARNUNG, 0.1, 1);
        if (jetzt % BELAG_TAKT == 0) for (SturmaugeArena.Stock s : geladen) ebeneZeigen(l, Vec3.atLowerCornerOf(a.ursprung()), s.ab(), s.bis(), staerke);
        felder.removeIf(f -> jetzt > f.bis + 8);
        for (ServerPlayer p : lebende(l)) {
            Vec3 b = bodenVon(l, p);
            if (b == null || !geladen.contains(a.stock(b.y))) continue;
            // Zeichen legen, wo noch keins liegt oder das alte gleich endet
            if (jetzt % 3 == 0 && felder.stream().noneMatch(f -> f.deckt(b, 4) && f.bis - jetzt > 14)) {
                boolean warnt = geladenAb - jetzt > 20;
                int ticks = (int) (warnt ? geladenAb - jetzt : 50);
                // Ein Zeichen, das ein altes abloest, gilt schon so lange wie dieses
                long seit = felder.stream().filter(f -> f.deckt(b, 0)).mapToLong(f -> f.seit).min().orElse(jetzt);
                felder.add(new Feld(b, seit, jetzt + ticks));
                if (warnt) kreis(b, FELD_R, Telegraph.VIOLETT, ticks);
                else zeichen(Art.FELD, Telegraph.VIOLETT, b, FELD_R, 0, 0, ticks);
            }
            if (!an) continue;
            if (jetzt % 4 == 0) l.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.x, b.y + 0.15, b.z, 8, 2.5, 0.05, 2.5, 0.25);
            // Wer eben erst hier landete, hat noch Zeit, am Eingang mehr
            long frist = b.distanceTo(a.ort("start")) < 5 ? 60 : 20;
            if (jetzt % FELD_TAKT != 0 || felder.stream().noneMatch(f -> f.deckt(b, 0) && (jetzt - f.seit >= frist || f.seit < geladenAb - 40))) continue;
            unter("spannung", () -> {
                ohneSchutz(p, Skalierung.spannung(kampf.weltstufe()) * FELD_TAKT / 20.0, SPANNUNG);
                Aufgeladen.laden(p, 0.08f);
            });
            if (jetzt % 20 == 0) l.playSound(null, b.x, b.y, b.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 0.6f, 1.8f);
        }
    }

    /** Gerichtete Angriffe beginnen erst, wenn es an seinem Platz ist. */
    @Override
    protected boolean auswahlErlaubt() {
        // Findet es seinen Platz lange nicht, greift es eben aus dem Flug an
        return !hat(FLIEGT) || jetzt - fliegtSeit > 50;
    }

    @Override
    protected String grundhaltung() {
        return hat(LEUCHTET) ? "offen" : hat(FLIEGT) ? "fliegen" : "ruhe";
    }

    /** Der Strahl reicht weit aus dem Koerper heraus. */
    @Override
    public double sichtWeite() {
        return aktionName().equals("strahl") ? 32 : 6;
    }

    private List<SturmaugeArm> arme(ServerLevel l) {
        List<SturmaugeArm> r = new ArrayList<>();
        for (UUID id : teile) if (l.getEntity(id) instanceof SturmaugeArm a) r.add(a);
        return r;
    }

    /**
     * Freie Arme schweben zu beiden Seiten, zwei vorn unten, zwei hinten oben, und rudern: Vor dem Auge ist nie einer. Sie kommen
     * mit Verzug nach, wenn es sich dreht oder fliegt. Haengt es am Boden, schlagen sie ueber ihm.
     */
    @Override
    protected void teileFuehren(ServerLevel l) {
        List<SturmaugeArm> arme = arme(l);
        boolean unten = jetzt < stecktBis;
        for (int i = 0; i < arme.size(); i++) {
            SturmaugeArm a = arme.get(i);
            if (!a.frei()) continue;
            int seite = i % 2 == 0 ? 1 : -1;
            boolean vorn = i < 2;
            double takt = jetzt * (0.05 + 0.015 * phase()) + i * 1.9;
            Vec3 v = Vec3.directionFromRotation(0, getYRot() + seite * (float) ((vorn ? 78 : 132) + Math.sin(takt) * 12)).scale(vorn ? 6.6 : 6);
            a.bewege(position().add(v.x, (unten ? 4 : vorn ? 0 : 2.6) + Math.sin(takt * 1.3) * 0.8, v.z), ablauf() == Ablauf.AUFTRITT ? 3 : 0.7);
        }
    }

    /** Ein freier Arm, der dieser Stelle am naechsten ist. */
    @Nullable
    private SturmaugeArm freierArm(ServerLevel l, Vec3 ort) {
        SturmaugeArm best = null;
        for (SturmaugeArm a : arme(l)) if (a.frei() && (best == null || a.position().distanceToSqr(ort) < best.position().distanceToSqr(ort))) best = a;
        return best;
    }

    private static final float ARM_ANTEIL = 0.6f;

    /** Ein Treffer auf einen liegenden Arm tut dem Auge weh. */
    void armGetroffen(DamageSource s, float menge) {
        weitergegeben = true;
        try {
            hurt(s, menge * ARM_ANTEIL);
        } finally {
            weitergegeben = false;
        }
    }

    // ------------------------------------------------------------------ Phasen

    @Override
    protected void phaseGewechselt(ServerLevel l, int neu) {
        stecktBis = -1;
        feldAus();
        himmelBis = -1;
        wechselAb = jetzt + (neu == 2 ? 200 : 0);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 5f, neu == 3 ? 1.2f : 0.8f);
        for (SturmaugeArm a : arme(l)) if (!a.getUUID().equals(nahArm)) a.loslassen();
        if (abschnitteAus) return;
        SturmaugeArena a = arena();
        String teil = neu == 2 ? "dach" : "bruecke";
        int[] k = a == null ? null : a.plan().kaesten().getOrDefault(teil, List.of()).stream().findFirst().orElse(null);
        int platzt = abschnittMarke("platzt");
        if (k != null) {
            Vec3 o = Vec3.atLowerCornerOf(a.ursprung());
            schauplatz = o.add((k[0] + k[3] + 1) / 2.0, (k[1] + k[4] + 1) / 2.0, (k[2] + k[5] + 1) / 2.0);
            platz = a.naechster("schwebe", schauplatz);
            if (neu == 3 && a.mitStockwerken()) platzBricht(l, a, platzt);
            // Die Bruecke bricht unter den Fuessen: Bis dahin liegt sie rot da
            if (neu == 3) zeichen(Art.STREIFEN, Telegraph.ROT, Boden.auf(l, new Vec3(schauplatz.x, o.y + k[4] - 1, o.z + k[2])), k[5] - k[2] + 1, (k[3] - k[0] + 1) / 2.0, 0, platzt);
        }
        spaeterFest(platzt, () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4f, 1.6f);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 6f, 0.7f);
            beben(1.4, 60, 28);
            if (schauplatz == null || a == null) return;
            Blitz.sichtbar(l, schauplatz);
            if (a.einsturz(l, teil) > 0) l.playSound(null, schauplatz.x, schauplatz.y, schauplatz.z, neu == 2 ? SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR : SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5f, 0.6f);
            schauplatz = null;
        });
    }

    /** Die Mitte des Platzes bricht weg: Rot liegt sie da, gruen die vier Schollen, die gleich aufsteigen. */
    private void platzBricht(ServerLevel l, SturmaugeArena a, int platzt) {
        Vec3 m = Vec3.atBottomCenterOf(a.ursprung().above());
        kreis(m, 21, Telegraph.ROT, platzt);
        for (Vec3 p : a.orte("insel")) zeichen(Art.RING, Telegraph.GRUEN, new Vec3(p.x, m.y, p.z), 4.5, 3.6, 0, platzt);
        platz = a.ort("mitte").add(0, 4, 0);
        angelegt = true;
        int dauer = a.umbauDauer();
        pauseBis = Math.max(pauseBis, jetzt + platzt + dauer);
        wechselAb = pauseBis;
        stock = SturmaugeArena.Stock.UNTEN;
        for (ServerPlayer p : lebende(l)) p.displayClientMessage(Component.translatable("kataklysmen.sturm.bricht").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
        spaeterFest(platzt, () -> {
            a.umbau(l);
            l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8f, 0.4f);
            zeichen(Art.BEBEN, 0, m, 1.2, 50, 0, dauer);
        });
    }

    /** Einmal pro Sekunde: Ladung am liegenden Arm der Aufgabe, Phase 3 (Boden und Rueckleitung). */
    @Override
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {
        if (nahArm != null && l.getEntity(nahArm) instanceof SturmaugeArm a && a.liegt()) {
            for (ServerPlayer p : lebende) if (p.distanceTo(a) <= 4) Aufgeladen.laden(p, 0.15f);
        }
        SturmaugeArena ar = arena();
        if (stock != null && ar != null && kampf.bericht() != null) for (ServerPlayer p : lebende) kampf.bericht().ebene(ar.stock(Boden.auf(l, p.position()).y).id());
        if (phase() < 3) return;
        float boden = KataklysmenConfig.BODEN_LADUNG_PRO_SEK.get().floatValue();
        for (ServerPlayer p : lebende) {
            float ladung = Debuffs.get(p).get(DebuffType.AUFGELADEN);
            if (ladung >= 0.5f && Blitzableiter.kontakt(l, p)) {
                // Rueckleitung: die Ladung schlaegt ueber den Ableiter in den Boss
                Debuffs.set(p, DebuffType.AUFGELADEN, 0f);
                Blitz.sichtbar(l, position());
                rueckschlag(ladung * KataklysmenConfig.ABLEITER_RUECKSCHLAG_ANTEIL.get());
            } else if (p.onGround()) {
                Aufgeladen.laden(p, boden);
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.1, p.getZ(), 5, 0.5, 0.05, 0.5, 0.15);
            }
        }
    }

    // ------------------------------------------------------------------ Eigene Angriffe

    @Override
    public List<String> angriffsNamen() {
        List<String> r = new ArrayList<>(List.of("blitz", "stoss", "armschlag", "sturz", "kette", "blick", "windhose", "trommel", "truemmer", "sog", "himmel"));
        SturmaugeArena a = arena();
        if (a != null && a.mitStockwerken()) r.add("spannung");
        return r;
    }

    @Override
    public void starteAngriff(ServerLevel l, String name, ServerPlayer t) {
        switch (name) {
            case "blitz" -> blitz(l, t);
            case "stoss" -> stoss(l, t);
            case "armschlag" -> armschlag(l, t);
            case "sturz" -> sturz(l, t);
            case "kette" -> kette(l, t);
            case "blick" -> blick(l, t);
            case "windhose" -> windhosen(l);
            case "trommel" -> trommel(l, t);
            case "truemmer" -> truemmerwurf(l, t);
            case "sog" -> sog(l);
            case "himmel" -> himmelssturz(l);
            case "spannung" -> spannung(l);
            default -> super.starteAngriff(l, name, t);
        }
    }

    @Override
    protected Set<String> wandert() {
        return Set.of("sturz");
    }

    @Override
    protected void angriffe(ServerLevel l, int ph, Optionen o) {
        ServerPlayer t = o.ziel;
        double weit = Math.hypot(t.getX() - getX(), t.getZ() - getZ());
        boolean gedeckt = himmel(l, t.position()).y > t.getY() + 1, sicht = freieSicht(auge(), t);
        o.add("blitz", gedeckt ? 0 : 3, 3);
        o.add("stoss", !sicht ? 0 : weit < STOSS_WEIT - 3 ? 2.5 : 0.5, 8);
        o.add("armschlag", 2.5, 5);
        SturmaugeArena a = arena();
        // Wer nicht auf seinem Stockwerk ist, holt es nicht dorthin zurueck
        boolean fremd = stock != null && a != null && a.stock(Boden.auf(l, t.position()).y) != stock;
        o.add("sturz", fremd ? 0 : weit < 24 ? 2 : 1, 12);
        o.add("windhose", jetzt >= windhosenBis ? 2.5 : 0, 14);
        o.add("trommel", 2.5, 9);
        if (ph >= 2) o.add("truemmer", 2.5, 8);
        if (ph >= 2) o.add("sog", weit < SOG_WEIT - 4 && sicht ? 2.5 : 0, 16);
        if (ph >= 3) o.add("himmel", 5, 45);
        if (ph >= 2) o.add("kette", gedeckt || weit > KETTE_LANG - 2 ? 0.3 : 2.5, 6);
        if (ph >= 3) o.add("blick", fremd ? 0 : weit < BLICK_WEIT - 3 && sicht ? 2.5 : 0.5, 14);
    }

    /** Ein Ziel und so viele weitere, wie die Teilnehmerzahl erlaubt, in zufaelliger Folge. */
    private List<ServerPlayer> ziele(ServerLevel l, ServerPlayer zuerst) {
        List<ServerPlayer> alle = new ArrayList<>(lebende(l));
        Collections.shuffle(alle, new Random(random.nextLong()));
        if (alle.remove(zuerst)) alle.add(0, zuerst);
        return List.copyOf(alle.subList(0, Math.min(alle.size(), Skalierung.maxZiele(alle.size()))));
    }

    /** Wo ein Blitz einschlaegt, der auf diese Stelle zielt: Ein Dach darueber faengt ihn ab. */
    private static Vec3 himmel(ServerLevel l, Vec3 m) {
        BlockPos p = BlockPos.containing(m);
        for (int y = 20; y >= 2; y--) {
            BlockPos q = p.above(y);
            VoxelShape v = l.getBlockState(q).getCollisionShape(l, q);
            if (!v.isEmpty()) return new Vec3(m.x, q.getY() + v.max(net.minecraft.core.Direction.Axis.Y), m.z);
        }
        return m;
    }

    private static final double BLITZ_R = 2.4;
    private static final int BLITZ_ABSTAND = 15;

    /** Blitze auf markierte Kreise, in jeder Phase einer mehr hintereinander, jeweils dort, wo die Ziele gerade stehen. */
    public void blitz(ServerLevel l, ServerPlayer t) {
        List<ServerPlayer> ziele = ziele(l, t);
        schlage("blitz", (phase() - 1) * BLITZ_ABSTAND);
        int los = marke("los"), warnung = Math.min(los - 1, 26);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 3f, 1.6f);
        for (int i = 0; i < phase(); i++)
            spaeter(los + i * BLITZ_ABSTAND - warnung, () -> {
                for (ServerPlayer p : ziele) if (p.isAlive()) einschlag(l, himmel(l, Boden.auf(l, p.position())), warnung);
            });
    }

    private void einschlag(ServerLevel l, Vec3 m, int warnung) {
        kreis(m, BLITZ_R, Telegraph.WEISS, warnung);
        spaeter(warnung - 8, () -> l.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.x, m.y + 0.2, m.z, 14, 1.2, 0.1, 1.2, 0.2));
        spaeter(warnung, () -> {
            Blitz.einschlag(l, m, schaden() * 0.75f, BLITZ_R, 0.5f, 0.1f, 6);
            EffektEntity.truemmer(l, m, 5, 0.4, l.getBlockState(BlockPos.containing(m.x, m.y - 0.2, m.z)));
        });
    }

    private static final double STOSS_WEIT = 24, STOSS_HALB = 24;

    /** Auf jeder Hoehe, auf der gerade jemand steht, ein Punkt unter oder ueber dem Auge. */
    private List<Vec3> ebenen(ServerLevel l) {
        List<Vec3> r = new ArrayList<>();
        for (ServerPlayer p : lebende(l)) {
            double y = Boden.auf(l, p.position()).y;
            if (r.stream().noneMatch(e -> Math.abs(e.y - y) < 1)) r.add(new Vec3(getX(), y, getZ()));
        }
        return r;
    }

    /** Windstoss: Es saugt Luft ein und blaest lange in einen festen Kegel, auf allen Ebenen zugleich. Deckung hilft, Schleichen haelt fest. */
    public void stoss(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("stoss", 0);
        blickFest(marke("ende"));
        float yaw = getYRot();
        Vec3 v = Vec3.directionFromRotation(0, yaw);
        List<Vec3> ebenen = ebenen(l);
        for (Vec3 m : ebenen) zeichen(Art.KEGEL, Telegraph.WEISS, m, STOSS_WEIT, STOSS_HALB, yaw, marke("los"));
        zwischen("saugt", "los", 2, n -> {
            Vec3 a = auge();
            for (int i = 0; i < 4; i++) {
                Vec3 q = Vec3.directionFromRotation(random.nextFloat() * 50 - 25, yaw + random.nextFloat() * 80 - 40).scale(9);
                l.sendParticles(ParticleTypes.CLOUD, a.x + q.x, a.y + q.y, a.z + q.z, 0, -q.x, -q.y, -q.z, 0.06);
            }
            if (n == 0) l.playSound(null, a.x, a.y, a.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 5f, 0.6f);
        });
        Set<UUID> getroffen = new HashSet<>();
        zwischen("los", "ende", 3, n -> {
            Vec3 a = auge();
            if (n == 0) {
                l.playSound(null, a.x, a.y, a.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 5f, 0.5f);
                beben(0.7, 40, 20);
            }
            for (Vec3 m : ebenen) {
                for (int i = 0; i < 18; i++) {
                    Vec3 q = Vec3.directionFromRotation(0, yaw + (random.nextFloat() * 2 - 1) * (float) STOSS_HALB), ab = m.add(q.scale(2 + random.nextDouble() * 16));
                    l.sendParticles(i % 6 == 0 ? ParticleTypes.GUST : ParticleTypes.CLOUD, ab.x, ab.y + 0.3 + random.nextDouble() * 1.8, ab.z, 0, q.x, 0.03, q.z, 1.1);
                }
                for (ServerPlayer p : imKegel(l, m, STOSS_WEIT, STOSS_HALB, yaw)) {
                    if (!freieSicht(a, p)) continue;
                    double k = p.isShiftKeyDown() ? 0.07 : 0.22;
                    boolean neu = getroffen.add(p.getUUID());
                    if (neu) treffe(p, schaden() * 0.4f);
                    p.push(v.x * k, neu ? 0.24 : 0.02, v.z * k);
                    p.hurtMarked = true;
                }
            }
        });
    }

    private static final double ARM_R = 3;
    private static final int ARM_ABSTAND = 13, ARM_LIEGT = 60;

    /** Armschlag: Auf seinen Wink holt ein Arm ueber dem Ziel aus (je Phase einer mehr) und schlaegt auf dessen Ebene zu. Danach liegt er da. */
    public void armschlag(ServerLevel l, ServerPlayer t) {
        List<ServerPlayer> alle = new ArrayList<>(lebende(l));
        Collections.shuffle(alle, new Random(random.nextLong()));
        if (alle.remove(t)) alle.add(0, t);
        aktion("befehl");
        int los = marke("los"), n = phase();
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_CHARGE, SoundSource.HOSTILE, 4f, 0.7f);
        for (int i = 0; i < n; i++) {
            ServerPlayer z = alle.get(i % alle.size());
            spaeter(los + i * ARM_ABSTAND, () -> {
                Vec3 ort = unterFuessen(l, z);
                SturmaugeArm a = freierArm(l, ort);
                if (a == null) return;
                kreis(ort, ARM_R, Telegraph.ROT, SturmaugeArm.AUSHOLEN);
                a.schlage(ort, ARM_LIEGT, () -> armTrifft(l, ort));
            });
        }
        basisangriff("armschlag", los + (n - 1) * ARM_ABSTAND + SturmaugeArm.AUSHOLEN + 14);
    }

    /** Der Boden unter dem Spieler; faellt er gerade ins Leere, der naechste Ort, an dem ein Arm liegen kann. */
    private Vec3 unterFuessen(ServerLevel l, ServerPlayer p) {
        double y = Boden.unter(l, p.getX(), p.getY() + 1.2, p.getZ(), 14);
        SturmaugeArena a = arena();
        if (!Double.isNaN(y) || a == null || a.naechster("arm", p.position()) == null) return Double.isNaN(y) ? p.position() : new Vec3(p.getX(), y, p.getZ());
        return Boden.auf(l, a.naechster("arm", p.position()));
    }

    private void armTrifft(ServerLevel l, Vec3 ort) {
        l.sendParticles(ParticleTypes.GUST, ort.x, ort.y + 0.4, ort.z, 3, 1.2, 0.2, 1.2, 0);
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 3f, 0.7f);
        EffektEntity.truemmer(l, ort, 9, 0.5, l.getBlockState(BlockPos.containing(ort.x, ort.y - 0.2, ort.z)));
        zeichen(Art.BEBEN, 0, ort, 1.0, 24, 0, 12);
        for (ServerPlayer p : imKreis(l, ort, ARM_R)) {
            treffe(p, schaden());
            Aufgeladen.laden(p, 0.25f);
            stosse(p, ort, 0.6, 0.45);
        }
        for (int i = 1; i < ARM_LIEGT / 12; i++) spaeter(i * 12, () -> zeichen(Art.RING, Telegraph.GRUEN, ort, 2.6, 2.1, 0, 12));
    }

    private static final double STURZ_R = 4.2;

    /** Sturzflug: Es steigt ueber sein Ziel, legt die Lider an und schlaegt auf dessen Ebene auf. Danach haengt es benommen am Boden. */
    public void sturz(ServerLevel l, ServerPlayer t) {
        Vec3 ziel = landeplatz(l, t);
        wende(ziel);
        schlage("sturz", 0);
        int steigt = marke("steigt"), oben = marke("oben"), treffer = marke("treffer"), frei = marke("frei");
        blickFest(frei);
        stecktBis = jetzt + frei;
        kreis(ziel, STURZ_R, Telegraph.ROT, treffer);
        bei("steigt", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_JUMP, SoundSource.HOSTILE, 5f, 0.5f);
            fahre(new Vec3(ziel.x, Math.max(getY() + 2, ziel.y + 11), ziel.z), oben - steigt, WEICH, () -> {});
        });
        bei("oben", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 2f, 1.8f);
            fahre(ziel, treffer - oben, STUERZEND, () -> aufprall(l, ziel));
        });
        zwischen("treffer", "frei", 12, n -> zeichen(Art.RING, Telegraph.GRUEN, ziel, 3.7, 3.1, 0, 12));
        bei("frei", () -> {
            SturmaugeArena a = arena();
            Vec3 q = a == null ? null : stock != null ? anlegeplatz(a, ziel) : a.naechster("schwebe", ziel);
            if (q != null) platz = q;
            naechsterPlatz = jetzt + 50;
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_JUMP, SoundSource.HOSTILE, 4f, 0.8f);
        });
    }

    /** Wo das Ziel steht, sonst der naechste Fleck auf seiner Ebene mit genug Platz, sonst der naechste vorgesehene Landeplatz. */
    private Vec3 landeplatz(ServerLevel l, ServerPlayer t) {
        Vec3 da = Boden.auf(l, t.position());
        for (double r = 0; r <= 4.5; r += 1.5) for (int i = 0; i < (r == 0 ? 1 : 8); i++) {
            Vec3 q = da.add(Math.cos(i * Math.PI / 4) * r, 0, Math.sin(i * Math.PI / 4) * r);
            double y = Boden.unter(l, q.x, da.y + 1.2, q.z, 2);
            if (!Double.isNaN(y) && frei(new Vec3(q.x, y, q.z))) return new Vec3(q.x, y, q.z);
        }
        SturmaugeArena a = arena();
        Vec3 ort = a == null ? null : a.naechster("landung", da);
        return Boden.auf(l, ort == null ? position() : ort);
    }

    private void aufprall(ServerLevel l, Vec3 m) {
        l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.7f);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.SLIME_BLOCK_FALL, SoundSource.HOSTILE, 4f, 0.5f);
        l.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, m.x, m.y + 0.5, m.z, 1, 0, 0, 0, 0);
        EffektEntity.truemmer(l, m, 16, 0.6, l.getBlockState(BlockPos.containing(m.x, m.y - 0.2, m.z)));
        beben(1.5, 40, 18);
        for (ServerPlayer p : imKreis(l, m, STURZ_R)) {
            treffe(p, schaden());
            Aufgeladen.laden(p, 0.4f);
            stosse(p, m, 0.9, 0.5);
        }
        if (phase() >= 2) welle(m, 0.5, 14, WIND, p -> treffe(p, schaden() * 0.4f));
    }

    private static final double KETTE_LANG = 24, KETTE_BREIT = 1.5, KETTE_SCHRITT = 2.4;

    /** Blitzkette (ab Phase 2): Blitze schlagen in einer Reihe auf das Ziel zu ein, in Phase 3 als Faecher. */
    public void kette(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("kette", 0);
        blickFest(marke("los") + 10);
        float yaw = getYRot();
        Vec3 m = new Vec3(getX(), Boden.auf(l, t.position()).y, getZ());
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 4f, 1.3f);
        for (int w : phase() == 3 ? new int[]{-26, 0, 26} : new int[]{0}) reihe(l, m, yaw + w, marke("los"));
    }

    private void reihe(ServerLevel l, Vec3 m, float yaw, int warten) {
        zeichen(Art.STREIFEN, Telegraph.WEISS, m, KETTE_LANG, KETTE_BREIT, yaw, warten);
        Vec3 v = Vec3.directionFromRotation(0, yaw);
        Set<UUID> getroffen = new HashSet<>();
        int n = (int) (KETTE_LANG / KETTE_SCHRITT);
        for (int i = 0; i <= n; i++) {
            Vec3 q = m.add(v.scale(i * KETTE_SCHRITT));
            double y = Boden.unter(l, q.x, m.y + 1.6, q.z, 3);
            if (Double.isNaN(y)) continue;
            Vec3 ort = himmel(l, new Vec3(q.x, y, q.z));
            int nr = i, flug = 3;
            // Leuchtende Splitter regnen herab, nur der letzte ist ein ganzer Blitz: So viele auf einmal wuerden blenden
            spaeter(Math.max(1, warten + 2 * i - flug), () -> EffektEntity.speer(l, ort.add(0, 9, 0), ort, flug, 0, BLITZSTEIN, 0.8f));
            spaeter(warten + 2 * i, () -> {
                if (nr == n) Blitz.sichtbar(l, ort);
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, ort.x, ort.y + 0.2, ort.z, 16, 0.5, 0.3, 0.5, 0.5);
                if (nr % 2 == 0) l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.2f, 1.4f);
                for (ServerPlayer p : imKreis(l, ort, KETTE_BREIT)) {
                    if (!getroffen.add(p.getUUID())) continue;
                    treffe(p, schaden() * 0.7f);
                    Aufgeladen.laden(p, 0.5f);
                    stosse(p, ort, 0.2, 0.3);
                }
            });
        }
    }

    private static final double BLICK_WEIT = 27, BLICK_HALB = 42, BLICK_TOT = 5.5;

    /**
     * Blick (Phase 3): Es sinkt auf die Ebene des Ziels und streicht mit einem Strahl von einer Seite zur anderen ueber sie. Hinter
     * Deckung, auf einer anderen Ebene und dicht am Auge ist man sicher.
     */
    public void blick(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        float mitte = getYRot();
        int seite = random.nextBoolean() ? 1 : -1;
        schlage("strahl", 0);
        int laedt = marke("laedt"), los = marke("los"), dauer = marke("ende") - los;
        blickFest(marke("ende"));
        double boden = Boden.auf(l, t.position()).y, weit = Mth.clamp(Math.hypot(t.getX() - getX(), t.getZ() - getZ()), 9, 18);
        Vec3 platz = new Vec3(getX(), boden + 0.6, getZ()), m = new Vec3(getX(), boden, getZ());
        halt = platz;
        fahre(platz, los - 6, WEICH, () -> {});
        zeichen(Art.KEGEL, Telegraph.ROT, m, BLICK_WEIT, BLICK_HALB, mitte, los);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 5f, 0.6f);
        zwischen("laedt", "los", 2, n -> {
            // Es dreht sich schon dorthin, wo der Strahl beginnt
            schaue(mitte - seite * (float) BLICK_HALB * Math.min(1f, (n + 2) / (float) Math.max(1, los - laedt - 6)), 0);
            Vec3 a = auge();
            for (int i = 0; i < 4; i++) {
                Vec3 q = Vec3.directionFromRotation(random.nextFloat() * 120 - 60, random.nextFloat() * 360).scale(4);
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, a.x + q.x, a.y + q.y, a.z + q.z, 0, -q.x, -q.y, -q.z, 0.12);
            }
        });
        float neigung = (float) (Mth.atan2(0.6 + AUGE - 1, weit) * Mth.RAD_TO_DEG);
        Set<UUID> getroffen = new HashSet<>();
        zwischen("los", "ende", 1, n -> {
            float yaw = mitte + seite * (float) BLICK_HALB * (2f * n / dauer - 1);
            schaue(yaw, neigung);
            if (n % 8 == 0) l.playSound(null, getX(), getY(), getZ(), n == 0 ? SoundEvents.LIGHTNING_BOLT_THUNDER : SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 5f, 1.8f);
            Vec3 v = Vec3.directionFromRotation(0, yaw), a = auge();
            // Wo der Strahl den Boden beruehrt, spritzen Funken
            Vec3 e = Vec3.directionFromRotation(neigung, yaw), auf = l.clip(new net.minecraft.world.level.ClipContext(a, a.add(e.scale(BLICK_WEIT)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getLocation();
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK, auf.x, auf.y + 0.2, auf.z, 8, 0.3, 0.2, 0.3, 0.6);
            if (n % 3 == 0) EffektEntity.truemmer(l, auf, 1, 0.4, l.getBlockState(BlockPos.containing(auf.add(e.scale(0.2)))));
            for (ServerPlayer p : lebende(l)) {
                double x = p.getX() - m.x, z = p.getZ() - m.z, r = Math.hypot(x, z), vor = x * v.x + z * v.z;
                if (!aufEbene(p, boden) || r < BLICK_TOT || r > BLICK_WEIT || vor <= 0 || Math.abs(x * v.z - z * v.x) > 0.7 + r * 0.02) continue;
                if (getroffen.contains(p.getUUID()) || !freieSicht(a, p)) continue;
                getroffen.add(p.getUUID());
                treffe(p, schaden() * 0.9f);
                Aufgeladen.laden(p, 0.7f);
                stosse(p, m, 0.5, 0.3);
            }
        });
    }

    private static final double HOSE_R = 2.2;
    private static final int HOSE_SCHRITT = 7, HOSE_VORLAUF = 14, HOSE_DAUER = 130;
    private long windhosenBis = -1, himmelBis = -1;

    @Override
    public boolean nachwirkung() {
        return super.nachwirkung() || jetzt < windhosenBis;
    }

    /** Windhosen: Je Phase eine mehr loest sich vom Auge und wandert auf die Spieler zu. Wen sie erfasst, den wirft sie hoch. */
    public void windhosen(ServerLevel l) {
        schlage("windhose", 0);
        int los = marke("los"), n = phase() + 1;
        windhosenBis = jetzt + los + HOSE_VORLAUF + HOSE_DAUER;
        bei("los", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_WHIRL, SoundSource.HOSTILE, 5f, 0.5f);
            List<ServerPlayer> alle = lebende(l);
            if (alle.isEmpty()) return;
            for (int i = 0; i < n; i++) {
                ServerPlayer z = alle.get(i % alle.size());
                double w = random.nextDouble() * Math.PI * 2, r = 6 + random.nextDouble() * 2;
                Vec3 b = Boden.auf(l, z.position()), ab = b;
                // Beginnt auf der Ebene ihres Ziels, wo dort Boden ist
                for (int k = 0; k < 12; k++) {
                    Vec3 q = b.add(Math.cos(w + k * 0.52) * r, 0, Math.sin(w + k * 0.52) * r);
                    double y = Boden.unter(l, q.x, b.y + 1.5, q.z, 4);
                    if (!Double.isNaN(y)) {
                        ab = new Vec3(q.x, y, q.z);
                        break;
                    }
                }
                hoseWandert(l, z, ab, 0, new HashSet<>());
            }
        });
    }

    /** Ein Schritt einer Windhose: Der Kreis liegt schon da, bevor sie ankommt. */
    private void hoseWandert(ServerLevel l, ServerPlayer z, Vec3 ort, int alt, Set<UUID> eben) {
        kreis(ort, HOSE_R, Telegraph.WEISS, HOSE_VORLAUF);
        spaeter(HOSE_VORLAUF, () -> {
            for (int h = 0; h < 14; h++) {
                double a = h * 0.9 + alt, r = 0.4 + h * 0.16;
                l.sendParticles(h % 5 == 0 ? ParticleTypes.GUST : ParticleTypes.CLOUD, ort.x + Math.cos(a) * r, ort.y + h * 0.45, ort.z + Math.sin(a) * r, h % 5 == 0 ? 1 : 3, 0.15, 0.1, 0.15, 0.02);
            }
            if (alt % 14 == 0) {
                l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.BREEZE_SLIDE, SoundSource.HOSTILE, 2f, 0.6f);
                EffektEntity.truemmer(l, ort, 2, 0.5, l.getBlockState(BlockPos.containing(ort.x, ort.y - 0.2, ort.z)));
            }
            Set<UUID> jetztDrin = new HashSet<>();
            for (ServerPlayer p : imKreis(l, ort, HOSE_R)) {
                jetztDrin.add(p.getUUID());
                if (eben.contains(p.getUUID())) continue;
                treffe(p, schaden() * 0.45f);
                Aufgeladen.laden(p, 0.2f);
                stosse(p, ort, 0.35, 0.85);
            }
            eben.clear();
            eben.addAll(jetztDrin);
        });
        if (alt + HOSE_SCHRITT >= HOSE_DAUER) return;
        spaeter(HOSE_SCHRITT, () -> {
            Vec3 d = z.isAlive() ? z.position().subtract(ort).multiply(1, 0, 1) : Vec3.ZERO;
            double w = random.nextDouble() * Math.PI * 2;
            Vec3 v = d.length() < 0.6 ? new Vec3(Math.cos(w), 0, Math.sin(w)) : d.normalize().add(Math.cos(w) * 0.35, 0, Math.sin(w) * 0.35).normalize(), q = ort.add(v.scale(1.45));
            double y = Boden.unter(l, q.x, ort.y + 1.6, q.z, 3);
            hoseWandert(l, z, Double.isNaN(y) ? ort : new Vec3(q.x, y, q.z), alt + HOSE_SCHRITT, eben);
        });
    }

    private static final double TROMMEL_ABSTAND = 4.4;

    /** Trommelschlag: Alle vier Arme schlagen im Viereck um das Ziel ein, kurz darauf ein Blitz in die Mitte. Erst hinein, dann hinaus. */
    public void trommel(ServerLevel l, ServerPlayer t) {
        schlage("trommel", 0);
        int mitte = marke("mitte"), los = Math.max(1, mitte - 16 - SturmaugeArm.AUSHOLEN);
        spaeter(los, () -> {
            Vec3 m = unterFuessen(l, t);
            double w = Math.toRadians(getYRot());
            for (int i = 0; i < ARME; i++) {
                double a = w + Math.PI / 4 + i * Math.PI / 2;
                Vec3 q = m.add(Math.cos(a) * TROMMEL_ABSTAND, 0, Math.sin(a) * TROMMEL_ABSTAND);
                double y = Boden.unter(l, q.x, m.y + 1.5, q.z, 4);
                if (Double.isNaN(y)) continue;
                Vec3 ort = new Vec3(q.x, y, q.z);
                SturmaugeArm arm = freierArm(l, ort);
                if (arm == null) continue;
                kreis(ort, ARM_R, Telegraph.ROT, SturmaugeArm.AUSHOLEN);
                arm.schlage(ort, 34, () -> armTrifft(l, ort));
            }
            spaeter(SturmaugeArm.AUSHOLEN - 4, () -> einschlag(l, himmel(l, m), 20));
        });
    }

    private static final double WRACK_R = 2.7;
    private static final int WRACK_FLUG = 14, WRACK_WARNUNG = 24;
    private static final BlockState[] WRACK = {Blocks.DARK_OAK_PLANKS.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState(), Blocks.BARREL.defaultBlockState(), Blocks.SPRUCE_LOG.defaultBlockState()};

    /** Truemmerwurf: Fuenf Wrackteile nacheinander, jedes dorthin, wohin das Ziel gerade laeuft. */
    public void truemmerwurf(ServerLevel l, ServerPlayer t) {
        List<ServerPlayer> ziele = ziele(l, t);
        schlage("truemmer", 6);
        String[] rucke = {"eins", "zwei", "drei", "vier", "fuenf"};
        for (int i = 0; i < rucke.length; i++) {
            int nr = i, ankunft = marke(rucke[i]) + WRACK_FLUG;
            spaeter(Math.max(0, ankunft - WRACK_WARNUNG), () -> {
                for (ServerPlayer p : ziele) {
                    if (!p.isAlive()) continue;
                    Vec3 lauf = p.getDeltaMovement().multiply(1, 0, 1).scale(nr % 2 == 0 ? 0 : 12), da = Boden.auf(l, p.position());
                    double y = Boden.unter(l, da.x + lauf.x, da.y + 1.5, da.z + lauf.z, 4);
                    Vec3 m = Double.isNaN(y) ? da : new Vec3(da.x + lauf.x, y, da.z + lauf.z);
                    kreis(m, WRACK_R, Telegraph.WEISS, WRACK_WARNUNG);
                    BlockState b = WRACK[(nr + random.nextInt(2)) % WRACK.length];
                    spaeter(WRACK_WARNUNG - WRACK_FLUG, () -> {
                        EffektEntity.wurf(l, auge().add(0, 1.5, 0), m.add(0, 0.6, 0), WRACK_FLUG, 5, b, 2.2f);
                        l.playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_SHOOT, SoundSource.HOSTILE, 4f, 0.6f);
                    });
                    spaeter(WRACK_WARNUNG, () -> {
                        l.playSound(null, m.x, m.y, m.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 2.5f, 0.7f);
                        EffektEntity.truemmer(l, m, 8, 0.6, b);
                        for (ServerPlayer q : imKreis(l, m, WRACK_R)) {
                            treffe(q, schaden() * 0.55f);
                            stosse(q, m, 0.5, 0.35);
                        }
                    });
                }
            });
        }
    }

    private static final double SOG_WEIT = 24, SOG_R = 7;

    /** Sog: Es zieht alle in Sichtweite zu sich heran, dann platzt der Sturm auf. Deckung, Schleichen und Weglaufen helfen. */
    public void sog(ServerLevel l) {
        schlage("sog", 0);
        int treffer = marke("treffer");
        blickFest(treffer + 8);
        List<Vec3> ebenen = ebenen(l);
        for (Vec3 m : ebenen) kreis(m, SOG_R, Telegraph.ROT, treffer);
        zwischen("zieht", "treffer", 1, n -> {
            Vec3 a = auge();
            if (n % 14 == 0) l.playSound(null, a.x, a.y, a.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 5f, 0.5f);
            for (int i = 0; i < 4; i++) {
                Vec3 q = Vec3.directionFromRotation(random.nextFloat() * 70 - 35, random.nextFloat() * 360).scale(10);
                l.sendParticles(ParticleTypes.CLOUD, a.x + q.x, a.y + q.y, a.z + q.z, 0, -q.x, -q.y, -q.z, 0.08);
            }
            for (ServerPlayer p : lebende(l)) {
                Vec3 weg = new Vec3(getX() - p.getX(), 0, getZ() - p.getZ());
                double r = weg.length();
                if (r < 1.5 || r > SOG_WEIT || !freieSicht(a, p)) continue;
                double k = p.isShiftKeyDown() ? 0.012 : 0.05;
                p.push(weg.x / r * k, 0, weg.z / r * k);
                p.hurtMarked = true;
            }
        });
        bei("treffer", () -> {
            Vec3 a = auge();
            l.playSound(null, a.x, a.y, a.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 6f, 0.4f);
            l.playSound(null, a.x, a.y, a.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 5f, 1.1f);
            l.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, a.x, a.y, a.z, 2, 1, 1, 1, 0);
            beben(1.4, 40, 20);
            Set<UUID> getroffen = new HashSet<>();
            for (Vec3 m : ebenen) for (ServerPlayer p : imKreis(l, m, SOG_R)) {
                if (!getroffen.add(p.getUUID())) continue;
                treffe(p, schaden());
                Aufgeladen.laden(p, 0.4f);
                stosse(p, m, 1.0, 0.5);
            }
        });
    }

    /**
     * Himmelssturz (Phase 3): Es laedt alle Wolken und reisst den Himmel herunter. Es trifft jeden, ueber dem kein Dach ist; die gruenen
     * Ringe liegen unter den naechsten Daechern. Danach haengt es benommen da.
     */
    public void himmelssturz(ServerLevel l) {
        feldAus();
        schlage("himmel", 0);
        int treffer = marke("treffer");
        himmelBis = jetzt + treffer + 40;
        blickFest(treffer + 20);
        gefahrUeberall(l, treffer);
        SturmaugeArena a = arena();
        Set<Vec3> gezeigt = new HashSet<>();
        for (ServerPlayer p : lebende(l)) {
            List<Vec3> dach = new ArrayList<>(a == null ? List.of() : a.orte("schutz"));
            dach.sort(java.util.Comparator.comparingDouble(q -> Math.hypot(q.x - p.getX(), q.z - p.getZ()) + 2.5 * Math.abs(q.y - p.getY())));
            for (Vec3 q : dach.subList(0, Math.min(2, dach.size()))) if (gezeigt.add(q)) zeichen(Art.RING, Telegraph.GRUEN, q, 1.8, 1.2, 0, treffer);
            p.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.5f, 0.4f);
        }
        zwischen("steigt", "treffer", 9, n -> {
            // Wetterleuchten: Funken regnen auf alles, was offen liegt
            for (ServerPlayer p : lebende(l)) for (int i = 0; i < 6; i++) {
                Vec3 q = himmel(l, p.position().add(random.nextDouble() * 18 - 9, 0, random.nextDouble() * 18 - 9));
                l.sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true, q.x, q.y + 0.3 + random.nextDouble() * 4, q.z, 2, 0.1, 0.8, 0.1, 0.1);
            }
            if (n % 27 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 6f, 0.5f + n / 200f);
        });
        bei("treffer", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 10f, 0.5f);
            beben(2.0, 90, 40);
            for (ServerPlayer p : lebende(l)) {
                Vec3 q = himmel(l, p.position());
                Blitz.sichtbar(l, q);
                // Unter einem Dach schlaegt es darueber ein
                if (q.y > p.getY() + 1 || !gewarnt(p)) continue;
                treffe(p, schaden() * 1.2f);
                Aufgeladen.laden(p, 1f);
                stosse(p, q.add(0.1, 0, 0), 0.3, 0.6);
            }
        });
        bei("frei", this::verwundbarMachen);
    }

    /** Koerper und Auge sofort in diese Richtung. */
    private void schaue(float yaw, float neigung) {
        setYRot(yaw);
        yBodyRot = yHeadRot = yaw;
        setXRot(neigung);
    }

    // ------------------------------------------------------------------ Aufgaben (Abschnitt 17.3)

    /** So lange ist die Blitzlanze unterwegs. */
    private static final int LANZE_FLUG = 4;

    /**
     * 2 Blitzlanze (Blocken + Buffen auf denselben Spieler), 3 Wolkenauge (Fernkampf + Debuffen + Nahkampf),
     * 4 Gewitterwand (Debuffen + Buffen + Fernkampf + Nahkampf), 5 Auge des Sturms (alle fuenf).
     */
    @Override
    protected List<Aufgabe> koopFolge(int stufe) {
        return switch (stufe) {
            case 2 -> List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN);
            case 3 -> List.of(Aufgabe.FERNKAMPF, Aufgabe.DEBUFFEN, Aufgabe.NAHKAMPF);
            case 4 -> List.of(Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
            default -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF);
        };
    }

    @Override
    @Nullable
    protected UUID koopZiel(int stufe, Aufgabe a, List<AufgabeFenster> bisher) {
        if (stufe != 2 || a != Aufgabe.BUFFEN) return null;
        for (AufgabeFenster f : bisher) if (f.aufgabe == Aufgabe.BLOCKEN) return f.ziel;
        return null;
    }

    @Override
    protected void koopBeginnt(ServerLevel l, int stufe) {
        if (stufe >= 4) l.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 5f, 0.5f);
    }

    @Override
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {
        if (f.aufgabe == Aufgabe.BUFFEN && jetzt % 5 == 0) {
            ServerPlayer t = ziel(l, f);
            if (t != null && Blitzableiter.kontakt(l, t)) kampf.beitrag(Aufgabe.BUFFEN, t);
        }
        if (f.aufgabe != Aufgabe.BLOCKEN) return;
        ServerPlayer t = ziel(l, f);
        if (t == null) return;
        // Die Lanze verlaesst das Auge so, dass sie mit dem Fensterende ankommt
        long los = f.ende - 1 - LANZE_FLUG;
        if (now == Math.max(f.start + 1, los - vorlauf("lanze", "los"))) {
            blickZiel(t);
            aktion("lanze");
        }
        if (now == los) {
            Vec3 von = auge().add(t.getEyePosition().subtract(auge()).normalize().scale(3));
            EffektEntity.speer(l, von, t.getEyePosition().add(t.getDeltaMovement().multiply(3, 0, 3)).add(0, -0.4, 0), LANZE_FLUG, 0, BLITZSTEIN, 1.4f);
            l.playSound(null, von.x, von.y, von.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 5f, 0.5f);
        }
        if (now != f.ende - 1) return;
        Blitz.sichtbar(l, t.position());
        ServerPlayer getroffen = lanze(l, f, 1.2f);
        if (getroffen != null) Aufgeladen.laden(getroffen, 1f);
    }

    @Override
    protected Grossangriff.Stoff stoff() {
        return new Grossangriff.Stoff(BLITZSTEIN, SPLITTER, null, ParticleTypes.ELECTRIC_SPARK, SoundEvents.BREEZE_CHARGE, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundEvents.BREEZE_WIND_CHARGE_BURST.value());
    }

    @Override
    protected Grossangriff.Bild grossangriff(ServerLevel l, AufgabeFenster f) {
        return switch (f.aufgabe) {
            // Ein Kugelblitz vor der Pupille, ein Gewitter durch den festgekrallten Arm, eine Ladung ueber dem Ziel
            case FERNKAMPF -> ladungAnMir(AUGE, 3.4, 1.7, "schiessen", "los", 5);
            case NAHKAMPF -> new Grossangriff.Bild(nahArm == null ? null : l.getEntity(nahArm), new Vec3(0, 3.4, 0), 1.3f, null, "schiessen", "los", 0);
            case BUFFEN -> new Grossangriff.Bild(ziel(l, f), new Vec3(0, 3.6, 0), 1f, null, "schiessen", "los", 3);
            default -> super.grossangriff(l, f);
        };
    }

    /** In jeden schlaegt ein Blitz ein. */
    @Override
    protected void schlaegtEin(ServerLevel l, AufgabeFenster f, ServerPlayer p) {
        if (f.aufgabe != Aufgabe.BLOCKEN) Blitz.sichtbar(l, p.position());
    }

    @Override
    protected void start(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2f, 1.4f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                if (aktionName().isEmpty()) aktion("ladung");
                t.addEffect(new MobEffectInstance(ModRegistry.UEBERLADEN, (int) (f.ende - f.start) + 20, 0), this);
                Debuffs.set(t, DebuffType.AUFGELADEN, Debuffs.maxStage(t, DebuffType.AUFGELADEN) - 0.5f);
                l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 2f, 1.6f);
            }
            case FERNKAMPF -> {
                // Das Auge reisst auf, in der Pupille steht der Stern
                flag(LEUCHTET, true);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3f, 1.6f);
            }
            case NAHKAMPF -> armHinlegen(l, f);
            case DEBUFFEN -> {
                panzerAn(f);
                if (f.stufe == 1 || aktionName().isEmpty()) aktion("panzer");
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3f, 0.5f);
            }
        }
    }

    /** Aufgabe Nahkampf: Ein Arm krallt sich in der Naehe eines Spielers fest, auf dessen Ebene, und kommt nicht mehr los. */
    private void armHinlegen(ServerLevel l, AufgabeFenster f) {
        List<ServerPlayer> alle = lebende(l);
        if (alle.isEmpty()) return;
        Vec3 bei = alle.get(random.nextInt(alle.size())).position();
        SturmaugeArena ar = arena();
        Vec3 ort = null;
        double weit = Double.MAX_VALUE;
        // Eine andere Ebene zaehlt wie ein langer Weg
        for (Vec3 q : ar == null ? List.<Vec3>of() : ar.orte("arm")) {
            double d = Math.hypot(q.x - bei.x, q.z - bei.z) + Math.abs(q.y - bei.y) * 4;
            // Nie auf einem geladenen Stockwerk, lieber auf seinem eigenen
            if (stock != null) d += geladen.contains(ar.stock(q.y)) ? 500 : ar.stock(q.y) == stock ? 0 : 60;
            if (d < weit) {
                weit = d;
                ort = q;
            }
        }
        Vec3 platz = Boden.auf(l, ort == null ? bei : ort);
        SturmaugeArm a = freierArm(l, platz);
        if (a == null) {
            List<SturmaugeArm> arme = arme(l);
            if (arme.isEmpty()) return;
            a = arme.get(0);
        }
        nahArm = a.getUUID();
        a.schlage(platz, (int) Math.max(1, f.ende - f.start), () -> {
            l.sendParticles(ParticleTypes.GUST, platz.x, platz.y + 0.4, platz.z, 2, 1, 0.2, 1, 0);
            l.playSound(null, platz.x, platz.y, platz.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.HOSTILE, 3f, 0.7f);
            EffektEntity.truemmer(l, platz, 6, 0.4, l.getBlockState(BlockPos.containing(platz.x, platz.y - 0.2, platz.z)));
        });
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_CHARGE, SoundSource.HOSTILE, 3f, 0.6f);
    }

    @Override
    protected List<? extends Entity> nahkampfOrte(ServerLevel l, AufgabeFenster f) {
        return nahArm != null && l.getEntity(nahArm) instanceof SturmaugeArm a ? List.of(a) : List.of();
    }

    @Override
    protected void telegraph(ServerLevel l, AufgabeFenster f, long now) {
        switch (f.aufgabe) {
            case BLOCKEN -> {}
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getY() + t.getBbHeight() + 0.6, t.getZ(), 4, 0.2, 0.1, 0.2, 0.05);
            }
            case FERNKAMPF -> {
                Vec3 a = ort(new Vec3(0, AUGE, -1.8));
                l.sendParticles(ParticleTypes.END_ROD, a.x, a.y, a.z, 5, 0.5, 0.5, 0.5, 0.02);
                if (jetzt % 8 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 3f, 2f);
            }
            case NAHKAMPF -> {
                if (jetzt % 12 == 0 && nahArm != null && l.getEntity(nahArm) instanceof SturmaugeArm a && a.liegt()) zeichen(Art.RING, Telegraph.GRUEN, a.position(), 2.6, 2.1, 0, 12);
            }
            case DEBUFFEN -> l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight() / 2, getZ(), 6, 2.2, 2.2, 2.2, 0.01);
        }
    }

    @Override
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2f, 0.8f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) {
                    effektWeg(t, ModRegistry.UEBERLADEN);
                    Debuffs.set(t, DebuffType.AUFGELADEN, 0f);
                }
            }
            case DEBUFFEN -> {
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
                l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + AUGE, getZ(), 60, 1.6, 1.6, 1.6, 0.35);
            }
            default -> {}
        }
    }

    /** Misserfolg: Gruppenschaden und Ladung, nie ein sofortiger Tod (Schaden stoppt bei debuffMinLeben). */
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
                    effektWeg(t, ModRegistry.UEBERLADEN);
                    Aufgeladen.entladen(t);
                }
            }
            default -> {
                for (ServerPlayer p : lebende(l)) {
                    treffeSicher(p, dmg);
                    Aufgeladen.laden(p, 0.5f);
                }
            }
        }
        aufraeumen(l, f);
    }

    @Override
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {
        if (f.aufgabe != Aufgabe.NAHKAMPF) return;
        if (nahArm != null && l.getEntity(nahArm) instanceof SturmaugeArm a) a.loslassen();
        nahArm = null;
    }

    // ------------------------------------------------------------------ Was zaehlt (KataklysmusBoss)

    @Override
    public boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        if (a == Aufgabe.FERNKAMPF) return getroffen == this && !weitergegeben;
        return nahArm != null && getroffen.getUUID().equals(nahArm);
    }

    /** Eis-Treffer: Verlangsamung (Wurftrank), Iron's chilled, frostbite, slowed. */
    @Override
    public boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        if (effekt.is(MobEffects.MOVEMENT_SLOWDOWN)) return true;
        return effekt.unwrapKey().map(k -> k.location().getNamespace().equals("irons_spellbooks")
                && Set.of("chilled", "frostbite", "slowed").contains(k.location().getPath())).orElse(false);
    }

    @Override
    public boolean zaehltDebuffTreffer(DamageSource s) {
        return eis(s);
    }

    @Override
    public boolean zaehltHeilung() {
        return false;
    }

    /** Schutz: Absorption oder Iron's fortify. Resistenz nicht: Die haelt mancher Anhaenger von selbst aufrecht. */
    @Override
    public boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        if (effekt.is(MobEffects.ABSORPTION)) return true;
        return effekt.unwrapKey().map(k -> k.location().toString().equals("irons_spellbooks:fortify")).orElse(false);
    }

    @Override
    public boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(ModRegistry.UEBERLADEN);
    }

    // ------------------------------------------------------------------ Rest

    /** Der Wirbel reisst ab, das Auge faellt aus der Luft und erlischt. */
    @Override
    protected void stirbt(ServerLevel l) {
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 6f, 0.5f);
        l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2, getZ(), 120, 3, 3, 3, 0.3);
        double y = Boden.unter(l, getX(), getY() + 1.2, getZ(), 40);
        SturmaugeArena a = arena();
        Vec3 naechster = a == null ? null : a.naechster("landung", position());
        Vec3 unten = !Double.isNaN(y) ? new Vec3(getX(), y, getZ()) : naechster != null ? Boden.auf(l, naechster) : position();
        fahre(unten, abschnittMarke("boden"), STUERZEND, () -> {
            l.playSound(null, unten.x, unten.y, unten.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.6f);
            EffektEntity.truemmer(l, unten, 18, 0.6, l.getBlockState(BlockPos.containing(unten.x, unten.y - 0.2, unten.z)));
            beben(1.4, 60, 22);
        });
    }

    private static final RawAnimation WIRBEL = RawAnimation.begin().thenLoop("animation.sturmauge.wirbel"), KRANZ = RawAnimation.begin().thenLoop("animation.sturmauge.kranz");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(koerperRegler());
        controllers.add(new AnimationController<>(this, "wirbel", 0, s -> s.setAndContinue(WIRBEL)));
        controllers.add(new AnimationController<>(this, "kranz", 0, s -> s.setAndContinue(KRANZ)));
    }

    @Override
    protected ParticleOptions abschnittPartikel() {
        return ParticleTypes.CLOUD;
    }
}
