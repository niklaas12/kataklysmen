package de.fantasyserver.kataklysmen.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Der gesamte Zustand des Ablaufs, gespeichert im Oberwelt-Ordner (data/kataklysmen.dat). Alles, wovon Wetter,
 * Kalender und Arena nach einem Neustart abhaengen, steht hier und nirgends sonst (Abschnitt 2 und 8).
 */
public class CataclysmData extends SavedData {
    public static final String NAME = "kataklysmen";

    public Phase phase = Phase.COOLDOWN;
    /** Restliche Zufallszeit in Online-Ticks (nur in COOLDOWN). -1 = noch nicht gewuerfelt. */
    public long cooldownLeft = -1;
    /** Vorgemerktes Omen: Event-Typ, der mit Beginn seiner Jahreszeit scharf wird. */
    @Nullable public EventType omen;
    /** Durch ein Omen festgelegter Typ fuer ARMED (ersetzt den Wurf). */
    @Nullable public EventType forcedType;
    /** Wurde ARMED durch ein Omen erreicht? Dann zaehlt auch ein schon laufendes Vorzeichen-Fenster. */
    public boolean armedByOmen;
    /** Index der Jahreszeit (absolut, Tag / Jahreszeit-Laenge), in der ARMED begann, und ob das im Fenster war. */
    public long armedSeasonIndex = Long.MIN_VALUE;
    public boolean armedInWindow;

    /** Typ des laufenden Events (ab WARNING). */
    @Nullable public EventType eventType;
    /** Online-Ticks im aktuellen Zustand. */
    public long phaseTicks;
    /** Online-Ticks seit dem Ausbruch (nur ACTIVE), Grundlage fuer Hoechstdauer und Hinweisstaerke. */
    public long runtime;
    /** Nur fuer /kataklysmen start: restliche Vorzeichen-Ticks, danach Ausbruch ohne Warten auf den Kalender. -1 = normal. */
    public long warningOverrideLeft = -1;
    /** Letzter Tag der Jahreszeit, an dem die Vorzeichen enden (absolut, Ecliptic-Tag). */
    public int windowEndDay = Integer.MIN_VALUE;

    /** Kalender-Haltewert (letzter Tag der Jahreszeit). Integer.MIN_VALUE = nicht festgehalten. */
    public int holdDay = Integer.MIN_VALUE;
    /** Wetter wurde vom Mod uebernommen und muss an Ecliptic Seasons zurueckgegeben werden. */
    public boolean weatherTaken;

    /** Pulsphase: true = Sturm/Hitzewelle/Bluete/Finsternis, false = Ruhe. Mit Restdauer in Ticks. */
    public boolean pulseStorm;
    public long pulseLeft;
    /** Tagessturm-Plan: fuer welchen Ingame-Tag, Start (Ticks nach dem Ende des Nachtsturms) und Laenge. -1 = kein Sturm. */
    public long pulsePlanDay = Long.MIN_VALUE;
    public int pulseDayStart = -1;
    public int pulseDayLength;
    /** Abgeleitet aus Plan und Tageszeit (nicht gespeichert): laeuft gerade der Nachtsturm, Ticks seit dem letzten Sturmende (-1 im Sturm). */
    public transient boolean pulseNight;
    public transient long pulseSinceStormEnd = -1;
    /** Nur zum Testen (/kataklysmen puls): erzwungene Pulsphase, solange {@code runtime} darunter liegt. -1 = nach Plan. */
    public transient long pulsBefehlBis = -1;
    public transient boolean pulsBefehlSturm;

    /** Position des Risses. y = Integer.MIN_VALUE: Hoehe wird beim Laden des Chunks bestimmt. */
    @Nullable public BlockPos riss;
    /** Riss muss noch gewuerfelt werden (beim Ausbruch war niemand online). */
    public boolean rissPending;
    /** Rauschen der Hinweis-Richtung in Grad, fest fuer das ganze Event. */
    public float hintNoise;

    /** Zaehler der Arena-Slots (nie zurueckgesetzt) und der aktive Slot (-1 = keiner). */
    public int slotCounter;
    public int activeSlot = -1;

    /** Rueckkehrposition je Spieler, der den Riss betreten hat. */
    public final Map<UUID, ReturnPos> returns = new HashMap<>();
    /** Gesicherte Gegenstaende nach einem Tod in der Arena (Inventar und Curios). */
    public final Map<UUID, CompoundTag> deathStash = new HashMap<>();
    /** Siege je Event, deren Beute ein Teilnehmer noch nicht bekommen hat (offline oder auf dem Todesbildschirm). */
    public final Map<UUID, Map<EventType, Integer>> offeneBeute = new HashMap<>();

