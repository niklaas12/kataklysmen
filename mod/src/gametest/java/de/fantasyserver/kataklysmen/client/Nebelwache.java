package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.systems.RenderSystem;
import de.fantasyserver.kataklysmen.Kataklysmen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

/**
 * Nur im unsichtbaren Client (werkzeuge/sicht.sh): misst in jedem Bild, ob das nahe Gelaende wirklich den Nebel bekommt, den
 * {@link Nebel} fuer die Fernsicht berechnet. Auf Bildern sieht man das nicht sicher, weil Distant Horizons den Rand des
 * nahen Gelaendes ueberblendet.
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class Nebelwache {
    private static int bilder, falsch, geblendet;
    private static float dichtester = Float.MAX_VALUE;
    private static String beispiel = "";

    private Nebelwache() {}

    @SubscribeEvent
    public static void nachWesen(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Nebel.Weite soll = Nebel.fern();
        if (soll == null) return;
        float start = RenderSystem.getShaderFogStart(), ende = RenderSystem.getShaderFogEnd();
        // Bei Dunkelheit und Blindheit bleibt der dichte Nebel von Vanilla, und Distant Horizons deckt die Fernsicht ganz zu
        if (Nebel.geblendet(e.getCamera())) {
            geblendet++;
            dichtester = Math.min(dichtester, ende);
            return;
        }
        bilder++;
        if (Math.abs(start - soll.start()) <= 1f && Math.abs(ende - soll.ende()) <= 1f) return;
        falsch++;
        beispiel = String.format(", zuletzt %.0f bis %.0f statt %.0f bis %.0f", start, ende, soll.start(), soll.ende());
    }

    @SubscribeEvent
    public static void amEnde(GameShuttingDownEvent e) {
        if (bilder == 0) return;
        // Ein einzelnes Bild darf beim Wechsel der Welt danebenliegen
        String was = falsch * 100 > bilder ? "Fehler: naher Nebel" : "Naher Nebel";
        String blind = geblendet == 0 ? "" : String.format(", dazu %d Bilder geblendet (Sicht bis %.0f Bloecke)", geblendet, dichtester);
        Kataklysmen.LOGGER.info("Vorschau: {} in {} von {} Bildern anders als in der Fernsicht{}{}", was, falsch, bilder, falsch == 0 ? "" : beispiel, blind);
    }
}
