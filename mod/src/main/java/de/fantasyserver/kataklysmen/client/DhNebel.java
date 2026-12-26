package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiFogFalloff;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import com.seibel.distanthorizons.api.interfaces.config.client.IDhApiFogConfig;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeFogRenderEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockColorOverrideEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockStateWrapperCreatedEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiMutableFogRenderParam;
import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Anbindung an Distant Horizons (Abschnitt 10), nur ueber dessen API. Die Klasse wird nur geladen, wenn DH installiert ist
 * (weiche Abhaengigkeit), die Rechnung steht in {@link Nebel}.
 * <ul>
 * <li>Fernnebel: {@code DhApiBeforeFogRenderEvent} setzt je Bild Beginn, Ende und Farbe.</li>
 * <li>Naher Nebel: DH schaltet ihn ab. {@link #nahnebel} hebt das ueber die API auf, solange ein Event Nebel braucht. Der
 * API-Wert liegt ueber der Einstellung des Spielers und wird nie gespeichert. DH loescht ihn selbst nach jedem Bild.</li>
 * <li>Farben: Gras und Laub fragt DH ueber die normalen Block-Farben ab ({@link Toenung}), alle anderen Bloecke mit
 * Texturvariante bekommen ihre Farbe aus {@link Fernfarben}. DH merkt sich beides, bis {@link #erneuern} es verwirft.</li>
 * </ul>
 */
final class DhNebel {
    /** Dichte, mit der DHs Kurve (1 - e^-(x * Dichte)^2) der Nebelkurve des nahen Gelaendes am naechsten kommt (hoechstens 5 % daneben). */
    private static final float DICHTE = 1.8f;

    private static final Map<Block, Bewuchs.Art> ARTEN = new ConcurrentHashMap<>();
    private static boolean gesetzt, wolkenlos;

    private DhNebel() {}

    static void anbinden() {
        try {
            // Aeltere Versionen kennen den Aufruf in nahnebel() nicht: hier merken, nicht erst beim Zeichnen
            IDhApiConfigValue.class.getMethod("setValue", Object.class, String.class);
            DhApi.events.bind(DhApiBeforeFogRenderEvent.class, new Fernnebel());
            DhApi.events.bind(DhApiBlockStateWrapperCreatedEvent.class, new Freigabe());
            DhApi.events.bind(DhApiBlockColorOverrideEvent.class, new Farbe());
            Nebel.dhBereit();
            Kataklysmen.LOGGER.info("Kataklysmen: Distant Horizons {} angebunden (Nebel und Farben der Fernsicht).", DhApi.getModVersion());
        } catch (Throwable t) {
            Kataklysmen.LOGGER.warn("Distant Horizons gefunden, aber die API passt nicht ({}). Fernsicht ohne Event-Nebel.", t.toString());
        }
    }

    // ------------------------------------------------------------------ Einstellungen

    private static IDhApiFogConfig nebel() {
        return DhApi.Delayed.configs.graphics().fog();
    }

    /** Zeichnet DH gerade eine Fernsicht? */
    static boolean zeigt() {
        IDhApiConfig c = DhApi.Delayed.configs;
        return c != null && Boolean.TRUE.equals(c.graphics().renderingEnabled().getValue());
    }

    /** Fernsicht in Bloecken: Darauf beziehen sich DHs Nebelwerte. */
    private static float sicht() {
        return Math.max(1, DhApi.Delayed.configs.graphics().chunkRenderDistance().getValue()) * 16f;
    }

    /** DHs eigener Nebel nach den Einstellungen des Spielers, umgerechnet auf die Kurve mit {@link #DICHTE}. */
    static Nebel.Weite normal() {
        float s = sicht();
        if (!Boolean.TRUE.equals(nebel().enableDhFog().getValue())) return new Nebel.Weite(s, 2 * s);
        float start = nebel().farFog().farFogStartDistance().getValue(), laenge = Math.max(0.01f, nebel().farFog().farFogEndDistance().getValue() - start);
        float dichte = Math.max(0.1f, nebel().farFog().farFogDensity().getValue());
        laenge *= switch (nebel().farFog().farFogFalloff().getValue()) {
            case EXPONENTIAL_SQUARED -> DICHTE / dichte;
            // gleiche Entfernung bis zum halben Nebel: ln 2 / dichte gegenueber sqrt(ln 2) / DICHTE
            case EXPONENTIAL -> 0.693f / dichte * DICHTE / 0.833f;
            default -> 1f;
        };
        return new Nebel.Weite(start * s, (start + laenge) * s);
    }

    /** Hat der Spieler den nahen Nebel in DH selbst eingeschaltet? */
    static boolean nahnebelGewollt() {
        return Boolean.TRUE.equals(nebel().enableVanillaFog().getTrueValue());
    }

    /**
     * Naher Nebel an, solange ein Event ihn braucht, danach gilt wieder die Einstellung des Spielers. DH setzt den Wert beim
     * Zeichnen jedes Bildes zurueck (IgnoredDimensionCsvHandler), einmal einschalten reicht deshalb nicht: {@link Nebel#onFog}
     * ruft das in jedem Bild auf, unmittelbar bevor DH den Wert liest.
     */
    static void nahnebel(boolean an) {
        if (DhApi.Delayed.configs == null || !an && !gesetzt) return;
        gesetzt = an;
        if (an) nebel().enableVanillaFog().setValue(true, "Kataklysmen");
        else nebel().enableVanillaFog().clearValue();
    }

    /**
     * DH zeichnet eigene Wolken, auch wenn sie im Spiel ausgeschaltet sind. In der Arena und in der Ewigen Nacht gibt es keine,
     * danach gilt wieder die Einstellung des Spielers.
     */
    static void ohneWolken(boolean an) {
        if (DhApi.Delayed.configs == null || an == wolkenlos) return;
        wolkenlos = an;
        IDhApiConfigValue<Boolean> w = DhApi.Delayed.configs.graphics().genericRendering().cloudRenderingEnabled();
        if (an) w.setValue(false, "Kataklysmen");
        else w.clearValue();
    }

    /** Verwirft die gebaute Fernsicht: Sie entsteht in ein paar Sekunden mit den aktuellen Farben neu. */
    static void erneuern() {
        if (DhApi.Delayed.renderProxy == null) return;
        try {
            DhApi.Delayed.renderProxy.clearRenderDataCache();
        } catch (Throwable t) {
            Kataklysmen.LOGGER.warn("Distant Horizons: Fernsicht nicht erneuert ({})", t.toString());
        }
    }

    // ------------------------------------------------------------------ Ereignisse von DH

    static final class Fernnebel extends DhApiBeforeFogRenderEvent {
        @Override
        public void beforeRender(DhApiCancelableEventParam<EventParam> e) {
            DhApiMutableFogRenderParam p = e.value.getFogRenderParam();
            // Unter Wasser oder geblendet deckt DH die ganze Fernsicht zu (Mindestdichte 1): so lassen
            if (p.getFarFogMinThickness() >= 1f) return;
            Nebel.Weite w = Nebel.fern();
            if (w == null) return;
            float s = sicht();
            p.setFarFogFalloff(EDhApiFogFalloff.EXPONENTIAL_SQUARED);
            p.setFarFogDensity(DICHTE);
            p.setFarFogStartPercent(w.start() / s);
            p.setFarFogEndPercent(w.ende() / s);
            p.setFarFogMinThickness(0f);
            p.setFarFogMaxThickness(1f);
            // Farbe des nahen Nebels, dort ist die Stimmung des Events schon eingemischt
            float[] c = RenderSystem.getShaderFogColor();
            p.setFogColor(new Color(Mth.clamp(c[0], 0f, 1f), Mth.clamp(c[1], 0f, 1f), Mth.clamp(c[2], 0f, 1f)));
        }
    }

    /** DH fragt nur fuer freigegebene Bloecke nach der Farbe: Das sind die mit Texturvariante. */
    static final class Freigabe extends DhApiBlockStateWrapperCreatedEvent {
        @Override
        public void blockStateWrapperCreated(DhApiEventParam<EventParam> e) {
            if (!(e.value.getBlockStateWrapper().getWrappedMcObject() instanceof BlockState s)) return;
            Bewuchs.Art art = KataklysmenClient.overlayArt(s.getBlock());
            if (art == null) return;
            ARTEN.put(s.getBlock(), art);
            e.value.setAllowApiColorOverride(true);
        }
    }

    /** Laeuft auf den Threads von DH, fuer jede Saeule der Fernsicht. */
    static final class Farbe extends DhApiBlockColorOverrideEvent {
        @Override
        public void onBlockColorOverridden(DhApiEventParam<EventParam> e) {
            EventParam p = e.value;
            if (!(p.getBlockStateWrapper().getWrappedMcObject() instanceof BlockState s)) return;
            Bewuchs.Art art = ARTEN.get(s.getBlock());
            int d = art == null ? 0 : Fernfarben.decke(art, s.is(Blocks.DIRT));
            if (d == 0) return;
            float k = (d >>> 24) / 255f;
            p.setColor(Math.round(Mth.lerp(k, p.getRed(), d >> 16 & 255)), Math.round(Mth.lerp(k, p.getGreen(), d >> 8 & 255)), Math.round(Mth.lerp(k, p.getBlue(), d & 255)));
        }
    }
}
