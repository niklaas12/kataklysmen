package de.fantasyserver.kataklysmen;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * config/kataklysmen-common.toml. Alle Werte aus Abschnitt 11 des Konzepts. Was dort als "Startwert" oder
 * "Platzhalter" steht, wird beim Testen abgestimmt und gehoert nicht in den Code.
 */
public final class KataklysmenConfig {
    public static final ModConfigSpec SPEC;

    /** Werte eines Bosses auf der ersten Weltstufe mit einem Spieler. Weltstufe und Teilnehmer vervielfachen Leben und Schaden (boss/Skalierung). */
    public record BossWerte(ModConfigSpec.DoubleValue leben, ModConfigSpec.DoubleValue schaden, ModConfigSpec.DoubleValue ruestung, ModConfigSpec.DoubleValue haerte, ModConfigSpec.DoubleValue schaerfe,
                            ModConfigSpec.DoubleValue druck, ModConfigSpec.DoubleValue lueckeSek) {}

    // ---- Ablauf
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.DoubleValue OMEN_TRUHEN_CHANCE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> OMEN_TRUHEN;
    public static final ModConfigSpec.DoubleValue OMEN_BOSS_CHANCE;
    public static final ModConfigSpec.DoubleValue MATERIAL_MOB_CHANCE;
    public static final ModConfigSpec.DoubleValue MATERIAL_PASSENDE;
    public static final ModConfigSpec.IntValue MATERIAL_BOSS_ANZAHL;
    public static final ModConfigSpec.IntValue MATERIAL_BOSS_STOFF;
    public static final ModConfigSpec.BooleanValue MATERIAL_BOSS_TROPHAEE;
    public static final ModConfigSpec.DoubleValue MATERIAL_BOSS_ROLLE;
    public static final ModConfigSpec.BooleanValue MATERIAL_SPAWNER_MOBS;
    public static final ModConfigSpec.DoubleValue EVENTMOBS_PRO_MINUTE;
    public static final ModConfigSpec.IntValue EVENTMOBS_MAX_NAHE;
    public static final ModConfigSpec.IntValue EVENTMOBS_ABSTAND_MIN;
    public static final ModConfigSpec.IntValue EVENTMOBS_ABSTAND_MAX;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EVENTMOBS_GEWICHTE;
    public static final ModConfigSpec.IntValue EVENTMOBS_STANDARD_GEWICHT;
    public static final ModConfigSpec.BooleanValue OMEN_APOTHEOSIS_BOSSE;
    public static final ModConfigSpec.DoubleValue COOLDOWN_MIN_WOCHEN;
    public static final ModConfigSpec.DoubleValue COOLDOWN_MAX_WOCHEN;
    public static final ModConfigSpec.DoubleValue WURF_EWIGE_NACHT;
    public static final ModConfigSpec.DoubleValue EVENT_HOECHSTDAUER_WOCHEN;
    public static final ModConfigSpec.IntValue NACHWIRKUNG_SEKUNDEN;
    public static final ModConfigSpec.IntValue START_VORZEICHEN_SEKUNDEN;
    public static final ModConfigSpec.DoubleValue VORZEICHEN_MIN_STUNDEN;

    // ---- Hinweise
    public static final ModConfigSpec.DoubleValue HINWEIS_START_ANTEIL;
    public static final ModConfigSpec.DoubleValue HINWEIS_RAUSCHEN_GRAD;

    // ---- Riss und Arena
    public static final ModConfigSpec.IntValue RISS_ABSTAND_MAX;
    public static final ModConfigSpec.IntValue RISS_ABSTAND_ZU_KOLONIE;
    public static final ModConfigSpec.IntValue KOLONIE_REICHWEITE;
    public static final ModConfigSpec.IntValue KOLONIE_PUFFER;
    public static final ModConfigSpec.IntValue ARENA_SLOT_ABSTAND;
    public static final ModConfigSpec.IntValue ARENA_HOEHE;
    public static final ModConfigSpec.IntValue BOSS_ERWACHEN_SEKUNDEN;
    public static final ModConfigSpec.IntValue ARENA_NACHLAUF_SEKUNDEN;
    public static final ModConfigSpec.BooleanValue TOD_HALTBARKEITSABZUG;
    public static final ModConfigSpec.DoubleValue TOD_HALTBARKEITSABZUG_ANTEIL;

    // ---- Debuffs
    public static final ModConfigSpec.DoubleValue DEBUFF_MIN_LEBEN;
    public static final ModConfigSpec.IntValue DEBUFF_MAX_STUFE;
    public static final ModConfigSpec.DoubleValue DEBUFF_ANSTIEG;
    public static final ModConfigSpec.DoubleValue DEBUFF_ABBAU;
    public static final ModConfigSpec.DoubleValue DEBUFF_ABBAU_ANDERE_DIM;
    public static final ModConfigSpec.IntValue DEBUFF_GEBAEUDE_LICHT;
    public static final ModConfigSpec.BooleanValue SCHUTZRAUM;
    public static final ModConfigSpec.IntValue SCHUTZRAUM_WEITE, SCHUTZRAUM_HOEHE, SCHUTZRAUM_GROESSE;

    // ---- Pulsplan und Wetter
    public static final ModConfigSpec.IntValue PULS_NACHT_START;
    public static final ModConfigSpec.IntValue PULS_NACHT_ENDE;
    public static final ModConfigSpec.DoubleValue PULS_TAG_CHANCE;
    public static final ModConfigSpec.DoubleValue PULS_TAG_MIN_DAUER_MIN;
    public static final ModConfigSpec.DoubleValue PULS_TAG_MAX_DAUER_MIN;
    public static final ModConfigSpec.DoubleValue PULS_TAG_RUHE_MIN_MIN;
    public static final ModConfigSpec.IntValue WETTER_ABGLEICH_TICKS;
    public static final ModConfigSpec.BooleanValue KALENDER_FESTHALTEN;
    public static final ModConfigSpec.BooleanValue WETTER_STEUERN;
    public static final ModConfigSpec.BooleanValue SCHNEEDECKE_UEBERALL;

    // ---- Kolonien
    public static final ModConfigSpec.DoubleValue KOLONIEWACHSTUM_WINTER;
    public static final ModConfigSpec.DoubleValue KOLONIEWACHSTUM_WUCHERUNG;

    // ---- Client-Staerke (vom Server vorgegeben)
    public static final ModConfigSpec.DoubleValue STAERKE_VORZEICHEN;
    public static final ModConfigSpec.DoubleValue STAERKE_RUHE;
    public static final ModConfigSpec.DoubleValue TEXTUR_VOLL_AB;

    // ---- Boss-Skalierung (Abschnitt 16)
    public static final ModConfigSpec.IntValue KOOP_MAX_SPIELER;
    public static final ModConfigSpec.DoubleValue BOSS_LEBEN_PRO_SPIELER;
    public static final ModConfigSpec.DoubleValue BOSS_LEBEN_PRO_SPIELER_UEBER_KOOP_MAX;
    public static final ModConfigSpec.DoubleValue BOSS_SCHADEN_PRO_SPIELER;
    public static final ModConfigSpec.DoubleValue BOSS_SCHADEN_MAX_FAKTOR;
    public static final ModConfigSpec.DoubleValue FERNKAMPF_MIN_ABSTAND;
    public static final ModConfigSpec.DoubleValue NAHKAMPF_MAX_ABSTAND;
    public static final ModConfigSpec.DoubleValue SCHULE_SCHWAECHE;
    public static final ModConfigSpec.DoubleValue SCHULE_RESISTENZ;
    public static final ModConfigSpec.IntValue PHASEN_PAUSE_SEKUNDEN;
    public static final ModConfigSpec.DoubleValue AUFTRITT_SEK;
    public static final ModConfigSpec.DoubleValue STERBEN_SEK;
    public static final ModConfigSpec.DoubleValue TREFFER_MAX_ANTEIL;
    public static final ModConfigSpec.BooleanValue WELTSTUFEN_AKTIV;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> STUFE_LEBEN;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> STUFE_NEBENSCHADEN, STUFE_PROZENT_LEBEN;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> STUFE_SCHADEN;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> STUFE_RUESTUNGSDURCHSCHLAG;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> STUFE_SCHUTZDURCHSCHLAG;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> SCHAERFE_SCHADEN, SCHAERFE_RUESTUNG, SCHAERFE_SCHUTZ;
    public static final ModConfigSpec.IntValue BOSS_ERFAHRUNG;
    public static final ModConfigSpec.BooleanValue KAMPFPROTOKOLL;
    public static final ModConfigSpec.IntValue SETZLINGE_MAX;
    public static final ModConfigSpec.DoubleValue FENSTER_WUCHT_WARNUNG_SEK;
    public static final ModConfigSpec.DoubleValue FENSTER_SCHWACHPUNKT_SEK;
    public static final ModConfigSpec.DoubleValue FENSTER_NAHKAMPF_SEK;
    public static final ModConfigSpec.DoubleValue FENSTER_SCHUTZWERT_SEK;
    public static final ModConfigSpec.DoubleValue FENSTER_BUFF_SEK;
    private static final ModConfigSpec.DoubleValue[] AUFGABE_VERSATZ = new ModConfigSpec.DoubleValue[6];
    public static final ModConfigSpec.IntValue ANFORDERUNG_BASIS;
    public static final ModConfigSpec.DoubleValue ANFORDERUNG_PRO_STUFE;

    // ---- Sturmfront (Abschnitt 9, M2)
    public static final ModConfigSpec.DoubleValue STURM_NACHREGEN_MIN;
    public static final ModConfigSpec.DoubleValue BLITZE_PRO_MINUTE;
    public static final ModConfigSpec.DoubleValue BLITZ_METALL_FAKTOR;
    public static final ModConfigSpec.DoubleValue BLITZ_METALL_TREFFER_RADIUS;
    public static final ModConfigSpec.IntValue BLITZ_ABSTAND_MAX;
    public static final ModConfigSpec.IntValue BLITZABLEITER_RADIUS;
    public static final ModConfigSpec.DoubleValue BLITZ_SCHADEN;
    public static final ModConfigSpec.DoubleValue BLITZ_SCHADEN_RADIUS;
    public static final ModConfigSpec.DoubleValue BLITZ_LADUNG_DIREKT;
    public static final ModConfigSpec.DoubleValue BLITZ_LADUNG_NAH;
    public static final ModConfigSpec.DoubleValue BLITZ_LADUNG_NAH_RADIUS;
    public static final ModConfigSpec.DoubleValue FERNE_BLITZE_PRO_MINUTE;
    public static final ModConfigSpec.DoubleValue ENTLADUNG_SCHADEN;
    public static final ModConfigSpec.DoubleValue ENTLADUNG_RADIUS;
    public static final ModConfigSpec.DoubleValue LADUNG_ABBAU_BLITZABLEITER;
    public static final ModConfigSpec.DoubleValue BLITZABLEITER_KONTAKT;
    public static final ModConfigSpec.DoubleValue AMULETT_LADUNG_FAKTOR;
    public static final ModConfigSpec.DoubleValue BOEEN_STAERKE;
    public static final ModConfigSpec.DoubleValue BOEEN_ABSTURZ_CHANCE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> METALL_ORIGINS;

    // ---- Das Sturmauge (Abschnitt 17.3, M2)
    public static final BossWerte STURMAUGE_WERTE;
    public static final ModConfigSpec.DoubleValue STURMAUGE_PHASE2_AB;
    public static final ModConfigSpec.DoubleValue STURMAUGE_PHASE3_AB;
    public static final ModConfigSpec.ConfigValue<List<? extends Number>> STUFE_ANGRIFF_PAUSE_SEK, STUFE_KAMPF_MINDEST_SEK, STUFE_STEHEN_SCHADEN, STUFE_MINDEST_TREFFER, STUFE_WUNDE, STUFE_SCHUTZ_SPERRE, STUFE_SCHUTZ_NACHWUCHS, STUFE_NACHSETZEN_SEK, STUFE_FEHLSCHLAG, STUFE_SPANNUNG,
            STUFE_DIENER_ANZAHL, STUFE_DIENER_SEK, STUFE_DIENER_LEBEN, STUFE_DIENER_TREFFER;
    public static final ModConfigSpec.DoubleValue STEHEN_SEK;
    public static final ModConfigSpec.DoubleValue PANZER_SCHADEN_FAKTOR;
    public static final ModConfigSpec.DoubleValue PANZER_HART_FAKTOR;
    public static final ModConfigSpec.DoubleValue PANZER_HART_LEBEN;
    public static final ModConfigSpec.DoubleValue VERWUNDBAR_SEK;
    public static final ModConfigSpec.DoubleValue VERWUNDBAR_FAKTOR;
    public static final ModConfigSpec.DoubleValue BODEN_LADUNG_PRO_SEK;
    public static final ModConfigSpec.DoubleValue ABLEITER_RUECKSCHLAG_ANTEIL;

