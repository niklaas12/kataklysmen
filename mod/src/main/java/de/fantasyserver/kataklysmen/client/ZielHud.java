package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Map;

/**
 * Unter dem Fadenkreuz des Spielers, der gerade Ziel einer Aufgabe ist: was hilft und wie viel Zeit bleibt. Der Kreis um
 * seine Fuesse liegt beim Geradeausschauen ausserhalb des Bilds, das Sinnbild ueber seinem Kopf sehen nur die anderen.
 */
public final class ZielHud {
    private static final int BREIT = 72;

    private ZielHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2 + 16;
        for (Map.Entry<KampfEffekt, Float> z : BodenZeichen.zieleVon(mc.player.getId(), delta.getGameTimeDeltaPartialTick(false))) {
            boolean blocken = z.getKey().b() > 0;
            int farbe = 0xFF000000 | z.getKey().farbe();
            String boss = ArenaHimmel.letzterBoss();
            Component text = blocken || boss == null ? Component.translatable(blocken ? "kataklysmen.ziel.blocken" : "kataklysmen.ziel.buffen")
                    : Component.translatable("kataklysmen.ziel.buffen." + boss);
            g.drawString(mc.font, text, x - mc.font.width(text) / 2, y, farbe, true);
            int links = x - BREIT / 2, oben = y + 11;
            g.fill(links - 1, oben - 1, links + BREIT + 1, oben + 4, 0xC0101014);
            g.fill(links, oben, links + Math.round(BREIT * (1 - z.getValue())), oben + 3, farbe);
            y += 20;
        }
    }
}
