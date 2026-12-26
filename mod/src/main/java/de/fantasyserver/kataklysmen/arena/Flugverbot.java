package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * In den Arenen fliegt niemand, egal woher es kommt: Gleiten (Elytra, auch im Zusatzplatz, Herkunft, Zauber; der Start scheitert
 * schon in {@link de.fantasyserver.kataklysmen.mixin.GleitenMixin}), das Flug-Attribut von NeoForge (Affixe, Traenke, Relikte),
 * das alte Flugrecht und fliegende Reittiere. Kreativmodus und Zuschauer sind ausgenommen. Laeuft auf beiden Seiten, sonst flattert
 * der Client bis zur Antwort des Servers.
 */
public final class Flugverbot {
    private static final ResourceLocation SPERRE = Kataklysmen.id("flugverbot");
    /** So lange darf ein Reittier ohne Boden sein, bevor es als Flug gilt (ein Sprung ist kuerzer). */
    private static final int REITTIER_TICKS = 30;
    private static final Map<UUID, Integer> SCHWEBT = new HashMap<>();
    private static final Map<UUID, Integer> GEMELDET = new HashMap<>();

    private Flugverbot() {}

    /** Gilt das Verbot fuer diesen Spieler gerade? */
    public static boolean gilt(Player p) {
        return !p.isCreative() && !p.isSpectator() && (p.level().dimension() == Arena.DIMENSION || !p.level().isClientSide() && Arena.kampf(p.level()) != null);
    }

    @SubscribeEvent
    public static void vor(PlayerTickEvent.Pre e) {
        durchsetzen(e.getEntity());
    }

    @SubscribeEvent
    public static void nach(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        durchsetzen(p);
        if (p instanceof ServerPlayer s) reittier(s);
    }

    static void durchsetzen(Player p) {
        AttributeInstance a = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (!gilt(p)) {
            if (a != null && !p.level().isClientSide() && a.hasModifier(SPERRE)) a.removeModifier(SPERRE);
            return;
        }
        boolean flog = p.isFallFlying() || p.getAbilities().flying;
        // -1 auf das Ergebnis schaltet das Attribut ab, ganz gleich, wer es einschaltet
        if (a != null && !p.level().isClientSide() && !a.hasModifier(SPERRE)) a.addTransientModifier(new AttributeModifier(SPERRE, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        if (p.isFallFlying()) p.stopFallFlying();
        if (p.getAbilities().flying || p.getAbilities().mayfly) {
            p.getAbilities().flying = false;
            p.getAbilities().mayfly = false;
            if (p instanceof ServerPlayer) p.onUpdateAbilities();
        }
        if (flog && p instanceof ServerPlayer s) melde(s);
    }

    private static void reittier(ServerPlayer p) {
        Entity r = p.getVehicle();
        if (r == null || !gilt(p) || r.onGround() || r.isInWater() || r.getDeltaMovement().y < -0.35) {
            SCHWEBT.remove(p.getUUID());
            return;
        }
        if (SCHWEBT.merge(p.getUUID(), 1, Integer::sum) < REITTIER_TICKS) return;
        SCHWEBT.remove(p.getUUID());
        p.stopRiding();
        melde(p);
    }

    /** Hoechstens alle fuenf Sekunden ein Hinweis. */
    static void melde(ServerPlayer p) {
        int jetzt = p.server.getTickCount();
        Integer letzte = GEMELDET.get(p.getUUID());
        if (letzte != null && jetzt - letzte >= 0 && jetzt - letzte < 100) return;
        GEMELDET.put(p.getUUID(), jetzt);
        p.displayClientMessage(Component.translatable("kataklysmen.arena.kein_flug").withStyle(ChatFormatting.GRAY), true);
    }
}
