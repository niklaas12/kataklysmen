package de.fantasyserver.kataklysmen.api;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventMobs;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.season.SeasonBridge;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Schnittstelle fuer andere Mods (Server). Nur lesen, der Mod steuert den Ablauf selbst. Kataklysmen haengt von
 * keinem dieser Mods ab; sie nutzen die Klasse optional (compileOnly oder Reflection).
 * <ul>
 * <li>Fuer Nachhall (Abschnitt 15, seit M1): {@link #aktivesEvent}, {@link #phase}, {@link #arenaDimension}.</li>
 * <li>{@link #info(MinecraftServer)}: aktueller Zustand als {@link EventInfo}.</li>
 * <li>{@link KataklysmusEvent}: Ereignisse bei Phasen- und Pulswechsel und am Ende eines Ausbruchs.</li>
 * <li>Eigene Wesen im Event spawnen lassen: in den Entity-Tag {@code kataklysmen:event_mobs/<event>} eintragen
 * ({@link #eventMobTag}), Gewicht ueber die Config {@code eventMobs.gewichte}.</li>
 * </ul>
 * Client-Seite: {@code de.fantasyserver.kataklysmen.client.KataklysmenClientApi}. Bei inkompatiblen Aenderungen
 * steigt {@link #VERSION}.
 */
public final class KataklysmenApi {
    public static final int VERSION = 1;

    private static Phase letztePhase;
    @Nullable private static EventType letztesEvent;
    private static boolean letzterPuls;

    private KataklysmenApi() {}

    public static EventInfo info(MinecraftServer server) {
        CataclysmData d = CataclysmManager.data(server);
        boolean sichtbar = d.phase == Phase.WARNING || d.phase == Phase.ACTIVE || d.phase == Phase.FADING;
        return new EventInfo(sichtbar ? d.eventType : null, d.phase, CataclysmManager.strength(d), d.phase == Phase.ACTIVE && d.pulseStorm,
                d.phase == Phase.ACTIVE ? d.runtime : 0L, CataclysmManager.maxDuration(), CataclysmManager.hintStrength(d),
                d.phase == Phase.ACTIVE ? d.riss : null, d.activeSlot >= 0, CataclysmManager.textureStage(d), d.isHolding(),
                SeasonBridge.currentSeason(server.overworld()), d.omen, d.phase == Phase.COOLDOWN ? d.cooldownLeft : -1L);
    }

    // ------------------------------------------------------------------ seit M1 (Nachhall, Abschnitt 15)

    /** Id des laufenden Events (z. B. "sturmfront") ab den Vorzeichen bis zum Ende der Nachwirkung, sonst null. */
    @Nullable
    public static String aktivesEvent(MinecraftServer server) {
        CataclysmData d = CataclysmData.get(server);
        return d.phase.busy() && d.eventType != null ? d.eventType.id() : null;
    }

    /** Zustand: cooldown, armed, warning, active, fading. */
    public static String phase(MinecraftServer server) {
        return CataclysmData.get(server).phase.id();
    }

    /** In dieser Dimension greift kein Stalker an. */
    public static ResourceKey<Level> arenaDimension() {
        return Arena.DIMENSION;
    }

    // ------------------------------------------------------------------ seit Version 1 (2026-12-14)

    /** Das Event im Ausbruch (nur Phase ACTIVE), sonst null. */
    @Nullable
    public static EventType ausbruch(MinecraftServer server) {
        EventInfo i = info(server);
        return i.aktiv() ? i.event() : null;
    }

    /** Stufe eines Debuffs beim Spieler (0 = keiner). */
    public static int debuffStufe(ServerPlayer p, DebuffType type) {
        return Debuffs.stage(p, type);
    }

    /** Entity-Tag der Event-Mobs dieses Events. */
    public static TagKey<EntityType<?>> eventMobTag(EventType type) {
        return EventMobs.tag(type);
    }

    /** Wurde das Wesen vom Event-Spawner erzeugt? */
    public static boolean istEventMob(Entity e) {
        return e.getTags().contains(EventMobs.MOB_TAG);
    }

    // ------------------------------------------------------------------ intern: Ereignisse ausloesen

    /** Vom Sekundentakt: vergleicht mit dem letzten Stand und loest die Wechsel-Ereignisse aus. */
    public static void abgleich(MinecraftServer server) {
        CataclysmData d = CataclysmManager.data(server);
        boolean puls = d.phase == Phase.ACTIVE && d.pulseStorm;
        if (letztePhase == null) {
            letztePhase = d.phase;
            letztesEvent = d.eventType;
            letzterPuls = puls;
            return;
        }
        boolean wechsel = d.phase != letztePhase || d.eventType != letztesEvent;
        if (wechsel) {
            Phase alt = letztePhase;
            EventType altesEvent = letztesEvent;
            letztePhase = d.phase;
            letztesEvent = d.eventType;
            NeoForge.EVENT_BUS.post(new KataklysmusEvent.PhaseGewechselt(server, info(server), alt, altesEvent));
        }
        if (puls != letzterPuls) {
            letzterPuls = puls;
            // Beim Phasenwechsel steht die Pulsphase schon in dessen Info
            if (!wechsel && d.phase == Phase.ACTIVE) NeoForge.EVENT_BUS.post(new KataklysmusEvent.PulsGewechselt(server, info(server)));
        }
    }

    /** Vom Ende eines Ausbruchs. */
    public static void beendet(MinecraftServer server, EventType type, boolean sieg) {
        NeoForge.EVENT_BUS.post(new KataklysmusEvent.Beendet(server, info(server), type, sieg));
    }

    /** Beim Serverstopp: naechster Start beginnt ohne Wechsel-Ereignis. */
    public static void zuruecksetzen() {
        letztePhase = null;
        letztesEvent = null;
        letzterPuls = false;
    }
}
