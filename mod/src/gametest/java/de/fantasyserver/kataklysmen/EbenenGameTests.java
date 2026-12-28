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

    /** Die ganze Giesserei steht unter Lava: Von ueberall fuehrt eine Bahn auf einen trockenen Platz, und ein Spieler ist schnell heraus. */
    @GameTest(template = "leer", batch = "lava_glutfuerst", timeoutTicks = 200 + KataklysmenGameTests.WARTEN)
    public static void lava_glutfuerst(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        java.util.Random z = new java.util.Random();
        BlockPos o = new BlockPos(100_000 + z.nextInt(4000) * 400, 150, 101_000 + z.nextInt(250) * 4000);
        KampfprobeGameTests.chunks(l, o, true);
        var a = (de.fantasyserver.kataklysmen.asche.GlutfuerstArena) ArenaLayout.fuer(EventType.ASCHESOMMER);
        check(h, Arena.vorlageSetzen(l, EventType.ASCHESOMMER, o, a), "Vorlage fehlt");
        BossFight f = new BossFight(94, EventType.ASCHESOMMER, o, a);
        Arena.testKampf = f;
        double auftritt = KataklysmenConfig.AUFTRITT_SEK.get();
        KataklysmenConfig.AUFTRITT_SEK.set(1.0);
        // Von Anfang an angemeldet: Mitten im Tick duerfen nicht hunderte Schritte dazukommen
        Runnable[] jeTick = new Runnable[1];
        h.onEachTick(() -> {
            if (jeTick[0] != null) jeTick[0].run();
        });
        KataklysmenGameTests.sobaldTickend(h, l, o, 40, () -> {
            ServerPlayer p = mock(h);
            Testhilfe.zaeh(p);
            f.betritt(p);
            f.gong(l);
            var b = (de.fantasyserver.kataklysmen.asche.GlutfuerstEntity) f.bossEntity(l);
            b.angriffeAus = b.abschnitteAus = true;
            KataklysmenConfig.AUFTRITT_SEK.set(auftritt);
            h.runAfterDelay(70, () -> {
                b.lavaSchub(a.alles(), 1, 400);
                h.runAfterDelay(4, () -> {
                    Vec3 null0 = Vec3.atLowerCornerOf(o);
                    List<BlockPos> nass = a.alles().stream().filter(q -> l.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA) && l.getBlockState(q.above()).isAir() && l.getBlockState(q.above(2)).isAir()).toList();
                    check(h, nass.size() > 1000, "Lava fehlt: " + nass.size());
                    Map<LivingEntity, PlanArena.Wurf> flug = new HashMap<>();
                    List<String> ohne = new ArrayList<>();
                    for (int i = 0; i < 200; i++) {
                        Vec3 q = Vec3.atBottomCenterOf(nass.get(z.nextInt(nass.size())));
                        PlanArena.Wurf w = a.auswurf(l, q, x -> true);
                        if (w == null) ohne.add(q.subtract(null0).toString());
                        else wirf(l, w, flug);
                    }
                    Kataklysmen.LOGGER.info("AUSWURF: {} von 200 ohne Bahn: {}", ohne.size(), ohne);
                    check(h, ohne.size() <= 10, ohne.size() + " von 200 Stellen ohne Weg aus der Lava: " + ohne);
                    int[] uhr = {0, -1};
                    Vec3 mitten = Vec3.atBottomCenterOf(nass.stream().min(Comparator.comparingDouble(q -> q.distSqr(o))).orElseThrow());
                    p.teleportTo(l, mitten.x, mitten.y, mitten.z, 0f, 0f);
                    p.setRemainingFireTicks(300);
                    jeTick[0] = () -> {
                        for (LivingEntity x : flug.keySet()) if (x.onGround() && x.tickCount > 1) LANDUNG.putIfAbsent(x, x.position());
                        if (++uhr[0] > 0 && uhr[1] < 0 && a.getragen(p)) uhr[1] = uhr[0];
                        if (uhr[0] != 60) return;
                        check(h, uhr[1] > 0 && uhr[1] <= KataklysmenConfig.LAVA_AUSWURF_TICKS.get() + 5, "Die Lava muss den Spieler nach kurzer Zeit auswerfen, nach " + uhr[1] + " Ticks");
                        check(h, p.getRemainingFireTicks() <= 40, "Er brennt danach nur kurz: " + p.getRemainingFireTicks());
                        landen(h, flug, null0);
                        f.beenden(l);
                        Arena.testKampf = null;
                        KampfprobeGameTests.chunks(l, o, false);
                        jeTick[0] = null;
                        h.succeed();
                    };
                });
            });
        });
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
        Map<LivingEntity, PlanArena.Wurf> flug = new HashMap<>();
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
            // Aus der Lava wirft kein Feld
            for (PlanArena.Wurf w : a.geladeneFelder()) check(h, !de.fantasyserver.kataklysmen.boss.Boden.lava(l, w.ort()), "Sprungfeld in der Lava bei " + w.ort().subtract(null0));
            if (t == 23) {
                KataklysmenConfig.AUFTRITT_SEK.set(auftritt);
                p.setHealth(p.getMaxHealth());
                b.ebenen().wechsle(l);
                check(h, b.ebenen().ziel() != null && b.ebenen().ziel() != Ebenen.Stock.BODEN, "Er will auf eine andere Ebene, nicht " + b.ebenen().ziel());
                check(h, !b.ebenen().geladen(Ebenen.Stock.BODEN), "Erst wird gewarnt");
            }
            if (t == 121) {
                check(h, p.getHealth() == p.getMaxHealth(), "Waehrend der Warnung kein Schaden, Leben " + p.getHealth());
                check(h, a.geladeneFelder().stream().anyMatch(w -> w.ort().distanceTo(p.position()) < NAH && !b.ebenen().meidet(w.ziel())), "Kein geladenes Sprungfeld in der Naehe: " + a.geladeneFelder());
                if (a.verteilt()) verteilt(h, a, b, null0);
                werfen(l, a, flug);
                vieleWuerfe(l, a, flug, z);
            }
            if (t == 200) landen(h, flug, null0);
            if (t == 244) {
                double weg = 1 - p.getHealth() / p.getMaxHealth(), jeSek = Skalierung.spannung(4);
                check(h, weg > jeSek * 3.9 && weg < jeSek * 5.6, "Fuenf Sekunden auf der falschen Ebene: " + weg + " des Lebens weg, je Sekunde sollen es " + jeSek + " sein");
                check(h, stock(a, b.getY()) != Ebenen.Stock.BODEN, "Er ist selbst noch am Boden, Hoehe " + (b.getY() - o.getY()));
            }
            if (t == 310) {
                check(h, !b.ebenen().geladen(Ebenen.Stock.BODEN) && a.geladeneFelder().isEmpty(), "Danach ist der Boden wieder frei");
                p.setHealth(p.getMaxHealth());
                b.setHealth(b.getMaxHealth() * 0.5f);
            }
            if (t == 314) {
                check(h, b.phase() == 2 && !a.hatPfeiler(), "Phase 2 ohne Pfeiler, ist Phase " + b.phase());
                // Er steht dort, wo gleich der erste Pfeiler aufsteigt
                Vec3 q = a.orte("pfeiler").get(0);
                steht[0] = null;
                p.teleportTo(l, q.x, o.getY() + 1, q.z, 0f, 0f);
                b.setHealth(b.getMaxHealth() * 0.2f);
            }
            if (t == 390) {
                check(h, b.phase() == 3 && a.hatPfeiler(), "Phase 3 mit Pfeilern, ist Phase " + b.phase());
                for (Vec3 q : a.orte("pfeiler")) {
                    BlockPos u = BlockPos.containing(q);
                    check(h, !l.getBlockState(u.below()).isAir() && l.getBlockState(u).getCollisionShape(l, u).isEmpty() && l.getBlockState(u.above()).getCollisionShape(l, u.above()).isEmpty(), "Auf dem Pfeiler " + q.subtract(null0) + " kann man nicht stehen");
                    check(h, a.bossPlaetze().stream().anyMatch(x -> x.distanceTo(q) < 1), "Der Boss kennt den Pfeiler nicht");
                }
                check(h, Math.abs(p.getY() - a.orte("pfeiler").get(0).y) < 0.6, "Der Pfeiler hebt ihn mit, Hoehe " + (p.getY() - o.getY()));
                b.ebenen().wechsle(l);
                for (Vec3 q : a.orte("landung")) if (q.y == o.getY() + 1 && proben.stream().allMatch(x -> x.distanceTo(q) > 14)) proben.add(q);
                // Beim Schmied steht der Boden dann unter Lava
                if (e == EventType.ASCHESOMMER) check(h, proben.isEmpty() && a.spawn(o).getY() > o.getY() + 3, "Unten gibt es keinen Platz mehr");
                else check(h, proben.size() >= 4, "Zu wenige Proben am Boden");
            }
            // An mehreren Stellen des Bodens muss ein Sprungfeld erreichbar sein
            int nr = (t - 392) / 32, takt = (t - 392) % 32;
            if (t >= 392 && nr < Math.min(8, proben.size())) {
                if (takt == 0) steht[0] = proben.get(nr);
                if (takt == 31) check(h, a.geladeneFelder().stream().anyMatch(w -> w.ort().distanceTo(p.position()) < NAH && !b.ebenen().meidet(w.ziel())), "Phase 3: kein Sprungfeld bei " + steht[0].subtract(null0) + ", Felder " + a.geladeneFelder().size());
            }
            if (t == 640) {
                check(h, b.sturmStaerke() == 1, "In Phase 3 tobt der Sturm");
                if (b instanceof de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity n) {
                    check(h, n.imNebel(p) && p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "Der schwarze Nebel muss unten stehen und schwaechen, Hoehe des Spielers " + (p.getY() - o.getY()));
                    for (Vec3 q : a.orte("pfeiler")) check(h, q.y - o.getY() > 4, "Auf den Pfeilern steht man ueber dem Nebel");
                }
                if (a instanceof de.fantasyserver.kataklysmen.asche.GlutfuerstArena g) check(h, g.geflutet() && !g.bautUm(), "Die Lava ist gestiegen");
            }
            if (t == 650) {
                if (a.verteilt()) verteilt(h, a, b, null0);
                werfen(l, a, flug);
                vieleWuerfe(l, a, flug, z);
            }
            if (t == 734) {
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
    private static void wirf(ServerLevel l, PlanArena.Wurf w, Map<LivingEntity, PlanArena.Wurf> flug) {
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
        x.setOnGround(!de.fantasyserver.kataklysmen.boss.Boden.lava(l, w.ort()));
        x.setDeltaMovement(w.schwung());
        l.addFreshEntity(x);
        flug.put(x, w);
    }

    private static void werfen(ServerLevel l, PlanArena a, Map<LivingEntity, PlanArena.Wurf> flug) {
        for (PlanArena.Wurf w : a.geladeneFelder()) if (!w.traegt()) wirf(l, w, flug);
    }

    /** Wo jede Figur zuerst aufsetzt. Auf Eis rutscht sie danach weiter, das zaehlt nicht. */
    private static final Map<LivingEntity, Vec3> LANDUNG = new HashMap<>();

    /** Viele zufaellige Bahnen auf einmal: Was die Rechnung frei nennt, muss auch treffen. */
    private static void vieleWuerfe(ServerLevel l, PlanArena a, Map<LivingEntity, PlanArena.Wurf> flug, java.util.Random z) {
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
            wirf(l, new PlanArena.Wurf(von, ziel, v), flug);
        }
    }

    private static void landen(GameTestHelper h, Map<LivingEntity, PlanArena.Wurf> flug, Vec3 null0) {
        List<String> daneben = new ArrayList<>();
        flug.forEach((x, w) -> {
            Vec3 da = LANDUNG.getOrDefault(x, x.position());
            if (x.isRemoved() || da.distanceTo(w.ziel()) >= 2.5) daneben.add(x.getType().toShortString() + " von " + w.ort().subtract(null0) + " nach " + w.ziel().subtract(null0) + " mit " + w.schwung() + ", landet bei " + da.subtract(null0) + " auf " + x.level().getBlockState(BlockPos.containing(da.x, da.y - 0.2, da.z)) + (x.isRemoved() ? " (weg)" : ""));
            x.discard();
        });
        int n = flug.size();
        LANDUNG.clear();
        flug.clear();
        for (String d : daneben) Kataklysmen.LOGGER.warn("WURF daneben: {}", d);
        Kataklysmen.LOGGER.info("WURF: {} von {} daneben", daneben.size(), n);
        check(h, daneben.isEmpty(), daneben.size() + " von " + n + " Wuerfen gehen daneben: " + (daneben.isEmpty() ? "" : daneben.get(0)));
    }

    /** Die Felder werfen auf viele verschiedene Plaetze und hoechstens eines, das nicht anders kann, mitten zum Boss. */
    private static void verteilt(GameTestHelper h, PlanArena a, AufgabenBoss b, Vec3 null0) {
        List<Vec3> plaetze = new ArrayList<>();
        int beiIhm = 0;
        for (PlanArena.Wurf w : a.geladeneFelder()) {
            if (w.ziel().distanceTo(b.position()) < Ebenen.ABSTAND - 1) beiIhm++;
            if (plaetze.stream().allMatch(q -> q.distanceTo(w.ziel()) > 6)) plaetze.add(w.ziel());
            Kataklysmen.LOGGER.info("VERTEILT: {} nach {}, {} Bloecke vom Boss", w.ort().subtract(null0), w.ziel().subtract(null0), Math.round(w.ziel().distanceTo(b.position())));
        }
        check(h, beiIhm <= 1, beiIhm + " von " + a.geladeneFelder().size() + " Feldern werfen mitten zum Boss");
        check(h, plaetze.size() >= Math.min(6, a.geladeneFelder().size() * 2 / 3), "Nur " + plaetze.size() + " verschiedene Landeplaetze fuer " + a.geladeneFelder().size() + " Felder");
    }

    /** So weit weg (Luftlinie) darf das naechste geladene Sprungfeld sein. */
    static final double NAH = 24;
}
