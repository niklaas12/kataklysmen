package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.kreatur.Kreatur;
import de.fantasyserver.kataklysmen.kreatur.Kreaturen;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Zeichnet die Kreaturen: Modell, Animation und Textur heissen wie die Art. */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class KreaturZeichner<T extends Kreatur> extends GeoEntityRenderer<T> {
    KreaturZeichner(EntityRendererProvider.Context ctx, float schatten) {
        super(ctx, new Modell<>());
        shadowRadius = schatten;
        Leuchten.mit(this);
    }

    @SubscribeEvent
    public static void anmelden(EntityRenderersEvent.RegisterRenderers e) {
        for (var t : Kreaturen.alle()) anmelden(e, t.get());
        e.registerEntityRenderer(Kreaturen.WURF.get(), ThrownItemRenderer::new);
    }

    private static <T extends Kreatur> void anmelden(EntityRenderersEvent.RegisterRenderers e, EntityType<T> t) {
        e.registerEntityRenderer(t, ctx -> new KreaturZeichner<>(ctx, t.getWidth() * 0.55f));
    }

    private static final class Modell<T extends Kreatur> extends GeoModel<T> {
        @Override
        public ResourceLocation getModelResource(T e) {
            return Kataklysmen.id("geo/entity/" + e.figur + ".geo.json");
        }

        @Override
        public ResourceLocation getAnimationResource(T e) {
            return Kataklysmen.id("animations/entity/" + e.figur + ".animation.json");
        }

        @Override
        public ResourceLocation getTextureResource(T e) {
            return Kataklysmen.id("textures/entity/" + e.figur + ".png");
        }

        @Override
        public void setCustomAnimations(T e, long id, AnimationState<T> s) {
            for (GeoBone b : getAnimationProcessor().getRegisteredBones()) b.setHidden(!e.zeigt(b.getName()));
        }
    }
}