    // Debuffs mit Hunger-Anteil (Unterkuehlung, Hitzschlag)
    public static final ModConfigSpec.ConfigValue<List<? extends String>> KEIN_HUNGER_ORIGINS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> STARKER_HUNGER_ORIGINS;
    public static final ModConfigSpec.DoubleValue HUNGER_DECKEL;

    // Ewiger Winter (M3)
    public static final ModConfigSpec.IntValue WAERMEQUELLE_RADIUS;
    public static final ModConfigSpec.DoubleValue FELL_SCHUTZ;
    public static final ModConfigSpec.DoubleValue WAERMESTEIN_FAKTOR;
    public static final ModConfigSpec.DoubleValue FROSTBISS_ANSTIEG;
    public static final ModConfigSpec.DoubleValue WARME_MAHLZEIT_ABBAU;
    public static final ModConfigSpec.IntValue FEUERZAUBER_WAERME_SEK;
    public static final ModConfigSpec.DoubleValue UNTERKUEHLUNG_HUNGER;
    public static final ModConfigSpec.DoubleValue UNTERKUEHLUNG_LANGSAM;
    public static final ModConfigSpec.IntValue SPRINT_GESPERRT_AB;
    public static final ModConfigSpec.DoubleValue ZAUBER_LANGSAMER_PRO_STUFE;
    public static final ModConfigSpec.IntValue ZAUBER_VERPUFFEN_AB;
    public static final ModConfigSpec.DoubleValue ZAUBER_VERPUFFEN_CHANCE;
    public static final ModConfigSpec.DoubleValue BOGEN_STREUUNG_PRO_STUFE;
    public static final ModConfigSpec.IntValue TIERE_FLIEHEN_RADIUS;

    // Das Winterherz (M3)
    public static final BossWerte WINTERHERZ_WERTE;
    public static final ModConfigSpec.DoubleValue WINTERHERZ_PHASE2_AB;
    public static final ModConfigSpec.DoubleValue WINTERHERZ_PHASE3_AB;
    public static final ModConfigSpec.DoubleValue SAEULEN_LEBEN;
    public static final ModConfigSpec.DoubleValue HUELLE_SCHADEN_FAKTOR;
    public static final ModConfigSpec.DoubleValue FROSTZONE_RADIUS;
    public static final ModConfigSpec.DoubleValue FROSTZONE_PRO_SEK;
    public static final ModConfigSpec.DoubleValue BECKEN_RADIUS;
    public static final ModConfigSpec.DoubleValue BECKEN_ERLOESCHEN_SEK;
    public static final ModConfigSpec.DoubleValue AUSSERHALB_BECKEN_PRO_SEK;
    public static final ModConfigSpec.DoubleValue BLIZZARD_BOEE;
    public static final ModConfigSpec.IntValue SPLITTER_ANZAHL;
    public static final ModConfigSpec.DoubleValue SPLITTER_ZEIT_SEK;
    public static final ModConfigSpec.DoubleValue SPLITTER_HEILUNG;
    public static final ModConfigSpec.IntValue HERZSCHLAG_MIN_TICKS;
    public static final ModConfigSpec.IntValue HERZSCHLAG_MAX_TICKS;

    // Aschesommer (M4)
    public static final ModConfigSpec.DoubleValue SCHWERE_RUESTUNG_PRO_TEIL;
    public static final ModConfigSpec.DoubleValue FEUERRESISTENZ_FAKTOR;
    public static final ModConfigSpec.DoubleValue KUEHLEND_ABBAU;
    public static final ModConfigSpec.DoubleValue KUEHLSTEIN_FAKTOR;
    public static final ModConfigSpec.DoubleValue SONNENHUT_FAKTOR;
    public static final ModConfigSpec.DoubleValue HITZE_SCHATTEN_FAKTOR;
    public static final ModConfigSpec.DoubleValue ALKOHOL_ANSTIEG;
    public static final ModConfigSpec.DoubleValue HITZSCHLAG_HUNGER;
    public static final ModConfigSpec.DoubleValue HITZSCHLAG_LANGSAM;
    public static final ModConfigSpec.IntValue HITZSCHLAG_SCHADEN_AB;
    public static final ModConfigSpec.DoubleValue HITZSCHLAG_SCHADEN;
    public static final ModConfigSpec.IntValue HITZSCHLAG_SCHADEN_SEK;

    // Der Glutfuerst (M4)
    public static final BossWerte GLUTFUERST_WERTE;
    public static final ModConfigSpec.DoubleValue GLUTFUERST_PHASE2_AB;
    public static final ModConfigSpec.DoubleValue GLUTFUERST_PHASE3_AB;
    public static final ModConfigSpec.DoubleValue MAGIE_ANTEIL;
    public static final ModConfigSpec.IntValue LAVA_WARNUNG_TICKS;
    public static final ModConfigSpec.IntValue LAVA_DAUER_TICKS;
    public static final ModConfigSpec.IntValue LAVA_SCHUB_P1_SEK;
    public static final ModConfigSpec.IntValue LAVA_SCHUB_P2_SEK;
    public static final ModConfigSpec.DoubleValue LAVA_HITZSCHLAG_PRO_SEK;
    public static final ModConfigSpec.IntValue LAVA_AUSWURF_TICKS;
    public static final ModConfigSpec.DoubleValue HITZEZONE_RADIUS;
    public static final ModConfigSpec.DoubleValue HITZEZONE_PRO_SEK;
    public static final ModConfigSpec.DoubleValue HITZEZONE_SCHADEN;
    public static final ModConfigSpec.DoubleValue FEUERZONE_RADIUS;
    public static final ModConfigSpec.IntValue FEUERZONE_TICKS;
    public static final ModConfigSpec.DoubleValue MAGMAWELLE_TEMPO;
    public static final ModConfigSpec.DoubleValue HAMMER_RADIUS;
    public static final ModConfigSpec.IntValue HITZEWELLE_BRENN_SEK;

    // Wucherung (M5)
    public static final ModConfigSpec.DoubleValue MASKE_FAKTOR;
    public static final ModConfigSpec.IntValue RAEUCHERWERK_SEK;
    public static final ModConfigSpec.IntValue NIESEN_AB;
    public static final ModConfigSpec.DoubleValue NIESEN_CHANCE;
    public static final ModConfigSpec.IntValue SICHT_AB;
    public static final ModConfigSpec.IntValue ATEMNOT_AB;
    public static final ModConfigSpec.DoubleValue ATEMNOT_LANGSAM;
    public static final ModConfigSpec.IntValue VORZEICHEN_WACHSTUM;
    public static final ModConfigSpec.IntValue VORZEICHEN_RADIUS;
    public static final ModConfigSpec.DoubleValue RANKEN_PRO_MINUTE;
    public static final ModConfigSpec.IntValue RANKEN_MAX_PRO_SPIELER;
    public static final ModConfigSpec.IntValue RANKEN_ABSTAND_MIN;
    public static final ModConfigSpec.IntValue RANKEN_ABSTAND_MAX;
    public static final ModConfigSpec.IntValue RANKEN_LEBENSDAUER_SEK;
    public static final ModConfigSpec.DoubleValue RANKEN_LEBEN;
    public static final ModConfigSpec.DoubleValue RANKEN_REICHWEITE;
    public static final ModConfigSpec.IntValue RANKEN_HALT_SEK;
    public static final ModConfigSpec.DoubleValue RANKEN_SCHADEN;
    public static final ModConfigSpec.DoubleValue DORNEN_SCHADEN;

    // Der Urwuchs (M5)
    public static final BossWerte URWUCHS_WERTE;
    public static final ModConfigSpec.DoubleValue URWUCHS_PHASE2_AB;
    public static final ModConfigSpec.DoubleValue URWUCHS_PHASE3_AB;
    public static final ModConfigSpec.IntValue KNOTEN_ANZAHL;
    public static final ModConfigSpec.DoubleValue KNOTEN_LEBEN;
    public static final ModConfigSpec.DoubleValue PEITSCHE_LEBEN;
    public static final ModConfigSpec.DoubleValue KAMPFRANKE_LEBEN;
    public static final ModConfigSpec.DoubleValue KAMPFDORNEN_SCHADEN;
    public static final ModConfigSpec.DoubleValue REGEN_PRO_KNOTEN;
    public static final ModConfigSpec.IntValue REGEN_STOP_SEK;
    public static final ModConfigSpec.DoubleValue URWUCHS_WACHSTUM;
    public static final ModConfigSpec.IntValue DORNENZONE_SEK;
    public static final ModConfigSpec.DoubleValue DORNENZONE_FREI;
    public static final ModConfigSpec.DoubleValue POLLENWOLKE_RADIUS;
    public static final ModConfigSpec.DoubleValue POLLENWOLKE_PRO_SEK;
    public static final ModConfigSpec.IntValue POLLENWOLKE_TICKS;
    public static final ModConfigSpec.IntValue SAMENKAPSEL_SEK;
    public static final ModConfigSpec.DoubleValue SETZLING_LEBEN;
    public static final ModConfigSpec.DoubleValue SETZLING_SCHADEN;
    public static final ModConfigSpec.DoubleValue SETZLING_FEUER_FAKTOR;
    public static final ModConfigSpec.DoubleValue BLUETE_FAKTOR;
    public static final ModConfigSpec.DoubleValue SPORENSTOSS_RADIUS;
    public static final ModConfigSpec.IntValue WURZELBRUCH_WARNUNG_TICKS;

    // ---- Ewige Nacht (M6)
    public static final ModConfigSpec.DoubleValue SCHLAFLOS_HEILUNG;
    public static final ModConfigSpec.DoubleValue TRAUMFAENGER_FAKTOR;
    public static final ModConfigSpec.DoubleValue SCHLAFLOS_SICHT;
    public static final ModConfigSpec.DoubleValue NACHT_HELLIGKEIT;
    public static final ModConfigSpec.DoubleValue NACHT_SICHT;
    public static final ModConfigSpec.IntValue FINSTERNIS_LICHT;
    public static final ModConfigSpec.BooleanValue NACHT_HIMMEL_MIT_SHADER;
    public static final ModConfigSpec.DoubleValue SPAWNER_PRO_MINUTE;
    public static final ModConfigSpec.DoubleValue SPAWNER_LICHT_FAKTOR;
    public static final ModConfigSpec.IntValue SPAWNER_LICHT_AB;
    public static final ModConfigSpec.IntValue SPAWNER_MAX_NAHE;
    public static final ModConfigSpec.IntValue SPAWNER_ABSTAND_MIN;
    public static final ModConfigSpec.IntValue SPAWNER_ABSTAND_MAX;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TAGESLICHT_ORIGINS;

    // ---- Der Lichtschlinger (M6)
    public static final BossWerte LICHTSCHLINGER_WERTE;
    public static final ModConfigSpec.DoubleValue LICHTSCHLINGER_PHASE2_AB;
    public static final ModConfigSpec.DoubleValue LICHTSCHLINGER_PHASE3_AB;
    public static final ModConfigSpec.IntValue ALTAR_ANZAHL;
    public static final ModConfigSpec.DoubleValue ALTAR_HELL, ALTAR_DUNKEL;
    public static final ModConfigSpec.DoubleValue ALTAR_LICHT;
    public static final ModConfigSpec.DoubleValue FACKEL_LICHT;
    public static final ModConfigSpec.IntValue ALTAR_FRASS_SEK;
    public static final ModConfigSpec.IntValue ALTAR_FRASS_WARNUNG_TICKS;
    public static final ModConfigSpec.IntValue ALTAR_STOER_TREFFER;
    public static final ModConfigSpec.DoubleValue HUNGER_WACHSTUM;
    public static final ModConfigSpec.DoubleValue HUNGER_STAERKE;
    public static final ModConfigSpec.DoubleValue LICHTFRASS_RADIUS;
    public static final ModConfigSpec.DoubleValue DUNKELHEIT_RADIUS;
    public static final ModConfigSpec.IntValue DUNKELHEIT_SEK;
    public static final ModConfigSpec.DoubleValue SOG_RADIUS;
    public static final ModConfigSpec.DoubleValue SOG_STAERKE;
    public static final ModConfigSpec.IntValue SOG_TICKS;
    public static final ModConfigSpec.DoubleValue HAND_LEBEN;
    public static final ModConfigSpec.IntValue HAND_WARNUNG_TICKS;
    public static final ModConfigSpec.DoubleValue HAND_RADIUS;
    public static final ModConfigSpec.DoubleValue KERN_FAKTOR;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Ablauf (Abschnitt 2). Alle Zeiten zaehlen nur Online-Zeit (mindestens ein Spieler online).").push("ablauf");
        ENABLED = b.comment("Hauptschalter. false = keine Timer, keine Events (Admin-Befehle gehen weiter).").define("aktiv", true);
        COOLDOWN_MIN_WOCHEN = b.comment("Zufallszeit nach jedem Event, Untergrenze in Wochen Online-Zeit").defineInRange("cooldownMinWochen", 2.0, 0.0, 52.0);
        COOLDOWN_MAX_WOCHEN = b.comment("Zufallszeit nach jedem Event, Obergrenze in Wochen Online-Zeit").defineInRange("cooldownMaxWochen", 4.0, 0.0, 52.0);
        WURF_EWIGE_NACHT = b.comment("Chance auf die Ewige Nacht beim Wurf zu Beginn des Vorzeichen-Fensters").defineInRange("wurfEwigeNacht", 0.20, 0.0, 1.0);
        EVENT_HOECHSTDAUER_WOCHEN = b.comment("Hoechstdauer eines Events in Wochen Online-Zeit (gilt auch fuer das Festhalten der Jahreszeit)")
                .defineInRange("eventHoechstdauerWochen", 1.0, 0.0, 52.0);
        NACHWIRKUNG_SEKUNDEN = b.comment("Dauer der Nachwirkung (FADING), in der die Effekte abklingen. Platzhalter.")
                .defineInRange("nachwirkungSekunden", 300, 1, 36000);
        START_VORZEICHEN_SEKUNDEN = b.comment("Nur fuer /kataklysmen start: so lange dauern die Vorzeichen, bevor der Ausbruch kommt")
                .defineInRange("startVorzeichenSekunden", 30, 0, 36000);
        VORZEICHEN_MIN_STUNDEN = b.comment("So viele Stunden Online-Zeit dauern die Vorzeichen mindestens, auch wenn das Fenster schon vorbei ist (es liegt oft",
                "zwischen zwei Spielabenden). Bis zum Ausbruch bleibt die Jahreszeit stehen. Startwert.")
                .defineInRange("vorzeichenMinStunden", 2.0, 0.0, 1000.0);
        b.pop();

