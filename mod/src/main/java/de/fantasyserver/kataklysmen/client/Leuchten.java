package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Leuchtflaechen der Boss-Modelle (Konzept 17: Phasenwechsel sichtbar an Textur und Leuchtflaechen). GeckoLib zeichnet zu
 * jeder Textur {@code <textur>_glowmask.png} mit voller Helligkeit darueber, schattiert die Flaechen aber nach ihrer Richtung:
 * Ein leuchtender Kern waere unten grau. Hier zeigen alle Flaechen zum Licht, dann leuchten sie rundum gleich.
 */
final class Leuchten {
    private Leuchten() {}

    static <T extends Entity & GeoAnimatable> GeoEntityRenderer<T> mit(GeoEntityRenderer<T> r) {
        r.addRenderLayer(new AutoGlowingGeoLayer<>(r) {
            @Override
            public void render(PoseStack ps, T e, BakedGeoModel m, @Nullable RenderType typ, MultiBufferSource quelle, @Nullable VertexConsumer b, float teil, int licht, int overlay) {
                super.render(ps, e, m, typ, t -> new Hell(quelle.getBuffer(t)), b, teil, licht, overlay);
            }
        });
        return r;
    }

    /** Reicht alles weiter, nur die Normale zeigt immer nach oben: So gibt der Entity-Shader volle Helligkeit. */
    private record Hell(VertexConsumer ziel) implements VertexConsumer {
        @Override
        public void addVertex(float x, float y, float z, int farbe, float u, float v, int overlay, int licht, float nx, float ny, float nz) {
            ziel.addVertex(x, y, z, farbe, u, v, overlay, licht, 0, 1, 0);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            ziel.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            ziel.setColor(r, g, b, a);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            ziel.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            ziel.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            ziel.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            ziel.setNormal(0, 1, 0);
            return this;
        }
    }
}
