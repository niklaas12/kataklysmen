package de.fantasyserver.kataklysmen.core;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.compat.Origins;
import de.fantasyserver.kataklysmen.net.StatePayload;
import de.fantasyserver.kataklysmen.season.SeasonBridge;
import de.fantasyserver.kataklysmen.weather.PulsePlan;
import de.fantasyserver.kataklysmen.weather.Schneedecke;
import de.fantasyserver.kataklysmen.weather.WeatherControl;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Ablauf, Zustand und Timer (Abschnitt 2). Alles laeuft auf dem Server einmal pro Sekunde.
 * <ul>
 * <li>Timer zaehlen nur Online-Zeit: Ist niemand online, pausieren Zufallszeit, Laufzeit und Nachwirkung.</li>
 * <li>Alles, was am Kalender haengt, laeuft auch ohne Spieler weiter, weil die Jahreszeit weiterlaeuft: Omen werden
 * scharf, Vorzeichen beginnen, die Jahreszeit wird ab den Vorzeichen festgehalten. Der Ausbruch selbst wartet, bis
 * jemand die Vorzeichen eine Mindestzeit erlebt hat.</li>
 * <li>Der Wetter-Abgleich laeuft ebenfalls ohne Spieler.</li>
 * <li>Das Soll-Wetter ergibt sich allein aus {@link CataclysmData}.</li>
 * </ul>
 */
public final class CataclysmManager {
    private static final RandomSource RANDOM = RandomSource.create();
    private static int tick;
    private static boolean syncNow;
    /** So oft stand der gehaltene Kalender seit dem Serverstart in einer fremden Jahreszeit. Einmal ist ein Absturz, oefter verstellt ihn jemand. */
    private static int fremdVerstellt;
    private static final int FREMD_VERSTELLT_AB = 3;

    private CataclysmManager() {}

    public static CataclysmData data(MinecraftServer server) {
        return CataclysmData.get(server);
    }

