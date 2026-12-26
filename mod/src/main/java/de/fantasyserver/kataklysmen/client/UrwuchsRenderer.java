package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.wucherung.RankeEntity;
import de.fantasyserver.kataklysmen.wucherung.SetzlingEntity;
import de.fantasyserver.kataklysmen.wucherung.UrwuchsEntity;
import de.fantasyserver.kataklysmen.wucherung.UrwuchsRanke;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Der Urwuchs (je Phase eine Textur; in Phase 2 waechst er ueber das Attribut scale), seine Ranken und Setzlinge. */
public final class UrwuchsRenderer {
    private UrwuchsRenderer() {}

    public static GeoEntityRenderer<UrwuchsEntity> urwuchs(EntityRendererProvider.Context ctx) {
        return BossModell.renderer(ctx, "urwuchs", 2f, e -> "urwuchs_p" + Math.clamp(e.phase(), 1, 3));
    }

    public static GeoEntityRenderer<UrwuchsRanke> schlagranke(EntityRendererProvider.Context ctx) {
        return TeilModell.renderer(ctx, "urwuchs_ranke", r -> "urwuchs_ranke", r -> true);
    }

    /** Ranke, Dornenranke, Wurzel und Wurzelknoten: je ein eigenes Modell mit dem Namen des Entity-Typs. */
    public static GeoEntityRenderer<RankeEntity> ranke(EntityRendererProvider.Context ctx, String name) {
        return TeilModell.renderer(ctx, name, r -> name, r -> true);
    }

    public static GeoEntityRenderer<SetzlingEntity> setzling(EntityRendererProvider.Context ctx) {
        return TeilModell.renderer(ctx, "setzling", s -> "setzling", s -> true);
    }
}
