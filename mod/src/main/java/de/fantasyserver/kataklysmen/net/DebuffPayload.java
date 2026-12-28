package de.fantasyserver.kataklysmen.net;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Debuff-Werte des eigenen Spielers fuer das HUD (Abschnitt 5), nur bei Aenderung. */
public record DebuffPayload(float[] levels, int maxStage, int schutz) implements CustomPacketPayload {
    public static final Type<DebuffPayload> TYPE = new Type<>(Kataklysmen.id("debuffs"));
    public static final StreamCodec<ByteBuf, DebuffPayload> CODEC = StreamCodec.of((buf, s) -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        f.writeByte(s.levels.length);
        for (float v : s.levels) f.writeFloat(v);
        f.writeByte(s.maxStage);
        f.writeByte(s.schutz);
    }, buf -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        int n = f.readByte();
        float[] l = new float[DebuffType.values().length];
        for (int i = 0; i < n; i++) {
            float v = f.readFloat();
            if (i < l.length) l[i] = v;
        }
        return new DebuffPayload(l, f.readByte(), f.readByte());
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void send(ServerPlayer p, DebuffPayload s) {
        if (p.connection == null) return;
        PacketDistributor.sendToPlayer(p, s);
    }
}
