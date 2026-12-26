package de.fantasyserver.kataklysmen.api;

import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Momentaufnahme des Kataklysmen-Zustands (Server). Unveraenderlich, bei jedem {@link KataklysmenApi#info} neu.
 *
 * @param event           laufendes Event ab den Vorzeichen (WARNING, ACTIVE, FADING), sonst null
 * @param phase           Zustand des Ablaufs
 * @param staerke         Staerke 0-1 der Effekte (Pulsphasen, Vorzeichen, Abklingen)
 * @param pulsSturm       Pulsphase: true = Sturm/Hitzewelle/Bluete/Finsternis, false = Ruhe
 * @param laufzeitTicks   Online-Ticks seit dem Ausbruch (nur ACTIVE)
 * @param hoechstdauerTicks Hoechstdauer eines Events in Online-Ticks
 * @param hinweis         Hinweisstaerke 0-1 auf den Riss (nur ACTIVE)
 * @param riss            Position des Risses in der Oberwelt (y = Integer.MIN_VALUE: Hoehe noch offen), sonst null
 * @param bossKampf       Arena-Slot belegt (Bosskampf laeuft oder wartet)
 * @param texturStufe     Texturvarianten 0 aus, 1 leicht, 2 voll
 * @param kalenderGehalten Jahreszeit wird festgehalten
 * @param jahreszeit      aktuelle Jahreszeit (0 Fruehling, 1 Sommer, 2 Herbst, 3 Winter)
 * @param omen            vorgemerktes Omen, sonst null
 * @param cooldownTicks   restliche Zufallszeit in Online-Ticks (nur COOLDOWN, sonst -1)
 */
public record EventInfo(@Nullable EventType event, Phase phase, float staerke, boolean pulsSturm, long laufzeitTicks,
                        long hoechstdauerTicks, float hinweis, @Nullable BlockPos riss, boolean bossKampf, int texturStufe,
                        boolean kalenderGehalten, int jahreszeit, @Nullable EventType omen, long cooldownTicks) {

    /** Laeuft gerade der Ausbruch (Phase ACTIVE)? */
    public boolean aktiv() {
        return phase == Phase.ACTIVE && event != null;
    }

    /** Laeuft gerade der Ausbruch genau dieses Events? */
    public boolean aktiv(EventType type) {
        return aktiv() && event == type;
    }
}