        b.comment("Beschaffung der Omen (Abschnitt 3). Chancen und Truhenliste sind Platzhalter, beim Testen abstimmen.").push("omen");
        OMEN_TRUHEN_CHANCE = b.comment("Chance auf ein Omen beim Fuellen einer Truhe aus der Liste (auch Lootr, pro Spieler). Platzhalter.")
                .defineInRange("truhenChance", 0.03, 0.0, 1.0);
        OMEN_TRUHEN = b.comment("Loottabellen der hoeherwertigen Truhen. Platzhalter-Auswahl: Schatz-Truhen aus Vanilla und YUNG.")
                .defineListAllowEmpty("truhen", List.of(
                        "minecraft:chests/end_city_treasure", "minecraft:chests/bastion_treasure", "minecraft:chests/ancient_city",
                        "minecraft:chests/woodland_mansion", "minecraft:chests/buried_treasure", "minecraft:chests/stronghold_library",
                        "minecraft:chests/desert_pyramid", "minecraft:chests/jungle_temple",
                        "betterdeserttemples:chests/tomb_pharaoh", "betterdeserttemples:chests/pharaoh_hidden",
                        "betterjungletemples:chests/treasure", "betterstrongholds:chests/treasure", "betterstrongholds:chests/grand_library",
                        "betteroceanmonuments:chests/upper_side_chamber", "betterdungeons:zombie_dungeon/chests/special",
                        "betterdungeons:skeleton_dungeon/chests/middle"), () -> "", o -> o instanceof String);
        OMEN_BOSS_CHANCE = b.comment("Chance auf ein Omen, wenn ein Spieler ein Bossmonster toetet (Entity-Tag kataklysmen:omen_bosse, Apotheosis-Bosse). Platzhalter.")
                .defineInRange("bossChance", 0.15, 0.0, 1.0);
        OMEN_APOTHEOSIS_BOSSE = b.comment("Apotheosis-Bosse zaehlen als Bossmonster").define("apotheosisBosse", true);
        b.pop();

        b.comment("Event-Materialien (Abschnitt 5): Drops im laufenden Event, Zutat der Gegenmittel-Rezepte. Platzhalter.").push("material");
        MATERIAL_MOB_CHANCE = b.comment("Chance, dass ein Monster, das ein Spieler im laufenden Event in der Oberwelt toetet, das Material des Events droppt")
                .defineInRange("mobChance", 0.05, 0.0, 1.0);
        MATERIAL_PASSENDE = b.comment("Dieselbe Chance fuer Wesen, die zum Event gehoeren (Entity-Tag kataklysmen:gibt_material/<event>, z. B. der Frostwolf der Fremde im Ewigen Winter)")
                .defineInRange("passendeChance", 0.2, 0.0, 1.0);
        MATERIAL_BOSS_ANZAHL = b.comment("So viel Material bekommt jeder Teilnehmer, wenn der Boss besiegt ist (direkt ins Inventar)")
                .defineInRange("bossAnzahl", 8, 0, 64);
        MATERIAL_BOSS_STOFF = b.comment("So viel vom Stoff des Bosses (Ewiger Firn, Schlackenstahl, Wolkenseide, Urwurzel, Verschlungenes Licht) bekommt jeder Teilnehmer.",
                "Der Kern des Bosses kommt immer dazu, einer je Sieg.").defineInRange("bossStoffAnzahl", 6, 0, 64);
        MATERIAL_BOSS_TROPHAEE = b.comment("Jeder Teilnehmer bekommt die Trophaee des Bosses").define("bossTrophaee", true);
        MATERIAL_BOSS_ROLLE = b.comment("Chance je Teilnehmer auf die Schriftrolle mit dem Zauber des Bosses (nur mit Iron's Spells)").defineInRange("bossRolleChance", 0.35, 0.0, 1.0);
        MATERIAL_SPAWNER_MOBS = b.comment("Monster aus Spawner-Bloecken droppen auch Material (aus: keine Mob-Farmen)").define("spawnerMobs", false);
        b.pop();

        b.comment("Event-Mobs: zusaetzliche Monster im laufenden Event aus dem Entity-Tag kataklysmen:event_mobs/<event>",
                "(z. B. Eis- und Schneemobs im Ewigen Winter). Andere Mods tragen ihre Wesen in den Tag ein. Platzhalter.").push("eventMobs");
        EVENTMOBS_PRO_MINUTE = b.comment("Spawnversuche je Spieler und Minute (nur im Dunkeln wie normale Monster, nie in Kolonien)")
                .defineInRange("proMinute", 2.0, 0.0, 60.0);
        EVENTMOBS_MAX_NAHE = b.comment("Hoechstens so viele Event-Mobs in 48 Bloecken um einen Spieler").defineInRange("maxNahe", 6, 0, 64);
        EVENTMOBS_ABSTAND_MIN = b.comment("Mindestabstand zum Spieler").defineInRange("abstandMin", 24, 8, 128);
        EVENTMOBS_ABSTAND_MAX = b.comment("Hoechstabstand zum Spieler").defineInRange("abstandMax", 48, 9, 128);
        EVENTMOBS_GEWICHTE = b.comment("Gewichte einzelner Mobs als \"id=gewicht\" (fehlende Tag-Eintraege bekommen standardGewicht)")
                .defineListAllowEmpty("gewichte", List.of("minecraft:stray=6", "friendsandfoes:iceologer=2", "yungscavebiomes:ice_cube=2",
                        "irons_spellbooks:ice_spider=1"), () -> "", o -> o instanceof String);
        EVENTMOBS_STANDARD_GEWICHT = b.comment("Gewicht fuer Tag-Eintraege ohne eigenen Wert").defineInRange("standardGewicht", 2, 1, 100);
        b.pop();

        b.comment("Hinweise auf den Riss (Abschnitt 7)").push("hinweise");
        HINWEIS_START_ANTEIL = b.comment("Hinweisstaerke beim Ausbruch, steigt linear bis 1.0 nach der Hoechstdauer").defineInRange("hinweisStartAnteil", 0.20, 0.0, 1.0);
        HINWEIS_RAUSCHEN_GRAD = b.comment("Hoechstes Rauschen der Richtung in Grad (fester Wert pro Event, fuer alle Spieler gleich). Startwert beim Testen festlegen.")
                .defineInRange("hinweisRauschenGrad", 10.0, 0.0, 90.0);
        b.pop();

        b.comment("Riss und Arena (Abschnitt 6)").push("arena");
        RISS_ABSTAND_MAX = b.comment("Hoechster Abstand des Risses vom zufaellig gewaehlten Spieler").defineInRange("rissAbstandMax", 2500, 16, 100000);
        RISS_ABSTAND_ZU_KOLONIE = b.comment("Mindestabstand des Risses vom Gebiet jeder Kolonie").defineInRange("rissAbstandZuKolonie", 800, 0, 100000);
        KOLONIE_REICHWEITE = b.comment("Groesster Radius eines Kolonie-Gebiets um das Zentrum, in Bloecken (MineColonies maxColonySize = 20 Chunks im Pack).",
                "Damit wird der Abstand zum Gebiet ohne Chunk-Laden abgeschaetzt.").defineInRange("kolonieReichweite", 320, 0, 10000);
        KOLONIE_PUFFER = b.comment("Puffer um das Kolonie-Gebiet fuer alle Regeln 'nicht in Kolonien'").defineInRange("koloniePuffer", 16, 0, 256);
        ARENA_SLOT_ABSTAND = b.comment("Abstand der Arena-Slots in der Riss-Dimension (Slot n bei x = n * Abstand)").defineInRange("arenaSlotAbstand", 20000, 1000, 1000000);
        ARENA_HOEHE = b.comment("Hoehe, auf der die Arena gebaut wird").defineInRange("arenaHoehe", 100, 16, 300);
        BOSS_ERWACHEN_SEKUNDEN = b.comment("Der Boss erwacht so viele Sekunden nach dem ersten Spieler (oder frueher per Gong)").defineInRange("bossErwachenSekunden", 60, 0, 3600);
        ARENA_NACHLAUF_SEKUNDEN = b.comment("So lange bleibt die Arena nach dem Sieg offen, danach kommen alle zurueck. Schaden gibt es in der Zeit nicht. Startwert.")
                .defineInRange("arenaNachlaufSekunden", 120, 0, 3600);
        TOD_HALTBARKEITSABZUG = b.comment("Tod in der Arena: gesicherte Gegenstaende verlieren Haltbarkeit").define("todHaltbarkeitsabzug", false);
        TOD_HALTBARKEITSABZUG_ANTEIL = b.comment("Anteil der maximalen Haltbarkeit, der abgezogen wird (nur wenn todHaltbarkeitsabzug = true)")
                .defineInRange("todHaltbarkeitsabzugAnteil", 0.10, 0.0, 1.0);
        b.pop();

        b.comment("Spieler-Debuffs (Abschnitt 5)").push("debuffs");
        DEBUFF_MIN_LEBEN = b.comment("Debuff-Schaden stoppt bei diesem Rest-Lebenswert (HP)").defineInRange("debuffMinLeben", 2.0, 0.5, 40.0);
        DEBUFF_MAX_STUFE = b.comment("Hoechste Debuff-Stufe").defineInRange("debuffMaxStufe", 4, 1, 10);
        DEBUFF_ANSTIEG = b.comment("Anstieg in Stufen pro Minute, solange die Bedingung gilt (vor Origin-Faktor). Platzhalter.")
                .defineInRange("debuffAnstieg", 0.25, 0.0, 60.0);
        DEBUFF_ABBAU = b.comment("Abbau in Stufen pro Minute, wenn die Bedingung wegfaellt. Platzhalter.").defineInRange("debuffAbbau", 0.5, 0.0, 60.0);
        DEBUFF_ABBAU_ANDERE_DIM = b.comment("Langsamer Abbau im Nether und End, Stufen pro Minute. Platzhalter.").defineInRange("debuffAbbauAndereDim", 0.1, 0.0, 60.0);
        DEBUFF_GEBAEUDE_LICHT = b.comment("Kolonie-Gebaeude mit Waerme- oder Lichtquelle: kein freier Himmel und Blocklicht mindestens so hoch")
                .defineInRange("debuffGebaeudeLicht", 10, 0, 15);
        SCHUTZRAUM = b.comment("Geschlossene Raeume schuetzen auch ohne Kolonie: Debuffs steigen dort nicht, mit genug Licht (debuffGebaeudeLicht) bauen sie ab.",
                "Dicht ist ein Raum, wenn die Luft nirgends ins Freie kommt. Tueren gelten auch offen als Wand, Laub und Zaeune sind undicht (Block-Tag kataklysmen:undicht).")
                .define("schutzraum", true);
        SCHUTZRAUM_WEITE = b.comment("So weit darf der Raum vom Spieler aus zu jeder Seite reichen (Bloecke)").defineInRange("schutzraumWeite", 32, 4, 64);
        SCHUTZRAUM_HOEHE = b.comment("So weit darf der Raum vom Spieler aus nach oben und unten reichen (Bloecke)").defineInRange("schutzraumHoehe", 20, 3, 64);
        SCHUTZRAUM_GROESSE = b.comment("So viel Luft darf der Raum hoechstens haben (Bloecke). Groesser gilt als Hoehle").defineInRange("schutzraumGroesse", 12000, 100, 60000);
        KEIN_HUNGER_ORIGINS = b.comment("Origins ohne Hunger: Hunger-Anteile der Debuffs werden durch Verlangsamung ersetzt (Automaton)")
                .defineListAllowEmpty("keinHungerOrigins", List.of("neoorigins:automaton"), () -> "", o -> o instanceof String);
        STARKER_HUNGER_ORIGINS = b.comment("Origins mit starkem Hunger: der Hunger-Anteil der Debuffs wird mit hungerDeckel gedeckelt")
                .defineListAllowEmpty("starkerHungerOrigins", List.of("neoorigins:feline", "neoorigins:draconic", "neoorigins:tiny", "neoorigins:hiveling",
                        "neoorigins:gorgon", "neoorigins:wraith", "neoorigins:fire_mage"), () -> "", o -> o instanceof String);
        HUNGER_DECKEL = b.comment("Faktor auf den Hunger-Anteil der Debuffs fuer Origins mit starkem Hunger").defineInRange("hungerDeckel", 0.5, 0.0, 1.0);
        b.pop();