    public record ReturnPos(ResourceKey<Level> dim, double x, double y, double z, float yRot) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("dim", dim.location().toString());
            t.putDouble("x", x);
            t.putDouble("y", y);
            t.putDouble("z", z);
            t.putFloat("yrot", yRot);
            return t;
        }

        static ReturnPos load(CompoundTag t) {
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, dim == null ? Level.OVERWORLD.location() : dim);
            return new ReturnPos(key, t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getFloat("yrot"));
        }
    }

    public static CataclysmData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CataclysmData::new, CataclysmData::load), NAME);
    }

    public boolean isHolding() {
        return holdDay != Integer.MIN_VALUE;
    }

    // ------------------------------------------------------------------ NBT

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider registries) {
        t.putString("phase", phase.id());
        t.putLong("cooldown_left", cooldownLeft);
        if (omen != null) t.putString("omen", omen.id());
        if (forcedType != null) t.putString("forced_type", forcedType.id());
        t.putBoolean("armed_by_omen", armedByOmen);
        t.putLong("armed_season_index", armedSeasonIndex);
        t.putBoolean("armed_in_window", armedInWindow);
        if (eventType != null) t.putString("event", eventType.id());
        t.putLong("phase_ticks", phaseTicks);
        t.putLong("runtime", runtime);
        t.putLong("warning_override_left", warningOverrideLeft);
        t.putInt("window_end_day", windowEndDay);
        t.putInt("hold_day", holdDay);
        t.putBoolean("weather_taken", weatherTaken);
        t.putBoolean("pulse_storm", pulseStorm);
        t.putLong("pulse_left", pulseLeft);
        t.putLong("pulse_plan_day", pulsePlanDay);
        t.putInt("pulse_day_start", pulseDayStart);
        t.putInt("pulse_day_length", pulseDayLength);
        if (riss != null) {
            t.putInt("riss_x", riss.getX());
            t.putInt("riss_y", riss.getY());
            t.putInt("riss_z", riss.getZ());
        }
        t.putBoolean("riss_pending", rissPending);
        t.putFloat("hint_noise", hintNoise);
        t.putInt("slot_counter", slotCounter);
        // activeSlot wird bewusst nicht gespeichert: Die Arena-Dimension wird bei jedem Start geloescht (Abschnitt 6).
        ListTag ret = new ListTag();
        returns.forEach((id, pos) -> {
            CompoundTag e = pos.save();
            e.putUUID("id", id);
            ret.add(e);
        });
        t.put("returns", ret);
        ListTag stash = new ListTag();
        deathStash.forEach((id, tag) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            e.put("items", tag);
            stash.add(e);
        });
        t.put("death_stash", stash);
        ListTag beute = new ListTag();
        offeneBeute.forEach((id, siege) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            siege.forEach((typ, n) -> e.putInt(typ.id(), n));
            beute.add(e);
        });
        t.put("offene_beute", beute);
        return t;
    }

    public static CataclysmData load(CompoundTag t, HolderLookup.Provider registries) {
        CataclysmData d = new CataclysmData();
        Phase p = Phase.byId(t.getString("phase"));
        d.phase = p == null ? Phase.COOLDOWN : p;
        d.cooldownLeft = t.contains("cooldown_left") ? t.getLong("cooldown_left") : -1;
        d.omen = EventType.byId(t.getString("omen"));
        d.forcedType = EventType.byId(t.getString("forced_type"));
        d.armedByOmen = t.getBoolean("armed_by_omen");
        d.armedSeasonIndex = t.contains("armed_season_index") ? t.getLong("armed_season_index") : Long.MIN_VALUE;
        d.armedInWindow = t.getBoolean("armed_in_window");
        d.eventType = EventType.byId(t.getString("event"));
        d.phaseTicks = t.getLong("phase_ticks");
        d.runtime = t.getLong("runtime");
        d.warningOverrideLeft = t.contains("warning_override_left") ? t.getLong("warning_override_left") : -1;
        d.windowEndDay = t.contains("window_end_day") ? t.getInt("window_end_day") : Integer.MIN_VALUE;
        d.holdDay = t.contains("hold_day") ? t.getInt("hold_day") : Integer.MIN_VALUE;
        d.weatherTaken = t.getBoolean("weather_taken");
        d.pulseStorm = t.getBoolean("pulse_storm");
        d.pulseLeft = t.getLong("pulse_left");
        d.pulsePlanDay = t.contains("pulse_plan_day") ? t.getLong("pulse_plan_day") : Long.MIN_VALUE;
        d.pulseDayStart = t.contains("pulse_day_start") ? t.getInt("pulse_day_start") : -1;
        d.pulseDayLength = t.getInt("pulse_day_length");
        if (t.contains("riss_x")) d.riss = new BlockPos(t.getInt("riss_x"), t.getInt("riss_y"), t.getInt("riss_z"));
        d.rissPending = t.getBoolean("riss_pending");
        d.hintNoise = t.getFloat("hint_noise");
        d.slotCounter = t.getInt("slot_counter");
        d.activeSlot = -1;
        for (Tag e : t.getList("returns", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            if (c.hasUUID("id")) d.returns.put(c.getUUID("id"), ReturnPos.load(c));
        }
        for (Tag e : t.getList("death_stash", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            if (c.hasUUID("id")) d.deathStash.put(c.getUUID("id"), c.getCompound("items"));
        }
        for (Tag e : t.getList("offene_beute", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            if (!c.hasUUID("id")) continue;
            Map<EventType, Integer> siege = new EnumMap<>(EventType.class);
            for (EventType typ : EventType.values()) if (c.getInt(typ.id()) > 0) siege.put(typ, c.getInt(typ.id()));
            if (!siege.isEmpty()) d.offeneBeute.put(c.getUUID("id"), siege);
        }
        // Ein Event-Typ ohne Event ergibt keinen Sinn mehr (z. B. nach Umbenennung): sauber in den Cooldown.
        if (d.phase.busy() && d.eventType == null) d.phase = Phase.COOLDOWN;
        return d;
    }
}
