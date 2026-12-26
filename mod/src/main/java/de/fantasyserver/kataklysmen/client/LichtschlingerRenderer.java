package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.fantasyserver.kataklysmen.nacht.AltarEntity;
import de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity;
import de.fantasyserver.kataklysmen.nacht.SchattenhandEntity;
import de.fantasyserver.kataklysmen.nacht.SchattenstrangEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.function.Function;

/** Der Lichtschlinger (je Phase eine Textur, waechst mit dem gefressenen Licht ueber das Attribut scale), Altaere, Schattenhaende und Straenge. */
public final class LichtschlingerRenderer {
    private LichtschlingerRenderer() {}

    public static GeoEntityRenderer<LichtschlingerEntity> lichtschlinger(EntityRendererProvider.Context ctx) {
        return BossModell.renderer(ctx, "lichtschlinger", 1.1f, e -> "lichtschlinger_p" + Math.clamp(e.phase(), 1, 3));
    }

    public static GeoEntityRenderer<AltarEntity> altar(EntityRendererProvider.Context ctx) {
        return TeilModell.renderer(ctx, "altar", a -> a.brennt() ? "altar_an" : "altar_aus", a -> true);
    }

    public static GeoEntityRenderer<SchattenhandEntity> hand(EntityRendererProvider.Context ctx) {
        return TeilModell.renderer(ctx, "schattenhand", h -> "schattenhand", h -> true);
    }

    /** So lang ist das Modell des Strangs (gen/teile_lichtschlinger.py), in Bloecken. */
    private static final float LANG = 8.5f;

    /** Der Strang zeigt im Modell nach vorn; hier wird er zum Ziel gedreht und bis dorthin gestreckt. */
    public static GeoEntityRenderer<SchattenstrangEntity> strang(EntityRendererProvider.Context ctx) {
        Function<SchattenstrangEntity, String> name = s -> s.licht() ? "lichtstrang" : "schattenstrang";
        return Leuchten.mit(new GeoEntityRenderer<SchattenstrangEntity>(ctx, new TeilModell<>(name, name)) {
            @Override
            protected void applyRotations(SchattenstrangEntity e, PoseStack ps, float alter, float yaw, float teil, float groesse) {
                Vec3 d = e.weg(teil);
                float[] von = e.stueck(teil);
                float lang = (float) d.length() * (von[1] - von[0]);
                ps.translate(d.x * von[0], d.y * von[0], d.z * von[0]);
                ps.mulPose(Axis.YP.rotation((float) Mth.atan2(d.x, d.z)));
                ps.mulPose(Axis.XP.rotation((float) -Mth.atan2(d.y, d.horizontalDistance())));
                ps.mulPose(Axis.YP.rotationDegrees(180));
                ps.scale(e.dicke(), e.dicke(), Math.max(0.01f, lang / LANG));
            }
        });
    }
}
