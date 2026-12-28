package de.fantasyserver.kataklysmen.zauberdeko;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Zeichnet das Bild eines {@link ZauberFeld}: waechst zu Beginn auf und schrumpft am Ende weg. */
public class ZauberFeldRenderer extends EntityRenderer<ZauberFeld> {
    public ZauberFeldRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(ZauberFeld f, Frustum s, double x, double y, double z) {
        return f.shouldRender(x, y, z) && s.isVisible(f.getBoundingBox().inflate(Math.max(1, f.groesse() * 2)));
    }

    @Override
    public void render(ZauberFeld f, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int licht) {
        BlockState b = f.block();
        boolean ding = !f.ding().isEmpty(), wesen = !f.wesen().isEmpty();
        if (b.isAir() && !ding && !wesen) return;
        if (f.istHell()) licht = LightTexture.FULL_BRIGHT;
        float t = f.tickCount + pt, g = f.groesse() * Mth.clamp((t + 1) / 4, 0.05f, 1) * Mth.clamp((f.dauer() - t) / 4, 0.02f, 1);
        Vec3 v = f.getDeltaMovement();
        ps.pushPose();
        if (wesen) {
            wesen(f, t, pt, g, ps, buf, licht);
        } else {
            boolean mitte = true;
            switch (f.lage()) {
                case STILL -> {
                    ps.mulPose(Axis.YP.rotationDegrees(-f.getYRot()));
                    mitte = ding;
                }
                case KREISEL -> ps.mulPose(Axis.YP.rotationDegrees(t * 6));
                case ROLLT -> {
                    ps.translate(0, g / 2, 0);
                    ps.mulPose(Axis.YP.rotationDegrees(-f.getYRot()));
                    ps.mulPose(Axis.XP.rotationDegrees(t * 26));
                }
                case SPITZE -> {
                    if (v.lengthSqr() < 1e-6) v = new Vec3(0, -1, 0);
                    ps.mulPose(Axis.YP.rotation((float) Mth.atan2(v.x, v.z)));
                    ps.mulPose(Axis.XP.rotation((float) -Mth.atan2(v.y, v.horizontalDistance())));
                    // Gegenstandsbilder zeigen nach rechts oben: so liegt die Spitze vorn
                    if (ding) {
                        ps.mulPose(Axis.YP.rotationDegrees(-90));
                        ps.mulPose(Axis.ZP.rotationDegrees(-45));
                    }
                }
            }
            ps.scale(g, g, g);
            if (ding) {
                Minecraft.getInstance().getItemRenderer().renderStatic(f.ding(), ItemDisplayContext.NONE, licht, OverlayTexture.NO_OVERLAY, ps, buf, f.level(), f.getId());
            } else {
                ps.translate(-0.5, mitte ? -0.5 : 0, -0.5);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(b, ps, buf, licht, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            }
        }
        ps.popPose();
    }

    private static void wesen(ZauberFeld f, float t, float pt, float g, PoseStack ps, MultiBufferSource buf, int licht) {
        if (f.puppe == null) {
            f.puppe = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(f.wesen())).create(f.level());
            if (f.puppe == null) return;
            f.puppe.setSilent(true);
        }
        f.puppe.setPos(f.position());
        f.puppe.setDeltaMovement(f.getDeltaMovement());
        f.puppe.setOnGround(true);
        f.puppe.setYRot(f.getYRot());
        f.puppe.yRotO = f.getYRot();
        if (f.puppe instanceof LivingEntity l) {
            l.yBodyRot = l.yBodyRotO = l.yHeadRot = l.yHeadRotO = f.getYRot();
            if (l.tickCount != f.tickCount) l.walkAnimation.update(f.getDeltaMovement().horizontalDistanceSqr() > 1e-4 ? 1f : 0f, 0.4f);
        }
        f.puppe.tickCount = f.tickCount;
        ps.scale(g, g, g);
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(f.puppe).render(f.puppe, f.getYRot(), pt, ps, buf, licht);
    }

    @Override
    public ResourceLocation getTextureLocation(ZauberFeld f) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
