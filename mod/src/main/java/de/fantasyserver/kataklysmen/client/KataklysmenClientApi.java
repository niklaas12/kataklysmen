package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import org.jetbrains.annotations.Nullable;

/**
 * Client-Seite der Schnittstelle fuer andere Mods (nur auf dem Client aufrufen). Liefert, was der Server an diesen
 * Spieler schickt, fuer eigene Optik oder Sounds. Server-Seite: {@link de.fantasyserver.kataklysmen.api.KataklysmenApi}.
 */
public final class KataklysmenClientApi {
    private KataklysmenClientApi() {}

    /**
     * @param event       sichtbares Event (Vorzeichen, Ausbruch, Abklingen), sonst null
     * @param staerke     Staerke 0-1, weich ueberblendet
     * @param draussen    Staerke unter freiem Himmel (drinnen schwaecher)
     * @param sturm       Pulsphase Sturm
     * @param naehe       Naehe zum Riss 0-1 (nur Oberwelt)
     * @param hinweis     Hinweisstaerke 0-1
     * @param hinweisYaw  Richtung zum Riss als Minecraft-Gierwinkel, NaN = keine
     * @param texturStufe Texturvarianten 0-2
     */
    public record Info(@Nullable EventType event, Phase phase, float staerke, float draussen, boolean sturm, float naehe,
                       float hinweis, float hinweisYaw, int texturStufe) {}

    public static Info info() {
        return new Info(ClientState.event(), ClientState.phase(), ClientState.strength(), ClientState.outdoorStrength(),
                ClientState.storm(), ClientState.near(), ClientState.hint(), ClientState.hintYaw(), ClientState.textureStage());
    }

    /** Debuff-Fortschritt des eigenen Spielers (wie im HUD). */
    public static float debuff(DebuffType type) {
        return ClientState.debuff(type);
    }
}
