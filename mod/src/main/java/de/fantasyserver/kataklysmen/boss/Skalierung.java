package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** Formeln aus Abschnitt 16.2. N = Teilnehmerzahl (verschiedene Spieler seit Kampfbeginn). */
public final class Skalierung {
    private Skalierung() {}

    public static int koopMax() {
        return KataklysmenConfig.KOOP_MAX_SPIELER.get();
    }

    /** Leben = Basis x (1 + lebenProSpieler x (min(N, koopMax) - 1) + lebenUeberKoopMax x max(0, N - koopMax)). */
    public static double lebenFaktor(int n) {
        int k = koopMax();
        int nn = Math.max(1, n);
        return 1.0 + KataklysmenConfig.BOSS_LEBEN_PRO_SPIELER.get() * (Math.min(nn, k) - 1)
                + KataklysmenConfig.BOSS_LEBEN_PRO_SPIELER_UEBER_KOOP_MAX.get() * Math.max(0, nn - k);
    }

    /** Schaden = Basis x min(1 + schadenProSpieler x (N - 1), schadenMaxFaktor). */
    public static double schadenFaktor(int n) {
        int nn = Math.max(1, n);
        return Math.min(1.0 + KataklysmenConfig.BOSS_SCHADEN_PRO_SPIELER.get() * (nn - 1), KataklysmenConfig.BOSS_SCHADEN_MAX_FAKTOR.get());
    }

    // ------------------------------------------------------------------ Weltstufe (0 Haven bis 4 Pinnacle)

    /** Vielfaches des Lebens auf dieser Weltstufe, auch fuer das Leben der Teile eines Bosses. */
    public static double stufeLeben(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_LEBEN, stufe, 0.45);
    }

    /** Vielfaches des Schadens der Schlaege auf dieser Weltstufe. */
    public static double stufeSchaden(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_SCHADEN, stufe, 0.33);
    }

    /** Vielfaches des Schadens von Zonen, Dornen und Setzlingen auf dieser Weltstufe. */
    public static double stufeNebenSchaden(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_NEBENSCHADEN, stufe, 0.55);
    }

    /** Prozentschaden rechnet mit hoechstens so viel Leben des Bosses. */
    public static double prozentSchadenLeben(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_PROZENT_LEBEN, stufe, 100);
    }

    public static double stufeRuestungsdurchschlag(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_RUESTUNGSDURCHSCHLAG, stufe, 0);
    }

    public static double stufeSchutzdurchschlag(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_SCHUTZDURCHSCHLAG, stufe, 0);
    }

    /** Aufschlag auf den Schaden (0.2 = 20 Prozent), bevor der Anteil des Bosses zaehlt. */
    public static double schaerfeSchaden(int stufe) {
        return stufenWert(KataklysmenConfig.SCHAERFE_SCHADEN, stufe, 0);
    }

    public static double schaerfeRuestung(int stufe) {
        return stufenWert(KataklysmenConfig.SCHAERFE_RUESTUNG, stufe, 0);
    }

    public static double schaerfeSchutz(int stufe) {
        return stufenWert(KataklysmenConfig.SCHAERFE_SCHUTZ, stufe, 0);
    }

    public static double angriffPause(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_ANGRIFF_PAUSE_SEK, stufe, 2.4);
    }

    /** So viele Sekunden haelt das Leben des Bosses mindestens. */
    public static double kampfMindestSek(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_KAMPF_MINDEST_SEK, stufe, 90);
    }

    public static double stehenSchaden(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_STEHEN_SCHADEN, stufe, 0.15);
    }

    public static double mindestTreffer(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_MINDEST_TREFFER, stufe, 0);
    }

    public static double nachsetzenSek(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_NACHSETZEN_SEK, stufe, 0);
    }

    public static double fehlschlag(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_FEHLSCHLAG, stufe, 0);
    }

    public static double dienerAnzahl(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_DIENER_ANZAHL, stufe, 0);
    }

    public static double dienerSek(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_DIENER_SEK, stufe, 0);
    }

    public static double dienerLeben(int stufe) {
        return Math.max(0.1, stufenWert(KataklysmenConfig.STUFE_DIENER_LEBEN, stufe, 1));
    }

    public static double dienerTreffer(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_DIENER_TREFFER, stufe, 0);
    }

    public static double spannung(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_SPANNUNG, stufe, 0);
    }

    public static double wundeHeilung(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_WUNDE, stufe, 1);
    }

    public static double schutzSperreSek(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_SCHUTZ_SPERRE, stufe, 0);
    }

    public static double schutzNachwuchs(int stufe) {
        return stufenWert(KataklysmenConfig.STUFE_SCHUTZ_NACHWUCHS, stufe, 1);
    }

    /** Zu kurze Listen liefern ihren letzten Wert, leere oder abgeschaltete den Wert der ersten Weltstufe. */
    private static double stufenWert(ModConfigSpec.ConfigValue<List<? extends Number>> liste, int stufe, double ohne) {
        List<? extends Number> l = liste.get();
        if (!KataklysmenConfig.WELTSTUFEN_AKTIV.get() || l.isEmpty()) return ohne;
        return l.get(Math.max(0, Math.min(stufe, l.size() - 1))).doubleValue();
    }

    /** Hoechste aktive Koop-Stufe: 1 = nur Basisangriffe, sonst k mit min(N, koopMax) &gt;= k. */
    public static int hoechsteStufe(int n) {
        return Math.max(1, Math.min(Math.max(1, n), koopMax()));
    }

    public static boolean stufeAktiv(int n, int stufe) {
        return stufe <= 1 || Math.min(n, koopMax()) >= stufe;
    }

    /** Mehrfachziel-Angriffe waehlen hoechstens min(lebende Spieler, koopMax) Ziele. */
    public static int maxZiele(int lebende) {
        return Math.max(0, Math.min(lebende, koopMax()));
    }

    /** Fensterdauer einer Aufgabe in Ticks (Platzhalter aus der Config). */
    public static int fensterTicks(Aufgabe a) {
        double s = switch (a) {
            case BLOCKEN -> KataklysmenConfig.FENSTER_WUCHT_WARNUNG_SEK.get();
            case DEBUFFEN -> KataklysmenConfig.FENSTER_SCHUTZWERT_SEK.get();
            case BUFFEN -> KataklysmenConfig.FENSTER_BUFF_SEK.get();
            case FERNKAMPF -> KataklysmenConfig.FENSTER_SCHWACHPUNKT_SEK.get();
            case NAHKAMPF -> KataklysmenConfig.FENSTER_NAHKAMPF_SEK.get();
        };
        return (int) Math.round(s * 20);
    }
}
