package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.asche.GlutfuerstEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Der Aschenschmied: je Phase eine Textur; Schurz und Schulterplatten fehlen in Phase 3 (Knochen {@code bis2_*}). */
public final class GlutfuerstRenderer {
    private GlutfuerstRenderer() {}

    public static GeoEntityRenderer<GlutfuerstEntity> glutfuerst(EntityRendererProvider.Context ctx) {
        return BossModell.renderer(ctx, "glutfuerst", 1.8f, e -> "glutfuerst_p" + Math.clamp(e.phase(), 1, 3));
    }
}
