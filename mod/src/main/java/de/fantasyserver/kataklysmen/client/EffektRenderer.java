package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Zeichnet {@link EffektEntity} aus den Modellen der Vanilla-Bloecke. */
public class EffektRenderer extends EntityRenderer<EffektEntity> {
    private final BlockRenderDispatcher bloecke = Minecraft.getInstance().getBlockRenderer();

    public EffektRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(EffektEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int licht) {
        BlockState b = e.block();
        if (b.getLightEmission() > 2) licht = LightTexture.FULL_BRIGHT;
        float t = e.tickCount + pt, g = e.groesse(), rest = e.dauer() - t;
        ps.pushPose();
        switch (e.art()) {
            case WURF -> {
                ps.mulPose(Axis.YP.rotationDegrees(e.getYRot() + t * 9));
                ps.mulPose(Axis.XP.rotationDegrees(t * 17));
                block(b, ps, buf, licht, g, g, g, -0.5f);
                // ein zweiter, schraeger Brocken macht aus dem Wuerfel einen Klumpen
                ps.mulPose(Axis.ZP.rotationDegrees(45));
                ps.mulPose(Axis.XP.rotationDegrees(45));
                block(b, ps, buf, licht, g * 0.86f, g * 0.86f, g * 0.86f, -0.5f);
            }
            case SPEER -> {
                Vec3 d = e.nach(t + 0.5).subtract(e.nach(t - 0.5));
                if (d.lengthSqr() < 1e-6) d = e.nach(e.dauer()).subtract(e.nach(e.dauer() - 1));
                ps.mulPose(Axis.YP.rotation((float) Mth.atan2(d.x, d.z)));
                ps.mulPose(Axis.XP.rotation((float) -Mth.atan2(d.y, d.horizontalDistance())));
                ps.mulPose(Axis.ZP.rotationDegrees(45 + t * 20));
                block(b, ps, buf, licht, g * 0.34f, g * 0.34f, g * 1.7f, -0.5f);
                block(b, ps, buf, licht, g * 0.18f, g * 0.18f, g * 2.5f, -0.5f);
            }
            case STACHEL -> {
                Vector3f w = e.weg();
                float an = Mth.clamp((t - w.y) / 2.5f, 0, 1) * Mth.clamp(rest / 5, 0, 1);
                if (an > 0) {
                    ps.mulPose(Axis.YP.rotationDegrees(e.getYRot()));
                    ps.mulPose(Axis.XP.rotationDegrees(w.x));
                    ps.mulPose(Axis.ZP.rotationDegrees(w.z));
                    ps.translate(0, (an - 1) * g, 0);
                    float unten = 0;
                    for (int i = 0; i < 3; i++) {
                        float h = g * (i == 0 ? 0.42f : i == 1 ? 0.33f : 0.25f), breit = g * (i == 0 ? 0.34f : i == 1 ? 0.22f : 0.11f);
                        ps.pushPose();
                        ps.translate(0, unten, 0);
                        ps.mulPose(Axis.YP.rotationDegrees(i * 23));
                        block(b, ps, buf, licht, breit, h, breit, 0);
                        ps.popPose();
                        unten += h * 0.96f;
                    }
                }
            }
            case LADUNG -> {
                float d = e.dicke(t), k = Mth.clamp(t / e.dauer(), 0, 1);
                // Kurz vor dem Schlag bebt sie
                if (rest < 18) ps.translate(Mth.sin(t * 5.1f) * 0.05f * d, Mth.sin(t * 6.3f) * 0.05f * d, Mth.sin(t * 4.7f) * 0.05f * d);
                for (int i = 0; i < 3; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(t * (3 + 5 * k) + i * 40));
                    ps.mulPose(Axis.XP.rotationDegrees(i * 45 + t * 2));
                    ps.mulPose(Axis.ZP.rotationDegrees(i * 30));
                    block(b, ps, buf, licht, d * 0.74f, d * 0.74f, d * 0.74f, -0.5f);
                    ps.popPose();
                }
                // Brocken kreisen heran und verschwinden in ihr
                for (int i = 0; i < 9; i++) {
                    float w = (t * 0.035f + i / 9f) % 1f, weit = g * (1.9f - 1.5f * w), klein = g * 0.2f * Mth.sin((float) Math.PI * w);
                    ps.pushPose();
                    ps.mulPose(Axis.ZP.rotationDegrees(i * 67));
                    ps.mulPose(Axis.YP.rotationDegrees(i * 131 + t * 6 + w * 180));
                    ps.translate(weit, 0, 0);
                    ps.mulPose(Axis.XP.rotationDegrees(t * 11));
                    block(b, ps, buf, licht, klein, klein, klein, -0.5f);
                    ps.popPose();
                }
            }
            case STRANG -> strang(e, b, t, ps, buf, licht);
            case TRUEMMER -> {
                float k = g * Mth.clamp(rest / 6, 0, 1);
                ps.mulPose(Axis.YP.rotationDegrees(e.getYRot() + t * 14));
                ps.mulPose(Axis.XP.rotationDegrees(t * 23));
                block(b, ps, buf, licht, k, k, k, -0.5f);
            }
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, licht);
    }

    /** Glieder von hoechstens einem Block Laenge entlang der Kurve, an der Spitze einer Kette haengt der gluehende Haken. */
    private void strang(EffektEntity e, BlockState b, float t, PoseStack ps, MultiBufferSource buf, int licht) {
        Vector3f w = e.weg();
        boolean kette = b.is(Blocks.CHAIN);
        float k = e.gestreckt(t), g = e.groesse(), lang = w.length() * k;
        if (lang < 0.05f) return;
        int n = Mth.ceil(lang);
        Vec3 alt = Vec3.ZERO;
        for (int i = 1; i <= n; i++) {
            float f = k * i / n;
            Vec3 p = new Vec3(w.x * f, w.y * f + e.bogen() * 4 * f * (1 - f), w.z * f), d = p.subtract(alt);
            float dick = kette ? g : g * (1.05f - 0.55f * i / n);                   // Ranken und Arme laufen spitz zu
            ps.pushPose();
            ps.translate(alt.x, alt.y, alt.z);
            ps.mulPose(Axis.YP.rotation((float) Mth.atan2(d.x, d.z)));
            ps.mulPose(Axis.XP.rotation((float) Mth.atan2(d.horizontalDistance(), d.y)));
            ps.mulPose(Axis.YP.rotationDegrees(kette ? i * 90 : i * 37));
            block(b, ps, buf, licht, dick, (float) d.length() * 1.04f, dick, 0);
            if (kette && i == n) {
                ps.translate(0, d.length(), 0);
                block(Blocks.MAGMA_BLOCK.defaultBlockState(), ps, buf, LightTexture.FULL_BRIGHT, 0.5f, 1.0f, 0.5f, 0);
                block(Blocks.POLISHED_DEEPSLATE.defaultBlockState(), ps, buf, licht, 1.1f, 0.3f, 0.3f, 1.2f);
            }
            ps.popPose();
            alt = p;
        }
    }

    /** Ein Block, waagrecht mittig, mit der Unterkante bei {@code unten} (in Teilen der Hoehe). */
    private void block(BlockState b, PoseStack ps, MultiBufferSource buf, int licht, float x, float y, float z, float unten) {
        ps.pushPose();
        ps.scale(x, y, z);
        ps.translate(-0.5f, unten, -0.5f);
        bloecke.renderSingleBlock(b, ps, buf, licht, OverlayTexture.NO_OVERLAY, net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(EffektEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
