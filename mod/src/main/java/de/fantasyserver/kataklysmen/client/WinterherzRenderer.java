package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.winter.WinterherzEntity;
import de.fantasyserver.kataklysmen.winter.WinterherzTeil;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Das Winterherz (je Phase eine Textur, die Schale fehlt in Phase 3) und seine Teile. Adern sieht man erst, wenn sie im Boden stecken. */
public final class WinterherzRenderer {
    private WinterherzRenderer() {}

    public static GeoEntityRenderer<WinterherzEntity> herz(EntityRendererProvider.Context ctx) {
        return BossModell.renderer(ctx, "winterherz", 1.6f, e -> "winterherz_p" + Math.clamp(e.phase(), 1, 3));
    }

    public static GeoEntityRenderer<WinterherzTeil> teil(EntityRendererProvider.Context ctx, String name) {
        return TeilModell.renderer(ctx, name, t -> t.art() == WinterherzTeil.Art.SPLITTER && t.leuchtet() ? name + "_leuchtet" : name,
                t -> t.art() != WinterherzTeil.Art.ADER || t.leuchtet());
    }
}
