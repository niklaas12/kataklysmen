package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.function.Function;

/**
 * Modell eines Bosses aus gen/figur.py. Zur Animation kommt hier dazu: der Knochen {@code blick} schaut zum Ziel, und Teile
 * erscheinen je nach Zustand ({@code panzer*} nur mit Panzer, {@code schwach*} nur bei offenem Schwachpunkt, {@code p2*} und
 * {@code p3*} erst ab dieser Phase, {@code bis1*} und {@code bis2*} nur bis zu ihr).
 */
public class BossModell<T extends AufgabenBoss> extends GeoModel<T> {
    private final String name;
    private final Function<T, String> textur;

    public BossModell(String name, Function<T, String> textur) {
        this.name = name;
        this.textur = textur;
    }

    /** Renderer mit Leuchtflaechen, {@code textur} waehlt je Zustand. */
    public static <T extends AufgabenBoss> GeoEntityRenderer<T> renderer(EntityRendererProvider.Context ctx, String name, float schatten, Function<T, String> textur) {
        return Leuchten.mit(new Zeichner<>(ctx, new BossModell<>(name, textur), schatten));
    }

    private static final class Zeichner<T extends AufgabenBoss> extends GeoEntityRenderer<T> {
        Zeichner(EntityRendererProvider.Context ctx, BossModell<T> m, float schatten) {
            super(ctx, m);
            shadowRadius = schatten;
        }

        /** Arme, Fluegel und Sprungposen reichen weit ueber die Trefferflaeche hinaus. */
        @Override
        public boolean shouldRender(T e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
            return !e.verborgen() && e.shouldRender(x, y, z) && f.isVisible(e.getBoundingBox().inflate(e.sichtWeite()));
        }
    }

    @Override
    public ResourceLocation getModelResource(T e) {
        return Kataklysmen.id("geo/entity/" + name + ".geo.json");
    }

    @Override
    public ResourceLocation getAnimationResource(T e) {
        return Kataklysmen.id("animations/entity/" + name + ".animation.json");
    }

    @Override
    public ResourceLocation getTextureResource(T e) {
        return Kataklysmen.id("textures/entity/" + Vorschau.textur(e, textur.apply(e)) + ".png");
    }

    @Override
    public void setCustomAnimations(T e, long id, AnimationState<T> s) {
        GeoBone blick = getAnimationProcessor().getBone("blick");
        EntityModelData d = s.getData(DataTickets.ENTITY_MODEL_DATA);
        if (blick != null && d != null) {
            float grad = e.kopfueber() ? -Mth.DEG_TO_RAD : Mth.DEG_TO_RAD;
            blick.setRotY(Mth.clamp(d.netHeadYaw(), -65f, 65f) * grad);
            blick.setRotX(Mth.clamp(d.headPitch(), -45f, 45f) * grad);
        }
        int ph = e.phase();
        for (GeoBone b : getAnimationProcessor().getRegisteredBones()) {
            String n = b.getName();
            boolean da;
            if (n.startsWith("panzer")) da = e.hat(AufgabenBoss.PANZER);
            else if (n.startsWith("schwach")) da = e.hat(AufgabenBoss.LEUCHTET);
            else if (n.startsWith("p2")) da = ph >= 2;
            else if (n.startsWith("p3")) da = ph >= 3;
            else if (n.startsWith("bis1")) da = ph <= 1;
            else if (n.startsWith("bis2")) da = ph <= 2;
            else if (!e.zeigt(n)) da = false;
            else continue;
            b.setHidden(!da);
        }
    }
}
