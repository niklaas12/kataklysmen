package de.fantasyserver.kataklysmen.net;

import de.fantasyserver.kataklysmen.Kataklysmen;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Zeichen am Boden und Erschuetterungen im Bosskampf. Der Client zeichnet sie selbst (client/BodenZeichen), darum haengen
 * Warnungen nicht von der Partikel-Einstellung ab.
 *
 * @param art   Form, siehe {@link Art}
 * @param a     Kreis, Ring, Feld (Boden unter Spannung): Radius; Kegel, Streifen: Laenge; Welle: Bloecke je Tick; Beben: Staerke; Ziel: Radius am Boden
 * @param b     Ring: innerer Radius; Kegel: halber Winkel; Streifen: halbe Breite; Welle: groesster Radius; Beben: Reichweite;
 *              Ziel: so weit reisst es andere mit (0 = niemanden)
 *              Ebene (unbrauchbar, client/EbenenBelag): y = Unterkante, a = Hoehe, b = wie weit sie belegt ist (0-1), farbe = Nummer des Ereignisses
 * @param yaw   Richtung von Kegel und Streifen
 * @param ticks so lange bis zum Treffer (die Form fuellt sich in dieser Zeit), Beben: Dauer; Ziel: 0 nimmt das Zeichen weg
 * @param wen   Ziel, Ring: Entity, an der das Zeichen haengt und mit der es wandert, sonst -1
 */
public record KampfEffekt(Art art, int farbe, float x, float y, float z, float a, float b, float yaw, int ticks, int wen) implements CustomPacketPayload {
    public enum Art { KREIS, RING, KEGEL, STREIFEN, WELLE, BEBEN, ZIEL, FELD, EBENE, STURM }

    public KampfEffekt(Art art, int farbe, float x, float y, float z, float a, float b, float yaw, int ticks) {
        this(art, farbe, x, y, z, a, b, yaw, ticks, -1);
    }

    public static final Type<KampfEffekt> TYPE = new Type<>(Kataklysmen.id("kampf_effekt"));
    public static final StreamCodec<ByteBuf, KampfEffekt> CODEC = StreamCodec.of((buf, s) -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        f.writeByte(s.art.ordinal());
        f.writeInt(s.farbe);
        f.writeFloat(s.x);
        f.writeFloat(s.y);
        f.writeFloat(s.z);
        f.writeFloat(s.a);
        f.writeFloat(s.b);
        f.writeFloat(s.yaw);
        f.writeVarInt(s.ticks);
        f.writeVarInt(s.wen + 1);
    }, buf -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        return new KampfEffekt(Art.values()[Math.floorMod(f.readByte(), Art.values().length)], f.readInt(), f.readFloat(), f.readFloat(), f.readFloat(),
                f.readFloat(), f.readFloat(), f.readFloat(), f.readVarInt(), f.readVarInt() - 1);
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void an(Iterable<ServerPlayer> spieler) {
        for (ServerPlayer p : spieler) if (p.connection != null) PacketDistributor.sendToPlayer(p, this);
    }
}
