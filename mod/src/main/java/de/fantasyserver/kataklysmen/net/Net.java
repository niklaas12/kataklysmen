package de.fantasyserver.kataklysmen.net;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
    private Net() {}

    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("2").optional();
        // Die Handler laufen nur auf dem Client; ClientHandlers wird erst beim ersten Paket geladen.
        r.playToClient(StatePayload.TYPE, StatePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHandlers.state(p)));
        r.playToClient(ConfigPayload.TYPE, ConfigPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHandlers.config(p)));
        r.playToClient(DebuffPayload.TYPE, DebuffPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHandlers.debuffs(p)));
        r.playToClient(KampfEffekt.TYPE, KampfEffekt.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHandlers.kampfEffekt(p)));
        r.playToClient(AufgabeAnzeige.TYPE, AufgabeAnzeige.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHandlers.aufgabe(p)));
    }
}
