package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.compat.Weltstufe;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Protokoll eines Bosskampfs, Grundlage fuer die Balance: Dauer je Phase, Schaden, Treffer und Tode je Spieler,
 * Ergebnis der Aufgaben und Zahl der Angriffe. Jeder Kampf haengt einen Absatz an {@code logs/kataklysmen-kaempfe.log}
 * an (Config {@code bosse.kampfprotokoll}), {@code /kataklysmen bericht} zeigt den letzten im Chat.
 */
public final class KampfBericht {
    /** Ausgang eines Kampfes. */
    public enum Ausgang { SIEG, ALLE_TOT, ABGEBROCHEN }

    private static final class Spieler {
        final String name;
        double schaden, erlitten;
        int treffer, gedeckelt, tode, stehen;

        Spieler(String name) {
            this.name = name;
        }
    }

    /** Zaehler je Aufgabe: erfuellt, verfehlt, durch Phasenwechsel oder Tod abgebrochen. */
    private static final int ERFUELLT = 0, VERFEHLT = 1, ABGEBROCHEN = 2;

    @Nullable private static String letzter;

    private final BossFight kampf;
    private final Map<UUID, Spieler> spieler = new LinkedHashMap<>();
    private final Map<Aufgabe, int[]> aufgaben = new EnumMap<>(Aufgabe.class);
    private final Map<String, Integer> angriffe = new TreeMap<>();
    /** Was den Spielern weh tat: Summe und Zahl der Treffer je Angriff. */
    private final Map<String, double[]> quellen = new TreeMap<>();
    /** Sekunden, die die Spieler auf einer Ebene waren. */
    private final Map<String, Integer> ebenen = new LinkedHashMap<>();
    /** Beginn je Phase in Kampf-Ticks, -1 = nicht erreicht. */
    private final long[] phaseAb = {-1, -1, -1};
    private double umgebung;
    private boolean fertig;

    KampfBericht(BossFight kampf) {
        this.kampf = kampf;
    }

    /** Der Bericht des letzten beendeten Kampfes seit dem Serverstart, sonst null. */
    @Nullable
    public static String letzter() {
        return letzter;
    }

    // ------------------------------------------------------------------ Mitschreiben

    void phase(int p) {
        if (phaseAb[p - 1] < 0) phaseAb[p - 1] = kampf.now();
    }

    void angriff(String name) {
        angriffe.merge(name, 1, Integer::sum);
    }

    void aufgabe(Aufgabe a, boolean erfuellt) {
        aufgaben.computeIfAbsent(a, k -> new int[3])[erfuellt ? ERFUELLT : VERFEHLT]++;
    }

    void aufgabeAbgebrochen(Aufgabe a) {
        aufgaben.computeIfAbsent(a, k -> new int[3])[ABGEBROCHEN]++;
    }

    /** Schaden am Boss nach allen Faktoren, auf das volle Leben mit N hochgerechnet. {@code p} null = Umgebung. */
    void schaden(@Nullable ServerPlayer p, double menge, boolean gedeckelt) {
        if (p == null) {
            umgebung += menge;
            return;
        }
        Spieler s = spieler(p);
        s.schaden += menge;
        s.treffer++;
        if (gedeckelt) s.gedeckelt++;
    }

    void erlitten(ServerPlayer p, double menge, String quelle) {
        if (menge <= 0) return;
        spieler(p).erlitten += menge;
        double[] q = quellen.computeIfAbsent(quelle, k -> new double[2]);
        q[0] += menge;
        q[1]++;
    }

    /** Einmal je Sekunde und Spieler: auf welcher Ebene er ist (nur Bosse, die ihre Ebenen benennen). */
    public void ebene(String name) {
        ebenen.merge(name, 1, Integer::sum);
    }

    /** Der Einschlag fuer Stehenbleiben hat ihn getroffen. */
    void stehenGeblieben(ServerPlayer p) {
        spieler(p).stehen++;
    }

    void tod(ServerPlayer p) {
        spieler(p).tode++;
    }

    private Spieler spieler(ServerPlayer p) {
        return spieler.computeIfAbsent(p.getUUID(), k -> new Spieler(p.getGameProfile().getName()));
    }

    // ------------------------------------------------------------------ Auswertung

    /** Kampfdauer in Ticks seit dem Ende des Auftritts. */
    public long dauer() {
        return phaseAb[0] < 0 ? 0 : kampf.now() - phaseAb[0];
    }

