package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.sturm.SturmaugeArm;
import de.fantasyserver.kataklysmen.sturm.SturmaugeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Das Sturmauge (je Phase eine Textur) und seine Wolkenarme. */
public final class SturmaugeRenderer {
    private SturmaugeRenderer() {}

    public static GeoEntityRenderer<SturmaugeEntity> auge(EntityRendererProvider.Context ctx) {
        return BossModell.renderer(ctx, "sturmauge", 2.2f, e -> "sturmauge_p" + Math.clamp(e.phase(), 1, 3));
    }

    public static GeoEntityRenderer<SturmaugeArm> arm(EntityRendererProvider.Context ctx) {
        return TeilModell.renderer(ctx, "sturmauge_arm", a -> "sturmauge_arm", a -> true);
    }
}
