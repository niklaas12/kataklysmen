package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.debuff.DebuffType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * HUD-Overlay der Debuffs mit Stufen (Abschnitt 5): links mittig, je Debuff Name, Stufenname und Stufen-Kaestchen,
 * das aktuelle Kaestchen fuellt sich mit dem Wert. Platzhalter-Optik aus Text und Flaechen, Icons entstehen separat.
 */
public final class DebuffHud {
    private static final int[] COLOR = {0xFF8FD3FF, 0xFFFF8A3D, 0xFFB7A6FF, 0xFFE8E25A, 0xFF8E7BB8};

    private DebuffHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        int max = Math.max(1, ClientState.maxStage());
        int shown = 0;
        for (DebuffType t : DebuffType.values()) if (ClientState.debuff(t) > 0.01f) shown++;
        if (shown == 0) return;
        int y = g.guiHeight() / 2 - shown * 11;
        for (DebuffType t : DebuffType.values()) {
            float v = ClientState.debuff(t);
            if (v <= 0.01f) continue;
            int stage = (int) Math.floor(v + 1e-4f);
            String stageKey = t.translationKey() + "." + stage;
            Component label = Component.translatable(t.translationKey()).append(": ")
                    .append(stage > 0 && I18n.exists(stageKey) ? Component.translatable(stageKey) : Component.translatable("kataklysmen.debuff.stufe", stage));
            int color = COLOR[t.ordinal() % COLOR.length];
            g.drawString(font, label, 4, y, color, true);
            int bx = 4, by = y + 10;
            for (int i = 0; i < max; i++) {
                int x0 = bx + i * 9;
                g.fill(x0, by, x0 + 8, by + 3, 0x80000000);
                float fill = Math.max(0f, Math.min(1f, v - i));
                if (fill > 0f) g.fill(x0, by, x0 + Math.round(8 * fill), by + 3, color);
            }
            y += 22;
        }
        // Damit man sieht, dass der Raum dicht ist
        if (ClientState.schutz() > 0) g.drawString(font, Component.translatable("kataklysmen.schutz." + ClientState.schutz()), 4, y, 0xFF9BE59B, true);
    }
}