        b.comment("Pulsplan und Wetter (Abschnitt 8). 1 Ingame-Tag = 24000 Ticks = 20 Minuten.").push("puls");
        PULS_NACHT_START = b.comment("Tageszeit (Ticks), ab der der Hauptsturm der Nacht laeuft").defineInRange("pulsNachtStart", 13500, 0, 23999);
        PULS_NACHT_ENDE = b.comment("Tageszeit (Ticks), zu der der Hauptsturm der Nacht endet").defineInRange("pulsNachtEnde", 22500, 0, 23999);
        PULS_TAG_CHANCE = b.comment("Chance auf einen kurzen Sturm am Tag (hoechstens einer pro Tag). Platzhalter.").defineInRange("pulsTagChance", 0.5, 0.0, 1.0);
        PULS_TAG_MIN_DAUER_MIN = b.comment("Kuerzester Tagessturm in realen Minuten").defineInRange("pulsTagMinDauerMin", 4.0, 0.0, 20.0);
        PULS_TAG_MAX_DAUER_MIN = b.comment("Laengster Tagessturm in realen Minuten").defineInRange("pulsTagMaxDauerMin", 6.0, 0.0, 20.0);
        PULS_TAG_RUHE_MIN_MIN = b.comment("Mindestens so viele reale Minuten am Stueck Ruhe am Tag. Hat Vorrang: passt kein Sturm, gibt es an dem Tag keinen.")
                .defineInRange("pulsTagRuheMinMin", 8.0, 0.0, 20.0);
        WETTER_ABGLEICH_TICKS = b.comment("Abstand des Wetter-Abgleichs Soll/Ist in Ticks").defineInRange("wetterAbgleichTicks", 100, 20, 6000);
        KALENDER_FESTHALTEN = b.comment("Jahreszeit waehrend saisongebundener Events festhalten (Ecliptic Seasons)").define("kalenderFesthalten", true);
        WETTER_STEUERN = b.comment("Event-Wetter setzen und halten").define("wetterSteuern", true);
        SCHNEEDECKE_UEBERALL = b.comment("Im Ewigen Winter liegt auch in warmen Biomen Schnee (nur Anzeige ueber Ecliptic Seasons, es werden keine Bloecke gesetzt)").define("schneedeckeUeberall", true);
        b.pop();

        b.comment("MineColonies (Abschnitt 8)").push("kolonien");
        KOLONIEWACHSTUM_WINTER = b.comment("Wachstum der Kolonie-Felder im Ewigen Winter").defineInRange("koloniewachstumWinter", 0.50, 0.0, 4.0);
        KOLONIEWACHSTUM_WUCHERUNG = b.comment("Wachstum der Kolonie-Felder in der Wucherung").defineInRange("koloniewachstumWucherung", 1.25, 0.0, 4.0);
        b.pop();

        b.comment("Staerke-Regler fuer die Client-Visuals (Abschnitt 10)").push("visuals");
        STAERKE_VORZEICHEN = b.comment("Staerke waehrend der Vorzeichen (0-1)").defineInRange("staerkeVorzeichen", 0.15, 0.0, 1.0);
        STAERKE_RUHE = b.comment("Staerke in der Ruhephase (0-1), Sturmphase = 1").defineInRange("staerkeRuhe", 0.4, 0.0, 1.0);
        TEXTUR_VOLL_AB = b.comment("Texturvarianten wechseln von 'leicht' auf 'voll', wenn dieser Anteil der Hoechstdauer erreicht ist (Hoehepunkt)")
                .defineInRange("texturVollAb", 0.5, 0.0, 1.0);
        b.pop();

