package de.fantasyserver.kataklysmen.net;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Config-Werte, die der Client braucht, vom Server (Abschnitt 11). Die Config ist {@code COMMON}: Jeder Client hat
 * seine eigene Datei, auf einem Server gelten aber dessen Werte. Gesendet beim Login und wenn die Config neu geladen
 * wird. Nicht dabei: {@code nachtHimmelMitShader}, ein Versuch fuer den Shader des jeweiligen Spielers.
 */
public record ConfigPayload(float staerkeRuhe, int sprintGesperrtAb, int sichtAb, float schlaflosSicht, float nachtSicht,
                            float nachtHelligkeit, int finsternisLicht, float boeenStaerke) implements CustomPacketPayload {
    public static final Type<ConfigPayload> TYPE = new Type<>(Kataklysmen.id("config"));
    public static final StreamCodec<ByteBuf, ConfigPayload> CODEC = StreamCodec.of((buf, s) -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        f.writeFloat(s.staerkeRuhe);
        f.writeVarInt(s.sprintGesperrtAb);
        f.writeVarInt(s.sichtAb);
        f.writeFloat(s.schlaflosSicht);
        f.writeFloat(s.nachtSicht);
        f.writeFloat(s.nachtHelligkeit);
        f.writeVarInt(s.finsternisLicht);
        f.writeFloat(s.boeenStaerke);
    }, buf -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        return new ConfigPayload(f.readFloat(), f.readVarInt(), f.readVarInt(), f.readFloat(), f.readFloat(), f.readFloat(),
                f.readVarInt(), f.readFloat());
    });

    /** Die Werte aus der Config dieses Servers. */
    public static ConfigPayload aktuell() {
        return new ConfigPayload(KataklysmenConfig.STAERKE_RUHE.get().floatValue(), KataklysmenConfig.SPRINT_GESPERRT_AB.get(),
                KataklysmenConfig.SICHT_AB.get(), KataklysmenConfig.SCHLAFLOS_SICHT.get().floatValue(),
                KataklysmenConfig.NACHT_SICHT.get().floatValue(), KataklysmenConfig.NACHT_HELLIGKEIT.get().floatValue(),
                KataklysmenConfig.FINSTERNIS_LICHT.get(), KataklysmenConfig.BOEEN_STAERKE.get().floatValue());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void send(ServerPlayer p) {
        if (p.connection == null) return;
        PacketDistributor.sendToPlayer(p, aktuell());
    }

    /** Server-Ereignisse (NeoForge-Bus). */
    public static final class Sync {
        private Sync() {}

        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
            if (e.getEntity() instanceof ServerPlayer p) send(p);
        }

        /** Mod-Bus: Die Config wurde neu geladen (Datei geaendert), alle Spieler bekommen die neuen Werte. */
        public static void onReload(ModConfigEvent.Reloading e) {
            if (e.getConfig().getSpec() != KataklysmenConfig.SPEC) return;
            MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
            if (s == null) return;
            s.execute(() -> {
                for (ServerPlayer p : s.getPlayerList().getPlayers()) send(p);
            });
        }
    }
}
