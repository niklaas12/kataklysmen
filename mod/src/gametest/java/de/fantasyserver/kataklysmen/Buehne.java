package de.fantasyserver.kataklysmen;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Eine freie Platte weitab der anderen Tests: Zauber reichen weiter als eine Testvorlage. Ein Test nach dem anderen. */
final class Buehne {
    /** Hier steht der Zauberer, er schaut nach Sueden (+z). */
    static final BlockPos MITTE = new BlockPos(4008, 100, 4008);

    private final GameTestHelper h;
    final ServerLevel l;
    final ServerPlayer p;

    Buehne(GameTestHelper h) {
        this.h = h;
        l = h.getLevel();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 3; z++) {
            l.setChunkForced((MITTE.getX() >> 4) + x, (MITTE.getZ() >> 4) + z, true);
            l.getChunk((MITTE.getX() >> 4) + x, (MITTE.getZ() >> 4) + z);
        }
        l.setDayTime(6000);
        raeume();
        p = KataklysmenGameTests.mock(h);
        p.teleportTo(l, MITTE.getX() + 0.5, MITTE.getY(), MITTE.getZ() + 0.5, 0f, 0f);
    }

    GameTestHelper h() {
        return h;
    }

    AABB raum() {
        return new AABB(MITTE).inflate(40, 30, 40);
    }

    /** Alles weg ausser Spielern, frischer Boden. */
    void raeume() {
        l.getEntitiesOfClass(Entity.class, raum(), e -> !(e instanceof ServerPlayer)).forEach(Entity::discard);
        for (BlockPos q : BlockPos.betweenClosed(MITTE.offset(-13, -6, -13), MITTE.offset(13, 10, 34)))
            l.setBlock(q, (q.getY() == MITTE.getY() - 1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    void ende() {
        l.getServer().getPlayerList().remove(p);
        raeume();
    }

    /** Ein Ziel, das stehen bleibt und viel aushaelt. */
    Mob ziel(double vor, double seite) {
        Mob m = EntityType.HUSK.create(l);
        m.setBaby(false);
        m.moveTo(MITTE.getX() + 0.5 + seite, MITTE.getY(), MITTE.getZ() + 0.5 + vor, 180, 0);
        m.setNoAi(true);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(190);
        m.setHealth(190);
        l.addFreshEntity(m);
        return m;
    }

    void schaueAuf(LivingEntity z) {
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, z.getBoundingBox().getCenter());
        p.setYHeadRot(p.getYRot());
    }

    Vec3 ort(double x, double y, double z) {
        return new Vec3(MITTE.getX() + 0.5 + x, MITTE.getY() + y, MITTE.getZ() + 0.5 + z);
    }
}
