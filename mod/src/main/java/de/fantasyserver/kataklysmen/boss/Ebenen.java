package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.arena.PlanArena;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Der Boss verlaesst seine Ebene und macht sie eine Zeit lang unbrauchbar: Sie glueht (friert, wuchert) auf, und ihre Sprungfelder
 * werfen die Spieler zu ihm.
 * Ab Phase 3 ist der Boden verdorben, gekaempft wird auf dem, was aus ihm kam (Schollen, Kristalle, Haende, Blueten), und den oberen Ebenen. Waehrend einer Aufgabe ruht das Feld.
 * Das Sturmauge hat eine eigene Fassung, weil sein Platz ganz wegbricht.
 */
public final class Ebenen {
    /** Hoehenbaender, gemessen vom Arenaboden. */
    public enum Stock {
        TIEF, BODEN, MITTE, HOCH;

        public static Stock von(double y) {
            return y < -1 ? TIEF : y < 3.5 ? BODEN : y < 10 ? MITTE : HOCH;
        }

        private double ab() {
            return new double[]{-24, -1, 3.5, 10}[ordinal()];
        }

        private double bis() {
            return new double[]{-1, 3.5, 10, 45}[ordinal()];
        }
    }

    public static final String NAME = "ebene";
    private static final int WARNUNG = 120, AN = 160, TAKT = 10, FRIST = 20;
    /** So lange bleibt er danach auf einer Ebene (Phase 1 bis 3). */
    private static final int[] BLEIBT = {560, 460, 340};
    private static final double FELD_R = 12;
    /** So weit von ihm landet man, wenn die Felder verteilen ({@link PlanArena#verteilt}). */
    public static final double ABSTAND = 9;

    /** Eine Flaeche mit Zeichen: Nur wer lange genug auf einer stand, nimmt Schaden. */
    private record Feld(Vec3 mitte, long seit, long bis) {
        boolean deckt(Vec3 p, double rand) {
            return Math.abs(p.y - mitte.y) < 2.2 && Math.hypot(p.x - mitte.x, p.z - mitte.z) <= FELD_R - rand;
        }
    }

    private final AufgabenBoss b;
    private final ParticleOptions funken;
    private final SoundEvent ton;
    private final Set<Stock> geladen = EnumSet.noneOf(Stock.class);
    private final List<Feld> felder = new ArrayList<>();
    private long geladenAb, geladenBis, wechselAb = -1, folgtAb;
    private int verzug;
    /** Bis dahin ist er auf dem Weg zu seinem Ziel, danach zaehlt, wo er steht. */
    private long zielBis;
    @Nullable private Vec3 ziel, gemieden;

    public Ebenen(AufgabenBoss b, ParticleOptions funken, SoundEvent ton) {
        this.b = b;
        this.funken = funken;
        this.ton = ton;
    }

    @Nullable
    private PlanArena arena() {
        return b.kampf != null && b.kampf.layout instanceof PlanArena a && a.mitEbenen() ? a : null;
    }

    private static Stock stock(PlanArena a, double y) {
        return Stock.von(y - a.ursprung().getY());
    }

    public boolean geladen(Stock s) {
        return geladen.contains(s) && b.jetzt >= geladenAb;
    }

    /** Ist diese Ebene gesperrt oder wird sie es gleich? */
    public boolean sperrt(Stock s) {
        return geladen.contains(s);
    }

    /** Liegt diese Stelle auf einer Ebene, die gerade unbrauchbar ist oder es gleich wird? */
    public boolean meidet(Vec3 q) {
        PlanArena a = arena();
        return a != null && (geladen.contains(stock(a, q.y + 0.5)) || b.unbrauchbar(q));
    }

    /** Jetzt keine neue Aufgabe: Erst muessen alle die Ebene wechseln. */
    boolean sperrtAufgaben() {
        return !geladen.isEmpty() && b.jetzt < (b.phase() >= 3 ? geladenAb : geladenBis);
    }

    /** Die Ebene, auf die er wollte, {@code null} = noch kein Wechsel. */
    @Nullable
    public Stock ziel() {
        PlanArena a = arena();
        return a == null || ziel == null ? null : stock(a, ziel.y);
    }

    /** Solange alle klettern muessen, legt er nichts obendrauf. */
    boolean warnt() {
        return !geladen.isEmpty() && b.jetzt < geladenAb + 30;
    }

    /** Muss er jetzt die Ebene wechseln, oder steht er selbst auf einer unbrauchbaren? */
    public boolean faellig() {
        PlanArena a = arena();
        if (a == null || wechselAb < 0) return false;
        if (b.jetzt >= wechselAb) return true;
        return b.jetzt >= Math.max(geladenAb, folgtAb) && geladen(stock(a, b.getY() + 0.5)) && !b.unterwegs();
    }

