package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Diener;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArena;
import de.fantasyserver.kataklysmen.sturm.SturmaugeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/** Diener: Wesen, die den Bossen beistehen. */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class DienerGameTests {
    private DienerGameTests() {}

    @GameTest(template = "leer", batch = "diener", timeoutTicks = 300)
    public static void diener(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        SturmaugeArena a = SturmaugeArena.klein(6);
        a.planen(o);
        BossFight f = new BossFight(98, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        ServerPlayer p = mock(h);
        Testhilfe.zaeh(p);
        f.betritt(p);
        f.gong(l);
        f.setWeltstufe(l, 4);
        SturmaugeEntity b = (SturmaugeEntity) f.bossEntity(l);
        b.angriffeAus = b.ortsfest = b.abschnitteAus = true;
        b.teleportTo(o.getX() + 0.5, o.getY() + 14, o.getZ() + 0.5);
        // Der Testplatz steckt in einer Kiste aus Barrieren, durch die kein Diener kommt: daneben auf die flache Welt
        BlockPos frei = new BlockPos(o.getX() + 18, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, o.getX() + 18, o.getZ() + 18), o.getZ() + 18);
        p.teleportTo(l, frei.getX() + 0.5, frei.getY(), frei.getZ() + 0.5, 0f, 0f);
        AABB hier = new AABB(frei).inflate(40);

        // Jede Art aller fuenf Events
        for (EventType t : EventType.values()) {
            List<EntityType<?>> arten = new ArrayList<>();
            for (Holder<EntityType<?>> x : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(Diener.tag(t))) arten.add(x.value());
            check(h, !arten.isEmpty(), "Keine Diener fuer " + t.id());
            for (EntityType<?> art : arten) {
                String n = EntityType.getKey(art).toString();
                Mob m = b.diener().rufe(l, art, new Vec3(p.getX() + 3, p.getY(), p.getZ()));
                check(h, m != null && Diener.ist(m) && m.isPersistenceRequired() && !m.isBaby() && m.getPassengers().isEmpty(), n + " erscheint nicht richtig");
                check(h, m.getTarget() == p, n + " greift den Spieler nicht an, sondern " + m.getTarget());
                double normal = m.getMaxHealth() / Skalierung.dienerLeben(4);
                check(h, Skalierung.dienerLeben(4) == 6 && normal >= 5, n + " hat zu wenig Leben: " + m.getMaxHealth());

                float vorher = b.getHealth();
                b.hurt(l.damageSources().mobAttack(m), 50f);
                m.setTarget(b);
                check(h, b.getHealth() == vorher && m.getTarget() != b, n + " schadet dem Boss");
                m.hurt(l.damageSources().mobAttack(b), 5f);
                m.hurt(l.damageSources().lava(), 5f);
                check(h, m.getHealth() == m.getMaxHealth(), n + " nimmt Schaden von seinem Boss oder von Lava");

                p.invulnerableTime = 0;
                p.setHealth(p.getMaxHealth());
                p.hurt(l.damageSources().mobAttack(m), 0.5f);
                float weg = p.getMaxHealth() - p.getHealth();
                check(h, Math.abs(weg - Skalierung.dienerTreffer(4) * p.getMaxHealth()) < 1.5, n + ": Ein Treffer nimmt " + weg);

                m.hurt(l.damageSources().playerAttack(p), 1e6f);
                check(h, m.isDeadOrDying(), n + " stirbt nicht");
                m.remove(Entity.RemovalReason.KILLED);
            }
        }
        check(h, l.getEntitiesOfClass(ItemEntity.class, hier).isEmpty() && l.getEntitiesOfClass(ExperienceOrb.class, hier).isEmpty(), "Diener lassen nichts fallen");
        check(h, l.getEntitiesOfClass(Mob.class, hier, m -> m != b && !f.istBoss(m) && !Diener.ist(m) && m instanceof net.minecraft.world.entity.monster.Slime).isEmpty(), "Der Magmawuerfel zerfaellt nicht");

        // Eine Welle: erst der Ring, dann hoechstens so viele wie erlaubt, nahe am Spieler
        p.setHealth(p.getMaxHealth());
        int[] uhr = {0}, n = {0};
        h.onEachTick(() -> {
            f.tick(l);
            int t = ++uhr[0];
            List<Mob> da = l.getEntitiesOfClass(Mob.class, hier, Diener::ist);
            if (t == 12) {
                check(h, da.stream().noneMatch(LivingEntity::isAlive), "Tote Diener bleiben liegen: " + da);
                n[0] = b.diener().welle(l);
                check(h, n[0] >= 1 && n[0] <= Diener.anzahl(4, 1), "Welle mit " + n[0] + " Dienern");
            }
            if (t == 20) check(h, da.isEmpty(), "Erst das Zeichen, dann der Diener");
            if (t == 42) {
                check(h, da.size() == n[0] && b.diener().lebendig() == n[0], n[0] + " angekuendigt, " + da.size() + " da");
                for (Mob m : da) check(h, m.distanceTo(p) < 16, "Zu weit weg: " + m.distanceTo(p));
                check(h, b.diener().welle(l) == Diener.anzahl(4, 1) - n[0] || n[0] < Diener.anzahl(4, 1), "Mehr als erlaubt");
            }
            if (t == 80) {
                f.beenden(l);
                check(h, l.getEntitiesOfClass(Mob.class, hier, Diener::ist).isEmpty(), "Nach dem Kampf sind die Diener weg");
                Arena.testKampf = null;
                h.succeed();
            }
        });
    }
}
