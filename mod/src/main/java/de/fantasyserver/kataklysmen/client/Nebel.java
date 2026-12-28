package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.arena.Arena;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Nebel der Events (Abschnitt 10): eine Rechnung fuer nah und fern. Jedes Event und jeder Debuff, der die Sicht nimmt,
 * nennt ein {@link Ziel}, {@link #anwenden} macht daraus Beginn und Ende in Bloecken.
 * <p>
 * Distant Horizons (DH) schaltet den Nebel des nahen Gelaendes ab und legt eigenen Nebel nur auf seine Fernsicht. Ohne
 * Gegenmittel steht das nahe Gelaende klar da, und an der Grenze der geladenen Chunks beginnt abrupt der Nebel. Deshalb:
 * <ul>
 * <li>Zeigt DH die Fernsicht, gehen beide Seiten von DHs eigenem Nebel aus und bekommen dieselben Werte und dieselbe
 * Farbe. Solange ein Event Nebel braucht, schaltet {@link DhNebel#nahnebel} den Nebel des nahen Gelaendes in jedem Bild ein.</li>
 * <li>Ohne DH ist das Ziel ein Anteil der normalen Sichtweite. Der Himmel rechnet immer so.</li>
 * <li>Mit Shader bleibt DH, wie es ist: Iris schaltet den DH-Nebel ab, die Stimmung traegt der Vollbild-Filter.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class Nebel {
    /**
     * Was ein Event oder Debuff in diesem Bild moechte.
     *
     * @param staerke wie weit der Nebel eingeblendet ist (0-1)
     * @param anteil  Sicht ohne Fernsicht, als Anteil der normalen (Einblendung schon eingerechnet)
     * @param bloecke Sicht mit Fernsicht in Bloecken, bei voller Staerke
     * @param beginn  wo der Nebel anfaengt, als Anteil der Sicht
     */
    record Ziel(float staerke, float anteil, float bloecke, float beginn) {}

    /** Beginn und Ende des Nebels in Bloecken. */
    record Weite(float start, float ende) {}

    /** Kuerzer wird die Sicht nie, auch wenn sich Event und Debuffs summieren. */
    private static final float MINDESTENS = 12f;

    /** Distant Horizons ist da, und seine API passt. */
    private static boolean dhBereit;
    private static int tick;
    private static Weite zuletzt = new Weite(0, 0);

    private Nebel() {}

    static void dhBereit() {
        dhBereit = true;
    }

    // ------------------------------------------------------------------ Rechnung

    /** Wie weit der Staerke-Regler zwischen "aus" und der Ruhestaerke steht (0-1). */
    static float ruhe(float staerke) {
        return Mth.clamp(staerke / Math.max(0.01f, ServerWerte.staerkeRuhe()), 0f, 1f);
    }

    /**
     * Wie weit er zwischen Ruhe und vollem Sturm steht (0-1). Der Nebel haengt nur am weichen Regler, nicht am Wechsel der
     * Pulsphase: Sonst reisst er in dem Moment auf, in dem der Sturm beginnt.
     */
    static float sturm(float staerke) {
        float r = Mth.clamp(ServerWerte.staerkeRuhe(), 0f, 0.99f);
        return Mth.clamp((staerke - r) / (1f - r), 0f, 1f);
    }

    /** Uebergang zwischen zwei Entfernungen: gleiche Schritte aendern die Sicht um den gleichen Faktor. */
    static float weite(float k, float von, float bis) {
        return (float) Math.exp(Mth.lerp(Mth.clamp(k, 0f, 1f), Math.log(Math.max(1f, von)), Math.log(Math.max(1f, bis))));
    }

    /** Wendet alle Ziele nacheinander auf den normalen Nebel an. Laenger als vorher wird die Sicht dabei nie. */
    static Weite anwenden(Weite normal, boolean fern, List<Ziel> ziele) {
        float ende = normal.ende(), beginn = normal.start() / Math.max(1f, ende);
        for (Ziel z : ziele) {
            ende = fern ? weite(z.staerke(), ende, Math.min(ende, z.bloecke())) : ende * z.anteil();
            beginn = Mth.lerp(Mth.clamp(z.staerke(), 0f, 1f), beginn, Math.min(beginn, z.beginn()));
        }
        ende = Math.max(ende, Math.min(MINDESTENS, normal.ende()));
        return new Weite(ende * beginn, ende);
    }

    private static List<Ziel> ziele() {
        List<Ziel> l = new ArrayList<>(3);
        // In der Arena gilt nur ihr eigener Dunst, dazu die Debuffs: Im Schneesturm waere der Boss sonst nicht zu sehen
        Ziel[] event = arena() ? new Ziel[]{ArenaHimmel.nebel()} : new Ziel[]{WinterClient.nebel(), AscheClient.nebel(), SturmClient.nebel(), WucherungClient.nebel(), NachtClient.nebel()};
        for (Ziel z : event) if (z != null && z.staerke() > 0.001f) l.add(z);
        for (Ziel z : new Ziel[]{WucherungClient.schleierNebel(), NachtClient.schlaflosNebel()}) if (z != null && z.staerke() > 0.001f) l.add(z);
        return l;
    }

    private static boolean arena() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == Arena.DIMENSION;
    }

    /** Normale Sichtweite in Bloecken, Grundlage fuer Debuffs, die sie verkuerzen. */
    static float normaleSicht() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16f;
    }

    private static boolean fernsicht() {
        return dhBereit && !Shader.aktiv(tick) && DhNebel.zeigt();
    }

    /** Nebel fuer die Fernsicht in diesem Bild, null ohne Event. */
    @Nullable
    static Weite fern() {
        if (!fernsicht()) return null;
        List<Ziel> z = ziele();
        if (z.isEmpty()) return null;
        Weite w = anwenden(DhNebel.normal(), true, z);
        return arena() ? ArenaHimmel.blind(w) : w;
    }

    /** Stufe der Texturvarianten hat gewechselt: Die Fernsicht muss ihre gespeicherten Farben neu holen. */
    static void fernsichtErneuern() {
        if (dhBereit) DhNebel.erneuern();
    }

    // ------------------------------------------------------------------ Spiel

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        tick++;
        if (!dhBereit) return;
        if (ziele().isEmpty() || !fernsicht()) DhNebel.nahnebel(false);
        ClientLevel level = Minecraft.getInstance().level;
        DhNebel.ohneWolken(level != null && level.effects() instanceof NachtEffekte && NachtEffekte.ohneWolken());
    }

    /** Spaet, damit andere Mods ihre Werte vorher setzen: Das Event hat das letzte Wort. */
    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true)
    public static void onFog(ViewportEvent.RenderFog e) {
        if (e.getType() != FogType.NONE || geblendet(e.getCamera())) return;
        List<Ziel> ziele = ziele();
        if (ziele.isEmpty()) return;
        if (e.getMode() == FogRenderer.FogMode.FOG_SKY) {
            e.setNearPlaneDistance(0f);
            e.setFarPlaneDistance(anwenden(new Weite(0f, e.getFarPlaneDistance()), false, ziele).ende());
        } else {
            Weite normal = new Weite(Math.max(0f, e.getNearPlaneDistance()), e.getFarPlaneDistance());
            Weite w = normal;
            if (fernsicht()) {
                DhNebel.nahnebel(true);
                w = anwenden(DhNebel.normal(), true, ziele);
                // Wer den nahen Nebel in DH selbst eingeschaltet hat, behaelt ihn mindestens
                if (DhNebel.nahnebelGewollt()) w = new Weite(Math.min(w.start(), normal.start()), Math.min(w.ende(), normal.ende()));
            } else {
                w = anwenden(normal, false, ziele);
            }
            if (arena()) w = ArenaHimmel.blind(w);
            e.setNearPlaneDistance(w.start());
            e.setFarPlaneDistance(w.ende());
            zuletzt = w;
        }
        e.setCanceled(true);
    }

    /** Blindheit und Dunkelheit haben ihren eigenen, viel dichteren Nebel. */
    static boolean geblendet(Camera c) {
        return c.getEntity() instanceof LivingEntity l && (l.hasEffect(MobEffects.BLINDNESS) || l.hasEffect(MobEffects.DARKNESS));
    }

    /**
     * Mischt die Nebelfarbe eines Events ein. Nachts wird sie dunkel wie der normale Nebel (sonst leuchtet der
     * Schneesturm, der meist nachts tobt), bleibt aber etwas heller als der schwarze Himmel.
     */
    static void toenen(ViewportEvent.ComputeFogColor e, float k, float r, float g, float b) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            float sonne = Mth.clamp(Mth.cos(level.getTimeOfDay((float) e.getPartialTick()) * Mth.TWO_PI) * 2f + 0.5f, 0.12f, 1f);
            Vec3 c = level.effects().getBrightnessDependentFogColor(new Vec3(r, g, b), sonne);
            r = (float) c.x;
            g = (float) c.y;
            b = (float) c.z;
        }
        e.setRed(Mth.lerp(k, e.getRed(), r));
        e.setGreen(Mth.lerp(k, e.getGreen(), g));
        e.setBlue(Mth.lerp(k, e.getBlue(), b));
    }

    /** Fuer die F3-Zeilen. */
    static String debug() {
        return ziele().isEmpty() ? "Nebel aus" : String.format("Nebel %.0f bis %.0f Bloecke, Fernsicht %s", zuletzt.start(), zuletzt.ende(), fernsicht() ? "ja" : "nein");
    }
}
