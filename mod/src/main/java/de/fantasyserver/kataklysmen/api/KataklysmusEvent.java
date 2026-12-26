package de.fantasyserver.kataklysmen.api;

import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.Nullable;

/**
 * Ereignisse der Kataklysmen auf {@code NeoForge.EVENT_BUS} (nur Server, nicht abbrechbar). Anmelden wie jedes
 * NeoForge-Ereignis, z. B. {@code @SubscribeEvent void x(KataklysmusEvent.PhaseGewechselt e)}.
 * Anmelden geht nur auf die Unterklassen, nicht auf diese abstrakte Klasse (NeoForge-Regel).
 */
public abstract class KataklysmusEvent extends Event {
    private final MinecraftServer server;
    private final EventInfo info;

    protected KataklysmusEvent(MinecraftServer server, EventInfo info) {
        this.server = server;
        this.info = info;
    }

    public MinecraftServer getServer() {
        return server;
    }

    /** Zustand direkt nach dem Wechsel. */
    public EventInfo getInfo() {
        return info;
    }

    /**
     * Zustand oder Event-Typ hat gewechselt (z. B. COOLDOWN -> ARMED, WARNING -> ACTIVE). Erkannt im Sekundentakt,
     * also hoechstens eine Sekunde spaeter. Mehrere Wechsel in einer Sekunde kommen als einer an.
     */
    public static class PhaseGewechselt extends KataklysmusEvent {
        private final Phase alt;
        @Nullable private final EventType altesEvent;

        public PhaseGewechselt(MinecraftServer server, EventInfo info, Phase alt, @Nullable EventType altesEvent) {
            super(server, info);
            this.alt = alt;
            this.altesEvent = altesEvent;
        }

        public Phase getAlt() {
            return alt;
        }

        public Phase getNeu() {
            return getInfo().phase();
        }

        @Nullable
        public EventType getAltesEvent() {
            return altesEvent;
        }
    }

    /**
     * Pulsphase hat gewechselt (Ruhe <-> Sturm/Hitzewelle/Bluete/Finsternis), nur waehrend des Ausbruchs. Die Pulsphase
     * beim Ausbruch selbst steht in der Info von {@link PhaseGewechselt}.
     */
    public static class PulsGewechselt extends KataklysmusEvent {
        public PulsGewechselt(MinecraftServer server, EventInfo info) {
            super(server, info);
        }

        public boolean isSturm() {
            return getInfo().pulsSturm();
        }
    }

    /** Der Ausbruch endet: durch Boss-Sieg ({@link #isSieg()}) oder Hoechstdauer bzw. Admin-Befehl. */
    public static class Beendet extends KataklysmusEvent {
        private final EventType event;
        private final boolean sieg;

        public Beendet(MinecraftServer server, EventInfo info, EventType event, boolean sieg) {
            super(server, info);
            this.event = event;
            this.sieg = sieg;
        }

        public EventType getEvent() {
            return event;
        }

        public boolean isSieg() {
            return sieg;
        }
    }
}
