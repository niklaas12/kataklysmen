package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Ebenen;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/** Ebenenwechsel und Pfeiler der vier Bosse, die auf dem Boden kaempfen, in ihren fertigen Arenen. */
@GameTestHolder(Kataklysmen.MODID + "_ebenen")
@PrefixGameTestTemplate(false)
public final class EbenenGameTests {
    private static final int ZEIT = 900 + KataklysmenGameTests.WARTEN;

    @GameTest(template = "leer", batch = "ebenen_winterherz", timeoutTicks = ZEIT)
    public static void ebenen_winterherz(GameTestHelper h) {
        pruefe(h, EventType.EWIGER_WINTER);
    }

    @GameTest(template = "leer", batch = "ebenen_glutfuerst", timeoutTicks = ZEIT)
    public static void ebenen_glutfuerst(GameTestHelper h) {
        pruefe(h, EventType.ASCHESOMMER);
    }

    @GameTest(template = "leer", batch = "ebenen_urwuchs", timeoutTicks = ZEIT)
    public static void ebenen_urwuchs(GameTestHelper h) {
        pruefe(h, EventType.WUCHERUNG);
    }

    @GameTest(template = "leer", batch = "ebenen_lichtschlinger", timeoutTicks = ZEIT)
    public static void ebenen_lichtschlinger(GameTestHelper h) {
        pruefe(h, EventType.EWIGE_NACHT);
    }

    private static Ebenen.Stock stock(PlanArena a, double y) {
        return Ebenen.Stock.von(y - a.ursprung().getY() + 0.1);
    }

