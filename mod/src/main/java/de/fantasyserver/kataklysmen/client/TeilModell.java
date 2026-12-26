package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Modell eines Teils, das zu einem Boss gehoert (Saeule, Ader, Ranke, Altar ...), aus gen/figur.py: Modell und Animationen
 * heissen wie das Teil, die Textur haengt vom Zustand ab.
 */
public final class TeilModell<T extends Entity & GeoAnimatable> extends GeoModel<T> {
    private final Function<T, String> name;
    private final Function<T, String> textur;

    TeilModell(Function<T, String> name, Function<T, String> textur) {
        this.name = name;
        this.textur = textur;
    }

    /** @param da ob das Teil gerade zu sehen ist (Adern und Ranken stecken im Boden, bis sie gebraucht werden) */
    public static <T extends Entity & GeoAnimatable> GeoEntityRenderer<T> renderer(EntityRendererProvider.Context ctx, String name, Function<T, String> textur, Predicate<T> da) {
        return Leuchten.mit(new GeoEntityRenderer<T>(ctx, new TeilModell<>(e -> name, textur)) {
            /** Animierte Teile reichen ueber die Trefferflaeche hinaus. */
            @Override
            public boolean shouldRender(T e, Frustum f, double x, double y, double z) {
                return da.test(e) && e.shouldRender(x, y, z) && f.isVisible(e.getBoundingBox().inflate(7));
            }
        });
    }

    @Override
    public void setCustomAnimations(T e, long id, AnimationState<T> s) {
        if (!(e instanceof BossTeil t)) return;
        boolean darin = darin(e);
        for (GeoBone b : getAnimationProcessor().getRegisteredBones()) b.setHidden(!t.zeigt(b.getName()) || darin && t.verdeckt(b.getName()));
    }

    /** Schaut der Spieler gerade aus dem Teil heraus, weil es ihn festhaelt? */
    private static boolean darin(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        Entity k = mc.getCameraEntity();
        return k != null && mc.options.getCameraType().isFirstPerson() && Math.hypot(k.getX() - e.getX(), k.getZ() - e.getZ()) < 1.3 && Math.abs(k.getY() - e.getY()) < 1.5;
    }

    @Override
    public ResourceLocation getModelResource(T e) {
        return Kataklysmen.id("geo/entity/" + name.apply(e) + ".geo.json");
    }

    @Override
    public ResourceLocation getAnimationResource(T e) {
        return Kataklysmen.id("animations/entity/" + name.apply(e) + ".animation.json");
    }

    @Override
    public ResourceLocation getTextureResource(T e) {
        return Kataklysmen.id("textures/entity/" + Vorschau.textur(e, textur.apply(e)) + ".png");
    }
}
