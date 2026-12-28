package de.fantasyserver.kataklysmen.zauberdeko;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Zeichnet den Boss einer Trophaee klein auf den Sockel, in seiner Ruhebewegung. */
public class TrophaeZeichner implements BlockEntityRenderer<TrophaeBlock.Figur> {
    private static final float HOCH = 0.95f, BREIT = 0.8f;

    public TrophaeZeichner(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(TrophaeBlock.Figur b, float pt, PoseStack ps, MultiBufferSource buf, int licht, int overlay) {
        Level l = b.getLevel();
        if (l == null || !(b.getBlockState().getBlock() instanceof TrophaeBlock t)) return;
        if (b.puppe == null) {
            b.puppe = BuiltInRegistries.ENTITY_TYPE.get(ZauberDeko.id(t.boss)).create(l);
            if (b.puppe == null) return;
            b.puppe.setSilent(true);
        }
        Entity e = b.puppe;
        e.setPos(b.getBlockPos().getX() + 0.5, b.getBlockPos().getY() + 0.31, b.getBlockPos().getZ() + 0.5);
        e.tickCount = (int) (l.getGameTime() & 0xffffff);
        float g = Math.min(HOCH / e.getBbHeight(), BREIT / e.getBbWidth());
        ps.pushPose();
        ps.translate(0.5, 5 / 16f, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(180 - b.getBlockState().getValue(DekoBlock.FACING).toYRot() + 180));
        ps.scale(g, g, g);
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e).render(e, 0, pt, ps, buf, licht);
        ps.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TrophaeBlock.Figur b) {
        return new AABB(b.getBlockPos()).inflate(0.6, 1, 0.6);
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}
