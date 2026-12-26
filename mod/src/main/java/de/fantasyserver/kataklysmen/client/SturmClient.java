package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Client-Visuals der Sturmfront (Abschnitt 9 und 10). Alles haengt am Staerke-Regler (Ruhe = nasser Nebel, Sturm =
 * Starkregen, Boeen, haeufige Blitze), unter Daechern abgeschwaecht, mit den Spieleroptionen fuer Partikel und Flackern.
 * <ul>
 * <li>Schraeger, dichter Regen mit Aufprall-Spritzern (eigene Partikel zusaetzlich zum Vanilla-Regen).</li>
 * <li>Wallende Nebelbaenke in Senken, gruenlich-graues Licht (Nebelfarbe), dichterer Nebel.</li>
 * <li>Blitze mit Nachleuchten (Bildschirm hellt kurz auf), Donner verzoegert nach Entfernung.</li>
 * <li>Wind (Geraeusch und Richtung), ferner Donner. Boeen schieben fliegende Spieler.</li>
 * <li>Hinweis (Abschnitt 7): Wolken in Richtung des Risses dunkler, Nebel und Wind ziehen dorthin, ferner Donner
 * kommt oefter von dort.</li>
 * <li>Shader-Modus: Farbstimmung als Vollbild-Filter, Nebelfarbe nur als Zusatz.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class SturmClient {
    private static final RandomSource RANDOM = RandomSource.create();
    /** Schallgeschwindigkeit in Bloecken pro Tick (343 m/s). */
    private static final float SCHALL = 17.15f;
    private static final Set<SoundInstance> VERZOEGERT = Collections.newSetFromMap(new IdentityHashMap<>());

    private static int tick;
    private static float basisYaw = RANDOM.nextFloat() * 360f, windYaw = basisYaw;
    private static float boe, blitz;
    private static WindSound wind;

    private SturmClient() {}

    static boolean aktiv() {
        return ClientState.event() == EventType.STURMFRONT && ClientState.strength() > 0.01f;
    }

    /** Windrichtung als Gierwinkel (fuer Partikel, Boeen, F3). */
    public static float windYaw() {
        return windYaw;
    }

    static Vec3 windDir() {
        return new Vec3(-Mth.sin(windYaw * Mth.DEG_TO_RAD), 0, Mth.cos(windYaw * Mth.DEG_TO_RAD));
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        tick++;
        blitz *= 0.85f;
        if (blitz < 0.01f) blitz = 0f;
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (!aktiv()) {
            if (wind != null) wind.ziel = 0f;
            return;
        }
        float s = ClientState.strength();
        float aussen = ClientState.outdoorStrength();
        boolean sturm = ClientState.storm();

        // Wind: wandernde Grundrichtung, mit der Hinweisstaerke zum Riss hingezogen
        basisYaw += (RANDOM.nextFloat() - 0.5f) * (sturm ? 1.2f : 0.4f);
        float hy = ClientState.hintYaw();
        if (!Float.isNaN(hy)) {
            float zug = Mth.clamp(ClientState.hint() * (0.5f + 0.5f * ClientState.near()), 0f, 1f);
            windYaw = basisYaw + Mth.wrapDegrees(hy - basisYaw) * zug;
        } else {
            windYaw = basisYaw;
        }
        // Boeen in Wellen
        float welle = Mth.sin(tick * 0.045f) * 0.5f + Mth.sin(tick * 0.11f + 1.3f) * 0.5f;
        boe = (sturm ? 0.35f : 0.12f) + (sturm ? 0.65f : 0.2f) * Math.max(0f, welle) * Math.max(0f, welle);

        partikel(mc.level, mc.player, s, sturm);
        boeen(mc.player, aussen);
        fernerDonner(mc, s, sturm);
        windGeraeusch(mc, aussen * (0.35f + 0.65f * boe));
    }

    private static void partikel(ClientLevel level, LocalPlayer p, float s, boolean sturm) {
        float pf = ClientState.particleFactor();
        Vec3 w = windDir();
        int regen = Math.round((sturm ? 16 : 3) * s * pf);
        for (int i = 0; i < regen; i++) {
            double x = p.getX() + (RANDOM.nextDouble() * 2 - 1) * 14 - w.x * 6;
            double z = p.getZ() + (RANDOM.nextDouble() * 2 - 1) * 14 - w.z * 6;
            double y = p.getY() + 6 + RANDOM.nextDouble() * 6;
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) > y) continue;
            double quer = (sturm ? 0.75 : 0.3) * (0.4 + boe);
            level.addParticle(ModRegistry.REGEN.get(), x, y, z, w.x * quer, -1.3 - RANDOM.nextDouble() * 0.3, w.z * quer);
        }
        if (tick % 3 != 0) return;
        int nebel = Math.round((sturm ? 1.5f : 2.5f) * s * pf);
        for (int i = 0; i < nebel; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, r = 6 + RANDOM.nextDouble() * 24;
            int x = Mth.floor(p.getX() + Math.cos(a) * r), z = Mth.floor(p.getZ() + Math.sin(a) * r);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int rand = (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + 5, z) + level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x - 5, z)
                    + level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z + 5) + level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z - 5)) / 4;
            boolean senke = rand - y >= 2;
            if (!senke && RANDOM.nextFloat() > 0.2f) continue;
            level.addParticle(ModRegistry.NEBEL.get(), x + 0.5, y + 0.6 + RANDOM.nextDouble(), z + 0.5, w.x * 0.03, 0.002, w.z * 0.03);
        }
    }

    /** Boeen auf fliegende Spieler (Elytra und Flug per Origin). Der Server prueft nur grob. */
    private static void boeen(LocalPlayer p, float aussen) {
        boolean fliegt = p.isFallFlying() || (p.getAbilities().flying && !p.isCreative() && !p.isSpectator());
        if (!fliegt || !p.level().canSeeSky(BlockPos.containing(p.getEyePosition()))) return;
        double k = ServerWerte.boeenStaerke() * boe * aussen * ClientState.boeen();
        Vec3 w = windDir();
        double hoch = (RANDOM.nextDouble() - 0.5) * k * 1.2;
        p.setDeltaMovement(p.getDeltaMovement().add(w.x * k, hoch, w.z * k));
    }

    /** Ferner Donner, oefter aus Richtung des Risses. */
    private static void fernerDonner(Minecraft mc, float s, boolean sturm) {
        float hint = ClientState.hint();
        float chance = (sturm ? 1f / 160f : 1f / 700f) * (0.5f + hint);
        if (RANDOM.nextFloat() >= chance) return;
        float yaw = RANDOM.nextFloat() * 360f;
        float hy = ClientState.hintYaw();
        if (!Float.isNaN(hy) && RANDOM.nextFloat() < 0.4f + 0.5f * hint) yaw = hy + (RANDOM.nextFloat() * 2 - 1) * 25f;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        double x = cam.x - Mth.sin(yaw * Mth.DEG_TO_RAD) * 80, z = cam.z + Mth.cos(yaw * Mth.DEG_TO_RAD) * 80;
        mc.getSoundManager().play(new SimpleSoundInstance(ModRegistry.SOUND_DONNER_FERN.get(), SoundSource.WEATHER,
                0.9f * s, 0.75f + RANDOM.nextFloat() * 0.25f, RANDOM, x, cam.y + 30, z));
    }

    private static void windGeraeusch(Minecraft mc, float lautstaerke) {
        if (wind == null || wind.isStopped()) {
            if (lautstaerke < 0.02f) return;
            wind = new WindSound();
            mc.getSoundManager().play(wind);
        }
        wind.ziel = Mth.clamp(lautstaerke, 0f, 1f);
    }

    /** Heulender Wind als Endlosschleife, Lautstaerke weich nachgefuehrt. */
    static final class WindSound extends AbstractTickableSoundInstance {
        float ziel;

        WindSound() {
            super(ModRegistry.SOUND_STURM_WIND.get(), SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.01f;
            relative = true;
        }

        @Override
        public void tick() {
            volume += (ziel - volume) * 0.05f;
            pitch = 0.8f + 0.3f * boe;
            if (ziel <= 0f && volume < 0.01f) stop();
        }
    }

    // ------------------------------------------------------------------ Blitze und Donner

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide() || !(e.getEntity() instanceof LightningBolt b) || !aktiv()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float nah = Mth.clamp(1f - (float) (b.position().distanceTo(mc.player.position()) / 192.0), 0f, 1f);
        blitz = Math.max(blitz, nah * ClientState.screenEffectFactor());
    }

    /** Donner verzoegert nach Entfernung (Schall), nur waehrend der Sturmfront. */
    @SubscribeEvent
    public static void onSound(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (s == null || !aktiv()) return;
        if (VERZOEGERT.remove(s)) return;
        if (!s.getLocation().equals(SoundEvents.LIGHTNING_BOLT_THUNDER.getLocation())) return;
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        int delay = (int) (cam.distanceTo(new Vec3(s.getX(), s.getY(), s.getZ())) / SCHALL);
        if (delay <= 1) return;
        e.setSound(null);
        VERZOEGERT.add(s);
        Minecraft.getInstance().getSoundManager().playDelayed(s, Math.min(delay, 200));
    }

    // ------------------------------------------------------------------ Nebel und Farbe

    /** Staerke der Abdunklung in Blickrichtung zum Riss (Hinweis): 0 bis 1. */
    private static float rissDunkel() {
        float hy = ClientState.hintYaw();
        if (Float.isNaN(hy)) return 0f;
        float blick = Minecraft.getInstance().gameRenderer.getMainCamera().getYRot();
        float cos = Mth.cos(Mth.wrapDegrees(blick - hy) * Mth.DEG_TO_RAD);
        return ClientState.hint() * Math.max(0f, cos);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        if (!aktiv() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        float aussen = ClientState.outdoorStrength();
        Nebel.toenen(e, aussen * 0.75f * (Shader.aktiv(tick) ? 0.4f : 1f), 0.30f, 0.36f, 0.32f);
        float dunkel = 1f - rissDunkel() * 0.35f * aussen;
        e.setRed(e.getRed() * dunkel);
        e.setGreen(e.getGreen() * dunkel);
        e.setBlue(e.getBlue() * dunkel);
    }

    /**
     * Gruenlich-grauer Dunst, im Sturm naeher, in Richtung Riss noch etwas dichter. Mit Fernsicht 900 Bloecke in der Ruhe,
     * 350 im Sturm (Startwerte).
     */
    @Nullable
    static Nebel.Ziel nebel() {
        if (!aktiv()) return null;
        float aussen = ClientState.outdoorStrength();
        float riss = rissDunkel() * aussen;
        return new Nebel.Ziel(Nebel.ruhe(aussen), Math.max(0.2f, 1f - 0.6f * aussen - 0.15f * riss),
                Nebel.weite(Nebel.sturm(aussen), 900f, 350f) * (1f - 0.3f * riss), 0.1f);
    }

    /** GUI-Ebene: Farbstimmung (im Shader-Modus staerker) und Nachleuchten der Blitze. */
    public static void renderOverlay(GuiGraphics g, DeltaTracker delta) {
        if (Minecraft.getInstance().player == null) return;
        if (aktiv()) {
            float a = (Shader.aktiv(tick) ? 0.16f : 0.06f) * ClientState.outdoorStrength();
            if (a > 0.005f) g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (a * 255) << 24) | 0x4C5C50);
        }
        if (blitz > 0.01f) g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (blitz * 0.4f * 255) << 24) | 0xEEF4FF);
    }
}
