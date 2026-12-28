package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.systems.RenderSystem;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.weather.Schneedecke;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Client-Visuals des Ewigen Winters (Abschnitt 9 und 10). Alles haengt am Staerke-Regler (Ruhe = dichter, stiller
 * Schneefall, Sturm = voller Blizzard), unter Daechern abgeschwaecht, mit den Spieleroptionen fuer Partikel.
 * <ul>
 * <li>Waagrecht fliegende Schneeflocken, Boeen in Wellen, wechselnde Windrichtung, Verwehungen am Boden.</li>
 * <li>Weisser Nebel: im Sturm sehr kurze Sicht, in der Ruhe maessig, nah und fern gleich ({@link Nebel}).</li>
 * <li>Fast kein Sonnenlicht: grau-blaeuliche Stimmung ueber Nebelfarbe und Vollbild-Filter (im Shader-Modus staerker).
 * Eine eigene Himmelsfarbe gibt es in NeoForge 1.21.1 nicht als Event, der dichte Nebel deckt den Himmel ab.</li>
 * <li>Frost an den Bildschirmraendern, waechst mit der Unterkuehlung (Vanilla-Textur des Pulverschnee-Rands).</li>
 * <li>Atemwolken bei allen Spielern, heulender Wind mit Richtung.</li>
 * <li>Hinweis (Abschnitt 7): Wind und Schnee kommen aus der Richtung des Risses, der Wind ist von dort hoerbar. Je
 * naeher, desto gleichmaessiger und staerker.</li>
 * <li>Sprintsperre ab Unterkuehlt auch auf dem Client, damit der Spieler nicht ruckelt.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class WinterClient {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final ResourceLocation FROST_RAND = ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");

    private static int tick;
    private static float basisYaw = RANDOM.nextFloat() * 360f, windYaw = basisYaw;
    private static float boe;
    private static float frost;
    @Nullable private static WindSound wind;

    private WinterClient() {}

    static boolean aktiv() {
        return ClientState.event() == EventType.EWIGER_WINTER && ClientState.strength() > 0.01f;
    }

    /** Richtung, in die der Wind weht (Gierwinkel). */
    public static float windYaw() {
        return windYaw;
    }

    static Vec3 windDir() {
        return new Vec3(-Mth.sin(windYaw * Mth.DEG_TO_RAD), 0, Mth.cos(windYaw * Mth.DEG_TO_RAD));
    }

    /** Hinweis-Zug 0-1: Wind kommt aus der Richtung des Risses, naeher = gleichmaessiger. */
    private static float zug() {
        return ClientState.zug();
    }

    @SubscribeEvent
    public static void onTickPre(ClientTickEvent.Pre e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        if ((int) Math.floor(ClientState.debuff(DebuffType.UNTERKUEHLUNG) + 1e-4f) >= ServerWerte.sprintGesperrtAb()) {
            Minecraft.getInstance().options.keySprint.setDown(false);
            if (p.isSprinting()) p.setSprinting(false);
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        tick++;
        float ziel = mc.player == null ? 0f : Mth.clamp(ClientState.debuff(DebuffType.UNTERKUEHLUNG) / Math.max(1, ClientState.maxStage()), 0f, 1f);
        frost += (ziel - frost) * 0.03f;
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (tick % 20 == 0) decke(mc);
        if (!aktiv()) {
            if (wind != null) wind.ziel = 0f;
            return;
        }
        float s = ClientState.strength();
        float aussen = ClientState.outdoorStrength();
        boolean sturm = ClientState.storm();

        // Wind: pendelt, kommt aber immer aus der Richtung des Risses
        float z = zug();
        basisYaw += (RANDOM.nextFloat() - 0.5f) * (sturm ? 3f : 1.2f) * (1f - 0.7f * z);
        if (tick % 600 == 0 && RANDOM.nextFloat() < 0.5f) basisYaw += (RANDOM.nextFloat() - 0.5f) * 120f;
        windYaw = ClientState.vomRiss(mc.player.getX(), mc.player.getZ(), basisYaw);
        float welle = Mth.sin(tick * 0.05f) * 0.6f + Mth.sin(tick * 0.13f + 0.7f) * 0.4f;
        boe = (sturm ? 0.45f : 0.1f) + (sturm ? 0.55f : 0.15f) * Math.max(0f, welle) * (1f - 0.4f * z) + 0.2f * z;

        schnee(mc.level, mc.player, s, sturm);
        atem(mc.level, mc.player);
        windGeraeusch(mc, aussen * (0.3f + 0.7f * boe));
    }

    /** Mittlere Schneehoehe beim letzten Neuzeichnen und in der letzten Sekunde, dazu die Sekunden ohne Veraenderung. */
    private static int gezeichnet = -1, zuletzt = -1, still;
    private static boolean deckeWacht;

    /**
     * Die Schneedecke waechst und taut (weather/Schneedecke): Ecliptic Seasons zeichnet dabei nur die Abschnitte um den Spieler und
     * zufaellige neu. Damit das Land gleichmaessig weiss wird, werden hier alle geladenen Abschnitte neu gebaut, in vier Schritten.
     */
    private static void decke(Minecraft mc) {
        if (ClientState.winter() && !deckeWacht) {
            deckeWacht = true;
            gezeichnet = zuletzt = -1;
        }
        if (!deckeWacht) return;
        int jetzt = Schneedecke.mittel(mc.level);
        if (jetzt < 0) return;
        if (gezeichnet < 0) gezeichnet = jetzt;
        still = jetzt == zuletzt ? still + 1 : 0;
        zuletzt = jetzt;
        if (Math.abs(jetzt - gezeichnet) >= 25 || jetzt != gezeichnet && still == 8) {
            gezeichnet = jetzt;
            abschnitteErneuern(mc);
        }
        // Nach dem Event bleibt die Wache, bis alles getaut ist und sich nichts mehr aendert
        if (!ClientState.winter() && still > 120) deckeWacht = false;
    }

    private static void abschnitteErneuern(Minecraft mc) {
        int weit = mc.options.getEffectiveRenderDistance(), cx = mc.player.chunkPosition().x, cz = mc.player.chunkPosition().z;
        for (int x = cx - weit; x <= cx + weit; x++)
            for (int z = cz - weit; z <= cz + weit; z++) {
                var c = mc.level.getChunkSource().getChunk(x, z, false);
                if (c == null) continue;
                // Schnee liegt nur unter freiem Himmel: Alles tief unter der Oberflaeche bleibt, wie es ist
                int tief = Integer.MAX_VALUE;
                for (int i = 0; i < 16; i += 5) for (int j = 0; j < 16; j += 5) tief = Math.min(tief, c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, i, j));
                for (int y = Math.max(mc.level.getMinSection(), (tief >> 4) - 1); y < mc.level.getMaxSection(); y++)
                    if (!c.getSection(mc.level.getSectionIndexFromSectionY(y)).hasOnlyAir()) mc.levelRenderer.setSectionDirty(x, y, z);
            }
    }

    private static void schnee(ClientLevel level, LocalPlayer p, float s, boolean sturm) {
        float pf = ClientState.particleFactor();
        Vec3 w = windDir();
        int n = Math.round((sturm ? 26 : 12) * s * pf);
        double quer = (sturm ? 0.9 : 0.12) * (0.4 + boe);
        for (int i = 0; i < n; i++) {
            // gegen den Wind versetzt erzeugen, damit die Flocken am Spieler vorbeiziehen
            double x = p.getX() + (RANDOM.nextDouble() * 2 - 1) * 16 - w.x * (sturm ? 10 : 3);
            double zz = p.getZ() + (RANDOM.nextDouble() * 2 - 1) * 16 - w.z * (sturm ? 10 : 3);
            double y = p.getY() + (sturm ? -1 + RANDOM.nextDouble() * 8 : 5 + RANDOM.nextDouble() * 6);
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(zz)) > y) continue;
            level.addParticle(ModRegistry.SCHNEE.get(), x, y, zz, w.x * quer, sturm ? -0.05 - RANDOM.nextDouble() * 0.05 : -0.08 - RANDOM.nextDouble() * 0.04, w.z * quer);
        }
        // Verwehungen: Schnee, der dicht ueber dem Boden mitgerissen wird (nur visuell)
        if (!sturm && boe < 0.2f) return;
        int drift = Math.round(6 * s * pf * boe);
        for (int i = 0; i < drift; i++) {
            double x = p.getX() + (RANDOM.nextDouble() * 2 - 1) * 10, zz = p.getZ() + (RANDOM.nextDouble() * 2 - 1) * 10;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(zz));
            if (Math.abs(y - p.getY()) > 6) continue;
            level.addParticle(ModRegistry.SCHNEE.get(), x, y + 0.1 + RANDOM.nextDouble() * 0.4, zz, w.x * quer * 1.3, 0.005, w.z * quer * 1.3);
        }
    }

    /** Atemwolken vor dem Mund aller Spieler in der Naehe. */
    private static void atem(ClientLevel level, LocalPlayer self) {
        for (AbstractClientPlayer p : level.players()) {
            if (p.distanceToSqr(self) > 32 * 32 || p.isInvisible() || p.isUnderWater()) continue;
            if ((tick + p.getId() * 13) % 45 != 0) continue;
            boolean eigener = p == self && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            if (eigener && RANDOM.nextFloat() < 0.5f) continue;
            Vec3 blick = p.getLookAngle();
            // Der eigene Atem stuende sonst genau vor der Kamera und verdeckte den Blick: tiefer und weiter weg
            Vec3 mund = p.getEyePosition().add(blick.scale(eigener ? 0.9 : 0.35)).add(0, eigener ? -0.5 : -0.12, 0);
            for (int i = 0; i < 3; i++)
                level.addParticle(ModRegistry.ATEM.get(), mund.x, mund.y, mund.z, blick.x * 0.03 + windDir().x * 0.01, 0.005, blick.z * 0.03 + windDir().z * 0.01);
        }
    }

    private static void windGeraeusch(Minecraft mc, float lautstaerke) {
        if (wind == null || wind.isStopped()) {
            if (lautstaerke < 0.02f) return;
            wind = new WindSound();
            mc.getSoundManager().play(wind);
        }
        wind.ziel = Mth.clamp(lautstaerke, 0f, 1f);
    }

    /** Heulender Wind als Endlosschleife, hoerbar aus der Richtung, aus der er kommt. */
    static final class WindSound extends AbstractTickableSoundInstance {
        float ziel;

        WindSound() {
            super(ModRegistry.SOUND_WINTER_WIND.get(), SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.01f;
            relative = false;
            attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            volume += (ziel - volume) * 0.05f;
            pitch = 0.7f + 0.35f * boe;
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            Vec3 von = windDir().scale(-6);
            x = cam.x + von.x;
            y = cam.y + 1;
            z = cam.z + von.z;
            if (ziel <= 0f && volume < 0.01f) stop();
        }
    }

    // ------------------------------------------------------------------ Nebel und Farbe

    /** Ziel-Sichtweite als Anteil der normalen (Sturm sehr kurz, Ruhe maessig). */
    static float sichtAnteil() {
        float aussen = ClientState.outdoorStrength();
        return Mth.lerp(Nebel.sturm(aussen), Mth.lerp(Nebel.ruhe(aussen), 1f, 0.4f), 0.1f);
    }

    /** Mit Fernsicht: 240 Bloecke in der Ruhe, 40 im Schneesturm (Startwerte). */
    @Nullable
    static Nebel.Ziel nebel() {
        if (!aktiv()) return null;
        float aussen = ClientState.outdoorStrength();
        return new Nebel.Ziel(Nebel.ruhe(aussen), sichtAnteil(), Nebel.weite(Nebel.sturm(aussen), 240f, 40f), 0.05f);
    }

    static final float NEBEL_R = 0.82f, NEBEL_G = 0.86f, NEBEL_B = 0.92f;

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        if (!aktiv() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        Nebel.toenen(e, Math.min(1f, ClientState.outdoorStrength() * 1.2f) * (Shader.aktiv(tick) ? 0.4f : 1f), NEBEL_R, NEBEL_G, NEBEL_B);
    }

    /** GUI-Ebene: grau-blaeuliche Stimmung (im Shader-Modus staerker) und Frost an den Bildschirmraendern. */
    public static void renderOverlay(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (aktiv()) {
            float a = (Shader.aktiv(tick) ? 0.18f : 0.08f) * ClientState.outdoorStrength();
            if (a > 0.005f) g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (a * 255) << 24) | 0x8A97A8);
        }
        if (frost > 0.01f && mc.options.getCameraType().isFirstPerson()) {
            RenderSystem.enableBlend();
            g.setColor(1f, 1f, 1f, Math.min(0.9f, frost));
            g.blit(FROST_RAND, 0, 0, -90, 0f, 0f, g.guiWidth(), g.guiHeight(), g.guiWidth(), g.guiHeight());
            g.setColor(1f, 1f, 1f, 1f);
            RenderSystem.disableBlend();
        }
    }

    /** Fuer die F3-Zeilen. */
    static String debug() {
        BlockPos pos = Minecraft.getInstance().player == null ? BlockPos.ZERO : Minecraft.getInstance().player.blockPosition();
        return String.format("Wind %.0f, Boee %.2f, Sicht %.2f, Frost %.2f, Shader %s @%s", windYaw, boe, sichtAnteil(), frost, Shader.aktiv(0) ? "ja" : "nein", pos.toShortString());
    }
}
