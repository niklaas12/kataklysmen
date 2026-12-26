package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.boss.BossTeil;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Event-Blitze (Abschnitt 2 und 9): {@code visualOnly}, dazu der Entity-Tag {@link CataclysmManager#EVENT_BLITZ_TAG}.
 * Kein Feuer, keine Mob-Verwandlung; Kupfer entrosten und Blitzableiter schalten macht Vanilla trotzdem (erlaubt).
 * Den Schaden berechnet der Mod hier.
 */
public final class Blitz {
    private Blitz() {}

    /** Nur der sichtbare Blitz, ohne Schaden (z. B. bei der Entladung, die ihren Schaden selbst macht). */
    @Nullable
    public static LightningBolt sichtbar(ServerLevel level, Vec3 pos) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(level);
        if (b == null) return null;
        b.moveTo(pos);
        b.setVisualOnly(true);
        b.addTag(CataclysmManager.EVENT_BLITZ_TAG);
        level.addFreshEntity(b);
        return b;
    }

    /** Event-Blitz mit Schaden und Ladung aus der Config. */
    public static void einschlag(ServerLevel level, Vec3 pos) {
        einschlag(level, pos, KataklysmenConfig.BLITZ_SCHADEN.get().floatValue(), KataklysmenConfig.BLITZ_SCHADEN_RADIUS.get(),
                KataklysmenConfig.BLITZ_LADUNG_DIREKT.get().floatValue(), KataklysmenConfig.BLITZ_LADUNG_NAH.get().floatValue(),
                KataklysmenConfig.BLITZ_LADUNG_NAH_RADIUS.get());
    }

    /**
     * Blitz mit eigenem Schaden: Lebewesen im Schadensumkreis nehmen Blitzschaden, Spieler dort bekommen die
     * direkte Ladung, Spieler im weiteren Umkreis die kleine Ladung. Bosse und ihre Teile sind ausgenommen.
     */
    public static void einschlag(ServerLevel level, Vec3 pos, float schaden, double radius, float ladung, float ladungNah, double nahRadius) {
        sichtbar(level, pos);
        double r = Math.max(radius, nahRadius);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(r, r + 2, r))) {
            if (e instanceof BossTeil || !e.isAlive()) continue;
            if (e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator())) continue;
            double dist = e.position().distanceTo(pos);
            if (dist <= radius) {
                if (schaden > 0) e.hurt(level.damageSources().lightningBolt(), schaden);
                if (e instanceof ServerPlayer p) Aufgeladen.laden(p, ladung);
            } else if (dist <= nahRadius && e instanceof ServerPlayer p) {
                Aufgeladen.laden(p, ladungNah);
            }
        }
    }
}
