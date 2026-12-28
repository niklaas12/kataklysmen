package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.net.DebuffPayload;
import de.fantasyserver.kataklysmen.net.StatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Client-Zustand (Abschnitt 10). Der Server gibt das Ziel des Staerke-Reglers vor, hier wird weich ueber Sekunden
 * ein- und ausgeblendet. Alle Visuals der Events lesen {@link #strength()} und die Hilfswerte fuer Spieleroptionen.
 */
public final class ClientState {
    /** Zeitkonstante der Ueberblendung in Ticks (ca. 3 Sekunden bis 63 %). */
    private static final float TAU = 60f;

    @Nullable private static EventType event;
    private static Phase phase = Phase.COOLDOWN;
    private static float target, current;
    private static float sky = 1f;
    // Wird von Sodiums Chunk-Threads gelesen (OverlayModel, Toenung).
    private static volatile int texStage;
    @Nullable private static volatile EventType texEvent;
    /** Steht der Spieler in der Arena? Auch das lesen die Chunk-Threads (Bewuchs). */
    private static volatile boolean arena;
    private static float hint, hintYaw = Float.NaN, near;
    private static boolean storm;
    @Nullable private static de.fantasyserver.kataklysmen.arena.RissEntity riss;
    private static float boeen = 1f;
    private static float nachtsicht = 1f;
    private static int schutz;
    private static float[] debuffs = new float[DebuffType.values().length];
    private static int maxStage = 4;
    /** Nur Vorschau: Texturvariante kommt vom Skript, nicht vom Server. */
    private static boolean vorschau;

    private ClientState() {}

    public static void accept(StatePayload p) {
        EventType[] types = EventType.values();
        event = p.event() >= 0 && p.event() < types.length ? types[p.event()] : null;
        Phase[] phases = Phase.values();
        phase = p.phase() >= 0 && p.phase() < phases.length ? phases[p.phase()] : Phase.COOLDOWN;
        target = event == null ? 0f : Mth.clamp(p.strength(), 0f, 1f);
        hint = p.hint();
        hintYaw = p.hintYaw();
        near = p.near();
        storm = p.storm();
        boeen = p.boeen();
        nachtsicht = p.nachtsicht();
        int stage = event == null ? 0 : p.texStage();
        if (vorschau) return;
        if (stage != texStage || (stage > 0 && texEvent != event)) {
            texStage = stage;
            texEvent = stage > 0 ? event : null;
            neuBauen();
        }
    }

    /** Jeder Wechsel der Texturstufe baut alle Chunks und die Fernsicht neu: nur bei Eventstart, Hoehepunkt und Ende. */
    private static void neuBauen() {
        OverlayModel.clearCache();
        Fernfarben.berechnen();
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer == null || mc.level == null) return;
        mc.levelRenderer.allChanged();
        Nebel.fernsichtErneuern();
    }

    /** Nur fuer {@link Vorschau}: Texturvariante ohne Server-Event setzen. */
    static void vorschauTextur(@Nullable EventType e, int stage) {
        vorschau = true;
        texStage = e == null ? 0 : stage;
        texEvent = e == null || stage <= 0 ? null : e;
        neuBauen();
    }

    public static void acceptDebuffs(DebuffPayload p) {
        debuffs = p.levels();
        schutz = p.schutz();
        maxStage = p.maxStage();
    }

    public static void reset() {
        event = null;
        phase = Phase.COOLDOWN;
        target = current = 0f;
        texStage = 0;
        texEvent = null;
        Fernfarben.reset();
        hintYaw = Float.NaN;
        riss = null;
        debuffs = new float[DebuffType.values().length];
        schutz = 0;
    }

    /** Jeden Client-Tick: Regler nachfuehren, Himmelssicht abschaetzen. */
    public static void tick() {
        current += (target - current) * (1f / TAU);
        if (Math.abs(target - current) < 0.001f) current = target;
        Minecraft mc = Minecraft.getInstance();
        float skyTarget = 1f;
        arena = mc.level != null && mc.level.dimension() == Arena.DIMENSION;
        if (mc.level != null && mc.player != null) {
            BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
            skyTarget = mc.level.canSeeSky(eye) ? 1f : 0.3f;
        }
        sky += (skyTarget - sky) * 0.05f;
    }

    // ------------------------------------------------------------------ Lesen

    @Nullable
    public static EventType event() {
        return event;
    }

    public static Phase phase() {
        return phase;
    }

    static boolean arena() {
        return arena;
    }

    /** Geglaetteter Staerke-Regler 0-1. */
    public static float strength() {
        return current;
    }

    /** Staerke, abgeschwaecht unter Daechern und in Hoehlen (nur wo Himmel sichtbar ist). */
    public static float outdoorStrength() {
        return current * sky;
    }

    public static boolean storm() {
        return storm;
    }

    /** Faktor der Boeen fuer den eigenen Spieler (Origin, Windwesen 0,5). */
    public static float boeen() {
        return boeen;
    }

    /** Faktor auf Dunkel-Overlay und Sichtverlust durch Schlaflos (Origins mit Nachtsicht 0,5). */
    public static float nachtsicht() {
        return nachtsicht;
    }

    public static int textureStage() {
        return texStage;
    }

    @Nullable
    public static EventType textureEvent() {
        return texEvent;
    }

    public static float hint() {
        return hint;
    }

    /** Laeuft der Ewige Winter sichtbar? Liest auch der Zeichen-Code des Wetters (mixin/SchneefallMixin). */
    public static boolean winter() {
        return event == EventType.EWIGER_WINTER && current > 0.05f;
    }

    /** Staerke des Hinweises 0-1: waechst mit der Dauer des Events und mit der Naehe zum Riss. */
    static float zug() {
        return Float.isNaN(hintYaw) ? 0f : Mth.clamp(hint * (0.5f + 0.5f * near), 0f, 1f);
    }

    /**
     * Alles geht vom Riss aus: Gierwinkel, in den Wind, Schnee, Regen, Asche und Sporen an dieser Stelle ziehen, naemlich vom Riss
     * weg. {@code wandern} = eigene, wandernde Richtung des Effekts: Sie laesst ihn um den wahren Winkel pendeln, frueh und weit
     * weg um bis zu 40 Grad, spaet und nah kaum noch. Steht der Riss in Sichtweite, zaehlt seine echte Stelle.
     */
    static float vomRiss(double x, double z, float wandern) {
        float pendel = 40f * (1f - zug()) * Mth.sin(wandern * Mth.DEG_TO_RAD);
        if (riss != null && riss.isAlive() && riss.level() == Minecraft.getInstance().level) {
            double dx = x - riss.getX(), dz = z - riss.getZ();
            if (dx * dx + dz * dz > 1) return Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f + pendel * 0.4f);
        }
        return Float.isNaN(hintYaw) ? wandern : Mth.wrapDegrees(hintYaw + 180f + pendel);
    }

    /** Dieselbe Richtung als Vektor der Laenge 1. */
    static net.minecraft.world.phys.Vec3 stroemung(double x, double z, float wandern) {
        float y = vomRiss(x, z, wandern) * Mth.DEG_TO_RAD;
        return new net.minecraft.world.phys.Vec3(-Mth.sin(y), 0, Mth.cos(y));
    }

    /** Der Riss in Sichtweite meldet sich jeden Tick (client/RissZeichner zeichnet ihn, arena/RissEntity tickt). */
    public static void riss(de.fantasyserver.kataklysmen.arena.RissEntity r) {
        riss = r;
    }

    /** Richtung zum Riss (Gierwinkel, verrauscht) oder NaN. */
    public static float hintYaw() {
        return hintYaw;
    }

    public static float near() {
        return near;
    }

    /** 0 = ungeschuetzt, 1 = Debuffs steigen hier nicht, 2 = sie bauen ab. */
    public static int schutz() {
        return schutz;
    }

    public static float debuff(DebuffType t) {
        return debuffs[t.ordinal()];
    }

    public static int maxStage() {
        return maxStage;
    }

    // ------------------------------------------------------------------ Spieleroptionen

    /** Faktor fuer Partikelmengen: weniger Partikel in den Optionen = weniger Event-Partikel. */
    public static float particleFactor() {
        ParticleStatus s = Minecraft.getInstance().options.particles().get();
        return switch (s) {
            case ALL -> 1f;
            case DECREASED -> 0.4f;
            case MINIMAL -> 0.1f;
        };
    }

    /** Faktor fuer Wackeln und Flackern (Bildschirmeffekt-Skala der Barrierefreiheit). */
    public static float screenEffectFactor() {
        return Minecraft.getInstance().options.screenEffectScale().get().floatValue();
    }
}