    // ------------------------------------------------------------------ Lebenszyklus

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent e) {
        SeasonBridge.check();
        WeatherControl.check();
        Origins.load();
        MinecraftServer server = e.getServer();
        CataclysmData d = data(server);
        Kataklysmen.LOGGER.info("Kataklysmen: Zustand {} (Event {}), Riss {}, Slotzaehler {}", d.phase, d.eventType, d.riss, d.slotCounter);
        // Vorzeichen aus einem Spielstand vor 0.2.0: Dort wurde die Jahreszeit erst ab dem Ausbruch gehalten.
        if (d.phase == Phase.WARNING && d.eventType != null && d.warningOverrideLeft < 0 && !d.isHolding())
            d.holdDay = haltewertAbVorzeichen(server.overworld(), d.eventType, d.windowEndDay);
        // Wiederherstellung (Abschnitt 2, 4, 8): Festhalten und Wetter werden im ersten Tick neu gesetzt.
        reconcileCalendar(server, d);
        reconcileWeather(server, d, true);
        syncNow = true;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent e) {
        tick = 0;
        fremdVerstellt = 0;
        de.fantasyserver.kataklysmen.api.KataklysmenApi.zuruecksetzen();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        syncNow = true;
        if (p.hasPermissions(2)) {
            if (!SeasonBridge.holdAvailable())
                p.sendSystemMessage(Component.translatable("kataklysmen.admin.kein_festhalten", SeasonBridge.problem()).withStyle(ChatFormatting.RED));
            if (!WeatherControl.available())
                p.sendSystemMessage(Component.translatable("kataklysmen.admin.kein_wetter", WeatherControl.problem()).withStyle(ChatFormatting.RED));
            if (fremdVerstellt >= FREMD_VERSTELLT_AB) p.sendSystemMessage(kalenderFremd());
        }
    }

    private static Component kalenderFremd() {
        return Component.translatable("kataklysmen.admin.kalender_fremd").withStyle(ChatFormatting.RED);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        tick++;
        if (tick % 20 != 0 || testMode) return;
        step(server, server.getPlayerCount() > 0);
    }

    /** Nur fuer GameTests: der normale Sekundentakt ruht, die Tests rufen {@link #step} selbst auf. */
    public static boolean testMode;

    /** Ein Sekundentakt. {@code online} = mindestens ein Spieler online (sonst pausieren die Timer, siehe {@link #advance}). */
    public static void step(MinecraftServer server, boolean online) {
        CataclysmData d = data(server);
        if (testMode) tick += 20;
        reconcileCalendar(server, d);
        advance(server, d, online ? 20 : 0);
        if (tick % KataklysmenConfig.WETTER_ABGLEICH_TICKS.get() < 20) reconcileWeather(server, d, false);
        Schneedecke.takt(server.overworld(), d.phase == Phase.ACTIVE && d.eventType == EventType.EWIGER_WINTER);
        if (online && d.phase == Phase.ACTIVE) Arena.tick(server, d);
        if (online && (syncNow || tick % 40 == 0)) {
            sync(server, d);
            syncNow = false;
        }
        de.fantasyserver.kataklysmen.api.KataklysmenApi.abgleich(server);
    }

    // ------------------------------------------------------------------ Zustandsautomat

    /**
     * Ein Schritt des Ablaufs. {@code dt} = Online-Ticks seit dem letzten Schritt. 0 = niemand online: Dann ruhen alle
     * Timer, nur die Uebergaenge am Kalender laufen weiter. Das Vorzeichen-Fenster dauert 8 Stunden Serverzeit und
     * liegt oft zwischen zwei Spielabenden, es darf nicht unbemerkt vergehen.
     */
    private static void advance(MinecraftServer server, CataclysmData d, long dt) {
        ServerLevel ow = server.overworld();
        boolean enabled = KataklysmenConfig.ENABLED.get();
        if (dt <= 0 && d.phase != Phase.COOLDOWN && d.phase != Phase.ARMED) return;
        switch (d.phase) {
            case COOLDOWN -> {
                if (d.cooldownLeft < 0) d.cooldownLeft = rollCooldown();
                int season = SeasonBridge.currentSeason(ow);
                if (d.omen != null && d.omen.season == season) {
                    EventType t = d.omen;
                    d.omen = null;
                    arm(server, d, t, true);
                } else if (enabled && dt > 0) {
                    d.cooldownLeft -= dt;
                    if (d.cooldownLeft <= 0) arm(server, d, null, false);
                }
            }
            case ARMED -> {
                int day = SeasonBridge.day(ow);
                int termLen = SeasonBridge.termLength(ow);
                int seasonLen = termLen * SeasonBridge.TERMS_PER_SEASON;
                int season = SeasonBridge.seasonOf(day, seasonLen);
                if (d.omen != null) {
                    // Ein vorgemerktes Omen ersetzt den Wurf: warten, bis seine Jahreszeit beginnt.
                    if (d.omen.season != season) return;
                    d.forcedType = d.omen;
                    d.omen = null;
                    d.armedByOmen = true;
                }
                if (!enabled && d.forcedType == null) return;
                if (!SeasonBridge.inWindow(day, termLen)) return;
                long idx = SeasonBridge.seasonIndex(day, seasonLen);
                // Ohne Omen nur ein Fenster, das nach dem Scharfwerden beginnt (Wurf zu Beginn des Fensters).
                if (!d.armedByOmen && d.armedInWindow && idx == d.armedSeasonIndex) return;
                EventType type = d.forcedType;
                if (type != null && type.season >= 0 && type.season != season) return;
                if (type == null) type = roll(season);
                startWarning(server, d, type, SeasonBridge.lastDayOfSeason(day, seasonLen), -1);
            }
            case WARNING -> {
                d.phaseTicks += dt;
                if (d.warningOverrideLeft >= 0) {
                    d.warningOverrideLeft -= dt;
                    if (d.warningOverrideLeft <= 0) activate(server, d);
                } else if (fensterVorbei(ow, d) && d.phaseTicks >= vorzeichenMindestens()) {
                    activate(server, d);
                }
            }
            case ACTIVE -> {
                d.phaseTicks += dt;
                d.runtime += dt;
                if (d.runtime >= maxDuration()) {
                    Kataklysmen.LOGGER.info("Kataklysmen: Hoechstdauer erreicht, Fallback ohne Belohnung.");
                    fade(server, d, false);
                }
            }
            case FADING -> {
                d.phaseTicks += dt;
                if (d.phaseTicks >= KataklysmenConfig.NACHWIRKUNG_SEKUNDEN.get() * 20L) toCooldown(server, d);
            }
        }
        d.setDirty();
    }

    /**
     * Ist das Vorzeichen-Fenster vorbei? Mit dem Festhalten steht der Kalender am Ende auf dem Haltewert - 1 (der letzte
     * Tag der Jahreszeit kommt nie an), deshalb zaehlt schon der vorletzte Tag.
     */
    private static boolean fensterVorbei(ServerLevel ow, CataclysmData d) {
        return SeasonBridge.day(ow) >= d.windowEndDay - 1;
    }

    /** So viele Online-Ticks dauern die Vorzeichen mindestens. */
    public static long vorzeichenMindestens() {
        return Math.round(KataklysmenConfig.VORZEICHEN_MIN_STUNDEN.get() * 72000);
    }

    public static long maxDuration() {
        return Math.max(20, KataklysmenConfig.wochenZuTicks(KataklysmenConfig.EVENT_HOECHSTDAUER_WOCHEN.get()));
    }

    private static long rollCooldown() {
        double min = KataklysmenConfig.COOLDOWN_MIN_WOCHEN.get();
        double max = Math.max(min, KataklysmenConfig.COOLDOWN_MAX_WOCHEN.get());
        return KataklysmenConfig.wochenZuTicks(min + RANDOM.nextDouble() * (max - min));
    }

    /** Wurf zu Beginn des Vorzeichen-Fensters: 20 % Ewige Nacht, sonst das Event der Jahreszeit. */
    private static EventType roll(int season) {
        EventType seasonal = EventType.forSeason(season);
        if (seasonal == null || RANDOM.nextDouble() < KataklysmenConfig.WURF_EWIGE_NACHT.get()) return EventType.EWIGE_NACHT;
        return seasonal;
    }

    public static void arm(MinecraftServer server, CataclysmData d, @Nullable EventType type, boolean byOmen) {
        ServerLevel ow = server.overworld();
        int day = SeasonBridge.day(ow);
        int termLen = SeasonBridge.termLength(ow);
        d.phase = Phase.ARMED;
        d.phaseTicks = 0;
        d.forcedType = type;
        d.armedByOmen = byOmen;
        d.armedSeasonIndex = SeasonBridge.seasonIndex(day, termLen * SeasonBridge.TERMS_PER_SEASON);
        d.armedInWindow = SeasonBridge.inWindow(day, termLen);
        d.setDirty();
        Kataklysmen.LOGGER.info("Kataklysmen: scharf ({}{})", type == null ? "Wurf folgt" : type.id(), byOmen ? ", Omen" : "");
    }

    /** Vorzeichen beginnen. {@code overrideTicks} &gt;= 0 nur fuer /kataklysmen start. */
    public static void startWarning(MinecraftServer server, CataclysmData d, EventType type, int windowEndDay, long overrideTicks) {
        d.phase = Phase.WARNING;
        d.phaseTicks = 0;
        d.eventType = type;
        d.forcedType = null;
        d.windowEndDay = windowEndDay;
        d.warningOverrideLeft = overrideTicks;
        // Per Befehl folgt der Ausbruch gleich, dort setzt activate den Haltewert
        d.holdDay = overrideTicks < 0 ? haltewertAbVorzeichen(server.overworld(), type, windowEndDay) : Integer.MIN_VALUE;
        d.setDirty();
        syncNow = true;
        Kataklysmen.LOGGER.info("Kataklysmen: Vorzeichen fuer {} bis Tag {}", type.id(), windowEndDay);
        if (overrideTicks == 0) activate(server, d);
    }

    /**
     * Saisongebundene Events halten die Jahreszeit schon ab den Vorzeichen fest: Sonst ginge sie vorbei, waehrend
     * niemand online ist, und das Event braeche in der falschen Jahreszeit aus. Bis zum letzten Tag laeuft der Kalender
     * dabei normal weiter. MIN_VALUE = nicht festhalten (Ewige Nacht, fremde Jahreszeit, abgeschaltet).
     */
    private static int haltewertAbVorzeichen(ServerLevel ow, EventType type, int windowEndDay) {
        if (!type.holdsCalendar() || !KataklysmenConfig.KALENDER_FESTHALTEN.get()) return Integer.MIN_VALUE;
        return SeasonBridge.seasonOf(windowEndDay, SeasonBridge.seasonLength(ow)) == type.season ? windowEndDay : Integer.MIN_VALUE;
    }

    public static void activate(MinecraftServer server, CataclysmData d) {
        ServerLevel ow = server.overworld();
        Arena.nachlaufBeenden(server, d);
        if (d.eventType == null) d.eventType = roll(SeasonBridge.currentSeason(ow));
        d.phase = Phase.ACTIVE;
        d.phaseTicks = 0;
        d.runtime = 0;
        d.warningOverrideLeft = -1;
        d.pulsePlanDay = Long.MIN_VALUE;
        float r = KataklysmenConfig.HINWEIS_RAUSCHEN_GRAD.get().floatValue();
        d.hintNoise = (RANDOM.nextFloat() * 2f - 1f) * r;
        if (d.eventType.holdsCalendar() && KataklysmenConfig.KALENDER_FESTHALTEN.get()) {
            int day = SeasonBridge.day(ow);
            int seasonLen = SeasonBridge.seasonLength(ow);
            if (SeasonBridge.seasonOf(day, seasonLen) == d.eventType.season) {
                d.holdDay = d.windowEndDay != Integer.MIN_VALUE && d.windowEndDay >= day
                        ? d.windowEndDay : SeasonBridge.lastDayOfSeason(day, seasonLen);
            } else {
                // Per Befehl in fremder Jahreszeit gestartet: Kalender springt vorwaerts in den letzten Term der eigenen.
                d.holdDay = SeasonBridge.lastDayOfNext(day, seasonLen, d.eventType.season);
                int ziel = SeasonBridge.windowStartDay(d.holdDay, SeasonBridge.termLength(ow));
                if (SeasonBridge.setDay(ow, ziel))
                    Kataklysmen.LOGGER.info("Kataklysmen: {} setzt den Kalender in seine Jahreszeit (Tag {} -> {})", d.eventType.id(), day, ziel);
                else
                    Kataklysmen.LOGGER.warn("Kataklysmen: {} laeuft ausserhalb seiner Jahreszeit, Kalender nicht setzbar.", d.eventType.id());
            }
        } else {
            d.holdDay = Integer.MIN_VALUE;
        }
        Arena.rollRiss(server, d);
        d.setDirty();
        syncNow = true;
        Kataklysmen.LOGGER.info("Kataklysmen: Ausbruch {} (Haltewert {}, Riss {})", d.eventType.id(),
                d.isHolding() ? d.holdDay : "-", d.riss);
        reconcileCalendar(server, d);
        reconcileWeather(server, d, true);
    }

    /** Ende durch Boss-Sieg ({@code victory}: die Arena bleibt noch kurz offen) oder Fallback: Nachwirkung, Kalender frei. */
    public static void fade(MinecraftServer server, CataclysmData d, boolean victory) {
        boolean warAktiv = d.phase == Phase.ACTIVE && d.eventType != null;
        d.phase = Phase.FADING;
        d.phaseTicks = 0;
        d.holdDay = Integer.MIN_VALUE;
        if (victory) Arena.sieg(server, d);
        else Arena.end(server, d);
        reconcileWeather(server, d, true);
        d.setDirty();
        syncNow = true;
        Kataklysmen.LOGGER.info("Kataklysmen: Nachwirkung ({})", victory ? "Boss besiegt" : "ohne Sieg");
        if (warAktiv) de.fantasyserver.kataklysmen.api.KataklysmenApi.beendet(server, d.eventType, victory);
    }

    public static void toCooldown(MinecraftServer server, CataclysmData d) {
        if (d.phase == Phase.ACTIVE) fade(server, d, false);
        d.phase = Phase.COOLDOWN;
        d.phaseTicks = 0;
        d.runtime = 0;
        d.eventType = null;
        d.forcedType = null;
        d.armedByOmen = false;
        d.windowEndDay = Integer.MIN_VALUE;
        d.warningOverrideLeft = -1;
        d.holdDay = Integer.MIN_VALUE;
        d.cooldownLeft = rollCooldown();
        d.pulsePlanDay = Long.MIN_VALUE;
        d.setDirty();
        syncNow = true;
        reconcileWeather(server, d, true);
        Kataklysmen.LOGGER.info("Kataklysmen: Cooldown {} Online-Stunden", d.cooldownLeft / 72000);
    }

    // ------------------------------------------------------------------ Omen (Abschnitt 3)

    public enum OmenResult { BELEGT, SCHARF, VORGEMERKT }

    public static OmenResult useOmen(MinecraftServer server, EventType type) {
        CataclysmData d = data(server);
        if (d.omen != null || d.forcedType != null || d.phase.busy()) return OmenResult.BELEGT;
        int season = SeasonBridge.currentSeason(server.overworld());
        if (type.season < 0 || type.season == season) {
            arm(server, d, type, true);
            return OmenResult.SCHARF;
        }
        d.omen = type;
        d.setDirty();
        Kataklysmen.LOGGER.info("Kataklysmen: Omen {} vorgemerkt", type.id());
        return OmenResult.VORGEMERKT;
    }

    // ------------------------------------------------------------------ Kalender (Abschnitt 4)

    private static void reconcileCalendar(MinecraftServer server, CataclysmData d) {
        if (!d.isHolding() || !KataklysmenConfig.KALENDER_FESTHALTEN.get() || !SeasonBridge.holdAvailable()) return;
        ServerLevel ow = server.overworld();
        int day = SeasonBridge.day(ow);
        int seasonLen = SeasonBridge.seasonLength(ow);
        boolean otherSeason = SeasonBridge.seasonIndex(day, seasonLen) != SeasonBridge.seasonIndex(d.holdDay, seasonLen);
        if (day >= d.holdDay || otherSeason) {
            if (SeasonBridge.setDay(ow, d.holdDay - 1) && otherSeason) kalenderWarFremd(server, day, d.holdDay - 1);
        }
    }

    /** Der gehaltene Kalender stand in einer anderen Jahreszeit: nach einem Absturz normal, wiederholt verstellt ihn etwas anderes. */
    private static void kalenderWarFremd(MinecraftServer server, int day, int neu) {
        fremdVerstellt++;
        if (fremdVerstellt < FREMD_VERSTELLT_AB) {
            Kataklysmen.LOGGER.info("Kataklysmen: Kalender stand ausserhalb der gehaltenen Jahreszeit (Tag {}), zurueckgesetzt auf {}", day, neu);
        } else if (fremdVerstellt == FREMD_VERSTELLT_AB) {
            Kataklysmen.LOGGER.warn("Kataklysmen: Etwas anderes verstellt die Jahreszeit, waehrend sie festgehalten wird (Tag {}), z. B. ein KubeJS-Skript. "
                    + "Es sollte ruhen, solange KataklysmenApi.info(server).kalenderGehalten() true ist.", day);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.hasPermissions(2)) p.sendSystemMessage(kalenderFremd());
        }
    }

    // ------------------------------------------------------------------ Wetter (Abschnitt 8)

    /** Soll-Wetter allein aus dem gespeicherten Zustand. */
    public static WeatherControl.Soll sollWetter(CataclysmData d) {
        if (d.phase != Phase.ACTIVE || d.eventType == null || !KataklysmenConfig.WETTER_STEUERN.get()) return WeatherControl.Soll.FREI;
        return switch (d.eventType) {
            // Hauptsturm nachts als Gewitter (in kalten Biomen Schneesturm), der kurze Tagessturm als Regen (Schneefall)
            case EWIGER_WINTER -> d.pulseStorm ? (d.pulseNight ? WeatherControl.Soll.GEWITTER : WeatherControl.Soll.REGEN) : WeatherControl.Soll.KLAR;
            case STURMFRONT -> d.pulseStorm ? WeatherControl.Soll.GEWITTER
                    : (d.pulseSinceStormEnd >= 0 && d.pulseSinceStormEnd < sturmNachregenTicks() ? WeatherControl.Soll.REGEN : WeatherControl.Soll.KLAR);
            default -> WeatherControl.Soll.KLAR;
        };
    }

    /** Sturmfront: so lange regnet es nach einem Sturm ohne Blitze weiter, dann wird es klar (Ticks). */
    private static long sturmNachregenTicks() {
        return Math.round(KataklysmenConfig.STURM_NACHREGEN_MIN.get() * 1200);
    }

    /** Nach /kataklysmen puls: Pulsphase und Wetter sofort uebernehmen. */
    static void pulsNeu(MinecraftServer server) {
        reconcileWeather(server, data(server), true);
        requestSync();
    }

    private static void reconcileWeather(MinecraftServer server, CataclysmData d, boolean force) {
        ServerLevel ow = server.overworld();
        if (d.phase == Phase.ACTIVE) PulsePlan.update(d, ow.getDayTime(), ow.random);
        WeatherControl.Soll soll = sollWetter(d);
        if (soll == WeatherControl.Soll.FREI) {
            if (d.weatherTaken) {
                WeatherControl.release(ow);
                d.weatherTaken = false;
                d.setDirty();
                Kataklysmen.LOGGER.info("Kataklysmen: Wetter an Ecliptic Seasons zurueckgegeben.");
            }
            return;
        }
        if (!WeatherControl.available()) return;
        if (!d.weatherTaken) {
            d.weatherTaken = true;
            d.setDirty();
        }
        int dauer = (int) Math.min(Integer.MAX_VALUE / 2, d.pulseLeft + 2400);
        if (WeatherControl.apply(ow, soll, dauer) && !force)
            Kataklysmen.LOGGER.debug("Kataklysmen: Wetter abgeglichen -> {}", soll);
    }

    /** Entity-Tag der Event-Blitze des Mods (LightningBolt hat in 1.21.1 keinen Getter fuer visualOnly). */
    public static final String EVENT_BLITZ_TAG = "kataklysmen_event_blitz";

    /** Sturmfront: natuerliche Blitze unterdruecken, Event-Blitze kommen nur vom Mod (visualOnly + Tag). */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent e) {
        if (!(e.getEntity() instanceof LightningBolt bolt) || e.getLevel().isClientSide()) return;
        if (e.getLevel().dimension() != Level.OVERWORLD || bolt.getTags().contains(EVENT_BLITZ_TAG) || bolt.getCause() != null) return;
        MinecraftServer server = e.getLevel().getServer();
        if (server == null) return;
        CataclysmData d = data(server);
        if (d.phase == Phase.ACTIVE && d.eventType == EventType.STURMFRONT) e.setCanceled(true);
    }

    // ------------------------------------------------------------------ Client-Sync (Abschnitt 10)

    public static void requestSync() {
        syncNow = true;
    }

    public static float strength(CataclysmData d) {
        return switch (d.phase) {
            case WARNING -> KataklysmenConfig.STAERKE_VORZEICHEN.get().floatValue();
            case ACTIVE -> d.pulseStorm ? 1f : KataklysmenConfig.STAERKE_RUHE.get().floatValue();
            case FADING -> {
                float f = 1f - d.phaseTicks / (float) (KataklysmenConfig.NACHWIRKUNG_SEKUNDEN.get() * 20L);
                yield KataklysmenConfig.STAERKE_RUHE.get().floatValue() * Mth.clamp(f, 0f, 1f);
            }
            default -> 0f;
        };
    }

    /**
     * Texturvarianten: 0 aus, 1 leicht (Eventstart), 2 voll (Hoehepunkt). Nur 3 Stufen, kein Pulsieren. Nur Aschesommer
     * und Wucherung haben Varianten (Ewiger Winter: Schnee von Ecliptic Seasons), sonst 0, damit die Clients ihre
     * Chunks nicht umsonst neu bauen.
     */
    public static int textureStage(CataclysmData d) {
        if (d.phase != Phase.ACTIVE || (d.eventType != EventType.ASCHESOMMER && d.eventType != EventType.WUCHERUNG)) return 0;
        return d.runtime >= KataklysmenConfig.TEXTUR_VOLL_AB.get() * maxDuration() ? 2 : 1;
    }

    /** Hinweisstaerke: linear von hinweisStartAnteil beim Ausbruch bis 1 nach der Hoechstdauer. */
    public static float hintStrength(CataclysmData d) {
        if (d.phase != Phase.ACTIVE) return 0f;
        float start = KataklysmenConfig.HINWEIS_START_ANTEIL.get().floatValue();
        return start + (1f - start) * Mth.clamp(d.runtime / (float) maxDuration(), 0f, 1f);
    }

    private static void sync(MinecraftServer server, CataclysmData d) {
        boolean visible = d.eventType != null && (d.phase == Phase.WARNING || d.phase == Phase.ACTIVE || d.phase == Phase.FADING);
        float strength = strength(d);
        int tex = textureStage(d);
        float hint = hintStrength(d);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean here = p.level().dimension() == Level.OVERWORLD || p.level().dimension() == Arena.DIMENSION;
            float yaw = Float.NaN, near = 0f;
            BlockPos r = d.riss;
            if (visible && d.phase == Phase.ACTIVE && r != null && p.level().dimension() == Level.OVERWORLD) {
                double dx = r.getX() + 0.5 - p.getX(), dz = r.getZ() + 0.5 - p.getZ();
                // Minecraft-Gierwinkel (0 = Sueden, 90 = Westen), mit festem Rauschen fuer alle Spieler
                yaw = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f + d.hintNoise);
                double dist = Math.sqrt(dx * dx + dz * dz);
                near = Mth.clamp(1f - (float) (dist / KataklysmenConfig.RISS_ABSTAND_MAX.get()), 0f, 1f);
            }
            StatePayload s = visible && here
                    ? new StatePayload(d.eventType.ordinal(), d.phase.ordinal(), strength, tex, hint, yaw, near, d.pulseStorm,
                            (float) Origins.factor(p, "boeen").rate(), (float) Origins.factor(p, "nachtsicht").rate())
                    : StatePayload.NONE;
            StatePayload.send(p, s);
        }
    }
}
