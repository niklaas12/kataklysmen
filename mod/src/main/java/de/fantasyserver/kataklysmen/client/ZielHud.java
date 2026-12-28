package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.systems.RenderSystem;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.net.AufgabeAnzeige;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Unter dem Fadenkreuz: jede Aufgabe, die gerade laeuft, mit Sinnbild, was zu tun ist, Restzeit und Treffern. Blocken und
 * Buffen sieht nur, wen es angeht, alle anderen sehen das Zeichen ueber dessen Kopf ({@link BodenZeichen}). Beim Nahkampf
 * zeigt ein Pfeil zur naechsten Stelle, ueber ihr steht ein Schwert.
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class ZielHud {
    private static final int BREIT = 90, HOCH = 20, BILD = 14, NACH = 24;
    private static final int GELB = 0xFFD75E, BLAU = 0x6FD3FF;

    private static final String[] SCHILD = {"XXXXXXX", "X  X  X", "X  X  X", "XXXXXXX", "X  X  X", " X X X ", "  XXX  "};
    private static final String[] KREUZ = {"  XXX  ", "  XXX  ", "XXXXXXX", "XXXXXXX", "XXXXXXX", "  XXX  ", "  XXX  "};
    private static final String[] BOGEN = {" XXX  X", "    XX ", "    XX ", "   X  X", "  X   X", " X    X", "X      "};
    private static final String[] FLASCHE = {"  XXX  ", "   X   ", "  X X  ", " X   X ", "XXXXXXX", "XXXXXXX", " XXXXX "};
    private static final String[] SCHWERT = {"     XX", "    XXX", "   XXX ", "X XXX  ", " XXX   ", " XXX   ", "X   X  "};
    private static final String[] PFEILE = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};

    private static final class Zeile {
        AufgabeAnzeige a;
        int alter;

        float rest(float pt) {
            return Mth.clamp((a.rest() - alter - pt) / Math.max(1, a.gesamt()), 0, 1);
        }

        boolean laeuft() {
            return a.stand() == AufgabeAnzeige.Stand.LAEUFT;
        }
    }

    private static final List<Zeile> ZEILEN = new ArrayList<>();

    private ZielHud() {}

    public static void accept(AufgabeAnzeige a) {
        Zeile z = ZEILEN.stream().filter(x -> x.a.nr() == a.nr() && x.a.boss().equals(a.boss()) && x.laeuft()).findFirst().orElse(null);
        if (z == null) {
            if (a.stand() != AufgabeAnzeige.Stand.LAEUFT) return;
            ZEILEN.add(z = new Zeile());
        }
        z.a = a;
        z.alter = 0;
        if (a.stand() == AufgabeAnzeige.Stand.ABGEBROCHEN) ZEILEN.remove(z);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post ev) {
        if (Minecraft.getInstance().isPaused()) return;
        // Etwas Nachsicht am Ende: Das Ergebnis kommt mit der Verzoegerung der Leitung
        ZEILEN.removeIf(z -> ++z.alter > (z.laeuft() ? z.a.rest() + 20 : z.a.aufgabe() == Aufgabe.DEBUFFEN ? 3 * NACH : NACH));
    }

    @SubscribeEvent
    public static void raus(ClientPlayerNetworkEvent.LoggingOut e) {
        ZEILEN.clear();
    }

    /** Eine Stelle, auf die man gerade schlagen muss, und der verstrichene Anteil der Zeit. */
    record Stelle(Entity ort, float anteil) {}

    static List<Stelle> stellen(float pt) {
        Minecraft mc = Minecraft.getInstance();
        List<Stelle> r = new ArrayList<>();
        if (mc.level != null) for (Zeile z : ZEILEN) if (z.laeuft()) for (int id : z.a.orte()) {
            Entity e = mc.level.getEntity(id);
            if (e != null && e.isAlive()) r.add(new Stelle(e, 1 - z.rest(pt)));
        }
        return r;
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || ZEILEN.isEmpty()) return;
        // Schrift am Bildschirm nimmt den Nebel der Welt an: Unter "Dunkelheit" waere der Hinweis kaum zu lesen
        float nebel = RenderSystem.getShaderFogStart();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        zeichnen(g, mc, delta.getGameTimeDeltaPartialTick(false));
        g.flush();
        RenderSystem.setShaderFogStart(nebel);
    }

    private static void zeichnen(GuiGraphics g, Minecraft mc, float pt) {
        int y = g.guiHeight() / 2 + 28;
        for (Zeile z : ZEILEN) {
            AufgabeAnzeige a = z.a;
            if (a.ziel() >= 0 && a.ziel() != mc.player.getId()) continue;
            int farbe = 0xFF000000 | farbe(a.aufgabe());
            Component text = Component.translatable("kataklysmen.ziel." + a.aufgabe().id() + (a.aufgabe() == Aufgabe.BLOCKEN ? "" : "." + a.boss()));
            String stand = a.benoetigt() > 1 ? "  " + Math.min(a.fortschritt(), a.benoetigt()) + "/" + a.benoetigt() : "";
            if (z.laeuft()) stand += wegweiser(mc, a);
            else {
                boolean gut = a.stand() == AufgabeAnzeige.Stand.GESCHAFFT;
                farbe = gut ? 0xFF7CFF6B : 0xFFFF3030;
                text = !gut && a.aufgabe() == Aufgabe.DEBUFFEN ? Component.translatable("kataklysmen.ziel.panzer_hart") : Component.translatable(gut ? "kataklysmen.ziel.geschafft" : "kataklysmen.ziel.verfehlt", Component.translatable("kataklysmen.aufgabe." + a.aufgabe().id()));
                stand = "";
            }
            int textBreit = mc.font.width(text), breit = BILD + 5 + Math.max(BREIT, textBreit + mc.font.width(stand));
            int x = (g.guiWidth() - breit) / 2, tx = x + BILD + 5;
            g.fill(x - 3, y - 2, x + breit + 3, y + HOCH - 4, 0xB0101014);
            bild(g, bild(a.aufgabe()), x, y, farbe);
            g.drawString(mc.font, text, tx, y, 0xFFFFFFFF, true);
            g.drawString(mc.font, stand, tx + textBreit, y, farbe, true);
            int lang = breit - BILD - 5;
            g.fill(tx, y + 11, tx + lang, y + 14, 0xFF303038);
            g.fill(tx, y + 11, tx + (z.laeuft() ? Math.round(lang * z.rest(pt)) : lang), y + 14, farbe);
            y += HOCH;
        }
    }

    /** Richtung und Entfernung zur naechsten Stelle, dahinter, ob sie deutlich hoeher oder tiefer liegt. */
    private static String wegweiser(Minecraft mc, AufgabeAnzeige a) {
        Entity nah = null;
        for (int id : a.orte()) {
            Entity e = mc.level.getEntity(id);
            if (e != null && (nah == null || mc.player.distanceToSqr(e) < mc.player.distanceToSqr(nah))) nah = e;
        }
        if (nah == null) return "";
        Vec3 d = nah.position().subtract(mc.player.position());
        double yaw = Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
        int i = Math.floorMod(Math.round((float) Mth.wrapDegrees(yaw - mc.player.getYRot()) / 45f), 8);
        int weit = Math.max(0, (int) Math.round(d.horizontalDistance() - nah.getBbWidth() / 2));
        return "  " + PFEILE[i] + " " + weit + " m" + (d.y > 3 ? " \u25B2" : d.y < -3 ? " \u25BC" : "");
    }

    private static int farbe(Aufgabe a) {
        return switch (a) {
            case BLOCKEN -> Telegraph.ROT;
            case BUFFEN -> Telegraph.VIOLETT;
            case NAHKAMPF -> Telegraph.GRUEN;
            case FERNKAMPF -> GELB;
            case DEBUFFEN -> BLAU;
        };
    }

    private static String[] bild(Aufgabe a) {
        return switch (a) {
            case BLOCKEN -> SCHILD;
            case BUFFEN -> KREUZ;
            case NAHKAMPF -> SCHWERT;
            case FERNKAMPF -> BOGEN;
            case DEBUFFEN -> FLASCHE;
        };
    }

    private static void bild(GuiGraphics g, String[] b, int x, int y, int farbe) {
        for (int i = 0; i < b.length; i++) for (int j = 0; j < b[i].length(); j++)
            if (b[i].charAt(j) != ' ') g.fill(x + j * 2, y + i * 2, x + j * 2 + 2, y + i * 2 + 2, farbe);
    }
}