    /** Minuten und Sekunden, z. B. 7:42. */
    public static String zeit(long ticks) {
        long s = Math.max(0, ticks) / 20;
        return s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
    }

    /** Beendet den Bericht (nur der erste Aufruf zaehlt) und schreibt ihn weg. {@code rest} = Lebensanteil des Bosses. */
    void abschliessen(Ausgang ausgang, double leben, double lebenFaktor, double rest) {
        if (fertig) return;
        fertig = true;
        if (phaseAb[0] < 0) return;
        String text = text(ausgang, leben, lebenFaktor, rest);
        letzter = text;
        Kataklysmen.LOGGER.info("Kataklysmen: Kampfbericht\n{}", text);
        if (!KataklysmenConfig.KAMPFPROTOKOLL.get()) return;
        Path datei = FMLPaths.GAMEDIR.get().resolve("logs").resolve("kataklysmen-kaempfe.log");
        try {
            Files.createDirectories(datei.getParent());
            Files.writeString(datei, text + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            Kataklysmen.LOGGER.warn("Kataklysmen: Kampfbericht nicht geschrieben ({})", e.toString());
        }
    }

    private String text(Ausgang ausgang, double leben, double lebenFaktor, double rest) {
        StringBuilder b = new StringBuilder();
        b.append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("  ").append(kampf.type.boss)
                .append("  ").append(switch (ausgang) {
                    case SIEG -> "SIEG";
                    case ALLE_TOT -> "ALLE TOT ODER DRAUSSEN";
                    case ABGEBROCHEN -> "ABGEBROCHEN";
                }).append("  N = ").append(kampf.n()).append("  Weltstufe ").append(Weltstufe.name(kampf.weltstufe())).append("  Dauer ").append(zeit(dauer()));
        if (ausgang != Ausgang.SIEG) b.append("  Boss bei ").append(Math.round(rest * 100)).append(" %");
        b.append("\n  Phasen:");
        for (int i = 0; i < 3; i++) {
            if (phaseAb[i] < 0) continue;
            long bis = i < 2 && phaseAb[i + 1] >= 0 ? phaseAb[i + 1] : kampf.now();
            b.append(i == 0 ? " " : ", ").append(i + 1).append(" = ").append(zeit(bis - phaseAb[i]));
        }
        double gesamt = umgebung;
        for (Spieler s : spieler.values()) gesamt += s.schaden;
        b.append(String.format(Locale.ROOT, "\n  Leben %.0f, Schaden %.0f, davon Umgebung %.0f", leben * lebenFaktor, gesamt, umgebung));
        for (Spieler s : spieler.values())
            b.append(String.format(Locale.ROOT, "\n  %s: %.0f Schaden (%.0f %%), %d Treffer, davon %d am Hoechstwert, %.0f erlitten, %d Mal stehen geblieben, %d Tode",
                    s.name, s.schaden, gesamt <= 0 ? 0 : s.schaden / gesamt * 100, s.treffer, s.gedeckelt, s.erlitten, s.stehen, s.tode));
        if (!aufgaben.isEmpty()) {
            b.append("\n  Aufgaben (erfuellt/verfehlt/abgebrochen):");
            aufgaben.forEach((a, z) -> b.append(' ').append(a.id()).append(' ').append(z[ERFUELLT]).append('/').append(z[VERFEHLT]).append('/').append(z[ABGEBROCHEN]));
        }
        if (!angriffe.isEmpty()) {
            b.append("\n  Angriffe:");
            angriffe.forEach((n, z) -> b.append(' ').append(n).append(' ').append(z));
        }
        if (!quellen.isEmpty()) {
            b.append("\n  Erlitten durch (Schaden, Treffer):");
            quellen.entrySet().stream().sorted((x, y) -> Double.compare(y.getValue()[0], x.getValue()[0]))
                    .forEach(e -> b.append(String.format(Locale.ROOT, " %s %.0f (%.0f)", e.getKey(), e.getValue()[0], e.getValue()[1])));
        }
        int sek = ebenen.values().stream().mapToInt(x -> x).sum();
        if (sek > 0) {
            b.append("\n  Spieler auf Ebene:");
            ebenen.forEach((n, z) -> b.append(' ').append(n).append(' ').append(Math.round(100.0 * z / sek)).append(" %"));
        }
        return b.append('\n').toString();
    }
}