        b.comment("Boss-Skalierung und Aufgaben (Abschnitt 16). Zeitfenster sind Platzhalter, beim Testen abstimmen.").push("bosse");
        KOOP_MAX_SPIELER = b.comment("Bis zu dieser Teilnehmerzahl kommen Koop-Angriffe dazu, darueber steigen nur die Werte").defineInRange("koopMaxSpieler", 5, 1, 5);
        BOSS_LEBEN_PRO_SPIELER = b.comment("Leben je zusaetzlichem Spieler bis koopMaxSpieler").defineInRange("bossLebenProSpieler", 0.75, 0.0, 10.0);
        BOSS_LEBEN_PRO_SPIELER_UEBER_KOOP_MAX = b.comment("Leben je weiterem Spieler ueber koopMaxSpieler").defineInRange("bossLebenProSpielerUeberKoopMax", 0.50, 0.0, 10.0);
        BOSS_SCHADEN_PRO_SPIELER = b.comment("Schaden je zusaetzlichem Spieler").defineInRange("bossSchadenProSpieler", 0.10, 0.0, 10.0);
        BOSS_SCHADEN_MAX_FAKTOR = b.comment("Hoechster Schadensfaktor").defineInRange("bossSchadenMaxFaktor", 2.0, 1.0, 20.0);
        FERNKAMPF_MIN_ABSTAND = b.comment("Treffer aus mindestens diesem Abstand zaehlen als Fernkampf").defineInRange("fernkampfMinAbstand", 8.0, 0.0, 64.0);
        NAHKAMPF_MAX_ABSTAND = b.comment("Nahkampf-Treffer aus hoechstens diesem Abstand").defineInRange("nahkampfMaxAbstand", 4.0, 0.0, 64.0);
        SCHULE_SCHWAECHE = b.comment("Schadensfaktor der Schule, gegen die der Boss schwach ist").defineInRange("schuleSchwaeche", 1.25, 0.0, 10.0);
        SCHULE_RESISTENZ = b.comment("Schadensfaktor der Schule, gegen die der Boss resistent ist").defineInRange("schuleResistenz", 0.5, 0.0, 10.0);
        PHASEN_PAUSE_SEKUNDEN = b.comment("Atempause bei einem Phasenwechsel: Der Boss greift nicht an und ist nicht angreifbar. Platzhalter.").defineInRange("phasenPauseSekunden", 5, 0, 120);
        AUFTRITT_SEK = b.comment("Auftritt des Bosses: So lange greift er nicht an und ist nicht angreifbar. Startwert.").defineInRange("auftrittSek", 4.0, 0.0, 60.0);
        STERBEN_SEK = b.comment("So lange zerfaellt der besiegte Boss. Startwert.").defineInRange("sterbenSek", 5.0, 0.0, 60.0);
        TREFFER_MAX_ANTEIL = b.comment("Hoechster Schaden eines Treffers als Anteil am Leben des Bosses, nach allen Faktoren (Ausruestung, N, Verwundbarkeit). Wie bei den Erstgeborenen in Wesen der Fremde.")
                .defineInRange("trefferHoechstAnteil", 0.02, 0.001, 1.0);
        WELTSTUFEN_AKTIV = b.comment("Bosse werden mit der Weltstufe von Apotheosis staerker. Es zaehlt die hoechste Stufe unter den Teilnehmern beim Betreten der Arena. Ohne Apotheosis gilt die erste Stufe.")
                .define("weltstufen", true);
        // Haven bis Summit: gerechnet gegen die Ausruestung (auf Haven leicht, auf Summit sehr gut verzaubert), wie man sie zum Freischalten der naechsten Stufe braucht (LIESMICH, Stand 0.5.3). Pinnacle: im Spiel erprobt.
        STUFE_LEBEN = b.comment("Vielfaches des Grundlebens je Weltstufe, Reihenfolge Haven, Frontier, Ascent, Summit, Pinnacle. Gilt auch fuer Teile und Helfer des Bosses.",
                "Vorgabe fuer einen Spieler mit der Ausruestung vom Ende der Stufe: ein Kampf von etwa vier bis sieben Minuten.")
                .defineList("stufeLebenFaktor", List.of(0.45, 0.66, 1.35, 4.8, 32.4), () -> 1.0, o -> o instanceof Number);
        STUFE_SCHADEN = b.comment("Vielfaches des Grundschadens je Weltstufe. Vorgabe: Ein voller Treffer nimmt am Ende der Stufe etwa 35 bis 45 Prozent des Lebens.")
                .defineList("stufeSchadenFaktor", List.of(0.33, 0.53, 0.87, 1.55, 5.29), () -> 1.0, o -> o instanceof Number);
        STUFE_NEBENSCHADEN = b.comment("Vielfaches des Schadens von Hitzezonen, Lava, Dornen und Setzlingen je Weltstufe").defineList("stufeNebenSchadenFaktor", List.of(0.55, 0.95, 1.5, 2.7, 5.29), () -> 1.0, o -> o instanceof Number);
        STUFE_RUESTUNGSDURCHSCHLAG = b.comment("Zusaetzlicher Ruestungsdurchschlag je Weltstufe (Apothic Attributes, armor_pierce). Apotheosis gibt jedem Monster schon 0, 0, 5, 15, 25.").defineList("stufeRuestungsdurchschlagWert", List.of(0.0, 0.0, 0.0, 0.0, 15.0), () -> 0.0, o -> o instanceof Number);
        STUFE_SCHUTZDURCHSCHLAG = b.comment("Zusaetzlicher Durchschlag gegen Schutz-Verzauberungen je Weltstufe (Apothic Attributes, prot_pierce). Apotheosis gibt jedem Monster schon 0, 0, 0, 10, 20.").defineList("stufeSchutzdurchschlagWert", List.of(0.0, 0.0, 0.0, 0.0, 10.0), () -> 0.0, o -> o instanceof Number);
        SCHAERFE_SCHADEN = b.comment("Schaerfe: so viel mehr Schaden machen die Bosse je Weltstufe (0.2 = 20 Prozent), auch mindestens (stufeTrefferMinAnteil) und in Zonen. Jeder Boss nimmt davon nur seinen Anteil, siehe schaerfe bei seinen Werten.")
                .defineList("schaerfeSchaden", List.of(0.05, 0.06, 0.07, 0.08, 0.1), () -> 0.0, o -> o instanceof Number);
        SCHAERFE_RUESTUNG = b.comment("Schaerfe: diesen Anteil der Ruestung uebergehen die Bosse je Weltstufe (Apothic Attributes, armor_shred), zusaetzlich zu stufeRuestungsdurchschlag. Ruestungshaerte bremst das.")
                .defineList("schaerfeRuestungAnteil", List.of(0.03, 0.05, 0.08, 0.1, 0.12), () -> 0.0, o -> o instanceof Number);
        SCHAERFE_SCHUTZ = b.comment("Schaerfe: diesen Anteil der Schutz-Verzauberungen uebergehen die Bosse je Weltstufe (Apothic Attributes, prot_shred), zusaetzlich zu stufeSchutzdurchschlag")
                .defineList("schaerfeSchutzAnteil", List.of(0.0, 0.03, 0.05, 0.08, 0.1), () -> 0.0, o -> o instanceof Number);
        BOSS_ERFAHRUNG = b.comment("Erfahrungspunkte fuer jeden Teilnehmer nach dem Sieg. Startwert.").defineInRange("erfahrung", 300, 0, 100000);
        KAMPFPROTOKOLL = b.comment("Jeden Bosskampf fuer die Balance in logs/kataklysmen-kaempfe.log festhalten (Dauer je Phase, Schaden, Tode, Aufgaben)").define("kampfprotokoll", true);
        SETZLINGE_MAX = b.comment("Gleichzeitige Setzlinge des Urwuchses. Platzhalter.").defineInRange("setzlingeMax", 6, 0, 64);
        FENSTER_WUCHT_WARNUNG_SEK = b.comment("Warnzeit vor dem Wuchtangriff (Blocken). Platzhalter.").defineInRange("fensterWuchtWarnungSek", 2.0, 0.1, 60.0);
        FENSTER_SCHWACHPUNKT_SEK = b.comment("Dauer des Schwachpunkts (Fernkampf). Platzhalter.").defineInRange("fensterSchwachpunktSek", 4.0, 0.1, 60.0);
        FENSTER_NAHKAMPF_SEK = b.comment("Dauer der Nahkampf-Stelle. Platzhalter.").defineInRange("fensterNahkampfSek", 4.0, 0.1, 60.0);
        FENSTER_SCHUTZWERT_SEK = b.comment("Dauer des Schutzwerts (Debuffen). Platzhalter.").defineInRange("fensterSchutzwertSek", 8.0, 0.1, 60.0);
        FENSTER_BUFF_SEK = b.comment("Dauer des Buff-Fensters. Platzhalter.").defineInRange("fensterBuffSek", 6.0, 0.1, 60.0);
        for (int k = 2; k <= 5; k++) {
            AUFGABE_VERSATZ[k] = b.comment("Versatz zwischen den Aufgaben eines Koop-Angriffs der Stufe " + k + " in Sekunden. Platzhalter, sinkt mit der Stufe.")
                    .defineInRange("aufgabeVersatzStufe" + k, 2.0 - 0.3 * (k - 2), 0.0, 30.0);
        }
        STUFE_ANGRIFF_PAUSE_SEK = b.comment("Zeit zwischen dem Ende eines Angriffs und der naechsten Angriffsauswahl je Weltstufe").defineList("stufeAngriffTaktSek", List.of(2.4, 1.9, 1.5, 1.1, 0.8), () -> 1.5, o -> o instanceof Number);
        STUFE_KAMPF_MINDEST_SEK = b.comment("So lange haelt das Leben eines Bosses je Weltstufe mindestens, egal wie stark die Gruppe ist (Sekunden, ohne Auftritt und Phasenwechsel). Ist er verwundbar, geht es um verwundbarFaktor schneller. 0 = keine Grenze.")
                .defineList("stufeKampfMindestSek", List.of(90.0, 105.0, 120.0, 135.0, 150.0), () -> 90.0, o -> o instanceof Number);
        STUFE_PROZENT_LEBEN = b.comment("Schaden als Anteil am aktuellen Leben (Apothic Attributes, current_hp_damage) rechnet so, als haette der Boss je Weltstufe hoechstens so viel Leben. Sonst waere sein Leben ohne Bedeutung.")
                .defineList("stufeProzentSchadenLeben", List.of(100.0, 150.0, 250.0, 350.0, 2000.0), () -> 2000.0, o -> o instanceof Number);
        STEHEN_SEK = b.comment("Bleibt ein Spieler im Kampf so lange auf einem Fleck, schlaegt der Boss dort ein (roter Kreis, gut eine Sekunde vorher). 0 = aus. Waehrend Aufgaben und des Finales zaehlt es nicht.").defineInRange("stehenbleibenSek", 3.0, 0.0, 60.0);
        STUFE_STEHEN_SCHADEN = b.comment("Schaden dieses Einschlags als Anteil am Leben des Spielers je Weltstufe. Ruestung hilft nicht dagegen. Trifft er mehrmals nacheinander, wird jeder weitere um die Haelfte dieses Werts staerker.").defineList("stufeStehenSchaden", List.of(0.1, 0.12, 0.15, 0.18, 0.2), () -> 0.15, o -> o instanceof Number);
        STUFE_MINDEST_TREFFER = b.comment("Ein voller Treffer eines Bosses nimmt je Weltstufe mindestens diesen Anteil am Leben des Spielers, schwaechere entsprechend weniger. Ausgewichene und geblockte Treffer nehmen nichts.")
                .defineList("stufeTrefferMinAnteil", List.of(0.0, 0.03, 0.06, 0.1, 0.15), () -> 0.0, o -> o instanceof Number);
        STUFE_NACHSETZEN_SEK = b.comment("Nachsetzen: So oft schlaegt der Boss je Weltstufe zusaetzlich zum laufenden Angriff bei den Spielern ein, drei weisse Kreise kurz nacheinander, vor allem dort, wohin sie laufen (Sekunden). 0 = nie. Waehrend Aufgaben und des Finales ruht es.")
                .defineList("stufeNachsetzenAlleSek", List.of(0.0, 16.0, 12.0, 8.0, 6.0), () -> 0.0, o -> o instanceof Number);
        STUFE_WUNDE = b.comment("Wunde: Nach einem Treffer des Bosses kommt vier Sekunden lang je Sekunde hoechstens so viel Leben zurueck, als Anteil am Leben des Spielers, je Weltstufe. 1 = keine Wunde. Bremst Lebensraub mit sehr starken Waffen.").defineList("stufeWundeHeilungAnteil", List.of(1.0, 0.4, 0.15, 0.06, 0.03), () -> 1.0, o -> o instanceof Number);
        STUFE_SCHUTZ_SPERRE = b.comment("Schutzherzen (Absorption): So viele Sekunden kommen nach jedem Treffer des Bosses oder seiner Helfer je Weltstufe gar keine dazu. Was noch da ist, bleibt.")
                .defineList("stufeSchutzherzenSperreSek", List.of(0.0, 6.0, 10.0, 15.0, 20.0), () -> 0.0, o -> o instanceof Number);
        STUFE_SCHUTZ_NACHWUCHS = b.comment("Danach wachsen Schutzherzen bis zum Ende des Kampfs hoechstens so schnell nach: Anteil am Leben des Spielers je Sekunde, je Weltstufe. 1 = keine Grenze.")
                .defineList("stufeSchutzherzenNachwuchsAnteil", List.of(1.0, 0.04, 0.02, 0.01, 0.005), () -> 1.0, o -> o instanceof Number);
        STUFE_FEHLSCHLAG = b.comment("Eine verfehlte Aufgabe nimmt je Weltstufe mindestens diesen Anteil am Leben der Betroffenen, Ruestung und Schutz helfen nicht dagegen. Sie toetet nie (debuffMinLeben). Bei Koop-Angriffen teilen sich die Aufgaben den Anteil zum groessten Teil.")
                .defineList("stufeFehlschlagAnteil", List.of(0.08, 0.14, 0.2, 0.28, 0.35), () -> 0.0, o -> o instanceof Number);
        STUFE_SPANNUNG = b.comment("Alle Bosse: Auf einer aufgeladenen Ebene verliert man je Sekunde diesen Anteil am Leben, je Weltstufe. Ruestung und Schutz helfen nicht dagegen, wer in der Luft ist, bleibt verschont.")
                .defineList("stufeSpannungAnteil", List.of(0.04, 0.06, 0.08, 0.1, 0.12), () -> 0.0, o -> o instanceof Number);
        STUFE_DIENER_ANZAHL = b.comment("Diener: So viele passende Wesen stehen dem Boss je Weltstufe hoechstens gleichzeitig bei, je weiterem Spieler eins mehr, nie mehr als 8. 0 = keine. Welche, steht im Entity-Tag kataklysmen:boss_diener/<event>.")
                .defineList("stufeDienerHoechstzahl", List.of(1, 1, 2, 3, 4), () -> 0, o -> o instanceof Number);
        STUFE_DIENER_SEK = b.comment("So viele Sekunden liegen je Weltstufe zwischen zwei Wellen, jede fuellt auf die Hoechstzahl auf. 0 = nie. Waehrend Aufgaben und des Finales kommen keine.")
                .defineList("stufeDienerWelleSek", List.of(60.0, 50.0, 40.0, 32.0, 28.0), () -> 0.0, o -> o instanceof Number);
        STUFE_DIENER_LEBEN = b.comment("Vielfaches ihres normalen Lebens je Weltstufe").defineList("stufeDienerLeben", List.of(1.0, 1.5, 2.5, 4.0, 6.0), () -> 1.0, o -> o instanceof Number);
        STUFE_DIENER_TREFFER = b.comment("Ein Treffer eines Dieners nimmt je Weltstufe mindestens diesen Anteil am Leben des Spielers, geblockte nehmen nichts")
                .defineList("stufeDienerTrefferAnteil", List.of(0.0, 0.01, 0.02, 0.03, 0.04), () -> 0.0, o -> o instanceof Number);
        PANZER_HART_FAKTOR = b.comment("Debuffen verfehlt: Der Panzer haertet aus und laesst nur noch diesen Anteil des Schadens durch, bis er zerbricht. Die Spieler verlieren dafuer kein Leben.").defineInRange("panzerHartFaktor", 0.1, 0.0, 1.0);
        PANZER_HART_LEBEN = b.comment("So viel haelt der harte Panzer aus, als Anteil am Leben des Bosses. Erst wenn er zerbricht, nimmt der Boss wieder normal Schaden (0 = kein harter Panzer).").defineInRange("panzerHartLeben", 0.08, 0.0, 1.0);
        PANZER_SCHADEN_FAKTOR = b.comment("Schadensfaktor, solange der Panzer der Aufgabe Debuffen steht (Wolkenpanzer, Eishuelle ...)").defineInRange("panzerSchadenFaktor", 0.25, 0.0, 1.0);
        VERWUNDBAR_SEK = b.comment("So lange ist der Boss nach einer erfuellten Aufgabe verwundbar").defineInRange("verwundbarSek", 5.0, 0.0, 60.0);
        VERWUNDBAR_FAKTOR = b.comment("Schadensfaktor, solange der Boss verwundbar ist").defineInRange("verwundbarFaktor", 1.5, 1.0, 10.0);
        ANFORDERUNG_BASIS = b.comment("Anforderung von Debuffen, Fernkampf und Nahkampf (Zahl der Treffer) in Stufe 1. Blocken und Buffen brauchen immer 1. Platzhalter.")
                .defineInRange("anforderungBasis", 2, 1, 50);
        ANFORDERUNG_PRO_STUFE = b.comment("Zusaetzliche Treffer je Stufe ueber 1 (abgerundet). Die Anforderung richtet sich nach der Stufe, nicht nach den Lebenden. Platzhalter.")
                .defineInRange("anforderungProStufe", 0.5, 0.0, 10.0);
        b.pop();

        b.comment("Sturmfront (Abschnitt 9). Alle Werte Platzhalter, beim Testen abstimmen.").push("sturmfront");
        STURM_NACHREGEN_MIN = b.comment("Nach einem Sturm regnet es so viele reale Minuten ohne Blitze weiter, dann wird es klar").defineInRange("sturmNachregenMin", 3.0, 0.0, 20.0);
        BLITZE_PRO_MINUTE = b.comment("Event-Blitze je Spieler und Minute in der Sturmphase (ohne Metallruestung)").defineInRange("blitzeProMinute", 3.0, 0.0, 120.0);
        BLITZ_METALL_FAKTOR = b.comment("Volle Metallruestung (4 Teile im Tag metallruestung) vervielfacht die Blitze um diesen Faktor, Teile anteilig").defineInRange("blitzMetallFaktor", 3.0, 1.0, 20.0);
        BLITZ_METALL_TREFFER_RADIUS = b.comment("Bei Metallruestung schlaegt ein Blitz hoechstens so weit vom Spieler ein").defineInRange("blitzMetallTrefferRadius", 1.5, 0.0, 16.0);
        BLITZ_ABSTAND_MAX = b.comment("Sonst schlagen Blitze bis zu so viele Bloecke vom Spieler entfernt ein").defineInRange("blitzAbstandMax", 24, 2, 128);
        BLITZABLEITER_RADIUS = b.comment("Blitzableiter in diesem Umkreis ziehen Event-Blitze ab (Vanilla und Friends & Foes)").defineInRange("blitzableiterRadius", 32, 0, 128);
        BLITZ_SCHADEN = b.comment("Schaden eines Event-Blitzes (berechnet der Mod, der Blitz selbst ist visualOnly)").defineInRange("blitzSchaden", 4.0, 0.0, 100.0);
        BLITZ_SCHADEN_RADIUS = b.comment("Umkreis des Blitzschadens").defineInRange("blitzSchadenRadius", 2.5, 0.0, 16.0);
        BLITZ_LADUNG_DIREKT = b.comment("Ladung (Stufen von Aufgeladen) bei einem Treffer im Schadensumkreis").defineInRange("blitzLadungDirekt", 1.0, 0.0, 10.0);
        BLITZ_LADUNG_NAH = b.comment("Ladung bei einem Einschlag in der Naehe").defineInRange("blitzLadungNah", 0.25, 0.0, 10.0);
        BLITZ_LADUNG_NAH_RADIUS = b.comment("Umkreis fuer 'Einschlag in der Naehe'").defineInRange("blitzLadungNahRadius", 8.0, 0.0, 64.0);
        FERNE_BLITZE_PRO_MINUTE = b.comment("Ferne Hinweis-Blitze je Spieler und Minute bei voller Hinweisstaerke (nur in Richtung des Risses, 48-96 Bloecke weit)").defineInRange("ferneBlitzeProMinute", 4.0, 0.0, 60.0);
        ENTLADUNG_SCHADEN = b.comment("Volle Ladung entlaedt sich: Schaden fuer den Spieler und Umstehende (stoppt bei debuffMinLeben)").defineInRange("entladungSchaden", 6.0, 0.0, 100.0);
        ENTLADUNG_RADIUS = b.comment("Umkreis, in dem Umstehende von der Entladung getroffen werden").defineInRange("entladungRadius", 4.0, 0.0, 32.0);
        LADUNG_ABBAU_BLITZABLEITER = b.comment("Abbau der Ladung in Stufen pro Sekunde bei Kontakt mit einem Blitzableiter").defineInRange("ladungAbbauBlitzableiter", 0.5, 0.0, 10.0);
        BLITZABLEITER_KONTAKT = b.comment("Abstand zum Blitzableiter, der als Kontakt zaehlt").defineInRange("blitzableiterKontakt", 1.8, 0.5, 8.0);
        AMULETT_LADUNG_FAKTOR = b.comment("Sturm-Amulett: Faktor auf jede Ladung (teilweiser Schutz)").defineInRange("amulettLadungFaktor", 0.5, 0.0, 1.0);
        BOEEN_STAERKE = b.comment("Staerke der Boeen auf fliegende Spieler (Client, Bloecke pro Tick)").defineInRange("boeenStaerke", 0.09, 0.0, 2.0);
        BOEEN_ABSTURZ_CHANCE = b.comment("Grobe Server-Pruefung: Chance pro Sekunde, dass eine Boee einen fliegenden Spieler im Sturm aus dem Flug wirft").defineInRange("boeenAbsturzChance", 0.15, 0.0, 1.0);
        METALL_ORIGINS = b.comment("Origins, die fuer Aufgeladen als volle Metallruestung zaehlen (Automaton: iron_frame)")
                .defineListAllowEmpty("metallOrigins", List.of("neoorigins:automaton"), () -> "", o -> o instanceof String);
        b.pop();

