package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.ArenaEvents;
import de.fantasyserver.kataklysmen.arena.RissEntity;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.item.OmenBeute;
import de.fantasyserver.kataklysmen.season.SeasonBridge;
import de.fantasyserver.kataklysmen.weather.PulsePlan;
import de.fantasyserver.kataklysmen.weather.WeatherControl;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Automatische Tests fuer M1 (gradlew runGameTestServer). Jeder Test hat einen eigenen Batch, weil alle denselben
 * Zustand (CataclysmData) nutzen und nacheinander laufen muessen. Der normale Sekundentakt ruht (testMode),
 * die Tests rufen {@link CataclysmManager#step} selbst auf.
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class KataklysmenGameTests {
    private KataklysmenGameTests() {}

    static CataclysmData reset(MinecraftServer s) {
        CataclysmManager.testMode = true;
        CataclysmData d = CataclysmManager.data(s);
        CataclysmManager.toCooldown(s, d);
        d.omen = null;
        d.cooldownLeft = 1_000_000_000L;
        return d;
    }

    private static int seasonStart(ServerLevel ow) {
        int len = SeasonBridge.seasonLength(ow);
        return (int) (SeasonBridge.seasonIndex(SeasonBridge.day(ow), len) * len);
    }

    private static int mocks;

    /**
     * Mock-Spieler wie GameTestHelper.makeMockServerPlayerInLevel, aber mit konfigurierter Verbindung
     * (NetworkRegistry.configureMockConnection), sonst scheitert Curios beim Senden seiner Daten. Ueberlebensmodus,
     * steht im Testbereich.
     */
    static ServerPlayer mock(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        CommonListenerCookie c = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "mock" + (++mocks)), false);
        ServerPlayer p = new ServerPlayer(s, h.getLevel(), c.gameProfile(), c.clientInformation());
        Connection con = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(con);
        NetworkRegistry.configureMockConnection(con);
        s.getPlayerList().placeNewPlayer(con, p, c);
        p.setGameMode(GameType.SURVIVAL);
        try {
            java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(p, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        // Mit Apothic Attributes hat jeder Spieler eine kleine Chance auf kritische Treffer: Dann liesse sich nichts nachrechnen
        net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getHolder(net.minecraft.resources.ResourceLocation.parse("apothic_attributes:crit_chance")).ifPresent(k -> p.getAttribute(k).setBaseValue(0));
        BlockPos at = h.absolutePos(new BlockPos(2, 1, 2));
        p.teleportTo(h.getLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
        MOCKS.add(p);
        return p;
    }

    private static final java.util.List<ServerPlayer> MOCKS = new java.util.ArrayList<>();

    /**
     * Mock-Spieler frueherer Tests abmelden. Fuer Boss-Kaempfe: Spieler im Slot-Umkreis zaehlen als Kaempfer, Reste
     * aus Nachbar-Tests wuerden sonst Ziel von Aufgaben.
     */
    static void alteMocksWeg(MinecraftServer s) {
        for (ServerPlayer p : MOCKS) if (s.getPlayerList().getPlayer(p.getUUID()) != null) s.getPlayerList().remove(p);
        MOCKS.clear();
    }

    /**
     * Wartet, bis die erzwungenen Chunks um {@code o} (Radius {@code r}) Entities ticken, und macht dann weiter.
     * Testpositionen sind zufaellig; neue Chunks brauchen manchmal etwas, bis sie generiert und geladen sind.
     * Nur aus der Testfunktion selbst aufrufen (onEachTick in einem Callback stoert die Tick-Liste des Tests); in
     * {@code weiter} kein onEachTick mehr.
     */
    /**
     * Reserve im Zeitlimit fuer Tests mit {@link #sobaldTickend}: Das Warten auf neue Chunks dauerte in Messungen
     * (2026-12-13) 1 bis 126 Ticks und zaehlt zum Zeitlimit des Tests. Ohne Reserve lief glutfuerst_kampf
     * (Ablauf rund 340 Ticks, Limit 600) gelegentlich in sein Zeitlimit.
     */
    static final int WARTEN = 400;

    static void sobaldTickend(GameTestHelper h, ServerLevel l, BlockPos o, int r, Runnable weiter) {
        // Neue Chunks entstehen auf anderen Threads in echter Zeit, der Testserver schafft in einer Sekunde aber 1000 Ticks.
        // Deshalb hier warten, bis sie fertig sind (tickende Chunks brauchen zwei weitere Reihen), danach sind es nur ein paar Ticks
        for (int x = (o.getX() - r >> 4) - 2; x <= (o.getX() + r >> 4) + 2; x++) for (int z = (o.getZ() - r >> 4) - 2; z <= (o.getZ() + r >> 4) + 2; z++) l.getChunk(x, z);
        if (tickend(l, o, r)) {
            weiter.run();
            return;
        }
        boolean[] los = {false};
        long ab = h.getTick();
        h.onEachTick(() -> {
            if (los[0] || !tickend(l, o, r)) return;
            los[0] = true;
            long dauer = h.getTick() - ab;
            if (dauer > WARTEN / 2) Kataklysmen.LOGGER.warn("GameTest: Chunks erst nach {} Ticks tickend (Reserve {})", dauer, WARTEN);
            weiter.run();
        });
    }

    /** Macht weiter, sobald die Bedingung gilt, spaetestens nach {@link #WARTEN} Ticks (das Licht rechnet auf einem anderen Thread in echter Zeit). */
    static void sobald(GameTestHelper h, java.util.function.BooleanSupplier bedingung, Runnable weiter) {
        sobald(h, bedingung, weiter, h.getTick() + WARTEN);
    }

    /** Tick fuer Tick statt mit onEachTick: Das legt viele Eintraege auf einmal an, und aus einem laufenden Schritt heraus stuerzt der Testserver davon ab. */
    private static void sobald(GameTestHelper h, java.util.function.BooleanSupplier bedingung, Runnable weiter, long bis) {
        if (bedingung.getAsBoolean() || h.getTick() >= bis) weiter.run();
        else h.runAfterDelay(1, () -> sobald(h, bedingung, weiter, bis));
    }

    private static boolean tickend(ServerLevel l, BlockPos o, int r) {
        boolean ok = l.isPositionEntityTicking(o);
        for (int dx = -1; dx <= 1 && ok; dx += 2) for (int dz = -1; dz <= 1 && ok; dz += 2)
            ok = l.isPositionEntityTicking(o.offset(dx * r, 0, dz * r));
        return ok;
    }

    static void check(GameTestHelper h, boolean ok, String msg) {
        if (ok) return;
        // Im Dev-Server meldet "test runall" Ergebnisse nur im Chat: Fehler zusaetzlich ins Log
        if (!(h.getLevel().getServer() instanceof net.minecraft.gametest.framework.GameTestServer))
            Kataklysmen.LOGGER.warn("GameTest fehlgeschlagen: {}", msg);
        h.fail(msg);
    }

    /** M1-Abnahme: Ein Event laeuft durch alle Zustaende, die Jahreszeit bleibt bis zum Ende stehen. */
    @GameTest(template = "leer", batch = "ablauf", timeoutTicks = 100)
    public static void ablauf(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel ow = s.overworld();
        CataclysmData d = reset(s);
        check(h, SeasonBridge.holdAvailable(), "Festhalten nicht verfuegbar: " + SeasonBridge.problem());
        int termLen = SeasonBridge.termLength(ow), len = SeasonBridge.seasonLength(ow);
        int start = seasonStart(ow);
        SeasonBridge.setDay(ow, start);

        d.cooldownLeft = 20;
        CataclysmManager.step(s, false);
        check(h, d.phase == Phase.COOLDOWN && d.cooldownLeft == 20, "Ohne Spieler muss die Zufallszeit pausieren");
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.ARMED, "Nach Ablauf der Zufallszeit muss das Event scharf sein, ist " + d.phase);

        int season = SeasonBridge.seasonOf(start, len);
        EventType type = EventType.forSeason(season);
        d.forcedType = type; // Wurf festlegen, damit das Festhalten sicher geprueft wird

        SeasonBridge.setDay(ow, start + termLen);
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.ARMED, "Ausserhalb des Vorzeichen-Fensters darf nichts passieren");

        SeasonBridge.setDay(ow, start + termLen * 5);
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.WARNING && d.eventType == type, "Im letzten Term muessen die Vorzeichen beginnen, ist " + d.phase);
        check(h, d.windowEndDay == start + len - 1, "Fensterende muss der letzte Tag der Jahreszeit sein");
        check(h, d.holdDay == d.windowEndDay, "Schon ab den Vorzeichen muss die Jahreszeit gehalten werden, Haltewert " + d.holdDay);

        SeasonBridge.setDay(ow, d.windowEndDay);
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.WARNING && SeasonBridge.day(ow) == d.windowEndDay - 1,
                "Fenster vorbei, Mindestzeit noch nicht: weiter Vorzeichen, ist " + d.phase + " an Tag " + SeasonBridge.day(ow));
        d.phaseTicks = CataclysmManager.vorzeichenMindestens();
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.ACTIVE, "Fenster und Mindestzeit vorbei: Der Ausbruch muss kommen, ist " + d.phase);
        check(h, d.holdDay == start + len - 1, "Haltewert muss der letzte Tag der Jahreszeit sein, ist " + d.holdDay);
        check(h, SeasonBridge.day(ow) == d.holdDay - 1, "Der Kalender muss um 1 zurueckgesetzt sein, ist " + SeasonBridge.day(ow));

        // Ecliptic zaehlt den Tag weiter: Er muss wieder auf den Haltewert-1 gehen, die Jahreszeit endet nicht.
        SeasonBridge.setDay(ow, d.holdDay);
        CataclysmManager.step(s, true);
        check(h, SeasonBridge.day(ow) == d.holdDay - 1, "Festhalten: Tag muss wieder Haltewert-1 sein");
        // Nach Absturz: Kalender steht in der naechsten Jahreszeit -> zuruecksetzen
        SeasonBridge.setDay(ow, d.holdDay + 3);
        CataclysmManager.step(s, true);
        check(h, SeasonBridge.day(ow) == d.holdDay - 1, "Kalender ausserhalb der gehaltenen Jahreszeit muss zurueckgesetzt werden");

        d.runtime = CataclysmManager.maxDuration() - 10;
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.FADING, "Nach der Hoechstdauer muss die Nachwirkung kommen, ist " + d.phase);
        check(h, !d.isHolding(), "Mit dem Fallback muss der Kalender frei sein");
        check(h, d.riss == null && d.activeSlot < 0, "Riss und Slot muessen weg sein");
        int frei = SeasonBridge.day(ow);
        SeasonBridge.setDay(ow, frei + 1);
        CataclysmManager.step(s, true);
        check(h, SeasonBridge.day(ow) == frei + 1, "Freigegebener Kalender darf nicht mehr zurueckgesetzt werden");

        d.phaseTicks = KataklysmenConfig.NACHWIRKUNG_SEKUNDEN.get() * 20L;
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.COOLDOWN && d.eventType == null, "Nach der Nachwirkung muss der Cooldown kommen");
        long min = KataklysmenConfig.wochenZuTicks(KataklysmenConfig.COOLDOWN_MIN_WOCHEN.get());
        long max = KataklysmenConfig.wochenZuTicks(KataklysmenConfig.COOLDOWN_MAX_WOCHEN.get());
        check(h, d.cooldownLeft >= min && d.cooldownLeft <= max, "Zufallszeit muss zwischen 2 und 4 Wochen liegen");
        reset(s);
        h.succeed();
    }

    /** Ohne Omen zaehlt ein schon laufendes Fenster nicht: Wurf erst zu Beginn eines neuen Fensters. */
    @GameTest(template = "leer", batch = "fenster", timeoutTicks = 100)
    public static void fenster(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel ow = s.overworld();
        CataclysmData d = reset(s);
        int termLen = SeasonBridge.termLength(ow), len = SeasonBridge.seasonLength(ow);
        int start = seasonStart(ow);
        SeasonBridge.setDay(ow, start + termLen * 5 + 1);
        CataclysmManager.arm(s, d, null, false);
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.ARMED, "Mitten im Fenster scharf geworden: erst das naechste Fenster zaehlt");
        SeasonBridge.setDay(ow, start + len + termLen * 5);
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.WARNING && d.eventType != null, "Im naechsten Fenster muss der Wurf kommen");
        reset(s);
        h.succeed();
    }

    /**
     * Das Vorzeichen-Fenster dauert 8 Stunden Serverzeit und faellt oft zwischen zwei Spielabende: Es beginnt ohne
     * Spieler, die Jahreszeit wartet, und der Ausbruch kommt erst nach der Mindestzeit online.
     */
    @GameTest(template = "leer", batch = "vorzeichen_offline", timeoutTicks = 100)
    public static void vorzeichen_offline(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel ow = s.overworld();
        CataclysmData d = reset(s);
        check(h, SeasonBridge.holdAvailable(), "Festhalten nicht verfuegbar: " + SeasonBridge.problem());
        int termLen = SeasonBridge.termLength(ow), len = SeasonBridge.seasonLength(ow);
        int start = seasonStart(ow), season = SeasonBridge.seasonOf(start, len);
        long min = CataclysmManager.vorzeichenMindestens();
        check(h, min > 20, "Mindestzeit der Vorzeichen, ist " + min);
        SeasonBridge.setDay(ow, start);
        CataclysmManager.arm(s, d, EventType.forSeason(season), false);
        SeasonBridge.setDay(ow, start + termLen * 5 + 1);
        CataclysmManager.step(s, false);
        check(h, d.phase == Phase.WARNING && d.phaseTicks == 0, "Das Fenster muss ohne Spieler beginnen, ist " + d.phase + " mit " + d.phaseTicks);
        // Zwei Tage spaeter war immer noch niemand da: Ecliptic Seasons steht schon in der naechsten Jahreszeit
        SeasonBridge.setDay(ow, start + len + 2);
        CataclysmManager.step(s, false);
        check(h, d.phase == Phase.WARNING && SeasonBridge.day(ow) == d.windowEndDay - 1 && SeasonBridge.currentSeason(ow) == season,
                "Die Jahreszeit muss auf die Spieler warten, Tag " + SeasonBridge.day(ow));
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.WARNING && d.phaseTicks == 20, "Mit Spielern zaehlt die Mindestzeit, ist " + d.phaseTicks);
        d.phaseTicks = min - 20;
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.ACTIVE && SeasonBridge.currentSeason(ow) == season, "Ausbruch in der eigenen Jahreszeit, ist " + d.phase);

        // Ein vorgemerktes Omen wird mit seiner Jahreszeit scharf, auch wenn niemand da ist
        reset(s);
        SeasonBridge.setDay(ow, start);
        EventType naechste = EventType.forSeason((season + 1) % 4);
        CataclysmManager.useOmen(s, naechste);
        SeasonBridge.setDay(ow, start + len);
        CataclysmManager.step(s, false);
        check(h, d.phase == Phase.ARMED && d.forcedType == naechste, "Omen muss ohne Spieler scharf werden, ist " + d.phase);

        // Die Ewige Nacht gehoert zu keiner Jahreszeit: Der Kalender laeuft weiter
        reset(s);
        SeasonBridge.setDay(ow, start + termLen * 5);
        CataclysmManager.startWarning(s, d, EventType.EWIGE_NACHT, start + len - 1, -1);
        SeasonBridge.setDay(ow, start + len + 1);
        d.phaseTicks = min;
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.ACTIVE && !d.isHolding() && SeasonBridge.day(ow) == start + len + 1,
                "Ewige Nacht: Ausbruch ohne Festhalten, ist " + d.phase + " an Tag " + SeasonBridge.day(ow));
        reset(s);
        SeasonBridge.setDay(ow, start);
        h.succeed();
    }

    /** Per Befehl in fremder Jahreszeit gestartet: Der Kalender springt vorwaerts in den letzten Term der eigenen. */
    @GameTest(template = "leer", batch = "fremde_jahreszeit", timeoutTicks = 100)
    public static void fremde_jahreszeit(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel ow = s.overworld();
        CataclysmData d = reset(s);
        check(h, SeasonBridge.holdAvailable(), "Festhalten nicht verfuegbar: " + SeasonBridge.problem());
        int termLen = SeasonBridge.termLength(ow), len = SeasonBridge.seasonLength(ow);
        int start = seasonStart(ow);
        SeasonBridge.setDay(ow, start + 3);
        int season = SeasonBridge.seasonOf(start, len);
        check(h, SeasonBridge.lastDayOfNext(start + 3, len, season) == start + len - 1, "Laufende Jahreszeit zaehlt mit");
        int winterIdx = (3 - season + 4) % 4;
        // Die Jahreszeit vor dem Winter waehlen, falls gerade Winter ist (sonst waere es kein Sprung)
        EventType type = season == 3 ? EventType.STURMFRONT : EventType.EWIGER_WINTER;
        int ziel = type == EventType.EWIGER_WINTER ? winterIdx : 3; // Herbst ist 3 Jahreszeiten nach dem Winter
        CataclysmManager.startWarning(s, d, type, SeasonBridge.lastDayOfSeason(start + 3, len), 0);
        check(h, d.phase == Phase.ACTIVE, "Ausbruch erwartet, ist " + d.phase);
        int tag = SeasonBridge.day(ow);
        check(h, SeasonBridge.seasonOf(tag, len) == type.season, "Kalender muss in der Jahreszeit des Events stehen, ist " + SeasonBridge.seasonOf(tag, len));
        check(h, d.holdDay == start + (ziel + 1) * len - 1, "Haltewert muss das Ende der naechsten passenden Jahreszeit sein, ist " + d.holdDay);
        check(h, tag == d.holdDay - termLen + 1, "Kalender muss am Anfang des letzten Terms stehen, ist " + tag);
        CataclysmManager.step(s, true);
        check(h, SeasonBridge.day(ow) == tag, "Nach dem Sprung darf das Festhalten nichts mehr verstellen");
        reset(s);
        SeasonBridge.setDay(ow, start);
        h.succeed();
    }

    private static final List<de.fantasyserver.kataklysmen.api.KataklysmusEvent> API_EVENTS = new java.util.ArrayList<>();
    private static boolean apiHorcht;

    /** Schnittstelle: Info, Wechsel-Ereignisse, Ende; Event-Mobs aus dem Tag mit Gewichten und Spawnregeln. */
    @GameTest(template = "leer", batch = "schnittstelle", timeoutTicks = 200)
    public static void schnittstelle(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        CataclysmData d = reset(s);
        if (!apiHorcht) {
            apiHorcht = true;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(de.fantasyserver.kataklysmen.api.KataklysmusEvent.PhaseGewechselt.class, API_EVENTS::add);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(de.fantasyserver.kataklysmen.api.KataklysmusEvent.PulsGewechselt.class, API_EVENTS::add);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(de.fantasyserver.kataklysmen.api.KataklysmusEvent.Beendet.class, API_EVENTS::add);
        }
        CataclysmManager.step(s, false);
        API_EVENTS.clear();
        check(h, de.fantasyserver.kataklysmen.api.KataklysmenApi.info(s).phase() == Phase.COOLDOWN
                && de.fantasyserver.kataklysmen.api.KataklysmenApi.info(s).event() == null, "Cooldown: kein Event");

        d.pulseStorm = false;
        CataclysmManager.startWarning(s, d, EventType.EWIGE_NACHT, Integer.MAX_VALUE, 0);
        CataclysmManager.step(s, false);
        var info = de.fantasyserver.kataklysmen.api.KataklysmenApi.info(s);
        check(h, info.aktiv(EventType.EWIGE_NACHT) && de.fantasyserver.kataklysmen.api.KataklysmenApi.ausbruch(s) == EventType.EWIGE_NACHT
                && "ewige_nacht".equals(de.fantasyserver.kataklysmen.api.KataklysmenApi.aktivesEvent(s))
                && "active".equals(de.fantasyserver.kataklysmen.api.KataklysmenApi.phase(s)),
                "Info muss den Ausbruch zeigen, ist " + info);
        check(h, API_EVENTS.size() == 1 && API_EVENTS.get(0) instanceof de.fantasyserver.kataklysmen.api.KataklysmusEvent.PhaseGewechselt w
                && w.getAlt() == Phase.COOLDOWN && w.getNeu() == Phase.ACTIVE && w.getInfo().event() == EventType.EWIGE_NACHT,
                "Ein PhaseGewechselt COOLDOWN -> ACTIVE erwartet, ist " + API_EVENTS);
        API_EVENTS.clear();
        CataclysmManager.step(s, false);
        check(h, API_EVENTS.isEmpty(), "Ohne Wechsel kein Ereignis");
        CataclysmManager.fade(s, d, true);
        check(h, API_EVENTS.size() == 1 && API_EVENTS.get(0) instanceof de.fantasyserver.kataklysmen.api.KataklysmusEvent.Beendet b
                && b.isSieg() && b.getEvent() == EventType.EWIGE_NACHT, "Beendet mit Sieg erwartet, ist " + API_EVENTS);
        CataclysmManager.step(s, false);
        check(h, API_EVENTS.size() == 2 && ((de.fantasyserver.kataklysmen.api.KataklysmusEvent.PhaseGewechselt) API_EVENTS.get(1)).getNeu() == Phase.FADING,
                "Danach PhaseGewechselt nach FADING");
        reset(s);
        CataclysmManager.step(s, false);
        API_EVENTS.clear();

        // Event-Mobs: Tag und Gewichte. Im Testserver ist nur Vanilla geladen, im Lauf mit den echten Mods kommt die Ice Spider dazu
        var winter = de.fantasyserver.kataklysmen.core.EventMobs.auswahl(EventType.EWIGER_WINTER);
        java.util.Map<String, Integer> gewichte = new java.util.TreeMap<>();
        for (var w : winter) gewichte.put(net.minecraft.world.entity.EntityType.getKey(w.getKey()).toString(), w.getValue());
        java.util.Map<String, Integer> erwartet = new java.util.TreeMap<>(java.util.Map.of("minecraft:stray", 6, "kataklysmen:frostling", 2, "kataklysmen:eiskoloss", 1));
        if (net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")) erwartet.put("irons_spellbooks:ice_spider", 1);
        check(h, gewichte.equals(erwartet), "Winter: " + erwartet + " erwartet, ist " + gewichte);
        // Jeder Kataklysmus hat zwei eigene Kreaturen
        for (EventType t : EventType.values())
            check(h, de.fantasyserver.kataklysmen.core.EventMobs.auswahl(t).stream().filter(w -> w.getKey() != null && net.minecraft.world.entity.EntityType.getKey(w.getKey()).getNamespace().equals("kataklysmen")).count() == 2, t.id() + ": zwei eigene Kreaturen erwartet");
        check(h, net.minecraft.world.entity.EntityType.STRAY.is(de.fantasyserver.kataklysmen.api.KataklysmenApi.eventMobTag(EventType.EWIGER_WINTER)), "Tag ueber die Schnittstelle");

        // Spawnregeln: geschlossene dunkle Zelle aus Stein
        BlockPos innen = h.absolutePos(new BlockPos(2, 2, 2));
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 2; y++)
                for (int z = -1; z <= 1; z++)
                    l.setBlockAndUpdate(innen.offset(x, y, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(innen, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        l.setBlockAndUpdate(innen.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        // Das Licht rechnet nebenher; unter Last sind 30 Ticks dafuer zu kurz
        int[] uhr = {0};
        h.onEachTick(() -> {
            if (++uhr[0] < 30 || uhr[0] > 170) return;
            if (uhr[0] < 165 && l.getBrightness(net.minecraft.world.level.LightLayer.SKY, innen) + l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, innen) > 0) {
                try {
                    Thread.sleep(5);
                } catch (InterruptedException x) {
                    Thread.currentThread().interrupt();
                }
                return;
            }
            uhr[0] = 1000;
            check(h, l.getBrightness(net.minecraft.world.level.LightLayer.SKY, innen) == 0 && l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, innen) == 0,
                    "Zelle muss dunkel sein");
            check(h, de.fantasyserver.kataklysmen.core.EventMobs.erzeuge(l, innen, net.minecraft.world.entity.EntityType.STRAY, true) == null,
                    "Stray braucht freien Himmel (eigene Spawnregel)");
            net.minecraft.world.entity.Mob m = de.fantasyserver.kataklysmen.core.EventMobs.erzeuge(l, innen, net.minecraft.world.entity.EntityType.ZOMBIE, true);
            check(h, m != null && de.fantasyserver.kataklysmen.api.KataklysmenApi.istEventMob(m) && m.getSpawnType() == net.minecraft.world.entity.MobSpawnType.EVENT,
                    "Im Dunkeln muss ein Monster mit Marke und Spawn-Art EVENT entstehen");
            m.discard();
            l.setBlockAndUpdate(innen.below(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            check(h, de.fantasyserver.kataklysmen.core.EventMobs.erzeuge(l, innen, net.minecraft.world.entity.EntityType.ZOMBIE, true) == null,
                    "Ohne festen Boden kein Spawn");
            h.succeed();
        });
    }

    /** Omen (Abschnitt 3): scharf, vorgemerkt, belegt; vorgemerkt wird mit seiner Jahreszeit scharf. */
    @GameTest(template = "leer", batch = "omen", timeoutTicks = 100)
    public static void omen(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel ow = s.overworld();
        CataclysmData d = reset(s);
        int len = SeasonBridge.seasonLength(ow);
        int start = seasonStart(ow);
        SeasonBridge.setDay(ow, start);
        int season = SeasonBridge.seasonOf(start, len);
        EventType passend = EventType.forSeason(season), naechste = EventType.forSeason((season + 1) % 4);

        check(h, CataclysmManager.useOmen(s, naechste) == CataclysmManager.OmenResult.VORGEMERKT && d.omen == naechste, "Fremde Jahreszeit: vormerken");
        check(h, CataclysmManager.useOmen(s, passend) == CataclysmManager.OmenResult.BELEGT, "Vorgemerkt: belegt");
        SeasonBridge.setDay(ow, start + len);
        CataclysmManager.step(s, true);
        check(h, d.phase == Phase.ARMED && d.forcedType == naechste && d.omen == null, "Vorgemerktes Omen muss mit seiner Jahreszeit scharf werden");

        reset(s);
        SeasonBridge.setDay(ow, start);
        check(h, CataclysmManager.useOmen(s, passend) == CataclysmManager.OmenResult.SCHARF && d.phase == Phase.ARMED, "Passende Jahreszeit: sofort scharf");
        check(h, CataclysmManager.useOmen(s, EventType.EWIGE_NACHT) == CataclysmManager.OmenResult.BELEGT, "Scharfes Omen: belegt");

        // Item: Bei "belegt" bleibt das Omen erhalten, sonst wird es verbraucht.
        ServerPlayer p = mock(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.OMEN.get(EventType.EWIGE_NACHT).get(), 2));
        p.getMainHandItem().use(ow, p, InteractionHand.MAIN_HAND);
        check(h, p.getMainHandItem().getCount() == 2, "Belegt: Omen darf nicht verbraucht werden");
        reset(s);
        p.getMainHandItem().use(ow, p, InteractionHand.MAIN_HAND);
        check(h, p.getMainHandItem().getCount() == 1 && d.phase == Phase.ARMED && d.forcedType == EventType.EWIGE_NACHT, "Nacht-Omen: verbraucht und scharf");
        reset(s);
        h.succeed();
    }

    /** Neustart: Der Zustand wird vollstaendig gespeichert und geladen (ausser dem aktiven Slot). */
    @GameTest(template = "leer", batch = "speichern", timeoutTicks = 40)
    public static void speichern(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        CataclysmData d = new CataclysmData();
        d.phase = Phase.ACTIVE;
        d.eventType = EventType.STURMFRONT;
        d.runtime = 12345;
        d.holdDay = 287;
        d.weatherTaken = true;
        d.pulseStorm = true;
        d.pulseLeft = 777;
        d.riss = new BlockPos(100, Integer.MIN_VALUE, -50);
        d.slotCounter = 7;
        d.activeSlot = 7;
        d.omen = EventType.WUCHERUNG;
        d.hintNoise = 4.5f;
        d.returns.put(java.util.UUID.randomUUID(), new CataclysmData.ReturnPos(Level.NETHER, 1, 2, 3, 90f));
        UUID fern = UUID.randomUUID();
        d.offeneBeute.put(fern, new java.util.EnumMap<>(java.util.Map.of(EventType.WUCHERUNG, 2)));
        CompoundTag t = d.save(new CompoundTag(), s.registryAccess());
        CataclysmData l = CataclysmData.load(t, s.registryAccess());
        check(h, l.phase == Phase.ACTIVE && l.eventType == EventType.STURMFRONT && l.runtime == 12345, "Zustand");
        check(h, l.holdDay == 287 && l.weatherTaken && l.pulseStorm && l.pulseLeft == 777, "Kalender und Wetter");
        check(h, l.riss != null && l.riss.getX() == 100 && l.riss.getY() == Integer.MIN_VALUE, "Riss");
        check(h, l.slotCounter == 7 && l.activeSlot == -1, "Slotzaehler bleibt, aktiver Slot ist nach Neustart tot");
        check(h, l.omen == EventType.WUCHERUNG && l.hintNoise == 4.5f && l.returns.size() == 1, "Omen, Rauschen, Rueckkehr");
        check(h, l.offeneBeute.equals(d.offeneBeute), "Offene Beute, ist " + l.offeneBeute);
        h.succeed();
    }

    /** Wetterhoheit: Soll setzen, nach Fremdaenderung wiederherstellen, am Ende zurueckgeben. */
    @GameTest(template = "leer", batch = "wetter", timeoutTicks = 100)
    public static void wetter(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel ow = s.overworld();
        CataclysmData d = reset(s);
        long tag = Math.floorDiv(ow.getDayTime(), 24000L) * 24000L;
        ow.setDayTime(tag + 18000);
        d.eventType = EventType.STURMFRONT;
        CataclysmManager.activate(s, d);
        check(h, d.pulseStorm && WeatherControl.thunderFlag(ow) && WeatherControl.rainFlag(ow), "Sturmfront nachts: Gewitter");
        check(h, d.weatherTaken, "Wetter muss als uebernommen gelten");
        // Schlafen / Ecliptic / Befehl macht klar: Der Abgleich muss es wiederherstellen.
        ow.setWeatherParameters(6000, 0, false, false);
        int n = KataklysmenConfig.WETTER_ABGLEICH_TICKS.get() / 20 + 1;
        for (int i = 0; i < n; i++) CataclysmManager.step(s, false);
        check(h, WeatherControl.thunderFlag(ow), "Abgleich muss das Gewitter wiederherstellen (auch ohne Spieler)");
        CataclysmManager.fade(s, d, false);
        check(h, !WeatherControl.rainFlag(ow) && !d.weatherTaken, "Ende: Wetter an Ecliptic zurueckgegeben");

        reset(s);
        ow.setDayTime(tag + 18000);
        ow.setWeatherParameters(0, 6000, true, true);
        d.eventType = EventType.ASCHESOMMER;
        CataclysmManager.activate(s, d);
        check(h, !WeatherControl.rainFlag(ow), "Aschesommer: kein Wetter");
        reset(s);
        h.succeed();
    }

    /** Pulsplan: Nachtsturm, hoechstens ein Tagessturm, immer genug Ruhe am Stueck. */
    @GameTest(template = "leer", batch = "puls", timeoutTicks = 40)
    public static void puls(GameTestHelper h) {
        CataclysmData d = new CataclysmData();
        RandomSource r = RandomSource.create(42);
        int ruhe = (int) (KataklysmenConfig.PULS_TAG_RUHE_MIN_MIN.get() * 1200);
        int nightEnd = KataklysmenConfig.PULS_NACHT_ENDE.get(), nightStart = KataklysmenConfig.PULS_NACHT_START.get();
        int window = Math.floorMod(nightStart - nightEnd, 24000);
        int dayStorms = 0;
        for (int day = 0; day < 300; day++) {
            long base = day * 24000L + nightEnd;
            int storms = 0, run = 0, bestQuiet = 0;
            boolean prev = false;
            for (int o = 0; o < window; o += 50) {
                PulsePlan.update(d, base + o, r);
                if (d.pulseStorm && !prev) storms++;
                run = d.pulseStorm ? 0 : run + 50;
                bestQuiet = Math.max(bestQuiet, run);
                prev = d.pulseStorm;
            }
            PulsePlan.update(d, base + window + 100, r);
            check(h, d.pulseStorm && d.pulseNight, "Nachts muss der Hauptsturm laufen");
            check(h, storms <= 1, "Hoechstens ein Tagessturm (Tag " + day + ")");
            check(h, bestQuiet >= ruhe - 50, "Zu wenig Ruhe am Stueck (Tag " + day + "): " + bestQuiet);
            dayStorms += storms;
        }
        check(h, dayStorms > 0, "Bei Chance > 0 muss es Tagesstuerme geben");
        h.succeed();
    }

    /** Skalierung (16.2) und Aufgaben-Fenster (16.3). */
    @GameTest(template = "leer", batch = "skalierung", timeoutTicks = 40)
    public static void skalierung(GameTestHelper h) {
        check(h, Math.abs(Skalierung.lebenFaktor(1) - 1.0) < 1e-9, "Leben N=1");
        check(h, Math.abs(Skalierung.lebenFaktor(5) - 4.0) < 1e-9, "Leben N=5: 1 + 0.75*4");
        check(h, Math.abs(Skalierung.lebenFaktor(7) - 5.0) < 1e-9, "Leben N=7: 4 + 0.5*2");
        check(h, Math.abs(Skalierung.schadenFaktor(4) - 1.3) < 1e-9, "Schaden N=4");
        check(h, Math.abs(Skalierung.schadenFaktor(20) - 2.0) < 1e-9, "Schaden gedeckelt");
        check(h, Skalierung.hoechsteStufe(1) == 1 && Skalierung.hoechsteStufe(4) == 4 && Skalierung.hoechsteStufe(7) == 5, "Stufen");
        check(h, Skalierung.maxZiele(8) == 5 && Skalierung.maxZiele(2) == 2, "Ziele");

        ServerLevel lvl = h.getLevel();
        BossFight f = new BossFight(1, EventType.STURMFRONT, BlockPos.ZERO);
        int[] ok = {0}, fail = {0};
        List<AufgabeFenster> fs = f.koopAngriff(lvl, 3, List.of(Aufgabe.FERNKAMPF, Aufgabe.DEBUFFEN, Aufgabe.NAHKAMPF), 1,
                w -> ok[0]++, w -> fail[0]++);
        check(h, fs.get(1).start - fs.get(0).start == KataklysmenConfig.aufgabeVersatzTicks(3), "Gestaffelt mit Versatz");
        ServerPlayer p = mock(h);
        check(h, !f.beitrag(Aufgabe.FERNKAMPF, p) || fs.get(0).start == 0, "Vor dem Fenster zaehlt nichts");
        f.tick(lvl);
        f.beitrag(Aufgabe.FERNKAMPF, p);
        for (int i = 0; i < 400; i++) f.tick(lvl);
        check(h, ok[0] == 1 && fail[0] == 2, "Ein Erfolg (Fernkampf), zwei Misserfolge, war " + ok[0] + "/" + fail[0]);
        h.succeed();
    }

    /**
     * Beispiel aus 16.1 (Abnahme Abschnitt 13): Spieler 1 drin, 2 und 3 kommen, 1 stirbt, 4 kommt. N = 4, Stufe 4,
     * die Koop-Ziele liegen nur auf den 3 Lebenden. Zurueckkehrende und Zuschauer zaehlen nicht.
     */
    @GameTest(template = "leer", batch = "teilnehmer", timeoutTicks = 40)
    public static void teilnehmer(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        alteMocksWeg(s);
        ServerLevel l = h.getLevel();
        BossFight f = new BossFight(93, EventType.EWIGE_NACHT, h.absolutePos(new BlockPos(2, 1, 2)));
        ServerPlayer p1 = mock(h), p2 = mock(h), p3 = mock(h), p4 = mock(h), zu = mock(h);
        zu.setGameMode(GameType.SPECTATOR);
        f.betritt(p1);
        check(h, f.n() == 1 && f.hoechsteStufe() == 1, "Solo: N = 1, nur Basisangriffe");
        f.betritt(p2);
        f.betritt(p3);
        check(h, f.n() == 3, "Spieler 2 und 3 kommen: N = 3, ist " + f.n());
        p1.hurt(p1.damageSources().genericKill(), Float.MAX_VALUE);
        check(h, !p1.isAlive(), "Spieler 1 muss tot sein");
        check(h, f.n() == 3, "Tod senkt N nicht");
        f.betritt(p4);
        f.betritt(p2);
        f.betritt(zu);
        check(h, f.n() == 4, "Spieler 4 kommt, 2 kehrt zurueck, Zuschauer zaehlt nicht: N = 4, ist " + f.n());
        check(h, f.hoechsteStufe() == 4, "Koop-Angriffe bis Stufe 4, ist " + f.hoechsteStufe());
        check(h, Arena.spielerImSlot(l, f).size() == 3, "Nur 3 leben im Slot, sind " + Arena.spielerImSlot(l, f).size());
        // Stufe 4 bleibt mit 3 Lebenden: Ziele nur auf Lebende, rotierend
        for (int i = 0; i < 10; i++) {
            for (AufgabeFenster w : f.koopAngriff(l, 4, List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF), 1, null, null)) {
                if (!w.aufgabe.hasTarget()) continue;
                check(h, w.ziel != null && !w.ziel.equals(p1.getUUID()) && !w.ziel.equals(zu.getUUID()),
                        "Ziel " + w.aufgabe + " muss ein lebender Teilnehmer sein, ist " + w.ziel);
            }
        }
        alteMocksWeg(s);
        h.succeed();
    }

    /**
     * Abnahme Abschnitt 13: Nahkampf und Fernkampf ueberschneiden sich nicht. Direkter Treffer bis nahkampfMaxAbstand
     * = Nahkampf, ab fernkampfMinAbstand = Fernkampf (Pfeile und Zauber gleich), dazwischen und Pfeile aus der Naehe
     * zaehlen nichts. Ohne Boss-Klasse zaehlt jeder passende Treffer, so bleibt nur die Abstandsregel.
     */
    @GameTest(template = "leer", batch = "abstand", timeoutTicks = 40)
    public static void abstand(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        alteMocksWeg(s);
        ServerLevel l = h.getLevel();
        double nah = KataklysmenConfig.NAHKAMPF_MAX_ABSTAND.get(), fern = KataklysmenConfig.FERNKAMPF_MIN_ABSTAND.get();
        check(h, nah < fern, "nahkampfMaxAbstand (" + nah + ") muss kleiner als fernkampfMinAbstand (" + fern + ") sein");
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        BossFight f = new BossFight(92, EventType.STURMFRONT, o);
        Arena.testKampf = f;
        try {
            net.minecraft.world.entity.monster.Husk ziel = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(2, 1, 2));
            ziel.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            ziel.setHealth(1000);
            f.registriereTeil(ziel);
            ServerPlayer p = mock(h);
            f.betritt(p);
            AufgabeFenster wn = f.oeffne(l, Aufgabe.NAHKAMPF, 1, 0, 99, null, null);
            AufgabeFenster wf = f.oeffne(l, Aufgabe.FERNKAMPF, 1, 0, 99, null, null);
            // {Abstand zur Hitbox, Pfeil?, erwartet Nahkampf, erwartet Fernkampf}
            double mitte = (nah + fern) / 2;
            Object[][] faelle = {
                    {nah - 1, false, 1, 0}, {nah - 1, true, 0, 0}, {mitte, false, 0, 0}, {mitte, true, 0, 0},
                    {fern + 2, true, 0, 1}, {fern + 2, false, 0, 1}};
            for (Object[] fall : faelle) {
                double d = (double) fall[0];
                boolean pfeil = (boolean) fall[1];
                int nVor = wn.fortschritt, fVor = wf.fortschritt;
                p.teleportTo(l, ziel.getX() + ziel.getBbWidth() / 2 + d, ziel.getY(), ziel.getZ(), 90f, 0f);
                ziel.invulnerableTime = 0;
                if (pfeil) {
                    net.minecraft.world.entity.projectile.Arrow a = new net.minecraft.world.entity.projectile.Arrow(l, p, new ItemStack(Items.ARROW), null);
                    ziel.hurt(ziel.damageSources().arrow(a, p), 1f);
                } else {
                    ziel.hurt(ziel.damageSources().playerAttack(p), 1f);
                }
                String fallText = (pfeil ? "Pfeil" : "Direkt") + " aus " + d;
                check(h, wn.fortschritt - nVor == (int) fall[2], fallText + ": Nahkampf " + (wn.fortschritt - nVor) + ", erwartet " + fall[2]);
                check(h, wf.fortschritt - fVor == (int) fall[3], fallText + ": Fernkampf " + (wf.fortschritt - fVor) + ", erwartet " + fall[3]);
            }
            ziel.discard();
            h.succeed();
        } finally {
            Arena.testKampf = null;
            alteMocksWeg(s);
        }
    }

    /**
     * Beschaffung der Omen (Abschnitt 3): Der Loot Modifier ist registriert und greift beim echten Fuellen einer
     * Truhe aus der Liste, nicht bei anderen Tabellen. Apotheosis-Bosse droppen ein Omen, wenn ein Spieler sie toetet.
     */
    @GameTest(template = "leer", batch = "omen_beute", timeoutTicks = 40)
    public static void omen_beute(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        alteMocksWeg(s);
        ServerLevel l = h.getLevel();
        double truheAlt = KataklysmenConfig.OMEN_TRUHEN_CHANCE.get(), bossAlt = KataklysmenConfig.OMEN_BOSS_CHANCE.get();
        try {
            KataklysmenConfig.OMEN_TRUHEN_CHANCE.set(1.0);
            KataklysmenConfig.OMEN_BOSS_CHANCE.set(1.0);
            check(h, OmenBeute.istOmenTruhe(net.minecraft.resources.ResourceLocation.parse("minecraft:chests/end_city_treasure")), "End-City-Schatz steht in der Truhenliste");
            check(h, omenIn(fuellen(h, "chests/end_city_treasure")) == 1, "Schatz-Truhe mit Chance 1: genau ein Omen");
            check(h, omenIn(fuellen(h, "chests/simple_dungeon")) == 0, "Andere Truhe: kein Omen");
            KataklysmenConfig.OMEN_TRUHEN_CHANCE.set(0.0);
            check(h, omenIn(fuellen(h, "chests/end_city_treasure")) == 0, "Chance 0: kein Omen");

            ServerPlayer p = mock(h);
            check(h, bossDrops(h, p, true, true) == 1, "Apotheosis-Boss, von einem Spieler getoetet: ein Omen");
            check(h, bossDrops(h, p, false, true) == 0, "Normales Mob: kein Omen");
            check(h, bossDrops(h, p, true, false) == 0, "Boss ohne Spieler als Toeter: kein Omen");
            h.succeed();
        } finally {
            KataklysmenConfig.OMEN_TRUHEN_CHANCE.set(truheAlt);
            KataklysmenConfig.OMEN_BOSS_CHANCE.set(bossAlt);
            alteMocksWeg(s);
        }
    }

    private static List<ItemStack> fuellen(GameTestHelper h, String tabelle) {
        ServerLevel l = h.getLevel();
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.withDefaultNamespace(tabelle));
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(l)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 1, 1))))
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        return l.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params);
    }

    private static int omenIn(List<ItemStack> beute) {
        int n = 0;
        for (ItemStack st : beute) if (st.getItem() instanceof de.fantasyserver.kataklysmen.item.OmenItem) n += st.getCount();
        return n;
    }

    private static int bossDrops(GameTestHelper h, ServerPlayer p, boolean apotheosis, boolean spieler) {
        ServerLevel l = h.getLevel();
        net.minecraft.world.entity.monster.Husk z = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(1, 1, 1));
        if (apotheosis) z.getPersistentData().putBoolean(OmenBeute.APOTHEOSIS_BOSS, true);
        z.hurt(spieler ? z.damageSources().playerAttack(p) : z.damageSources().genericKill(), Float.MAX_VALUE);
        if (spieler && z.isAlive()) z.kill();
        int n = 0;
        for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(z.blockPosition()).inflate(3))) {
            if (e.getItem().getItem() instanceof de.fantasyserver.kataklysmen.item.OmenItem) n += e.getItem().getCount();
            e.discard();
        }
        return n;
    }

    /**
     * Ablauf eines Bosskampfs: Auftritt und Phasenwechsel sind unangreifbar und brechen Aufgaben neutral ab, jeder
     * Angreifer hat seine eigene Trefferpause, ein Treffer ist gedeckelt, keine Phase wird uebersprungen. Der besiegte
     * Boss zerfaellt, danach nimmt niemand mehr Schaden, und der Bericht steht.
     */
    @GameTest(template = "leer", batch = "bossablauf", timeoutTicks = 300)
    public static void bossablauf(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        reset(s);
        alteMocksWeg(s);
        ServerLevel l = h.getLevel();
        double auftritt = KataklysmenConfig.AUFTRITT_SEK.get(), sterben = KataklysmenConfig.STERBEN_SEK.get();
        int pause = KataklysmenConfig.PHASEN_PAUSE_SEKUNDEN.get();
        KataklysmenConfig.AUFTRITT_SEK.set(1.0);
        KataklysmenConfig.STERBEN_SEK.set(1.0);
        KataklysmenConfig.PHASEN_PAUSE_SEKUNDEN.set(1);
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        var a = de.fantasyserver.kataklysmen.sturm.SturmaugeArena.klein(6);
        a.planen(o);
        BossFight f = new BossFight(88, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        h.onEachTick(() -> f.tick(l));
        ServerPlayer p = mock(h), q = mock(h);
        f.betritt(p);
        f.betritt(q);
        f.gong(l);
        var b = (de.fantasyserver.kataklysmen.sturm.SturmaugeEntity) f.bossEntity(l);
        b.angriffeAus = true;
        b.ortsfest = true;
        b.teleportTo(o.getX() + 0.5, o.getY() + 3, o.getZ() + 0.5);
        var pa = l.damageSources().playerAttack(p);
        var qa = l.damageSources().playerAttack(q);
        float voll = b.getMaxHealth(), hoechstens = (float) (voll * KataklysmenConfig.TREFFER_MAX_ANTEIL.get());
        float ab2 = (float) (voll * KataklysmenConfig.STURMAUGE_PHASE2_AB.get());
        h.runAfterDelay(10, () -> {
            check(h, b.ablauf() == AufgabenBoss.Ablauf.AUFTRITT && !b.hurt(pa, 50f) && b.getHealth() == voll, "Auftritt: unangreifbar, " + b.ablauf() + " " + b.getHealth());
        });
        h.runAfterDelay(24, () -> {
            check(h, b.ablauf() == AufgabenBoss.Ablauf.KAMPF && f.bericht() != null, "Nach dem Auftritt: Kampf, ist " + b.ablauf());
            Testhilfe.ohneRuestung(b);
            float je = (float) (10 / b.lebenFaktor());
            b.hurt(pa, 10f);
            b.hurt(qa, 10f);
            check(h, Math.abs(voll - b.getHealth() - 2 * je) < 0.05f, "Zwei Spieler zugleich: beide Treffer zaehlen, " + (voll - b.getHealth()) + " statt " + 2 * je);
            b.hurt(pa, 10f);
            check(h, Math.abs(voll - b.getHealth() - 2 * je) < 0.05f, "Derselbe Spieler sofort noch einmal: Trefferpause");
            float vor = b.getHealth();
            b.invulnerableTime = 0;
            b.hurt(pa, 100000f);
            check(h, Math.abs(vor - b.getHealth() - hoechstens) < 0.05f, "Ein Treffer nimmt hoechstens " + hoechstens + ", war " + (vor - b.getHealth()));
        });
        AufgabeFenster[] w = new AufgabeFenster[1];
        h.runAfterDelay(26, () -> w[0] = b.starteEinzeln(Aufgabe.FERNKAMPF));
        h.runAfterDelay(40, () -> {
            check(h, b.hat(AufgabenBoss.LEUCHTET) && !w[0].beendet(), "Aufgabe laeuft");
            p.setHealth(20f);
            q.setHealth(20f);
            b.setHealth(ab2 + 1f);
            b.invulnerableTime = 0;
            b.hurt(pa, 100000f);
            check(h, Math.abs(b.getHealth() - ab2) < 0.02f, "Ein Treffer endet an der Schwelle zur Phase 2: " + ab2 + ", ist " + b.getHealth());
        });
        h.runAfterDelay(43, () -> {
            check(h, b.phase() == 2 && b.ablauf() == AufgabenBoss.Ablauf.WECHSEL, "Phasenwechsel laeuft, Phase " + b.phase() + ", " + b.ablauf());
            check(h, w[0].beendet() && !w[0].erfuellt() && !b.hat(AufgabenBoss.LEUCHTET), "Aufgabe neutral abgebrochen und aufgeraeumt");
            check(h, p.getHealth() == 20f && q.getHealth() == 20f, "Abbruch ist kein Misserfolg: kein Schaden");
            check(h, !b.hurt(pa, 50f), "Phasenwechsel: unangreifbar");
            // Ein anderer Mod setzt das Leben direkt: Phase 3 kommt trotzdem als eigener Wechsel
            b.setHealth(voll * 0.05f);
        });
        h.runAfterDelay(50, () -> check(h, b.phase() == 2, "Phase 2 darf nicht uebersprungen werden, ist " + b.phase()));
        h.runAfterDelay(66, () -> check(h, b.phase() == 3 && b.ablauf() == AufgabenBoss.Ablauf.WECHSEL, "Dann Phase 3 mit eigenem Wechsel, " + b.phase() + " " + b.ablauf()));
        h.runAfterDelay(90, () -> {
            check(h, b.ablauf() == AufgabenBoss.Ablauf.KAMPF, "Danach wieder Kampf, ist " + b.ablauf());
            b.setHealth(1f);
            b.invulnerableTime = 0;
            b.hurt(pa, 100000f);
            check(h, f.istBesiegt() && b.ablauf() == AufgabenBoss.Ablauf.STERBEN && !b.isRemoved(), "Sieg sofort, der Boss zerfaellt noch, " + b.ablauf());
            p.invulnerableTime = 0;
            p.hurt(l.damageSources().lava(), 10f);
            check(h, p.getHealth() == 20f, "Nach dem Sieg kein Schaden mehr, Leben " + p.getHealth());
            f.betritt(mock(h));
            check(h, f.n() == 2, "Wer nach dem Sieg kommt, ist kein Teilnehmer");
            String t = de.fantasyserver.kataklysmen.boss.KampfBericht.letzter();
            check(h, t != null && t.contains("SIEG") && t.contains(p.getGameProfile().getName()) && t.contains("fernkampf 0/0/1"), "Bericht: " + t);
        });
        h.runAfterDelay(105, () -> check(h, !b.isRemoved(), "Der Boss zerfaellt noch"));
        h.runAfterDelay(114, () -> {
            check(h, b.isRemoved(), "Danach ist er weg");
            KataklysmenConfig.AUFTRITT_SEK.set(auftritt);
            KataklysmenConfig.STERBEN_SEK.set(sterben);
            KataklysmenConfig.PHASEN_PAUSE_SEKUNDEN.set(pause);
            f.beenden(l);
            Arena.testKampf = null;
            alteMocksWeg(s);
            h.succeed();
        });
    }

    /** Starke Ausruestung: Mindestdauer, Prozentschaden, Stehenbleiben, Mindesttreffer und Wunde. */
    @GameTest(template = "leer", batch = "kraftregeln", timeoutTicks = 400)
    public static void kraftregeln(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        MinecraftServer s = l.getServer();
        reset(s);
        alteMocksWeg(s);
        double auftritt = KataklysmenConfig.AUFTRITT_SEK.get();
        KataklysmenConfig.AUFTRITT_SEK.set(1.0);
        KataklysmenConfig.STUFE_WUNDE.set(java.util.List.of(0.2));
        KataklysmenConfig.STUFE_MINDEST_TREFFER.set(java.util.List.of(0.1));
        KataklysmenConfig.SCHAERFE_SCHADEN.set(java.util.List.of(0.0));
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        var a = de.fantasyserver.kataklysmen.sturm.SturmaugeArena.klein(6);
        a.planen(o);
        BossFight f = new BossFight(89, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        // Beide halten still, nur q wechselt alle zwei Sekunden den Platz
        ServerPlayer p = mock(h), q = mock(h);
        Vec3 ort = Vec3.atBottomCenterOf(o.offset(-3, 0, 0));
        int[] t = {0};
        h.onEachTick(() -> {
            p.teleportTo(l, ort.x, ort.y, ort.z, 0, 0);
            if (t[0]++ % 40 == 0) q.teleportTo(l, ort.x + (t[0] / 40 % 2 == 0 ? 6 : 3), ort.y, ort.z, 0, 0);
            f.tick(l);
        });
        f.betritt(p);
        f.betritt(q);
        f.gong(l);
        var b = (de.fantasyserver.kataklysmen.sturm.SturmaugeEntity) f.bossEntity(l);
        b.angriffeAus = true;
        b.ortsfest = true;
        b.teleportTo(o.getX() + 0.5, o.getY() + 4, o.getZ() + 0.5);
        float voll = b.getMaxHealth();
        h.runAfterDelay(30, () -> {
            check(h, b.ablauf() == AufgabenBoss.Ablauf.KAMPF, "Kampf laeuft, ist " + b.ablauf());
            Testhilfe.ohneRuestung(b);
            // Wie "Executing" aus Apotheosis: Leben auf 0 und die(), ohne Treffer
            b.setHealth(0f);
            b.die(l.damageSources().playerAttack(p));
            check(h, b.getHealth() == voll && !b.isDeadOrDying() && !f.istBesiegt(), "Eine Hinrichtung toetet den Boss nicht, Leben " + b.getHealth());
            // Beliebig starke Treffer: Der Vorrat (4 %) ist nach zweien leer
            for (int i = 0; i < 10; i++) {
                b.invulnerableTime = 0;
                b.hurt(l.damageSources().playerAttack(i % 2 == 0 ? p : q), 1e6f);
            }
            check(h, Math.abs((voll - b.getHealth()) / voll - 0.04) < 0.003, "Zehn Riesentreffer nehmen zusammen 4 %, waren " + (voll - b.getHealth()) / voll);
            // Mindesttreffer: 10 Prozent, auch wenn der Schaden fuer so viel Leben eine Kleinigkeit ist
            q.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            q.setHealth(1000f);
            q.invulnerableTime = 0;
            b.treffe(q, b.schaden());
            check(h, Math.abs(q.getHealth() - 900f) < 1f, "Ein Treffer nimmt wenigstens 10 %, Leben " + q.getHealth());
            p.setHealth(20f);
            b.stehenTesten = true;
        });
        // Wunde: Lebensraub heilt jeden Tick voll und legt Schutzherzen an, durch kommen 20 % je Sekunde und keine Schutzherzen
        for (int i = 32; i <= 51; i++) h.runAfterDelay(i, () -> {
            q.heal(1000f);
            q.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(500);
            q.setAbsorptionAmount(q.getAbsorptionAmount() + 500);
        });
        h.runAfterDelay(53, () -> {
            float mehr = q.getHealth() - 900;
            check(h, mehr > 60 && mehr <= 100, "Wunde: ein Teil der Heilung kommt an, waren " + mehr);
            // Der letzte Stoss kam nach dem letzten Tick des Bosses; schon der naechste Treffer darf ihn nicht mehr finden
            b.schutzHalten(q);
            check(h, q.getAbsorptionAmount() == 0, "Wunde: keine neuen Schutzherzen, waren " + q.getAbsorptionAmount());
            q.setAbsorptionAmount(0);
        });
        h.runAfterDelay(130, () -> {
            q.heal(1000f);
            check(h, q.getHealth() == 1000f, "Nach vier Sekunden heilt die Wunde wieder normal, Leben " + q.getHealth());
            // Schutzherzen bleiben laenger weg als die Wunde: Neue fangen den naechsten Treffer nicht ab
            q.setAbsorptionAmount(400f);
            q.invulnerableTime = 0;
            b.treffe(q, b.schaden());
            check(h, q.getHealth() < 1000f && q.getAbsorptionAmount() == 0, "Nach einem Treffer wachsen Schutzherzen lange nicht nach, waren " + q.getAbsorptionAmount() + ", Leben " + q.getHealth());
            q.setAbsorptionAmount(0);
        });
        h.runAfterDelay(31, () -> {
            float vor = b.getHealth();
            int[] n = {0};
            // Eine Sekunde lang jeden Tick: hoechstens das Leben durch die Mindestdauer
            for (int i = 1; i <= 20; i++) h.runAfterDelay(i, () -> {
                b.invulnerableTime = 0;
                b.hurt(l.damageSources().playerAttack(n[0]++ % 2 == 0 ? p : q), 1e6f);
            });
            h.runAfterDelay(21, () -> {
                double je = (vor - b.getHealth()) / voll, soll = 1 / KataklysmenConfig.STUFE_KAMPF_MINDEST_SEK.get().getFirst().doubleValue();
                check(h, je > soll * 0.7 && je < soll * 1.3, "Je Sekunde hoechstens " + soll + " des Lebens, war " + je);
            });
        });
        h.runAfterDelay(200, () -> {
            check(h, p.getHealth() < 20f || p.isDeadOrDying(), "Wer stehen bleibt, wird getroffen, Leben " + p.getHealth());
            check(h, q.getHealth() == 1000f, "Wer laeuft, nicht, Leben " + q.getHealth());
            KataklysmenConfig.AUFTRITT_SEK.set(auftritt);
            KataklysmenConfig.STUFE_WUNDE.set(java.util.List.copyOf(KataklysmenConfig.STUFE_WUNDE.getDefault()));
            KataklysmenConfig.STUFE_MINDEST_TREFFER.set(java.util.List.copyOf(KataklysmenConfig.STUFE_MINDEST_TREFFER.getDefault()));
            KataklysmenConfig.SCHAERFE_SCHADEN.set(java.util.List.copyOf(KataklysmenConfig.SCHAERFE_SCHADEN.getDefault()));
            f.beenden(l);
            b.discard();
            Arena.testKampf = null;
            alteMocksWeg(s);
            h.succeed();
        });
    }

    /** Arena: Slots, Teilnehmerzahl N, Rueckkehr, Kampf ohne Sieg, Tod mit Inventarsicherung. */
    @GameTest(template = "leer", batch = "arena", timeoutTicks = 100, required = false)
    public static void arena(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        // Der Vanilla-GameTest-Server baut seine Welt ohne Datapack-Dimensionen: dann im echten Server testen.
        if (s.getLevel(Arena.DIMENSION) == null) h.fail("GameTest-Server laedt keine Datapack-Dimensionen, Arena im Dev-Server testen");
        CataclysmData d = reset(s);
        d.eventType = EventType.EWIGE_NACHT;
        CataclysmManager.activate(s, d);
        ServerPlayer p1 = mock(h), p2 = mock(h);
        p1.setGameMode(GameType.SURVIVAL);
        p2.setGameMode(GameType.SURVIVAL);
        int slots = d.slotCounter;
        Arena.enter(p1);
        check(h, p1.level().dimension() == Arena.DIMENSION, "Spieler 1 muss in der Arena sein");
        check(h, d.activeSlot == slots + 1 && d.returns.containsKey(p1.getUUID()), "Neuer Slot und Rueckkehrposition");
        ServerLevel arena = s.getLevel(Arena.DIMENSION);
        check(h, arena != null && !arena.getBlockState(p1.blockPosition().below()).isAir(), "Arena (Platzhalter) muss gebaut sein");
        Arena.enter(p2);
        Arena.enter(p1);
        BossFight f = Arena.kampf();
        check(h, f != null && f.n() == 2, "N muss 2 sein (keine Doppelzaehlung)");

        // Tod in der Arena: nichts faellt, alles kommt zurueck.
        // Nach dem Dimensionswechsel ist ein Spieler unverwundbar, bis sein Client den Wechsel bestaetigt;
        // der Mock hat keinen Client, also hier bestaetigen.
        p1.hasChangedDimension();
        p2.hasChangedDimension();
        p1.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
        p1.getInventory().setItem(39, new ItemStack(Items.IRON_HELMET));
        p1.hurt(p1.damageSources().genericKill(), Float.MAX_VALUE);
        check(h, d.deathStash.containsKey(p1.getUUID()), "Inventar muss gesichert sein");
        check(h, p1.getInventory().isEmpty(), "Inventar darf nicht fallen");
        List<net.minecraft.world.entity.item.ItemEntity> drops = arena.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p1.blockPosition()).inflate(8));
        check(h, drops.isEmpty(), "Keine Items am Boden");
        ArenaEvents.restore(p1);
        check(h, p1.getInventory().getItem(0).is(Items.DIAMOND_SWORD) && p1.getInventory().getItem(39).is(Items.IRON_HELMET), "Gegenstaende zurueck am selben Platz");
        check(h, f.n() == 2, "Tod senkt N nicht");

        // Ende: alle zurueck
        p1.setHealth(20f);
        CataclysmManager.fade(s, d, false);
        check(h, p2.level().dimension() == Level.OVERWORLD, "Nach dem Ende muss Spieler 2 zurueck sein");
        check(h, d.activeSlot < 0 && Arena.kampf() == null, "Slot tot");

        // Kampf ohne Sieg: alle draussen -> Slot verworfen, Riss bleibt
        reset(s);
        d.eventType = EventType.EWIGE_NACHT;
        CataclysmManager.activate(s, d);
        Arena.enter(p2);
        int slot = d.activeSlot;
        Arena.returnPlayer(p2, d);
        CataclysmManager.step(s, true);
        check(h, d.activeSlot < 0 && Arena.kampf() == null, "Kampf ohne Sieg muss den Slot verwerfen");
        check(h, d.phase == Phase.ACTIVE, "Event laeuft weiter");
        Arena.enter(p2);
        check(h, d.activeSlot == slot + 1 && Arena.kampf().n() == 1, "Neuer Versuch: neuer Slot, N beginnt neu");
        reset(s);
        h.succeed();
    }

    /** Riss: Position um einen Spieler, Entity beim Laden des Chunks, nicht gespeichert. */
    @GameTest(template = "leer", batch = "riss", timeoutTicks = 200)
    public static void riss(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        CataclysmData d = reset(s);
        alteMocksWeg(s);
        ServerPlayer p = mock(h);
        int alt = KataklysmenConfig.RISS_ABSTAND_MAX.get();
        KataklysmenConfig.RISS_ABSTAND_MAX.set(16);
        d.eventType = EventType.EWIGE_NACHT;
        CataclysmManager.activate(s, d);
        KataklysmenConfig.RISS_ABSTAND_MAX.set(alt);
        check(h, d.riss != null, "Riss muss gewuerfelt sein (Spieler online)");
        check(h, Math.abs(d.riss.getX() - p.getBlockX()) <= 17 && Math.abs(d.riss.getZ() - p.getBlockZ()) <= 17, "Riss in Reichweite");
        // Chunk am Riss laden wie ein Spieler in der Naehe
        s.overworld().getChunk(d.riss.getX() >> 4, d.riss.getZ() >> 4);
        h.runAfterDelay(40, () -> {
            CataclysmManager.step(s, true);
            List<RissEntity> e = s.overworld().getEntitiesOfClass(RissEntity.class, new AABB(p.blockPosition()).inflate(40, 400, 40));
            check(h, e.size() == 1, "Genau ein Riss-Eingang, gefunden " + e.size());
            check(h, d.riss.getY() != Integer.MIN_VALUE, "Hoehe beim Laden bestimmt");
            check(h, !e.get(0).getType().canSerialize(), "Riss wird nicht gespeichert");
            CataclysmManager.step(s, true);
            check(h, s.overworld().getEntitiesOfClass(RissEntity.class, new AABB(p.blockPosition()).inflate(40, 400, 40)).size() == 1, "Kein zweiter Riss");
            CataclysmManager.fade(s, d, false);
            check(h, !e.get(0).isAlive(), "Ende: Riss weg");
            reset(s);
            h.succeed();
        });
    }

    /** Debuffs: Anstieg im Event, Abbau danach, Deckel, kein Tod durch den Debuff allein. */
    @GameTest(template = "leer", batch = "debuff", timeoutTicks = 100)
    public static void debuff(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        CataclysmData d = reset(s);
        ServerPlayer p = mock(h);
        p.setGameMode(GameType.SURVIVAL);
        d.eventType = EventType.EWIGER_WINTER;
        CataclysmManager.activate(s, d);
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(p);
        float v = Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG);
        float soll = KataklysmenConfig.DEBUFF_ANSTIEG.get().floatValue();
        check(h, Math.abs(v - soll) < 0.02f, "Nach einer Minute muss die Unterkuehlung um debuffAnstieg steigen, ist " + v);
        check(h, Debuffs.get(p).get(DebuffType.HITZSCHLAG) == 0f, "Andere Debuffs bleiben 0");
        Debuffs.add(p, DebuffType.UNTERKUEHLUNG, 99f);
        check(h, Debuffs.stage(p, DebuffType.UNTERKUEHLUNG) == KataklysmenConfig.DEBUFF_MAX_STUFE.get(), "Deckel bei debuffMaxStufe");
        CataclysmManager.fade(s, d, false);
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(p);
        float nach = Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG);
        check(h, nach < KataklysmenConfig.DEBUFF_MAX_STUFE.get() - 0.4f, "Nach dem Event muss der Debuff abbauen, ist " + nach);
        p.setHealth(5f);
        Debuffs.hurt(p, p.damageSources().magic(), 10f);
        check(h, p.isAlive() && Math.abs(p.getHealth() - KataklysmenConfig.DEBUFF_MIN_LEBEN.get()) < 0.01f, "Debuff-Schaden stoppt bei debuffMinLeben, ist " + p.getHealth());
        reset(s);
        h.succeed();
    }

    /** Alte origin_factors.json (ohne _stand): fehlende nachtsicht- und boeen-Eintraege kommen dazu, eigene Werte bleiben. */
    @GameTest(template = "leer", batch = "origin_nachtrag", timeoutTicks = 20)
    public static void origin_nachtrag(GameTestHelper h) {
        com.google.gson.JsonObject root = new com.google.gson.JsonObject();
        com.google.gson.JsonObject breeze = new com.google.gson.JsonObject();
        breeze.addProperty("boeen", 0.8);
        root.add("neoorigins:breeze", breeze);
        com.google.gson.JsonObject abyssal = new com.google.gson.JsonObject();
        abyssal.addProperty("unterkuehlung", 1.5);
        root.add("neoorigins:abyssal", abyssal);
        check(h, de.fantasyserver.kataklysmen.compat.Origins.nachtragen(root), "Alte Datei muss ergaenzt werden");
        check(h, root.getAsJsonObject("neoorigins:breeze").get("boeen").getAsDouble() == 0.8, "Eigener boeen-Wert bleibt");
        check(h, root.getAsJsonObject("neoorigins:air_mage").get("boeen").getAsDouble() == 0.5
                && root.getAsJsonObject("neoorigins:windwalker").get("boeen").getAsDouble() == 0.5, "Fehlende boeen-Eintraege kommen dazu");
        check(h, root.getAsJsonObject("neoorigins:abyssal").get("nachtsicht").getAsDouble() == 0.5
                && root.getAsJsonObject("neoorigins:abyssal").get("unterkuehlung").getAsDouble() == 1.5, "nachtsicht dazu, andere Werte bleiben");
        check(h, root.get("_stand").getAsInt() == 2 && !de.fantasyserver.kataklysmen.compat.Origins.nachtragen(root), "Danach Stand 2, kein zweites Ergaenzen");
        h.succeed();
    }

    /** Config-Paket an den Client: Werte aus der Server-Config, verlustfrei hin und zurueck. */
    @GameTest(template = "leer", batch = "config_paket", timeoutTicks = 20)
    public static void config_paket(GameTestHelper h) {
        int alt = KataklysmenConfig.SPRINT_GESPERRT_AB.get();
        try {
            KataklysmenConfig.SPRINT_GESPERRT_AB.set(5);
            var a = de.fantasyserver.kataklysmen.net.ConfigPayload.aktuell();
            check(h, a.sprintGesperrtAb() == 5 && a.boeenStaerke() == KataklysmenConfig.BOEEN_STAERKE.get().floatValue()
                    && a.nachtHelligkeit() == KataklysmenConfig.NACHT_HELLIGKEIT.get().floatValue(), "Paket traegt die Server-Werte, " + a);
            io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
            de.fantasyserver.kataklysmen.net.ConfigPayload.CODEC.encode(buf, a);
            var b = de.fantasyserver.kataklysmen.net.ConfigPayload.CODEC.decode(buf);
            check(h, a.equals(b) && buf.readableBytes() == 0, "Hin und zurueck gleich, " + b);
        } finally {
            KataklysmenConfig.SPRINT_GESPERRT_AB.set(alt);
        }
        h.succeed();
    }

    /** Event-Materialien: Mob-Drops nur im laufenden Event, nur von Spielern, keine Spawner-Mobs; Boss-Beute; Rezepte. */
    @GameTest(template = "leer", batch = "material", timeoutTicks = 40)
    public static void material(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        CataclysmData d = reset(s);
        double alt = KataklysmenConfig.MATERIAL_MOB_CHANCE.get();
        try {
            ServerPlayer p = mock(h);
            KataklysmenConfig.MATERIAL_MOB_CHANCE.set(1.0);
            check(h, materialDrops(h, p, net.minecraft.world.entity.EntityType.HUSK, true, false) == 0, "Kein Event: kein Material");
            d.eventType = EventType.STURMFRONT;
            d.phase = Phase.WARNING;
            check(h, materialDrops(h, p, net.minecraft.world.entity.EntityType.HUSK, true, false) == 0, "Vorzeichen: noch kein Material");
            d.phase = Phase.ACTIVE;
            check(h, materialDrops(h, p, net.minecraft.world.entity.EntityType.HUSK, true, false) == 1, "Sturmfront, Spieler toetet Monster: ein Sturmglas");
            check(h, materialDrops(h, p, net.minecraft.world.entity.EntityType.HUSK, false, false) == 0, "Tod ohne Spieler: kein Material");
            check(h, materialDrops(h, p, net.minecraft.world.entity.EntityType.COW, true, false) == 0, "Kein Monster: kein Material");
            check(h, materialDrops(h, p, net.minecraft.world.entity.EntityType.HUSK, true, true) == 0, "Monster aus einem Spawner: kein Material");
            KataklysmenConfig.MATERIAL_MOB_CHANCE.set(0.0);
            check(h, materialDrops(h, p, net.minecraft.world.entity.EntityType.HUSK, true, false) == 0, "Chance 0: kein Material");
            // Boss-Beute: jeder Teilnehmer bekommt bossAnzahl und Erfahrung, direkt ins Inventar
            BossFight f = new BossFight(90, EventType.EWIGER_WINTER, h.absolutePos(BlockPos.ZERO));
            UUID fern = UUID.randomUUID();
            f.teilnehmer().add(p.getUUID());
            f.teilnehmer().add(fern);
            int ep = p.totalExperience;
            de.fantasyserver.kataklysmen.item.EventMaterial.bossBeute(s, f);
            var frost = ModRegistry.MATERIAL.get(EventType.EWIGER_WINTER).get();
            int n = p.getInventory().countItem(frost);
            check(h, n == KataklysmenConfig.MATERIAL_BOSS_ANZAHL.get(), "Boss-Beute: " + KataklysmenConfig.MATERIAL_BOSS_ANZAHL.get() + " Frostkristalle erwartet, " + n);
            check(h, p.totalExperience - ep == KataklysmenConfig.BOSS_ERFAHRUNG.get(), "Erfahrung: " + (p.totalExperience - ep));
            check(h, d.offeneBeute.remove(fern).equals(java.util.Map.of(EventType.EWIGER_WINTER, 1)), "Wer offline ist, behaelt seinen Anteil");
            // Tot auf dem Todesbildschirm: erst nach dem Respawn, sonst waere die Beute mit dem alten Koerper weg
            ServerPlayer tot = mock(h);
            tot.setHealth(0f);
            f.teilnehmer().clear();
            f.teilnehmer().add(tot.getUUID());
            de.fantasyserver.kataklysmen.item.EventMaterial.bossBeute(s, f);
            check(h, tot.getInventory().countItem(frost) == 0 && d.offeneBeute.containsKey(tot.getUUID()), "Tote bekommen die Beute noch nicht");
            tot.setHealth(20f);
            de.fantasyserver.kataklysmen.item.EventMaterial.beuteAuszahlen(tot);
            check(h, tot.getInventory().countItem(frost) == n && !d.offeneBeute.containsKey(tot.getUUID()), "Nach dem Respawn: einmal der volle Anteil");
            // Echter Boss: Sieg und Beute nur beim ersten Tod, ein zweites die() gibt nichts mehr
            BossFight f2 = new BossFight(89, EventType.STURMFRONT, h.absolutePos(BlockPos.ZERO));
            f2.teilnehmer().add(p.getUUID());
            var boss = ModRegistry.STURMAUGE.get().create(l);
            boss.setKampf(f2);
            boss.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 3, 1.5)));
            l.addFreshEntity(boss);
            boss.die(l.damageSources().playerAttack(p));
            boss.die(l.damageSources().playerAttack(p));
            int glas = p.getInventory().countItem(ModRegistry.MATERIAL.get(EventType.STURMFRONT).get());
            check(h, f2.istBesiegt() && glas == KataklysmenConfig.MATERIAL_BOSS_ANZAHL.get(), "Boss-Tod: Sieg und einmal Beute, Sturmglas " + glas);
            boss.discard();
            for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(boss.blockPosition()).inflate(4))) e.discard();
            // Rezeptbuch: Material im Inventar schaltet das Rezept frei (Advancement wie bei Vanilla)
            check(h, s.getAdvancements().get(Kataklysmen.id("recipes/equipment/waermestein")) != null, "Rezept-Advancement fehlt");
            p.containerMenu.broadcastChanges();
            check(h, p.getRecipeBook().contains(Kataklysmen.id("waermestein")) && !p.getRecipeBook().contains(Kataklysmen.id("pollenmaske")),
                    "Material schaltet nur sein Rezept frei (Waermestein ja, Pollenmaske nein)");
            // Rezepte: echte Rezeptsuche mit dem Muster aus den Event-Materialien
            ItemStack g = new ItemStack(ModRegistry.MATERIAL.get(EventType.STURMFRONT).get()), fk = new ItemStack(frost),
                    w = new ItemStack(ModRegistry.MATERIAL.get(EventType.WUCHERUNG).get()), e = ItemStack.EMPTY;
            check(h, gefertigt(l, 3, List.of(e, new ItemStack(Items.STRING), e, g, new ItemStack(Items.LIGHTNING_ROD), g, e, g, e)).is(ModRegistry.STURM_AMULETT.get()),
                    "Rezept Sturm-Amulett");
            check(h, gefertigt(l, 3, List.of(e, fk, e, fk, new ItemStack(Items.MAGMA_BLOCK), fk, e, fk, e)).is(ModRegistry.WAERMESTEIN.get()), "Rezept Waermestein");
            check(h, gefertigt(l, 3, List.of(new ItemStack(Items.LEATHER), w, new ItemStack(Items.LEATHER), w, new ItemStack(Items.WHITE_WOOL), w, e, e, e))
                    .is(ModRegistry.POLLENMASKE.get()), "Rezept Pollenmaske");
            ItemStack r = gefertigt(l, 2, List.of(w, new ItemStack(Items.CHARCOAL), new ItemStack(Items.STICK), e));
            check(h, r.is(ModRegistry.RAEUCHERWERK.get()) && r.getCount() == 2, "Rezept Raeucherwerk (2 Stueck), war " + r);
            check(h, gefertigt(l, 3, List.of(e, new ItemStack(Items.STRING), e, fk, new ItemStack(Items.LIGHTNING_ROD), fk, e, fk, e)).isEmpty(),
                    "Sturm-Amulett nicht aus Frostkristallen");
            ItemStack ga = new ItemStack(ModRegistry.MATERIAL.get(EventType.ASCHESOMMER).get()),
                    ss = new ItemStack(ModRegistry.MATERIAL.get(EventType.EWIGE_NACHT).get()), fa = new ItemStack(Items.STRING);
            check(h, gefertigt(l, 3, List.of(e, ga, e, ga, new ItemStack(Items.PACKED_ICE), ga, e, ga, e)).is(ModRegistry.KUEHLSTEIN.get()), "Rezept Kuehlstein");
            check(h, gefertigt(l, 3, List.of(ss, fa, ss, fa, e, fa, ss, new ItemStack(Items.FEATHER), ss)).is(ModRegistry.TRAUMFAENGER.get()), "Rezept Traumfaenger");
            check(h, s.getAdvancements().get(Kataklysmen.id("recipes/equipment/kuehlstein")) != null
                    && s.getAdvancements().get(Kataklysmen.id("recipes/equipment/traumfaenger")) != null, "Rezept-Advancements der Talismane fehlen");
        } finally {
            KataklysmenConfig.MATERIAL_MOB_CHANCE.set(alt);
            reset(s);
        }
        h.succeed();
    }

    private static ItemStack gefertigt(ServerLevel l, int breite, List<ItemStack> feld) {
        var in = net.minecraft.world.item.crafting.CraftingInput.of(breite, feld.size() / breite, feld);
        return l.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, in, l)
                .map(r -> r.value().assemble(in, l.registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static int materialDrops(GameTestHelper h, ServerPlayer p, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> typ,
                                     boolean spieler, boolean spawner) {
        ServerLevel l = h.getLevel();
        var z = h.spawnWithNoFreeWill(typ, new BlockPos(1, 1, 1));
        if (spawner) z.finalizeSpawn(l, l.getCurrentDifficultyAt(z.blockPosition()), net.minecraft.world.entity.MobSpawnType.SPAWNER, null);
        z.hurt(spieler ? z.damageSources().playerAttack(p) : z.damageSources().genericKill(), Float.MAX_VALUE);
        if (z.isAlive()) z.kill();
        int n = 0;
        for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(z.blockPosition()).inflate(3))) {
            if (e.getItem().getItem() instanceof de.fantasyserver.kataklysmen.item.EventMaterial.MaterialItem) n += e.getItem().getCount();
            e.discard();
        }
        return n;
    }
}
