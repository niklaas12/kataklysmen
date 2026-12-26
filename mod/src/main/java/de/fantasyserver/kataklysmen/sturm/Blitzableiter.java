package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Blitzableiter ueber die POI-Daten (wie Vanilla bei natuerlichen Blitzen). Friends &amp; Foes registriert seine
 * Kupfer-Varianten als eigene POI-Typen ({@code friendsandfoes:exposed_lightning_rod} usw.): Gezaehlt wird jeder
 * POI-Typ, dessen Name auf {@code lightning_rod} endet.
 */
public final class Blitzableiter {
    private Blitzableiter() {}

    static boolean istAbleiter(Holder<PoiType> h) {
        return h.is(PoiTypes.LIGHTNING_ROD) || h.unwrapKey().map(k -> k.location().getPath().endsWith("lightning_rod")).orElse(false);
    }

    /** Naechster Blitzableiter im Umkreis (quadratische Suche wie Vanilla). */
    public static Optional<BlockPos> naechster(ServerLevel level, BlockPos pos, int radius) {
        if (radius <= 0) return Optional.empty();
        return level.getPoiManager().findClosest(Blitzableiter::istAbleiter, pos, radius, PoiManager.Occupancy.ANY);
    }

    /** Einschlagpunkt eines Blitzes, den ein Ableiter abzieht: die Spitze des Ableiters (wie Vanilla). */
    public static Vec3 spitze(BlockPos ableiter) {
        return Vec3.atBottomCenterOf(ableiter.above());
    }

    /** Beruehrt die Entity einen Blitzableiter (Abstand zum Block hoechstens blitzableiterKontakt)? */
    public static boolean kontakt(ServerLevel level, Entity e) {
        double r = KataklysmenConfig.BLITZABLEITER_KONTAKT.get();
        return naechster(level, e.blockPosition(), (int) Math.ceil(r) + 1)
                .filter(b -> Vec3.atCenterOf(b).distanceTo(e.position().add(0, e.getBbHeight() / 2, 0)) <= r + 0.5)
                .isPresent();
    }
}