    private static void pruefe(GameTestHelper h, EventType e) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        java.util.Random z = new java.util.Random();
        BlockPos o = new BlockPos(100_000 + z.nextInt(4000) * 400, 150, 101_000 + z.nextInt(250) * 4000);
        KampfprobeGameTests.chunks(l, o, true);
        PlanArena a = (PlanArena) ArenaLayout.fuer(e);
        check(h, Arena.vorlageSetzen(l, e, o, a) && a.mitEbenen(), "Vorlage oder Landeplaetze fehlen");
        BossFight f = new BossFight(93, e, o, a);
        Arena.testKampf = f;
        double auftritt = KataklysmenConfig.AUFTRITT_SEK.get();
        KataklysmenConfig.AUFTRITT_SEK.set(1.0);
        Vec3 null0 = Vec3.atLowerCornerOf(o);
        ServerPlayer[] s = new ServerPlayer[1];
        AufgabenBoss[] boss = new AufgabenBoss[1];
        Vec3 unten = a.orte("landung").stream().filter(q -> q.y == o.getY() + 1).min(Comparator.comparingDouble(q -> q.distanceTo(Vec3.atBottomCenterOf(o)))).orElseThrow();
        Vec3[] steht = {unten};
        List<Vec3> proben = new ArrayList<>();
        Map<LivingEntity, PlanArena.Wurfwind> flug = new HashMap<>();
        int[] uhr = {0};
        h.onEachTick(() -> {
            AufgabenBoss b = boss[0];
            if (b == null) return;
            ServerPlayer p = s[0];
            int t = ++uhr[0];
            if (steht[0] != null) p.teleportTo(l, steht[0].x, steht[0].y, steht[0].z, 0f, 0f);
            f.tick(l);
            a.tick(l, f);
            flug.forEach((x, w) -> {
                if (x.onGround() && x.tickCount > 1) LANDUNG.putIfAbsent(x, x.position());
            });
            // Hier flutet nichts den Boden, also darf auch kein Wind aus einer Lavarinne wehen
            for (PlanArena.Wurfwind w : a.wurfwinde()) check(h, !de.fantasyserver.kataklysmen.boss.Boden.lava(l, w.ort()), "Wind aus Lava bei " + w.ort().subtract(null0));
            if (t == 23) {
                KataklysmenConfig.AUFTRITT_SEK.set(auftritt);
                p.setHealth(p.getMaxHealth());
                b.ebenen().wechsle(l);
                check(h, b.ebenen().ziel() != null && b.ebenen().ziel() != Ebenen.Stock.BODEN, "Er will auf eine andere Ebene, nicht " + b.ebenen().ziel());
                check(h, !b.ebenen().geladen(Ebenen.Stock.BODEN), "Erst wird gewarnt");
            }
            if (t == 121) {
                check(h, p.getHealth() == p.getMaxHealth(), "Waehrend der Warnung kein Schaden, Leben " + p.getHealth());
                check(h, a.wurfwinde().stream().anyMatch(w -> w.ort().distanceTo(p.position()) < Ebenen.WIND_NAH + 1 && !b.ebenen().meidet(w.ziel())), "Kein Wurfwind in der Naehe: " + a.wurfwinde());
                werfen(l, a, flug);
                vieleWuerfe(l, a, flug, z);
            }
            if (t == 200) landen(h, flug, null0);
            if (t == 224) {
                double weg = 1 - p.getHealth() / p.getMaxHealth(), jeSek = Skalierung.spannung(4);
                check(h, weg > jeSek * 3.9 && weg < jeSek * 5.6, "Fuenf Sekunden auf der falschen Ebene: " + weg + " des Lebens weg, je Sekunde sollen es " + jeSek + " sein");
                check(h, stock(a, b.getY()) != Ebenen.Stock.BODEN, "Er ist selbst noch am Boden, Hoehe " + (b.getY() - o.getY()));
            }
            if (t == 290) {
                check(h, !b.ebenen().geladen(Ebenen.Stock.BODEN) && a.wurfwinde().isEmpty(), "Danach ist der Boden wieder frei");
                p.setHealth(p.getMaxHealth());
                b.setHealth(b.getMaxHealth() * 0.5f);
            }
            if (t == 294) {
                check(h, b.phase() == 2 && !a.hatPfeiler(), "Phase 2 ohne Pfeiler, ist Phase " + b.phase());
                // Er steht dort, wo gleich der erste Pfeiler aufsteigt
                Vec3 q = a.orte("pfeiler").get(0);
                steht[0] = null;
                p.teleportTo(l, q.x, o.getY() + 1, q.z, 0f, 0f);
                b.setHealth(b.getMaxHealth() * 0.2f);
            }
            if (t == 370) {
                check(h, b.phase() == 3 && a.hatPfeiler(), "Phase 3 mit Pfeilern, ist Phase " + b.phase());
                for (Vec3 q : a.orte("pfeiler")) {
                    BlockPos u = BlockPos.containing(q);
                    check(h, !l.getBlockState(u.below()).isAir() && l.getBlockState(u).getCollisionShape(l, u).isEmpty() && l.getBlockState(u.above()).getCollisionShape(l, u.above()).isEmpty(), "Auf dem Pfeiler " + q.subtract(null0) + " kann man nicht stehen");
                    check(h, a.bossPlaetze().stream().anyMatch(x -> x.distanceTo(q) < 1), "Der Boss kennt den Pfeiler nicht");
                }
                check(h, Math.abs(p.getY() - a.orte("pfeiler").get(0).y) < 0.6, "Der Pfeiler hebt ihn mit, Hoehe " + (p.getY() - o.getY()));
                b.ebenen().wechsle(l);
                for (Vec3 q : a.orte("landung")) if (q.y == o.getY() + 1 && proben.stream().allMatch(x -> x.distanceTo(q) > 14)) proben.add(q);
                check(h, proben.size() >= 4, "Zu wenige Proben am Boden");
            }
            // An mehreren Stellen des Bodens muss ein Wind auf eine sichere Ebene wehen
            int nr = (t - 372) / 32, takt = (t - 372) % 32;
            if (t >= 372 && nr < Math.min(8, proben.size())) {
                if (takt == 0) steht[0] = proben.get(nr);
                if (takt == 31) check(h, a.wurfwinde().stream().anyMatch(w -> w.ort().distanceTo(p.position()) < Ebenen.WIND_NAH + 1 && !b.ebenen().meidet(w.ziel())), "Phase 3: kein Wind bei " + steht[0].subtract(null0) + ", Winde " + a.wurfwinde().size());
            }
            if (t == 630) {
                werfen(l, a, flug);
                vieleWuerfe(l, a, flug, z);
            }
            if (t == 714) {
                landen(h, flug, null0);
                check(h, b.ebenen().geladen(Ebenen.Stock.BODEN) && b.ebenen().geladen(Ebenen.Stock.TIEF), "Der Boden bleibt in Phase 3 verdorben");
                check(h, stock(a, b.getY()).ordinal() >= Ebenen.Stock.MITTE.ordinal(), "Er kaempft oben, ist auf Hoehe " + (b.getY() - o.getY()));
                boss[0] = null;
                f.beenden(l);
                Arena.testKampf = null;
                KampfprobeGameTests.chunks(l, o, false);
                h.succeed();
            }
        });
        KataklysmenGameTests.sobaldTickend(h, l, o, 40, () -> {
            s[0] = mock(h);
            Testhilfe.zaeh(s[0]);
            f.betritt(s[0]);
            f.gong(l);
            f.setWeltstufe(l, 4);
            AufgabenBoss b = (AufgabenBoss) f.bossEntity(l);
            b.angriffeAus = b.abschnitteAus = true;
            boss[0] = b;
        });
    }

    /**
     * Fliegt wie ein Spieler ohne Tasten. Zwei Figuren decken seine Masse (0,6 breit, 1,8 hoch) ab: ein Creeper ohne Willen ist genauso breit,
     * ein verkleinerter Ruestungsstaender genauso hoch.
     */
    private static void wirf(ServerLevel l, PlanArena.Wurfwind w, Map<LivingEntity, PlanArena.Wurfwind> flug) {
        LivingEntity x;
        if (flug.size() % 2 == 0) {
            // Sie duerfen sich nicht gegenseitig schubsen
            Creeper c = new Creeper(EntityType.CREEPER, l) {
                @Override
                public boolean isPushable() {
                    return false;
                }

                @Override
                protected void pushEntities() {}
            };
            c.removeAllGoals(g -> true);
            c.setPersistenceRequired();
            x = c;
        } else {
            x = new ArmorStand(EntityType.ARMOR_STAND, l);
            x.getAttribute(Attributes.SCALE).setBaseValue(1.8 / 1.975);
            x.refreshDimensions();
        }
        x.setInvulnerable(true);
        x.setPos(w.ort());
        x.setOnGround(true);
        x.setDeltaMovement(w.schwung());
        l.addFreshEntity(x);
        flug.put(x, w);
    }

    private static void werfen(ServerLevel l, PlanArena a, Map<LivingEntity, PlanArena.Wurfwind> flug) {
        for (PlanArena.Wurfwind w : a.wurfwinde()) wirf(l, w, flug);
    }

    /** Wo jede Figur zuerst aufsetzt. Auf Eis rutscht sie danach weiter, das zaehlt nicht. */
    private static final Map<LivingEntity, Vec3> LANDUNG = new HashMap<>();

    /** Viele zufaellige Bahnen auf einmal: Was die Rechnung frei nennt, muss auch treffen. */
    private static void vieleWuerfe(ServerLevel l, PlanArena a, Map<LivingEntity, PlanArena.Wurfwind> flug, java.util.Random z) {
        List<Vec3> orte = a.orte("landung");
        for (int i = 0; i < 1500 && flug.size() < 200; i++) {
            Vec3 q = orte.get(z.nextInt(orte.size())), ziel = orte.get(z.nextInt(orte.size()));
            Vec3 von = new Vec3(q.x + z.nextDouble() * 6 - 3, q.y, q.z + z.nextDouble() * 6 - 3);
            double y = de.fantasyserver.kataklysmen.boss.Boden.unter(l, von.x, von.y + 0.6, von.z, 2);
            if (Double.isNaN(y) || Double.isNaN(de.fantasyserver.kataklysmen.boss.Boden.unter(l, ziel.x, ziel.y + 0.5, ziel.z, 1)) || Math.hypot(ziel.x - von.x, ziel.z - von.z) < 2.5 || Math.hypot(ziel.x - von.x, ziel.z - von.z) > 40) continue;
            von = new Vec3(von.x, y, von.z);
            if (de.fantasyserver.kataklysmen.boss.Boden.lava(l, von) || !l.noCollision(new net.minecraft.world.phys.AABB(von.x - 0.3, y + 0.1, von.z - 0.3, von.x + 0.3, y + 1.8, von.z + 0.3))) continue;
            Vec3 v = PlanArena.wurfbahn(l, von, ziel, true);
            if (v == null) continue;
            wirf(l, new PlanArena.Wurfwind(von, ziel, v, 0), flug);
        }
    }

    private static void landen(GameTestHelper h, Map<LivingEntity, PlanArena.Wurfwind> flug, Vec3 null0) {
        List<String> daneben = new ArrayList<>();
        flug.forEach((x, w) -> {
            Vec3 da = LANDUNG.getOrDefault(x, x.position());
            if (x.isRemoved() || da.distanceTo(w.ziel()) >= 2.5) daneben.add(x.getType().toShortString() + " von " + w.ort().subtract(null0) + " nach " + w.ziel().subtract(null0) + " mit " + w.schwung() + ", landet bei " + da.subtract(null0) + (x.isRemoved() ? " (weg)" : ""));
            x.discard();
        });
        int n = flug.size();
        LANDUNG.clear();
        flug.clear();
        for (String d : daneben) Kataklysmen.LOGGER.warn("WURF daneben: {}", d);
        Kataklysmen.LOGGER.info("WURF: {} von {} daneben", daneben.size(), n);
        check(h, daneben.isEmpty(), daneben.size() + " von " + n + " Wuerfen gehen daneben: " + (daneben.isEmpty() ? "" : daneben.get(0)));
    }
}