    public void loese(ServerLevel l) {
        if (b.jetzt >= wechselAb) wechsle(l);
        else folge(l);
    }

    /** Ein Platz fuer ihn auf einer dieser Ebenen, eher in der Naehe der Spieler. */
    @Nullable
    private Vec3 platz(ServerLevel l, PlanArena a, Set<Stock> wo) {
        List<ServerPlayer> alle = b.lebende(l);
        Vec3 bei = alle.isEmpty() ? b.position() : alle.get(b.getRandom().nextInt(alle.size())).position();
        List<Vec3> orte = a.bossPlaetze();
        orte.removeIf(q -> !wo.contains(stock(a, q.y)) || !b.gleitet() && !b.kommtHin(q));
        // Wer schwebt, nimmt lieber einen Ort ohne Mauer auf dem Weg
        if (b.gleitet() && orte.stream().anyMatch(b::kommtHin)) orte.removeIf(q -> !b.kommtHin(q));
        // Nicht dorthin, wo schon einer steht: Der kaeme sonst nicht mehr weg
        if (orte.stream().anyMatch(q -> !b.bedraengt(q, ABSTAND))) orte.removeIf(q -> b.bedraengt(q, ABSTAND));
        orte.sort(Comparator.comparingDouble(q -> Math.hypot(q.x - bei.x, q.z - bei.z) + (b.gleitet() ? q.distanceTo(b.position()) : 0)));
        return orte.isEmpty() ? null : orte.get(b.getRandom().nextInt(Math.min(3, orte.size())));
    }

    private Set<Stock> verdorben() {
        return b.phase() >= 3 ? EnumSet.of(Stock.TIEF, Stock.BODEN) : EnumSet.noneOf(Stock.class);
    }