        b.comment("Das Sturmauge (Abschnitt 17.3). Boss-Werte sind Platzhalter, beim Testen abstimmen.").push("sturmauge");
        STURMAUGE_WERTE = bossWerte(b, 2200.0, 36.0, 10.0, 2.0, 1.0, 1.0, 0.0);
        STURMAUGE_PHASE2_AB = b.comment("Phase 2 ab diesem Lebensanteil").defineInRange("phase2Ab", 0.66, 0.0, 1.0);
        STURMAUGE_PHASE3_AB = b.comment("Phase 3 ab diesem Lebensanteil").defineInRange("phase3Ab", 0.33, 0.0, 1.0);
        BODEN_LADUNG_PRO_SEK = b.comment("Phase 3: Der Boden laedt Spieler auf, Stufen pro Sekunde").defineInRange("bodenLadungProSek", 0.08, 0.0, 10.0);
        ABLEITER_RUECKSCHLAG_ANTEIL = b.comment("Phase 3: Anteil am Leben des Bosses, den er je Ladungsstufe verliert, die ein Spieler ueber einen Blitzableiter zurueckleitet (ohne Obergrenze je Treffer)")
                .defineInRange("ableiterRueckschlagAnteil", 0.02, 0.0, 1.0);
        b.pop();

        b.comment("Ewiger Winter (Abschnitt 9). Alle Werte Platzhalter, beim Testen abstimmen.").push("ewigerWinter");
        WAERMEQUELLE_RADIUS = b.comment("Waermequellen (Block-Tag kataklysmen:waermequelle: Feuer, Lagerfeuer, Lava, Ofen ...) in diesem Umkreis waermen: die Unterkuehlung baut ab")
                .defineInRange("waermequelleRadius", 4, 0, 16);
        FELL_SCHUTZ = b.comment("Volle Fellkleidung (4 Teile im Tag kataklysmen:fellkleidung) senkt den Anstieg um diesen Anteil. Teile zaehlen anteilig,",
                "Teile aus fellkleidung_mittel zu 80 %, aus fellkleidung_leicht zu 40 %").defineInRange("fellSchutz", 0.75, 0.0, 1.0);
        WAERMESTEIN_FAKTOR = b.comment("Waermestein (Talisman-Slot, Nebenhand oder Schnellleiste): Faktor auf den Anstieg (teilweiser Schutz)").defineInRange("waermesteinFaktor", 0.5, 0.0, 1.0);
        FROSTBISS_ANSTIEG = b.comment("Kalte Bisse und Hiebe (Effekt-Tag kataklysmen:frostbiss, z. B. Frostwolf) erhoehen die Unterkuehlung im Ewigen Winter um so viele Stufen,",
                "hoechstens alle 3 Sekunden, gemindert durch Fellkleidung und Waermestein").defineInRange("frostbissAnstieg", 0.25, 0.0, 4.0);
        WARME_MAHLZEIT_ABBAU = b.comment("Eine warme Mahlzeit (Tag kataklysmen:warme_mahlzeit) senkt die Unterkuehlung um so viele Stufen. Waehrend eines waermenden Effekts",
                "(Effekt-Tag kataklysmen:waermt, z. B. Wohlbehagen oder Kaelteschutz) steigt sie nicht.")
                .defineInRange("warmeMahlzeitAbbau", 1.0, 0.0, 10.0);
        FEUERZAUBER_WAERME_SEK = b.comment("Ein Feuer-Zauber (Iron's Spellbooks) waermt kurz: so viele Sekunden steigt die Unterkuehlung nicht").defineInRange("feuerzauberWaermeSek", 20, 0, 600);
        UNTERKUEHLUNG_HUNGER = b.comment("Hunger (Erschoepfung) pro Sekunde je Stufe").defineInRange("unterkuehlungHunger", 0.03, 0.0, 4.0);
        UNTERKUEHLUNG_LANGSAM = b.comment("Verlangsamung je Stufe ab Stufe 2 (Anteil der Laufgeschwindigkeit)").defineInRange("unterkuehlungLangsam", 0.06, 0.0, 0.5);
        SPRINT_GESPERRT_AB = b.comment("Ab dieser Stufe ist Sprinten gesperrt (Unterkuehlt)").defineInRange("sprintGesperrtAb", 3, 1, 10);
        ZAUBER_LANGSAMER_PRO_STUFE = b.comment("Iron's Spellbooks: cast_time_reduction sinkt je Stufe um diesen Wert (-10/-20/-30 %), hoechstens 3 Stufen")
                .defineInRange("zauberLangsamerProStufe", 0.10, 0.0, 1.0);
        ZAUBER_VERPUFFEN_AB = b.comment("Ab dieser Stufe kann ein Zauber verpuffen (Erfrierung)").defineInRange("zauberVerpuffenAb", 4, 1, 10);
        ZAUBER_VERPUFFEN_CHANCE = b.comment("Chance, dass ein Zauber verpufft (SpellPreCastEvent wird abgebrochen)").defineInRange("zauberVerpuffenChance", 0.25, 0.0, 1.0);
        BOGEN_STREUUNG_PRO_STUFE = b.comment("Zusaetzliche Streuung von Pfeilen je Stufe (Vanilla-Streuung eines Bogens = 1)").defineInRange("bogenStreuungProStufe", 1.5, 0.0, 20.0);
        TIERE_FLIEHEN_RADIUS = b.comment("Vorzeichen: Tiere in diesem Umkreis um Spieler ziehen weg").defineInRange("tiereFliehenRadius", 24, 0, 128);
        b.pop();

        b.comment("Das Winterherz (Abschnitt 17.1). Boss-Werte sind Platzhalter, beim Testen abstimmen.").push("winterherz");
        WINTERHERZ_WERTE = bossWerte(b, 2400.0, 38.0, 12.0, 4.0, 0.25, 1.0, 0.0);
        WINTERHERZ_PHASE2_AB = b.comment("Phase 2 ab diesem Lebensanteil (die Huelle bricht)").defineInRange("phase2Ab", 0.66, 0.0, 1.0);
        WINTERHERZ_PHASE3_AB = b.comment("Phase 3 ab diesem Lebensanteil (der Kern zerbricht in Splitter)").defineInRange("phase3Ab", 0.33, 0.0, 1.0);
        SAEULEN_LEBEN = b.comment("Leben einer Frostsaeule (Phase 1). Sie schmilzt nur durch Feuer. Waechst mit der Weltstufe.").defineInRange("frostsaeuleLeben", 60.0, 1.0, 100000.0);
        HUELLE_SCHADEN_FAKTOR = b.comment("Phase 1: Schadensfaktor der Eishuelle, solange alle vier Saeulen stehen. Jede geschmolzene Saeule oeffnet die Huelle ein Stueck (linear bis 1).")
                .defineInRange("huelleSchadenFaktor", 0.25, 0.0, 1.0);
        FROSTZONE_RADIUS = b.comment("Umkreis der Frostzonen um Saeulen und freiliegende Eisadern").defineInRange("frostzoneRadius", 5.0, 0.0, 32.0);
        FROSTZONE_PRO_SEK = b.comment("Unterkuehlung in einer Frostzone, Stufen pro Sekunde").defineInRange("frostzoneProSek", 0.1, 0.0, 4.0);
        BECKEN_RADIUS = b.comment("Phase 2: In diesem Umkreis um ein brennendes Waermebecken ist es warm").defineInRange("beckenRadius", 3.0, 0.0, 16.0);
        BECKEN_ERLOESCHEN_SEK = b.comment("Phase 2: Alle so viele Sekunden erlischt ein Waermebecken (reihum)").defineInRange("beckenErloeschenSek", 8.0, 0.5, 120.0);
        AUSSERHALB_BECKEN_PRO_SEK = b.comment("Phase 2: Unterkuehlung ausserhalb eines brennenden Beckens, Stufen pro Sekunde").defineInRange("ausserhalbBeckenProSek", 0.05, 0.0, 4.0);
        BLIZZARD_BOEE = b.comment("Phase 2: Staerke der Blizzard-Boeen (Rueckstoss)").defineInRange("blizzardBoee", 0.6, 0.0, 4.0);
        SPLITTER_ANZAHL = b.comment("Phase 3: Zahl der Kernsplitter").defineInRange("splitterAnzahl", 5, 2, 12);
        SPLITTER_ZEIT_SEK = b.comment("Phase 3: Zeit, alle Splitter in der gezeigten Reihenfolge zu zerstoeren").defineInRange("splitterZeitSek", 12.0, 1.0, 120.0);
        SPLITTER_HEILUNG = b.comment("Phase 3: Fuegen sich die Splitter wieder zusammen, heilt der Boss diesen Anteil seines Lebens").defineInRange("splitterHeilung", 0.08, 0.0, 1.0);
        HERZSCHLAG_MIN_TICKS = b.comment("Herzschlag bei vollem Leben (Ticks zwischen zwei Schlaegen). Er wird mit sinkendem Leben langsamer.").defineInRange("herzschlagMinTicks", 18, 4, 200);
        HERZSCHLAG_MAX_TICKS = b.comment("Herzschlag kurz vor dem Tod (Ticks)").defineInRange("herzschlagMaxTicks", 34, 4, 400);
        b.pop();

        b.comment("Aschesommer (Abschnitt 9). Alle Werte Platzhalter, beim Testen abstimmen.").push("aschesommer");
        SCHWERE_RUESTUNG_PRO_TEIL = b.comment("Hitzschlag: jedes Teil schwerer Ruestung (Tag kataklysmen:schwere_ruestung) erhoeht den Anstieg um diesen Anteil")
                .defineInRange("schwereRuestungProTeil", 0.25, 0.0, 4.0);
        FEUERRESISTENZ_FAKTOR = b.comment("Feuerresistenz wirkt nur teilweise: Faktor auf den Anstieg (hoechstens x0,5, daher mindestens 0,5)")
                .defineInRange("feuerresistenzFaktor", 0.5, 0.5, 1.0);
        KUEHLEND_ABBAU = b.comment("Ein kuehlendes Getraenk (Tag kataklysmen:kuehlend, bei Traenken nur die Wasserflasche) senkt den Hitzschlag um so viele Stufen")
                .defineInRange("kuehlendAbbau", 1.0, 0.0, 10.0);
        KUEHLSTEIN_FAKTOR = b.comment("Kuehlstein (Talisman-Slot, Nebenhand oder Schnellleiste): Faktor auf den Anstieg des Hitzschlags").defineInRange("kuehlsteinFaktor", 0.5, 0.0, 1.0);
        SONNENHUT_FAKTOR = b.comment("Sonnenhut (Item-Tag kataklysmen:sonnenhut) auf dem Kopf: Faktor auf den Anstieg des Hitzschlags").defineInRange("sonnenhutFaktor", 0.75, 0.0, 1.0);
        HITZE_SCHATTEN_FAKTOR = b.comment("Hitzschlag ohne freien Himmel (unter Dach, Baeumen, Ueberhang): Faktor auf den Anstieg.",
                "Im Wasser und ohne Himmelslicht (Hoehlen, geschlossene Raeume) steigt er gar nicht, er baut dann ab.").defineInRange("hitzeSchattenFaktor", 0.5, 0.0, 1.0);
        ALKOHOL_ANSTIEG = b.comment("Alkohol (Tag kataklysmen:alkohol) erhoeht den Hitzschlag um so viele Stufen (im Aschesommer oder solange er nicht abgebaut ist)")
                .defineInRange("alkoholAnstieg", 1.0, 0.0, 10.0);
        HITZSCHLAG_HUNGER = b.comment("Hunger sinkt schneller: Erschoepfung pro Sekunde je Stufe").defineInRange("hitzschlagHunger", 0.04, 0.0, 4.0);
        HITZSCHLAG_LANGSAM = b.comment("Origins ohne Hunger: statt Hunger Verlangsamung je Stufe").defineInRange("hitzschlagLangsam", 0.03, 0.0, 0.5);
        HITZSCHLAG_SCHADEN_AB = b.comment("Ab dieser Stufe macht der Hitzschlag Schaden (stoppt bei debuffMinLeben)").defineInRange("hitzschlagSchadenAb", 4, 1, 10);
        HITZSCHLAG_SCHADEN = b.comment("Schaden des Hitzschlags").defineInRange("hitzschlagSchaden", 1.0, 0.0, 100.0);
        HITZSCHLAG_SCHADEN_SEK = b.comment("Alle so viele Sekunden").defineInRange("hitzschlagSchadenSek", 10, 1, 600);
        b.pop();

