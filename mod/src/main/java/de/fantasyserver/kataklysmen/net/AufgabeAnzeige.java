package de.fantasyserver.kataklysmen.net;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Stand einer Aufgabe im Bosskampf fuer die Anzeige am Bildschirm (client/ZielHud). Kommt beim Start, bei jedem Treffer, wenn
 * sich die Stellen aendern, und am Ende.
 *
 * @param nr     unterscheidet gleichzeitige Aufgaben
 * @param boss   Id des Bosses (waehlt den Hinweis: was hilft)
 * @param ziel   Entity-Id des Spielers, den die Aufgabe angeht, -1 = alle
 * @param rest   Ticks bis zum Ende
 * @param gesamt Dauer des Fensters in Ticks
 * @param orte   Nahkampf: Entities, auf die man schlagen muss
 */
public record AufgabeAnzeige(int nr, Aufgabe aufgabe, String boss, int ziel, int rest, int gesamt, int fortschritt, int benoetigt, Stand stand,
                             List<Integer> orte) implements CustomPacketPayload {
    public enum Stand { LAEUFT, GESCHAFFT, VERFEHLT, ABGEBROCHEN }

    public static final Type<AufgabeAnzeige> TYPE = new Type<>(Kataklysmen.id("aufgabe"));
    public static final StreamCodec<ByteBuf, AufgabeAnzeige> CODEC = StreamCodec.of((buf, s) -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        f.writeVarInt(s.nr);
        f.writeEnum(s.aufgabe);
        f.writeUtf(s.boss);
        f.writeVarInt(s.ziel + 1);
        f.writeVarInt(s.rest);
        f.writeVarInt(s.gesamt);
        f.writeVarInt(s.fortschritt);
        f.writeVarInt(s.benoetigt);
        f.writeEnum(s.stand);
        f.writeCollection(s.orte, FriendlyByteBuf::writeVarInt);
    }, buf -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        return new AufgabeAnzeige(f.readVarInt(), f.readEnum(Aufgabe.class), f.readUtf(), f.readVarInt() - 1, f.readVarInt(), f.readVarInt(), f.readVarInt(),
                f.readVarInt(), f.readEnum(Stand.class), f.readList(FriendlyByteBuf::readVarInt));
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void an(Iterable<ServerPlayer> spieler) {
        for (ServerPlayer p : spieler) if (p.connection != null) PacketDistributor.sendToPlayer(p, this);
    }
}