    /** Er wechselt die Ebene; die, auf der die meisten stehen, wird unbrauchbar. */
    public void wechsle(ServerLevel l) {
        PlanArena a = arena();
        if (a == null) return;
        ende();
        int[] zahl = new int[Stock.values().length];
        List<ServerPlayer> alle = b.lebende(l);
        for (ServerPlayer p : alle) zahl[stock(a, p.getY() + 0.5).ordinal()]++;
        Stock voll = stock(a, b.getY() + 0.5);
        for (Stock s : Stock.values()) if (zahl[s.ordinal()] > zahl[voll.ordinal()]) voll = s;
        // Auf den Schollen sperrt er nicht die ganze Ebene: Die vollste geht unter
        boolean eine = b.phase() >= 3 && voll == Stock.MITTE && a.gebilde() != null && a.gebilde().stattEbene() && alle.stream().anyMatch(p -> a.gebilde().darauf(p.position())) && untergang(l, a, WARNUNG);
        Set<Stock> weg = verdorben(), frei = EnumSet.complementOf(EnumSet.copyOf(weg.isEmpty() ? EnumSet.noneOf(Stock.class) : weg));
        frei.remove(voll);
        if (b.grubeMit() && voll == Stock.BODEN) {
            weg.add(Stock.TIEF);
            frei.remove(Stock.TIEF);
        }
        ziel = platz(l, a, frei);
        if (eine) {
            if (ziel == null) ziel = platz(l, a, EnumSet.of(voll));
        } else if (ziel == null) {
            // Sonst gibt es fuer ihn keine Ebene: Dann bleibt die der Spieler heil
            weg.remove(voll);
            weg.retainAll(verdorben());
            ziel = platz(l, a, EnumSet.of(voll));
        } else weg.add(voll);
        wechselAb = b.jetzt + WARNUNG + AN + BLEIBT[b.phase() - 1];
        if (ziel == null || weg.isEmpty()) return;
        geladen.addAll(weg);
        geladenAb = b.jetzt + WARNUNG;
        geladenBis = b.phase() >= 3 ? wechselAb : geladenAb + AN;
        folgtAb = geladenAb + 60;
        verzug = 0;
        for (Stock s : geladen) b.ebeneBricht(l, a, s, WARNUNG);
        l.playSound(null, b.getX(), b.getY(), b.getZ(), ton, SoundSource.HOSTILE, 6f, 0.5f);
        for (ServerPlayer p : alle) {
            if (!geladen.contains(stock(a, p.getY() + 0.5))) continue;
            p.playNotifySound(ton, SoundSource.HOSTILE, 1.2f, 0.7f);
            p.displayClientMessage(Component.translatable("kataklysmen.ebene." + b.figur() + (ziel.y > p.getY() ? ".hoch" : ".runter")).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
        }
        zielBis = b.jetzt + 100;
        b.geheZu(l, ziel);
    }

    private long untergangAb;

    /** Einer der Plaetze aus Phase 3 geht unter, am liebsten der vollste, nie seiner. */
    private boolean untergang(ServerLevel l, PlanArena a, int warnung) {
        List<ServerPlayer> alle = b.lebende(l);
        Vec3 m = a.gebilde().untergang(l, alle, ziel != null && b.jetzt < zielBis ? List.of(b.position(), ziel) : List.of(b.position()), warnung);
        if (m == null) return false;
        b.kreis(m, 4.8, Telegraph.VIOLETT, warnung);
        if (b.kampf.bericht() != null) b.kampf.bericht().angriff("untergang");
        for (ServerPlayer p : alle) if (Math.abs(p.getY() - m.y) < 4 && Math.hypot(p.getX() - m.x, p.getZ() - m.z) < 7) {
            p.playNotifySound(ton, SoundSource.HOSTILE, 1.2f, 0.7f);
            p.displayClientMessage(Component.translatable("kataklysmen.ebene." + b.figur() + ".sinkt").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
        }
        return true;
    }

    /** Ab und zu geht einer unter, auch ohne dass er die Ebene wechselt. Aufgaben und Kletterpausen bleiben frei. */
    private void untergaenge(ServerLevel l, PlanArena a) {
        int takt = b.phase() < 3 || a.gebilde() == null ? 0 : a.gebilde().untergangTakt();
        if (takt <= 0 || b.angriffeAus) return;
        if (b.aufgabeLaeuft() || warnt() || b.jetzt < b.pauseBis) untergangAb = Math.max(untergangAb, b.jetzt + 60);
        else if (b.jetzt >= untergangAb) untergangAb = b.jetzt + (untergang(l, a, 90) ? takt : 60);
    }

    private void folge(ServerLevel l) {
        PlanArena a = arena();
        folgtAb = b.jetzt + 120;
        Vec3 q = a == null ? null : platz(l, a, EnumSet.complementOf(EnumSet.copyOf(geladen)));
        if (q == null) {
            // Er kommt nicht weg: Dann wird die Ebene wieder frei, statt dass er auf ihr sitzen bleibt
            if (b.phase() < 3) ende();
            return;
        }
        ziel = q;
        zielBis = b.jetzt + 100;
        b.geheZu(l, q);
    }

    /** Phase 3 beginnt: Nach {@code platzt} Ticks kommt aus dem Boden, worauf man dann kaempft. */
    void phase(ServerLevel l, int neu, int platzt) {
        PlanArena a = arena();
        ende();
        if (a == null) return;
        wechselAb = b.pauseBis + (neu == 3 ? 0 : 160);
        if (neu != 3) {
            b.spaeterFest(platzt, () -> a.umbau(l, neu));
            return;
        }
        for (Vec3 p : a.orte("pfeiler")) b.zeichen(KampfEffekt.Art.RING, Telegraph.GRUEN, new Vec3(p.x, a.ursprung().getY() + 1, p.z), 4, 3.2, 0, platzt);
        b.pauseBis = Math.max(b.pauseBis, b.jetzt + platzt + a.pfeilerDauer());
        wechselAb = b.pauseBis;
        untergangAb = b.pauseBis + 200;
        for (ServerPlayer p : b.lebende(l)) p.displayClientMessage(Component.translatable("kataklysmen.ebene." + b.figur() + ".bricht").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
        // Erst steht alles, dann veraendert sich alles um sie herum
        b.spaeterFest(platzt + a.pfeilerDauer() + 5, () -> a.umbau(l, 3));
        b.spaeterFest(platzt, () -> {
            a.pfeiler(l);
            b.beben(1.2, 60, a.pfeilerDauer());
            // Wer schwebt, macht Platz
            Vec3 q = b.gleitet() ? platz(l, a, EnumSet.of(Stock.MITTE, Stock.HOCH)) : null;
            if (q != null) b.geheZu(l, q);
        });
    }

    void ende() {
        geladen.clear();
        felder.clear();
    }

    /** Der Boden, auf oder dicht ueber dem ein Spieler gerade ist. Ein Huepfer hilft nicht, ein Aufwind schon. */
    @Nullable
    private static Vec3 bodenVon(ServerLevel l, ServerPlayer p) {
        double y = Boden.unter(l, p.getX(), p.getY() + 0.6, p.getZ(), 2);
        return Double.isNaN(y) || p.getY() - y > 1.4 ? null : new Vec3(p.getX(), y, p.getZ());
    }

    void tick(ServerLevel l) {
        PlanArena a = arena();
        if (a == null) return;
        long jetzt = b.jetzt;
        if (wechselAb < 0) wechselAb = jetzt + BLEIBT[0];
        felder(l, a);
        untergaenge(l, a);
        if (geladen.isEmpty()) return;
        if (jetzt >= geladenBis && b.phase() < 3) {
            ende();
            return;
        }
        // Solange er selbst noch auf der Ebene ist, beginnt sie nicht zu schaden
        if (b.phase() < 3 && jetzt == geladenAb - 1 && verzug < 80 && !b.aufgabeLaeuft() && geladen.contains(stock(a, b.getY() + 0.5))) {
            verzug++;
            geladenAb++;
            geladenBis++;
        }
        // Waehrend einer Aufgabe glimmt es nur
        double staerke = b.aufgabeLaeuft() ? 0.25 : Math.clamp(1 - (geladenAb - jetzt) / (double) WARNUNG, 0.1, 1);
        if (jetzt % AufgabenBoss.BELAG_TAKT == 0) for (Stock s : geladen) b.ebeneZeigen(l, Vec3.atLowerCornerOf(a.ursprung()), s.ab(), s.bis(), staerke);
        if (b.aufgabeLaeuft()) {
            // Wer eine Aufgabe loest, darf dafuer ueberall hin. Danach warnt es neu
            felder.clear();
            geladenAb = Math.max(geladenAb, jetzt + 60);
            return;
        }
        felder.removeIf(f -> jetzt > f.bis + 8);
        for (ServerPlayer p : b.lebende(l)) {
            Vec3 s = bodenVon(l, p);
            if (s == null || !geladen.contains(stock(a, s.y))) continue;
            // Zeichen legen, wo noch keins liegt oder das alte gleich endet
            if (jetzt % 3 == 0 && felder.stream().noneMatch(f -> f.deckt(s, 4) && f.bis - jetzt > 14)) {
                boolean warnt = geladenAb - jetzt > 20;
                int ticks = (int) (warnt ? geladenAb - jetzt : 50);
                // Ein Zeichen, das ein altes abloest, gilt schon so lange wie dieses
                long seit = felder.stream().filter(f -> f.deckt(s, 0)).mapToLong(f -> f.seit).min().orElse(jetzt);
                felder.add(new Feld(s, seit, jetzt + ticks));
                if (warnt) b.kreis(s, FELD_R, Telegraph.VIOLETT, ticks);
                else b.zeichen(KampfEffekt.Art.FELD, Telegraph.VIOLETT, s, FELD_R, 0, 0, ticks);
            }
            if (jetzt < geladenAb) continue;
            if (jetzt % 4 == 0) l.sendParticles(funken, s.x, s.y + 0.15, s.z, 8, 2.5, 0.05, 2.5, 0.05);
            // Wer eben erst hier landete, hat noch Zeit, am Eingang mehr
            long frist = s.distanceTo(Vec3.atBottomCenterOf(a.spawn(a.ursprung()))) < 5 ? 60 : FRIST;
            if (jetzt % TAKT != 0 || felder.stream().noneMatch(f -> f.deckt(s, 0) && (jetzt - f.seit >= frist || f.seit < geladenAb - 40))) continue;
            b.unter(NAME, () -> b.ohneSchutz(p, Skalierung.spannung(b.kampf.weltstufe()) * TAKT / 20.0, AufgabenBoss.SPANNUNG));
            if (jetzt % 20 == 0) l.playSound(null, s.x, s.y, s.z, ton, SoundSource.HOSTILE, 0.6f, 1.6f);
        }
    }

    /**
     * Fuehrt die Sprungfelder: Von gesperrten Ebenen werfen sie auf eine sichere, die kleinen werfen immer. Nie landet man direkt vor ihm;
     * jedes dritte (wo sie sich verteilen) oder jedes ausser dem dritten fuehrt aber in seine Naehe, damit man an ihn herankommt.
     */
    private void felder(ServerLevel l, PlanArena a) {
        Vec3 er = ziel != null && b.jetzt < zielBis ? ziel : b.position();
        Stock dort = stock(a, er.y);
        if (gemieden == null || er.distanceTo(gemieden) > 4) {
            a.felderMeiden(er, ABSTAND);
            gemieden = er;
        }
        List<Vec3> alle = a.sprungfelder();
        a.felderLaden(l, this::meidet, (von, q) -> {
            double weit = Math.hypot(q.x - von.x, q.z - von.z), bei = q.distanceTo(er);
            // Mitten zu ihm nur, wenn es nicht anders geht, und nicht viele Felder auf dieselbe Stelle
            double r = weit + (bei < ABSTAND ? 60 : 0) + 18 * a.naheZiele(von, q);
            return alle.indexOf(von) % 3 == 0 == a.verteilt() ? r + 0.9 * bei + (stock(a, q.y) == dort ? 0 : 8) : r;
        });
        if (b.jetzt % 20 == 0) for (PlanArena.Wurf w : a.geladeneFelder()) b.zeichen(KampfEffekt.Art.RING, Telegraph.GRUEN, w.ort(), PlanArena.FELD_R + 0.4, 0.9, 0, 20);
    }
}