        b.comment("Der Glutfuerst (Abschnitt 17.2). Boss-Werte sind Platzhalter, beim Testen abstimmen.").push("glutfuerst");
        GLUTFUERST_WERTE = bossWerte(b, 2600.0, 42.0, 14.0, 6.0, 1.0, 1.0, 0.0);
        GLUTFUERST_PHASE2_AB = b.comment("Phase 2 ab diesem Lebensanteil (schnellere Lavaschuebe, Hitzezone)").defineInRange("phase2Ab", 0.66, 0.0, 1.0);
        GLUTFUERST_PHASE3_AB = b.comment("Phase 3 ab diesem Lebensanteil (die Kranbruecke stuerzt ein, er springt oefter)").defineInRange("phase3Ab", 0.33, 0.0, 1.0);
        MAGIE_ANTEIL = b.comment("Anteil des Boss-Schadens, der magisch ist (Feuerimmunitaet der Origins hilft dagegen nicht)").defineInRange("magieAnteil", 0.5, 0.0, 1.0);
        LAVA_WARNUNG_TICKS = b.comment("Lavaschub: Warnzeit mit gluehenden Rissen (Ticks)").defineInRange("lavaWarnungTicks", 60, 5, 1200);
        LAVA_DAUER_TICKS = b.comment("Lavaschub: so lange bleibt der Boden Lava (Ticks)").defineInRange("lavaDauerTicks", 200, 20, 6000);
        LAVA_SCHUB_P1_SEK = b.comment("Phase 1: Abstand der Lavaschuebe (je drei Platten)").defineInRange("lavaSchubP1Sek", 14, 2, 600);
        LAVA_SCHUB_P2_SEK = b.comment("Phase 2 und 3: Abstand der Lavaschuebe (der ganze Hallenboden)").defineInRange("lavaSchubP2Sek", 18, 2, 600);
        LAVA_AUSWURF_TICKS = b.comment("Nach so vielen Ticks in der Lava spuckt sie den Spieler auf den naechsten trockenen Platz (0 = nie)").defineInRange("lavaAuswurfTicks", 10, 0, 1200);
        LAVA_HITZSCHLAG_PRO_SEK = b.comment("Hitzschlag pro Sekunde fuer Spieler in Lava (auch feuerimmune Origins)").defineInRange("lavaHitzschlagProSek", 0.3, 0.0, 4.0);
        HITZEZONE_RADIUS = b.comment("Ab Phase 2: Hitzezone um den Boss").defineInRange("hitzeringRadius", 5.0, 0.0, 32.0);
        HITZEZONE_PRO_SEK = b.comment("Hitzschlag pro Sekunde in der Hitzezone (Feuerresistenz: x feuerresistenzFaktor)").defineInRange("hitzezoneProSek", 0.15, 0.0, 4.0);
        HITZEZONE_SCHADEN = b.comment("Schaden pro Sekunde in der Hitzezone ohne Feuerresistenz und in der Lava der Arena. Waechst mit der Weltstufe.").defineInRange("hitzezoneSchadenProSek", 3.0, 0.0, 1000.0);
        FEUERZONE_RADIUS = b.comment("Lavaball: Radius der Feuerzone am Aufschlag").defineInRange("feuerzoneRadius", 2.5, 0.5, 16.0);
        FEUERZONE_TICKS = b.comment("Lavaball: Dauer der Feuerzone (Ticks)").defineInRange("feuerzoneTicks", 100, 10, 1200);
        MAGMAWELLE_TEMPO = b.comment("Magmawelle: Ausbreitung in Bloecken pro Tick").defineInRange("magmawelleTempo", 0.5, 0.05, 4.0);
        HAMMER_RADIUS = b.comment("Hammerschlag: Radius um den Einschlag").defineInRange("hammerEinschlagRadius", 4.0, 1.0, 32.0);
        HITZEWELLE_BRENN_SEK = b.comment("Hitzewelle ohne Schutz: so lange brennt das Ziel").defineInRange("hitzewelleBrennSek", 6, 0, 60);
        b.pop();

        b.comment("Wucherung (Abschnitt 9). Alle Werte Platzhalter, beim Testen abstimmen.").push("wucherung");
        MASKE_FAKTOR = b.comment("Pollenmaske im Curios-Slot head: Faktor auf den Anstieg der Pollen (auch Pollenwolken des Urwuchses)").defineInRange("maskeFaktor", 0.5, 0.0, 1.0);
        RAEUCHERWERK_SEK = b.comment("Raeucherwerk: so lange steigen die Pollen nicht und bauen ab (Effekt Raeucherduft)").defineInRange("raeucherwerkSek", 300, 1, 3600);
        NIESEN_AB = b.comment("Ab dieser Pollen-Stufe niest der Spieler").defineInRange("niesenAb", 1, 1, 10);
        NIESEN_CHANCE = b.comment("Chance je Sekunde und Stufe zu niesen (kurz langsamer, Sprint endet)").defineInRange("niesenChance", 0.02, 0.0, 1.0);
        SICHT_AB = b.comment("Ab dieser Pollen-Stufe Sichtstoerung (Schleier und kuerzere Sicht auf dem Client)").defineInRange("sichtAb", 2, 1, 10);
        ATEMNOT_AB = b.comment("Ab dieser Pollen-Stufe Atemnot im Wald (kein Sprint, langsamer)").defineInRange("atemnotAb", 3, 1, 10);
        ATEMNOT_LANGSAM = b.comment("Atemnot: Verlangsamung").defineInRange("atemnotLangsam", 0.15, 0.0, 0.9);
        VORZEICHEN_WACHSTUM = b.comment("Vorzeichen: zusaetzliche Wachstums-Ticks je Spieler und Sekunde auf Pflanzen in der Naehe").defineInRange("vorzeichenWachstum", 6, 0, 200);
        VORZEICHEN_RADIUS = b.comment("Vorzeichen: Umkreis um den Spieler").defineInRange("vorzeichenRadius", 16, 1, 64);
        RANKEN_PRO_MINUTE = b.comment("Ranken und Dornen je Spieler und Minute (nicht in Kolonien)").defineInRange("rankenProMinute", 2.0, 0.0, 60.0);
        RANKEN_MAX_PRO_SPIELER = b.comment("Hoechstens so viele Ranken und Dornen im Umkreis von 32 Bloecken um einen Spieler").defineInRange("rankenMaxProSpieler", 4, 0, 64);
        RANKEN_ABSTAND_MIN = b.comment("Ranken entstehen mindestens so weit vom Spieler").defineInRange("rankenAbstandMin", 4, 1, 64);
        RANKEN_ABSTAND_MAX = b.comment("und hoechstens so weit").defineInRange("rankenAbstandMax", 12, 2, 64);
        RANKEN_LEBENSDAUER_SEK = b.comment("Danach verschwinden Ranken und Dornen von selbst").defineInRange("rankenLebensdauerSek", 30, 1, 600);
        RANKEN_LEBEN = b.comment("Leben einer Ranke oder Dornenranke (zum Kappen)").defineInRange("rankenLeben", 6.0, 1.0, 1000.0);
        RANKEN_REICHWEITE = b.comment("Ranken halten Spieler in diesem Umkreis fest, Dornen verletzen dort").defineInRange("rankenReichweite", 1.6, 0.5, 8.0);
        RANKEN_HALT_SEK = b.comment("So lange haelt eine Ranke fest, danach kann man sich kurz befreien").defineInRange("rankenHaltSek", 4, 1, 60);
        RANKEN_SCHADEN = b.comment("Schaden pro Sekunde, solange eine Ranke festhaelt").defineInRange("rankenSchaden", 1.0, 0.0, 100.0);
        DORNEN_SCHADEN = b.comment("Schaden pro Sekunde bei Beruehrung einer Dornenranke").defineInRange("dornenSchaden", 2.0, 0.0, 100.0);
        b.pop();

        b.comment("Der Urwuchs (Abschnitt 17.4). Boss-Werte sind Platzhalter, beim Testen abstimmen.").push("urwuchs");
        URWUCHS_WERTE = bossWerte(b, 2700.0, 40.0, 14.0, 4.0, 1.0, 1.25, 1.4);
        URWUCHS_PHASE2_AB = b.comment("Phase 2 ab diesem Lebensanteil (das Glas birst, der Boss waechst, Dornen ueberwuchern Zonen, Setzlinge)").defineInRange("phase2Ab", 0.66, 0.0, 1.0);
        URWUCHS_PHASE3_AB = b.comment("Phase 3 ab diesem Lebensanteil (die Bluete ist offen, Sporenstoesse)").defineInRange("phase3Ab", 0.33, 0.0, 1.0);
        KNOTEN_ANZAHL = b.comment("Phase 1: Wurzelknoten im Wurzelnetz").defineInRange("knoten", 6, 0, 6);
        KNOTEN_LEBEN = b.comment("Leben eines Wurzelknotens. Waechst mit der Weltstufe.").defineInRange("wurzelknotenLeben", 110.0, 1.0, 100000.0);
        REGEN_PRO_KNOTEN = b.comment("Heilung je stehendem Wurzelknoten: Anteil des Maximallebens pro Sekunde").defineInRange("heilungProKnoten", 0.0006, 0.0, 0.1);
        PEITSCHE_LEBEN = b.comment("Leben einer Peitschenranke, solange sie am Boden liegt. Waechst mit der Weltstufe.").defineInRange("peitschenrankeLeben", 54.0, 1.0, 100000.0);
        KAMPFRANKE_LEBEN = b.comment("Leben der Dornen und der haltenden Wurzeln in der Arena. Waechst mit der Weltstufe.").defineInRange("kampfrankeLeben", 20.0, 1.0, 100000.0);
        KAMPFDORNEN_SCHADEN = b.comment("Schaden pro Sekunde in den Dornenzonen der Arena. Waechst mit der Weltstufe.").defineInRange("kampfdornenSchaden", 5.0, 0.0, 1000.0);
        REGEN_STOP_SEK = b.comment("Gift-Treffer stoppen die Regeneration so lange").defineInRange("regenStopSek", 5, 0, 120);
        URWUCHS_WACHSTUM = b.comment("Phase 2: Der Boss waechst auf diese Groesse (Attribut scale)").defineInRange("wachstum", 1.3, 1.0, 3.0);
        DORNENZONE_SEK = b.comment("Ab Phase 2: Alle so viele Sekunden ueberwuchern Dornen eine weitere Zone der Arena").defineInRange("dornenzoneSek", 15, 1, 600);
        DORNENZONE_FREI = b.comment("Mindestens dieser Anteil der Zonen bleibt frei, sonst welkt die aelteste").defineInRange("dornenzoneFrei", 0.55, 0.0, 1.0);
        POLLENWOLKE_RADIUS = b.comment("Pollenwolke: Radius (ab Phase 2 groesser, x1,5)").defineInRange("pollenwolkeRadius", 4.0, 0.5, 32.0);
        POLLENWOLKE_PRO_SEK = b.comment("Pollenwolke: Pollen pro Sekunde (vor Maske und Origin-Faktor)").defineInRange("pollenwolkeProSek", 0.2, 0.0, 4.0);
        POLLENWOLKE_TICKS = b.comment("Pollenwolke: Dauer (Ticks)").defineInRange("pollenwolkeTicks", 120, 10, 2400);
        SAMENKAPSEL_SEK = b.comment("Ab Phase 2: Abstand der Samenkapseln, die Setzlinge entlassen (hoechstens setzlingeMax gleichzeitig)").defineInRange("samenkapselSek", 12, 1, 600);
        SETZLING_LEBEN = b.comment("Leben eines Setzlings. Waechst mit der Weltstufe.").defineInRange("setzlingGrundLeben", 24.0, 1.0, 100000.0);
        SETZLING_SCHADEN = b.comment("Nahkampfschaden eines Setzlings. Waechst mit der Weltstufe.").defineInRange("setzlingGrundSchaden", 8.0, 0.0, 1000.0);
        SETZLING_FEUER_FAKTOR = b.comment("Feuer wirkt besonders: Faktor auf Feuerschaden an Setzlingen").defineInRange("setzlingFeuerFaktor", 2.0, 1.0, 10.0);
        BLUETE_FAKTOR = b.comment("Phase 3: Fernkampf-Treffer in die offene Bluete machen so viel mehr Schaden").defineInRange("blueteFaktor", 1.5, 1.0, 10.0);
        SPORENSTOSS_RADIUS = b.comment("Phase 3: Radius des Sporenstosses um den Boss").defineInRange("sporenstossRadius", 6.0, 1.0, 32.0);
        WURZELBRUCH_WARNUNG_TICKS = b.comment("Wurzelbruch: so lange hebt sich der Boden vorher (Ticks)").defineInRange("wurzelbruchWarnungTicks", 30, 5, 200);
        b.pop();

