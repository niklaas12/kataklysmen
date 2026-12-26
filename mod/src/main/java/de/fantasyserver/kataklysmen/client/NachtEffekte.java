package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Himmel und Licht der Oberwelt waehrend der Ewigen Nacht (Abschnitt 9 und 10). Ersetzt die Vanilla-Effekte von
 * {@code minecraft:overworld} (registriert ueber {@code RegisterDimensionSpecialEffectsEvent}, gilt damit auch fuer
 * die Arena-Dimension mit denselben Effekten). Ohne Ewige Nacht verhaelt sich alles wie Vanilla.
 */
public class NachtEffekte extends DimensionSpecialEffects.OverworldEffects {
    /** Himmelslicht-Farbe der Nacht (Vanilla-Nacht etwa 0,48/0,48/1): blaeulich-violett. */
    private static final float HIMMEL_R = 0.45f, HIMMEL_G = 0.38f, HIMMEL_B = 1f;

    /** In der Arena der Himmel des Bosses. Volle Nacht: kein Vanilla-Himmel, die Loeschfarbe ist die Nebelfarbe (keine Sterne, kein Mond, keine Sonne). */
    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera, Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        if (ArenaHimmel.zeichnen(modelViewMatrix, camera, setupFog)) return true;
        if (!NachtClient.himmelErsetzen()) return false;
        setupFog.run();
        return true;
    }

    /**
     * Keine Wolken in der Arena und in der Ewigen Nacht (kein Wetter, schwarzer Himmel). Die Hoehe NaN schaltet sie in
     * Vanilla und in Sodium ab, {@link #renderClouds} dagegen fragt Sodium nicht. Distant Horizons hat eigene Wolken
     * ({@link DhNebel#ohneWolken}).
     */
    @Override
    public float getCloudHeight() {
        return ohneWolken() ? Float.NaN : super.getCloudHeight();
    }

    static boolean ohneWolken() {
        return ArenaHimmel.aktiv() || NachtClient.dunkel() > 0.5f && (!Shader.aktiv(NachtClient.tick) || KataklysmenConfig.NACHT_HIMMEL_MIT_SHADER.get());
    }

    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ, Matrix4f modelViewMatrix, Matrix4f projectionMatrix) {
        return ohneWolken();
    }

    /**
     * Rechnet das Himmelslicht mit der Mindest-Helligkeit {@code nachtHelligkeit} neu (unabhaengig von der echten
     * Tageszeit) und schwaecht in der Finsternis das Blocklicht um {@code finsternisLicht} Stufen. Danach wendet
     * Vanilla Nachtsicht, Darkness-Effekt und Gamma an.
     */
    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker, float skyLight, int pixelX, int pixelY, Vector3f colors) {
        if (ArenaHimmel.licht(level, blockLightRedFlicker, pixelX, pixelY, colors)) return;
        float k = NachtClient.dunkel();
        if (k <= 0.001f || level.getSkyFlashTime() > 0) return;
        colors.lerp(nachtFarbe(level.dimensionType(), blockLightRedFlicker, pixelX, pixelY, NachtClient.finsternis() * k, partialTicks), k);
    }

    /** Lightmap-Farbe der Ewigen Nacht fuer Blocklicht {@code block} und Himmelslicht {@code himmel} (0-15). */
    static Vector3f nachtFarbe(DimensionType dt, float flackern, int block, int himmel, float finsternis, float partialTicks) {
        float hs = LightTexture.getBrightness(dt, himmel) * ServerWerte.nachtHelligkeit();
        float bb = LightTexture.getBrightness(dt, block);
        int weg = ServerWerte.finsternisLicht();
        if (finsternis > 0f && weg > 0) bb = Mth.lerp(finsternis, bb, LightTexture.getBrightness(dt, Math.max(0, block - weg)));
        float f = bb * flackern;
        Vector3f c = new Vector3f(f, f * ((f * 0.6f + 0.4f) * 0.6f + 0.4f), f * (f * f * 0.6f + 0.4f));
        c.add(HIMMEL_R * hs, HIMMEL_G * hs, HIMMEL_B * hs);
        c.lerp(new Vector3f(0.75f, 0.75f, 0.75f), 0.04f);
        float dw = Minecraft.getInstance().gameRenderer.getDarkenWorldAmount(partialTicks);
        if (dw > 0f) c.lerp(new Vector3f(c).mul(0.7f, 0.6f, 0.6f), dw);
        return c;
    }
}
