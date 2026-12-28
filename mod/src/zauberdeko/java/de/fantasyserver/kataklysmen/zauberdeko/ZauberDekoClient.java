package de.fantasyserver.kataklysmen.zauberdeko;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Zeichner fuer Zauberfelder und Deko mit eigenem Inhalt. */
@EventBusSubscriber(modid = ZauberDeko.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ZauberDekoClient {
    private ZauberDekoClient() {}

    @SubscribeEvent
    public static void zeichner(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ZauberDeko.FELD.get(), ZauberFeldRenderer::new);
        e.registerBlockEntityRenderer(TrophaeBlock.ART.get(), TrophaeZeichner::new);
    }
}