        b.comment("Ewige Nacht (Abschnitt 9). Alle Werte Platzhalter, beim Testen abstimmen.").push("ewigeNacht");
        SCHLAFLOS_HEILUNG = b.comment("Schlaflos: jede Heilung sinkt um diesen Anteil je Stufe (Regeneration laesst nach)").defineInRange("schlaflosHeilung", 0.15, 0.0, 0.25);
        TRAUMFAENGER_FAKTOR = b.comment("Schattenfaenger (Talisman-Slot, Nebenhand oder Schnellleiste): Faktor auf den Anstieg von Schlaflos").defineInRange("traumfaengerFaktor", 0.5, 0.0, 1.0);
        SCHLAFLOS_SICHT = b.comment("Schlaflos: Sichtweite sinkt um diesen Anteil je Stufe (Client-Nebel)").defineInRange("schlaflosSicht", 0.15, 0.0, 0.25);
        NACHT_HELLIGKEIT = b.comment("Client: Mindest-Helligkeit des Himmelslichts (Vanilla-Nacht etwa 0,24, Tag 1), damit die Nacht spielbar bleibt").defineInRange("nachtHelligkeit", 0.14, 0.0, 1.0);
        NACHT_SICHT = b.comment("Client: Sichtweite in der Ewigen Nacht als Anteil der normalen (vor Schlaflos)").defineInRange("nachtSicht", 0.7, 0.1, 1.0);
        FINSTERNIS_LICHT = b.comment("Client, Finsternis (Sturmphase): Blocklicht wirkt um so viele Stufen schwaecher (nur optisch, Fackelreichweite sinkt)").defineInRange("finsternisLicht", 4, 0, 15);
        NACHT_HIMMEL_MIT_SHADER = b.comment("Client, Versuch: Auch mit Shader (Iris) den Himmel weglassen. Complementary zeichnet Himmel, Sterne und Mond im Vanilla-Himmelsdurchgang,",
                "der Mod ueberspringt ihn dann. Ungetestet, daher aus: Mit Shader gilt sonst der Dunkel-Filter (Abschnitt 10).").define("nachtHimmelMitShader", false);
        SPAWNER_PRO_MINUTE = b.comment("Eigener Spawner: Mobs je Spieler und Minute im Dunkeln (Monster-Liste des Bioms)").defineInRange("spawnerProMinute", 3.0, 0.0, 60.0);
        SPAWNER_LICHT_FAKTOR = b.comment("Bei Licht seltener: Faktor auf die Rate, wenn der Spawnpunkt hell ist").defineInRange("spawnerLichtFaktor", 0.3, 0.0, 1.0);
        SPAWNER_LICHT_AB = b.comment("Ab diesem Blocklicht gilt ein Spawnpunkt als hell").defineInRange("spawnerLichtAb", 8, 0, 15);
        SPAWNER_MAX_NAHE = b.comment("Hoechstens so viele Event-Mobs im Umkreis von 48 Bloecken um einen Spieler").defineInRange("spawnerMaxNahe", 8, 0, 64);
        SPAWNER_ABSTAND_MIN = b.comment("Event-Mobs entstehen mindestens so weit vom Spieler").defineInRange("spawnerAbstandMin", 16, 4, 64);
        SPAWNER_ABSTAND_MAX = b.comment("und hoechstens so weit").defineInRange("spawnerAbstandMax", 40, 8, 96);
        TAGESLICHT_ORIGINS = b.comment("Origins mit Tageslichtschaden (in_fire unter freiem Himmel): kein Tageslichtschaden waehrend der Ewigen Nacht. Enderite (nur Schwaeche) fehlt bewusst.")
                .defineListAllowEmpty("tageslichtOrigins", List.of("neoorigins:revenant", "neoorigins:umbral", "neoorigins:sporeling", "neoorigins:sculkborn",
                        "neoorigins:necromancer", "neoorigins:kraken", "neoorigins:warden", "neoorigins:vampire", "neoorigins:wraith", "neoorigins:skeleton",
                        "neoorigins:caveborn", "neoorigins:phantom", "neoorigins:darkness_mage"), () -> "", o -> o instanceof String);
        b.pop();

        b.comment("Der Lichtschlinger (Abschnitt 17.5). Boss-Werte sind Platzhalter, beim Testen abstimmen.").push("lichtschlinger");
        LICHTSCHLINGER_WERTE = bossWerte(b, 2500.0, 38.0, 10.0, 2.0, 1.0, 1.5, 1.0);
        LICHTSCHLINGER_PHASE2_AB = b.comment("Phase 2 ab diesem Lebensanteil (die Fackeln gehen aus)").defineInRange("phase2Ab", 0.66, 0.0, 1.0);
        LICHTSCHLINGER_PHASE3_AB = b.comment("Phase 3 ab diesem Lebensanteil (alle Altaere erloeschen, der Kern liegt frei)").defineInRange("phase3Ab", 0.33, 0.0, 1.0);
        ALTAR_ANZAHL = b.comment("Altaere des Tempels").defineInRange("altaere", 4, 0, 16);
        ALTAR_HELL = b.comment("So viel Schaden nimmt der Boss, solange alle Altaere brennen (1 = normal). Mit jedem dunklen Altar sinkt es gleichmaessig bis altarDunkelFaktor.").defineInRange("altarHellFaktor", 1.2, 0.05, 5.0);
        ALTAR_DUNKEL = b.comment("So viel Schaden nimmt der Boss, wenn alle Altaere dunkel sind. Unter 1 haelt sein Leben auch mindestens entsprechend laenger (stufeKampfMindestSek).").defineInRange("altarDunkelFaktor", 0.4, 0.05, 5.0);
        ALTAR_LICHT = b.comment("Gefressenes Licht je Altar (Anzeige 0-1); ein neu entzuendeter Altar gibt es zurueck").defineInRange("altarLicht", 0.25, 0.0, 1.0);
        FACKEL_LICHT = b.comment("Gefressenes Licht je Lichtquelle der Spieler (Fackel, Laterne)").defineInRange("fackelLicht", 0.02, 0.0, 1.0);
        ALTAR_FRASS_SEK = b.comment("Phase 1 und 2: so oft frisst er einen brennenden Altar").defineInRange("altarFrassSek", 20, 2, 600);
        ALTAR_FRASS_WARNUNG_TICKS = b.comment("So lange saugt er an einem Altar, bevor er erlischt (Ticks); der Weg dorthin kommt dazu").defineInRange("altarFrassWarnungTicks", 60, 5, 600);
        ALTAR_STOER_TREFFER = b.comment("So viele Treffer, waehrend er an einem Altar saugt, und er verschluckt sich: Der Altar brennt weiter, er ist kurz verwundbar. Je weiterem Spieler die Haelfte mehr").defineInRange("altarStoerTreffer", 6, 1, 100);
        HUNGER_WACHSTUM = b.comment("Mit vollem gefressenem Licht waechst er um diesen Anteil (Attribut scale)").defineInRange("hungerWachstum", 0.5, 0.0, 3.0);
        HUNGER_STAERKE = b.comment("Mit vollem gefressenem Licht macht er so viel mehr Schaden, auch mindestens (stufeTrefferMinAnteil)").defineInRange("hungerSchaden", 0.8, 0.0, 5.0);
        LICHTFRASS_RADIUS = b.comment("Lichtfrass: loescht Lichtquellen (und Altaere) in diesem Umkreis um das Ziel").defineInRange("lichtfrassRadius", 6.0, 1.0, 32.0);
        DUNKELHEIT_RADIUS = b.comment("Dunkelheitspuls: Umkreis um den Boss").defineInRange("dunkelheitRadius", 12.0, 1.0, 64.0);
        DUNKELHEIT_SEK = b.comment("Dunkelheitspuls: Dauer des Darkness-Effekts").defineInRange("dunkelheitSek", 6, 1, 60);
        SOG_RADIUS = b.comment("Verschlingen: Sog zum Maul in diesem Umkreis").defineInRange("sogRadius", 14.0, 1.0, 64.0);
        SOG_STAERKE = b.comment("Verschlingen: Zug je Tick (Bloecke)").defineInRange("sogStaerke", 0.08, 0.0, 1.0);
        SOG_TICKS = b.comment("Verschlingen: Dauer des Sogs (Ticks)").defineInRange("sogTicks", 40, 5, 400);
        HAND_LEBEN = b.comment("Leben einer Schattenhand (Aufgabe Nahkampf, nur Nahkampf zerschlaegt sie). Waechst mit der Weltstufe.").defineInRange("schattenhandLeben", 36.0, 1.0, 100000.0);
        HAND_WARNUNG_TICKS = b.comment("Schattenhaende als Bodenzone: Warnzeit (Ticks)").defineInRange("handWarnungTicks", 30, 5, 200);
        HAND_RADIUS = b.comment("Schattenhaende: Radius der Bodenzone und Griffweite").defineInRange("handRadius", 1.8, 0.5, 8.0);
        KERN_FAKTOR = b.comment("Phase 3: Geschosse in den freien Kern (40 bis 75 % der Hoehe) machen so viel mehr Schaden").defineInRange("kernFaktor", 1.5, 1.0, 10.0);
        b.pop();

        SPEC = b.build();
    }

    private KataklysmenConfig() {}

    public static final long TICKS_PRO_WOCHE = 7L * 24 * 60 * 60 * 20;

    public static long wochenZuTicks(double wochen) {
        return (long) (wochen * TICKS_PRO_WOCHE);
    }

    /** Anforderung einer Aufgabe in Stufe k (Abschnitt 16.3): Blocken und Buffen 1, sonst Basis + proStufe x (k - 1). */
    public static int anforderung(de.fantasyserver.kataklysmen.boss.Aufgabe a, int stufe) {
        if (a.hasTarget()) return 1;
        return ANFORDERUNG_BASIS.get() + (int) Math.floor(ANFORDERUNG_PRO_STUFE.get() * (Math.max(1, stufe) - 1));
    }

    /** Versatz zwischen den Aufgaben eines Koop-Angriffs der Stufe k (2..5) in Ticks. */
    public static int aufgabeVersatzTicks(int stufe) {
        int k = Math.max(2, Math.min(5, stufe));
        return (int) Math.round(AUFGABE_VERSATZ[k].get() * 20);
    }

    /** Grundwerte eines Bosses, die Weltstufe vervielfacht sie. */
    private static BossWerte bossWerte(ModConfigSpec.Builder b, double leben, double schaden, double ruestung, double haerte, double schaerfe, double druck, double luecke) {
        return new BossWerte(
                b.comment("Grundleben mit einem Spieler. Weltstufe und Teilnehmer vervielfachen es (bosse.stufeLebenFaktor, bosse.bossLebenProSpieler).").defineInRange("grundLeben", leben, 1.0, 1000000.0),
                b.comment("Grundschaden mit einem Spieler, mal bosse.stufeSchadenFaktor. Jeder Angriff macht einen Teil oder ein Vielfaches davon").defineInRange("grundSchaden", schaden, 0.0, 100000.0),
                b.comment("Ruestung").defineInRange("ruestung", ruestung, 0.0, 1000.0),
                b.comment("Ruestungshaerte").defineInRange("ruestungshaerte", haerte, 0.0, 1000.0),
                b.comment("Diesen Anteil der Schaerfe (bosse.schaerfeSchaden, schaerfeRuestungAnteil, schaerfeSchutzAnteil) bekommt dieser Boss: 1 = ganz, 0 = keine").defineInRange("schaerfe", schaerfe, 0.0, 5.0),
                b.comment("Druck: So viel dichter folgen seine Angriffe und das Nachsetzen aufeinander. 1 = wie in bosse.stufeAngriffTaktSek, 2 = doppelt so dicht. Am Schaden aendert es nichts").defineInRange("druck", druck, 0.25, 4.0),
                b.comment("Lueckenfueller: Drohte den Spielern so lange nichts (Sekunden auf der hoechsten Weltstufe, darunter laenger), schickt er einen kleinen Angriff dazwischen. 0 = nie").defineInRange("lueckeSek", luecke, 0.0, 60.0));
    }
}
