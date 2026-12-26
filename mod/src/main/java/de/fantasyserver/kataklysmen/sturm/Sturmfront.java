package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.compat.Colonies;
import de.fantasyserver.kataklysmen.compat.Origins;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.item.SturmAmulett;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Sturmfront in der Oberwelt (Abschnitt 9). Laeuft je Spieler einmal pro Sekunde.
 * <ul>
 * <li>Event-Blitze in der Sturmphase, bevorzugt auf Spieler mit Metallruestung. Blitzableiter im Umkreis ziehen sie
 * ab. Im Kolonie-Gebiet plus Puffer gibt es keine Event-Blitze.</li>
 * <li>Hinweis (Abschnitt 7): ferne Blitze nur in Richtung des Risses, haeufiger mit der Hinweisstaerke.</li>
 * <li>Boeen: Der Wind wird auf dem Client berechnet. Der Server prueft nur grob und wirft fliegende Spieler im
 * Sturm gelegentlich aus dem Flug.</li>
 * <li>Aufgeladen steigt nicht von selbst (Bedingung immer falsch), Blitzableiter bauen die Ladung ab.</li>
 * <li>Sturm-Amulett blockt Regenschaden: NeoOrigins setzt {@code damage_in_water} mit {@code include_rain} als
 * Schadensart {@code minecraft:drown} um (in Wasser oder Regen). Geblockt wird nur, wenn der Spieler nicht im
 * Wasser steht, echtes Ertrinken bleibt.</li>
 * </ul>
 */
public final class Sturmfront {
    private static final RandomSource RANDOM = RandomSource.create();

    private Sturmfront() {}

    /** Beim Laden der Klasse: Aufgeladen steigt nie passiv, nur durch Blitze. */
    public static void init() {
        Debuffs.setCondition(DebuffType.AUFGELADEN, p -> false);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 7) return;
        sekunde(p);
    }

    /** Eine Sekunde Sturmfront-Logik fuer einen Spieler. */
    public static void sekunde(ServerPlayer p) {
        Aufgeladen.sekunde(p);
        CataclysmData d = CataclysmData.get(p.server);
        if (d.phase != Phase.ACTIVE || d.eventType != EventType.STURMFRONT) return;
        if (p.level().dimension() != Level.OVERWORLD || p.isCreative() || p.isSpectator()) return;
        ServerLevel level = p.serverLevel();
        float hint = CataclysmManager.hintStrength(d);
        if (d.pulseStorm) {
            float metall = Aufgeladen.metallAnteil(p);
            double rate = KataklysmenConfig.BLITZE_PRO_MINUTE.get() * (1 + (KataklysmenConfig.BLITZ_METALL_FAKTOR.get() - 1) * metall) / 60.0;
            if (RANDOM.nextDouble() < rate) blitzBei(level, p, metall);
            boeen(p);
        }
        double hinweis = KataklysmenConfig.FERNE_BLITZE_PRO_MINUTE.get() * hint * (d.pulseStorm ? 1.0 : 0.25) / 60.0;
        if (d.riss != null && RANDOM.nextDouble() < hinweis) hinweisBlitz(level, p, d);
    }

    /** Ein Event-Blitz um den Spieler. Mit Metallruestung trifft er mit dem Metall-Anteil direkt neben ihn. */
    static void blitzBei(ServerLevel level, ServerPlayer p, float metall) {
        double a = RANDOM.nextDouble() * Math.PI * 2;
        double r = RANDOM.nextFloat() < metall
                ? RANDOM.nextDouble() * KataklysmenConfig.BLITZ_METALL_TREFFER_RADIUS.get()
                : 4 + RANDOM.nextDouble() * Math.max(0, KataklysmenConfig.BLITZ_ABSTAND_MAX.get() - 4);
        ziel(level, p.getX() + Math.cos(a) * r, p.getZ() + Math.sin(a) * r);
    }

    /** Ferner Hinweis-Blitz in Richtung des Risses (Richtung mit dem festen Rauschen des Events). */
    static void hinweisBlitz(ServerLevel level, ServerPlayer p, CataclysmData d) {
        BlockPos riss = d.riss;
        if (riss == null) return;
        double base = Math.atan2(riss.getZ() + 0.5 - p.getZ(), riss.getX() + 0.5 - p.getX()) + Math.toRadians(d.hintNoise);
        double a = base + (RANDOM.nextDouble() * 2 - 1) * Math.toRadians(20);
        double r = 48 + RANDOM.nextDouble() * 48;
        ziel(level, p.getX() + Math.cos(a) * r, p.getZ() + Math.sin(a) * r);
    }

    /** Schlaegt an x/z ein (Hoehe vom Gelaende), Blitzableiter ziehen ab, nie im Kolonie-Gebiet. Nur geladene Chunks. */
    @Nullable
    public static Vec3 ziel(ServerLevel level, double x, double z) {
        BlockPos col = BlockPos.containing(x, level.getSeaLevel(), z);
        if (!level.hasChunkAt(col)) return null;
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, col);
        Vec3 pos = Blitzableiter.naechster(level, ground, KataklysmenConfig.BLITZABLEITER_RADIUS.get())
                .map(Blitzableiter::spitze)
                .orElse(Vec3.atBottomCenterOf(ground));
        if (Colonies.isProtected(level, BlockPos.containing(pos))) return null;
        Blitz.einschlag(level, pos);
        return pos;
    }

    /** Grobe Server-Pruefung der Boeen: Fliegen im Sturm unter freiem Himmel ist kaum moeglich. */
    public static void boeen(ServerPlayer p) {
        boolean fliegt = p.isFallFlying() || (p.getAbilities().flying && !p.isCreative());
        if (!fliegt || !p.level().canSeeSky(p.blockPosition())) return;
        double chance = KataklysmenConfig.BOEEN_ABSTURZ_CHANCE.get() * Origins.factor(p, "boeen").rate();
        if (RANDOM.nextDouble() >= chance) return;
        if (p.isFallFlying()) p.stopFallFlying();
        if (p.getAbilities().flying) {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
        float yaw = RANDOM.nextFloat() * 360f;
        p.push(Mth.sin(yaw * Mth.DEG_TO_RAD) * 0.6, -0.2, Mth.cos(yaw * Mth.DEG_TO_RAD) * 0.6);
        p.hurtMarked = true;
    }

    /** Sturm-Amulett blockt Regenschaden (drown im Regen, nicht im Wasser). */
    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getSource().is(DamageTypes.DROWN)) return;
        if (p.isInWater() || !p.isInWaterOrRain()) return;
        if (SturmAmulett.traegt(p)) e.setCanceled(true);
    }
}
