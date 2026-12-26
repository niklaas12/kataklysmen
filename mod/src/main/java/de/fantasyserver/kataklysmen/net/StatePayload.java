package de.fantasyserver.kataklysmen.net;

import de.fantasyserver.kataklysmen.Kataklysmen;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Event-Zustand fuer die Client-Visuals (Abschnitt 10), alle 2 Sekunden und bei jedem Wechsel.
 * <ul>
 * <li>{@code event}: Ordinal von EventType, -1 = keins (oder Spieler im Nether/End);</li>
 * <li>{@code phase}: Ordinal von Phase;</li>
 * <li>{@code strength}: Ziel des Staerke-Reglers 0-1 (der Client blendet weich ueber Sekunden);</li>
 * <li>{@code texStage}: Texturvarianten 0 aus, 1 leicht, 2 voll;</li>
 * <li>{@code hint}: Hinweisstaerke 0-1 (waechst mit der Laufzeit);</li>
 * <li>{@code hintYaw}: Richtung zum Riss als Gierwinkel, verrauscht, NaN = keine; nie eine Position oder Entfernung;</li>
 * <li>{@code near}: Naehe 0-1, nur fuer die Staerke des Hinweises;</li>
 * <li>{@code storm}: Pulsphase (Sturm/Hitzewelle/Bluete/Finsternis);</li>
 * <li>{@code boeen}: Faktor der Boeen fuer diesen Spieler (Origin-Faktor "boeen", Windwesen 0,5);</li>
 * <li>{@code nachtsicht}: Faktor auf Dunkel-Overlay und Sichtverlust durch Schlaflos (Origin-Faktor "nachtsicht").</li>
 * </ul>
 */
public record StatePayload(int event, int phase, float strength, int texStage, float hint, float hintYaw, float near, boolean storm, float boeen, float nachtsicht)
        implements CustomPacketPayload {
    public static final StatePayload NONE = new StatePayload(-1, 0, 0f, 0, 0f, Float.NaN, 0f, false, 1f, 1f);

    public static final Type<StatePayload> TYPE = new Type<>(Kataklysmen.id("state"));
    public static final StreamCodec<ByteBuf, StatePayload> CODEC = StreamCodec.of((buf, s) -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        f.writeByte(s.event);
        f.writeByte(s.phase);
        f.writeFloat(s.strength);
        f.writeByte(s.texStage);
        f.writeFloat(s.hint);
        f.writeFloat(s.hintYaw);
        f.writeFloat(s.near);
        f.writeBoolean(s.storm);
        f.writeFloat(s.boeen);
        f.writeFloat(s.nachtsicht);
    }, buf -> {
        FriendlyByteBuf f = new FriendlyByteBuf(buf);
        return new StatePayload(f.readByte(), f.readByte(), f.readFloat(), f.readByte(), f.readFloat(), f.readFloat(), f.readFloat(), f.readBoolean(), f.readFloat(), f.readFloat());
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void send(ServerPlayer p, StatePayload s) {
        if (p.connection == null) return;
        PacketDistributor.sendToPlayer(p, s);
    }
}
