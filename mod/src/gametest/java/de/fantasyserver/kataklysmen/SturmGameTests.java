package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.sturm.Aufgeladen;
import de.fantasyserver.kataklysmen.sturm.Blitz;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArena;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArm;
import de.fantasyserver.kataklysmen.sturm.SturmaugeEntity;
import de.fantasyserver.kataklysmen.sturm.Sturmfront;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Automatische Tests fuer M2 (Sturmfront, Das Sturmauge). Wie die M1-Tests: eigener Batch je Test, der normale
 * Sekundentakt ruht. Der Boss laeuft hier in der Testwelt mit einem Test-Kampf ({@link Arena#testKampf}).
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class SturmGameTests {
    private SturmGameTests() {}

    private static ServerLevel l(GameTestHelper h) {
        return h.getLevel();
    }

    private static float ladung(ServerPlayer p) {
        return Debuffs.get(p).get(DebuffType.AUFGELADEN);
    }

    private static void heilen(ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            Debuffs.set(p, DebuffType.AUFGELADEN, 0f);
        }
    }

    /** Event-Blitz: visualOnly mit Tag, Schaden und Ladung vom Mod, kein Feuer. */
    @GameTest(template = "leer", batch = "sturm_blitz", timeoutTicks = 60)
    public static void sturm_blitz(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        reset(s);
        ServerLevel l = h.getLevel();
        ServerPlayer p = mock(h), q = mock(h);
        q.teleportTo(l, p.getX() + 6, p.getY(), p.getZ(), 0f, 0f);
        heilen(p, q);
        Blitz.einschlag(l, p.position());
        float dmg = KataklysmenConfig.BLITZ_SCHADEN.get().floatValue();
        check(h, Math.abs(p.getHealth() - (20f - dmg)) < 0.01f, "Blitzschaden vom Mod erwartet, Leben " + p.getHealth());
        check(h, Math.abs(ladung(p) - KataklysmenConfig.BLITZ_LADUNG_DIREKT.get()) < 0.01f, "Direkte Ladung erwartet, ist " + ladung(p));
        check(h, q.getHealth() == 20f && Math.abs(ladung(q) - KataklysmenConfig.BLITZ_LADUNG_NAH.get()) < 0.01f,
                "Nahe Ladung ohne Schaden erwartet, Leben " + q.getHealth() + ", Ladung " + ladung(q));
        List<LightningBolt> b = l.getEntitiesOfClass(LightningBolt.class, new AABB(p.blockPosition()).inflate(3));
        check(h, !b.isEmpty() && b.get(0).getTags().contains(CataclysmManager.EVENT_BLITZ_TAG), "Event-Blitz mit Tag erwartet");
        try {
            var f = LightningBolt.class.getDeclaredField("visualOnly");
            f.setAccessible(true);
            check(h, f.getBoolean(b.get(0)), "Event-Blitz muss visualOnly sein");
        } catch (ReflectiveOperationException e) {
            h.fail("Feld visualOnly nicht lesbar: " + e);
        }
        h.runAfterDelay(10, () -> {
            boolean feuer = BlockPos.betweenClosedStream(p.blockPosition().offset(-4, -2, -4), p.blockPosition().offset(4, 3, 4))
                    .anyMatch(pos -> l.getBlockState(pos).is(Blocks.FIRE));
            check(h, !feuer, "Event-Blitze setzen kein Feuer");
            heilen(p, q);
            h.succeed();
        });
    }

    /** Blitzableiter ziehen Event-Blitze ab, Kontakt baut Ladung ab. */
    @GameTest(template = "leer", batch = "sturm_ableiter", timeoutTicks = 60)
    public static void sturm_ableiter(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerLevel l = h.getLevel();
        BlockPos stange = h.absolutePos(new BlockPos(4, 1, 4));
        l.setBlock(stange, Blocks.LIGHTNING_ROD.defaultBlockState(), 3);
        h.runAfterDelay(2, () -> {
            Vec3 z = Sturmfront.ziel(l, stange.getX() + 6.5, stange.getZ() + 0.5);
            check(h, z != null && BlockPos.containing(z).equals(stange.above()), "Blitz muss auf die Spitze des Ableiters gehen, war " + z);
            ServerPlayer p = mock(h);
            p.teleportTo(l, stange.getX() + 1.5, stange.getY(), stange.getZ() + 0.5, 0f, 0f);
            heilen(p);
            Debuffs.set(p, DebuffType.AUFGELADEN, 2f);
            Aufgeladen.sekunde(p);
            float soll = 2f - KataklysmenConfig.LADUNG_ABBAU_BLITZABLEITER.get().floatValue();
            check(h, Math.abs(ladung(p) - soll) < 0.01f, "Kontakt mit dem Ableiter muss Ladung abbauen, ist " + ladung(p));
            heilen(p);
            h.succeed();
        });
    }

    /** Volle Ladung entlaedt sich: Schaden fuer Spieler und Umstehende, stoppt bei debuffMinLeben. */
    @GameTest(template = "leer", batch = "sturm_entladung", timeoutTicks = 40)
    public static void sturm_entladung(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerPlayer p = mock(h), q = mock(h);
        heilen(p, q);
        int max = Debuffs.maxStage(p, DebuffType.AUFGELADEN);
        float dmg = KataklysmenConfig.ENTLADUNG_SCHADEN.get().floatValue();
        Debuffs.set(p, DebuffType.AUFGELADEN, max - 0.2f);
        Aufgeladen.laden(p, 0.5f);
        check(h, ladung(p) == 0f, "Nach der Entladung ist die Ladung weg, ist " + ladung(p));
        check(h, Math.abs(p.getHealth() - (20f - dmg)) < 0.01f, "Entladung trifft den Spieler, Leben " + p.getHealth());
        check(h, Math.abs(q.getHealth() - (20f - dmg)) < 0.01f, "Entladung trifft Umstehende, Leben " + q.getHealth());
        heilen(p, q);
        // Verstaerkt ein anderer Mod den Schaden (kritischer Treffer), bleibt es dabei
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> krit = e -> {
            if (e.getEntity() == p) e.setAmount(e.getAmount() * 3);
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, krit);
        p.setHealth(4f);
        Debuffs.hurt(p, l(h).damageSources().magic(), 10f);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(krit);
        check(h, p.isAlive() && Math.abs(p.getHealth() - KataklysmenConfig.DEBUFF_MIN_LEBEN.get()) < 0.01f, "Auch verstaerkt toetet er nie, Leben " + p.getHealth());
        heilen(p, q);
        p.setHealth(3f);
        Debuffs.set(p, DebuffType.AUFGELADEN, max - 0.2f);
        Aufgeladen.laden(p, 0.5f);
        check(h, p.isAlive() && Math.abs(p.getHealth() - KataklysmenConfig.DEBUFF_MIN_LEBEN.get()) < 0.01f, "Entladung toetet nie, Leben " + p.getHealth());
        heilen(p, q);
        h.succeed();
    }

    /** Sturm-Amulett: halbe Ladung; blockt Regenschaden (drown im Regen), nicht im Wasser. */
    @GameTest(template = "leer", batch = "sturm_amulett", timeoutTicks = 120)
    public static void sturm_amulett(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerLevel l = h.getLevel();
        ServerPlayer p = mock(h), ohne = mock(h);
        heilen(p, ohne);
        var inv = CuriosApi.getCuriosInventory(p).orElse(null);
        check(h, inv != null && inv.getStacksHandler("necklace").isPresent(), "Curios-Slot necklace fehlt am Spieler");
        inv.setEquippedCurio("necklace", 0, new ItemStack(ModRegistry.STURM_AMULETT.get()));
        Aufgeladen.laden(p, 1f);
        float soll = KataklysmenConfig.AMULETT_LADUNG_FAKTOR.get().floatValue();
        check(h, Math.abs(ladung(p) - soll) < 0.01f, "Amulett halbiert die Ladung, ist " + ladung(p));
        l.setWeatherParameters(0, 6000, true, false);
        h.runAfterDelay(60, () -> {
            if (!p.isInWaterOrRain()) {
                Kataklysmen.LOGGER.warn("sturm_amulett: am Testort regnet es nicht, Regen-Teil uebersprungen");
            } else {
                heilen(p, ohne);
                p.hurt(p.damageSources().drown(), 2f);
                ohne.hurt(ohne.damageSources().drown(), 2f);
                check(h, p.getHealth() == 20f, "Amulett blockt Regenschaden, Leben " + p.getHealth());
                check(h, ohne.getHealth() < 20f, "Ohne Amulett wirkt der Regenschaden, Leben " + ohne.getHealth());
            }
            l.setWeatherParameters(6000, 0, false, false);
            inv.setEquippedCurio("necklace", 0, ItemStack.EMPTY);
            heilen(p, ohne);
            h.succeed();
        });
    }

    /** Grobe Server-Pruefung der Boeen: Flug im Sturm wird abgebrochen. */
    @GameTest(template = "leer", batch = "sturm_boeen", timeoutTicks = 200)
    public static void sturm_boeen(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerPlayer p = mock(h);
        boolean[] fertig = {false};
        int[] uhr = {0};
        // Boeen wehen nur unter freiem Himmel, und den kennt der Server erst, wenn das Licht berechnet ist
        h.onEachTick(() -> {
            if (fertig[0] || !p.level().canSeeSky(p.blockPosition()) && ++uhr[0] < 180) return;
            fertig[0] = true;
            check(h, p.level().canSeeSky(p.blockPosition()), "Der Spieler steht nicht unter freiem Himmel");
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            double alt = KataklysmenConfig.BOEEN_ABSTURZ_CHANCE.get();
            KataklysmenConfig.BOEEN_ABSTURZ_CHANCE.set(1.0);
            Sturmfront.boeen(p);
            KataklysmenConfig.BOEEN_ABSTURZ_CHANCE.set(alt);
            check(h, !p.getAbilities().flying, "Boee muss den Flug abbrechen");
            p.getAbilities().mayfly = false;
            h.succeed();
        });
    }

    /** Das Wrackfeld: Aufwinde werfen nach oben, ein Fall auf ein Wrackteil tut nicht weh, der Sturz ins Leere schon. */
    @GameTest(template = "leer", batch = "sturmauge_arena", timeoutTicks = 40)
    public static void sturmauge_arena(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        SturmaugeArena a = SturmaugeArena.klein(6);
        a.planen(o);
        BossFight f = new BossFight(99, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        ServerPlayer p = mock(h);
        heilen(p);
        Vec3 d = a.orte("duese").get(0);
        p.teleportTo(l, d.x, d.y, d.z, 0f, 0f);
        a.tick(l, f);
        check(h, p.getDeltaMovement().y > 0.8, "Der Aufwind muss nach oben tragen, dy " + p.getDeltaMovement().y);
        check(h, a.getragen(p), "Im Auge traegt der Wind: kein Fallschaden (ArenaEvents.onSturz)");
        for (Vec3 weg : List.of(new Vec3(0, -16, 0), new Vec3(46, 3, 0), new Vec3(0, 3, -46))) {
            heilen(p);
            Vec3 q = Vec3.atBottomCenterOf(o).add(weg);
            p.teleportTo(l, q.x, q.y, q.z, 0f, 0f);
            a.tick(l, f);
            check(h, p.blockPosition().closerThan(a.spawn(o), 1.5), "Absturz: zurueck an den Eingang, steht bei " + p.blockPosition().subtract(o));
            check(h, p.getHealth() < 20f && ladung(p) > 0f, "Absturz mit Schaden und Ladung");
        }
        Arena.testKampf = null;
        heilen(p);
        h.succeed();
    }

    /**
     * Stockwerke in der fertigen Arena: Das Auge wechselt nach oben und laedt den Platz auf. Vorher ist Zeit, ein Wurfwind traegt
     * hinauf, danach kostet jede Sekunde unten einen festen Teil des Lebens, oben nichts.
     */
    @GameTest(template = "leer", batch = "sturmauge_stockwerke", timeoutTicks = 700 + KataklysmenGameTests.WARTEN)
    public static void sturmauge_stockwerke(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        java.util.Random z = new java.util.Random();
        BlockPos o = new BlockPos(100_000 + z.nextInt(4000) * 400, 150, 101_000 + z.nextInt(250) * 4000);
        KampfprobeGameTests.chunks(l, o, true);
        SturmaugeArena a = new SturmaugeArena();
        check(h, Arena.vorlageSetzen(l, EventType.STURMFRONT, o, a), "Vorlage fehlt");
        BossFight f = new BossFight(92, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        double auftritt = KataklysmenConfig.AUFTRITT_SEK.get();
        KataklysmenConfig.AUFTRITT_SEK.set(1.0);
        ServerPlayer[] s = new ServerPlayer[2];
        SturmaugeEntity[] boss = new SturmaugeEntity[1];
        Vec3 null0 = Vec3.atLowerCornerOf(o), unten = Vec3.atBottomCenterOf(o).add(-4, 1, 4), oben = Vec3.atBottomCenterOf(o).add(-5, 9, 21);
        java.util.Map<net.minecraft.world.entity.Entity, SturmaugeArena.Wurf> flug = new java.util.HashMap<>();
        // Eine einzige Uhr: Termine aus einem laufenden Schritt heraus vertraegt der Testserver nicht
        int[] uhr = {0};
        h.onEachTick(() -> {
            SturmaugeEntity b = boss[0];
            if (b == null) return;
            ServerPlayer p = s[0], q = s[1];
            int t = ++uhr[0];
            if (t < 243) {
                p.teleportTo(l, unten.x, unten.y, unten.z, 0f, 0f);
                q.teleportTo(l, oben.x, oben.y, oben.z, 0f, 0f);
            }
            f.tick(l);
            a.tick(l, f);
            if (t == 23) {
                KataklysmenConfig.AUFTRITT_SEK.set(auftritt);
                check(h, b.stockwerk() == SturmaugeArena.Stock.UNTEN, "Der Kampf beginnt unten, ist " + b.stockwerk());
                heilen(p, q);
                b.starteAngriff(l, "spannung", p);
                check(h, b.stockwerk() == SturmaugeArena.Stock.MITTE && !b.geladen(SturmaugeArena.Stock.UNTEN), "Es wechselt auf die mittlere Ebene, die Spannung kommt erst");
            }
            if (t == 120) {
                check(h, p.getHealth() == p.getMaxHealth(), "Waehrend der Warnung kein Schaden, Leben " + p.getHealth());
                check(h, a.stock(b.getY()) == SturmaugeArena.Stock.MITTE, "Das Auge ist nach fuenf Sekunden oben, Hoehe " + (b.getY() - o.getY()));
                check(h, a.geladeneFelder().stream().anyMatch(w -> w.ort().distanceTo(p.position()) < EbenenGameTests.NAH && a.stock(w.ziel().y) == SturmaugeArena.Stock.MITTE), "Ein Sprungfeld in der Naehe ist geladen: " + a.geladeneFelder());
                // Fliegt wie ein Spieler ohne Tasten: landet auf der anderen Ebene
                for (SturmaugeArena.Wurf w : a.geladeneFelder()) {
                    if (w.traegt()) continue;
                    var x = new net.minecraft.world.entity.decoration.ArmorStand(l, w.ort().x, w.ort().y, w.ort().z);
                    x.setOnGround(true);
                    x.setDeltaMovement(w.schwung());
                    l.addFreshEntity(x);
                    flug.put(x, w);
                }
            }
            if (t == 195) flug.forEach((x, w) -> {
                check(h, x.position().distanceTo(w.ziel()) < 2.5, "Der Wurf von " + w.ort().subtract(null0) + " geht daneben: " + x.position().subtract(null0) + " statt " + w.ziel().subtract(null0));
                x.discard();
            });
            if (t == 243) {
                double weg = 1 - p.getHealth() / p.getMaxHealth(), jeSek = Skalierung.spannung(4);
                check(h, weg > jeSek * 3.9 && weg < jeSek * 5.6, "Fuenf Sekunden auf geladenem Boden: " + weg + " des Lebens weg, je Sekunde sollen es " + jeSek + " sein");
                check(h, q.getHealth() == q.getMaxHealth(), "Auf der Ebene des Auges ist es sicher, Leben " + q.getHealth());
                // Zurueck am Eingang: erst Zeit zum Reagieren
                Vec3 e = a.ort("start");
                p.teleportTo(l, e.x, e.y, e.z, 0f, 0f);
                heilen(p);
            }
            if (t == 288) check(h, p.getHealth() == p.getMaxHealth(), "Am Eingang bleibt Zeit, Leben " + p.getHealth());
            if (t == 373) {
                check(h, p.getHealth() < p.getMaxHealth(), "Dann ist auch der Eingang geladen");
                boss[0] = null;
                f.beenden(l);
                Arena.testKampf = null;
                KampfprobeGameTests.chunks(l, o, false);
                h.succeed();
            }
        });
        KataklysmenGameTests.sobaldTickend(h, l, o, 40, () -> {
            s[0] = mock(h);
            s[1] = mock(h);
            Testhilfe.zaeh(s[0], s[1]);
            f.betritt(s[0]);
            f.betritt(s[1]);
            f.gong(l);
            f.setWeltstufe(l, 4);
            SturmaugeEntity b = (SturmaugeEntity) f.bossEntity(l);
            b.angriffeAus = true;
            boss[0] = b;
        });
    }

    /**
     * Das Auge sperrt nie die Ebene, auf der es selbst ist: ueber viele Wechsel in jeder Phase, auch mitten in Aufgaben. Schadet eine Ebene, ist es weg
     * von ihr, und unten schwebt es wirklich dicht ueber dem Platz.
     */
    @GameTest(template = "leer", batch = "sturmauge_ebene", timeoutTicks = 2100 + KataklysmenGameTests.WARTEN)
    public static void sturmauge_ebene(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        java.util.Random z = new java.util.Random();
        BlockPos o = new BlockPos(100_000 + z.nextInt(4000) * 400, 150, 101_000 + z.nextInt(250) * 4000);
        KampfprobeGameTests.chunks(l, o, true);
        SturmaugeArena a = new SturmaugeArena();
        check(h, Arena.vorlageSetzen(l, EventType.STURMFRONT, o, a), "Vorlage fehlt");
        BossFight f = new BossFight(98, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        double auftritt = KataklysmenConfig.AUFTRITT_SEK.get();
        KataklysmenConfig.AUFTRITT_SEK.set(1.0);
        ServerPlayer[] s = new ServerPlayer[1];
        SturmaugeEntity[] boss = new SturmaugeEntity[1];
        // Uhr, Ticks mit gesperrter Ebene, Wechsel, letzte Ebene, so lange ist es schon auf einer gesperrten, laengste Zeit
        int[] uhr = {0, 0, 0, -1, 0, 0};
        h.onEachTick(() -> {
            SturmaugeEntity b = boss[0];
            if (b == null) return;
            ServerPlayer p = s[0];
            int t = ++uhr[0];
            p.setHealth(p.getMaxHealth());
            if (t % 60 == 1) {
                List<Vec3> orte = a.orte("landung");
                Vec3 q = orte.get(z.nextInt(orte.size()));
                p.teleportTo(l, q.x, q.y, q.z, 0f, 0f);
            }
            f.tick(l);
            a.tick(l, f);
            if (t == 23) KataklysmenConfig.AUFTRITT_SEK.set(auftritt);
            if (t == 490) b.setHealth(b.getMaxHealth() * 0.5f);
            if (t == 1000) b.setHealth(b.getMaxHealth() * 0.2f);
            // Schnellere Wechsel als im Kampf, jeder mit voller Warnung
            if (t > 30 && t % 240 == 0 && b.stockwerk() != null && b.wechseltJetzt()) b.spannung(l);
            if (b.stockwerk() != null && b.stockwerk().ordinal() != uhr[3]) {
                uhr[3] = b.stockwerk().ordinal();
                uhr[2]++;
            }
            // Knapp an der Grenze schaukelt es nur
            SturmaugeArena.Stock hier = a.stock(b.getY() + 0.7);
            boolean dort = hier == a.stock(b.getY() - 0.7) && b.gesperrt(hier);
            uhr[4] = dort ? uhr[4] + 1 : 0;
            uhr[5] = Math.max(uhr[5], uhr[4]);
            check(h, uhr[4] <= 120, "Tick " + t + ", Phase " + b.phase() + ": Es sperrt " + hier + " und bleibt selbst dort, Hoehe " + (b.getY() - o.getY()) + ", " + b.aktionName());
            for (SturmaugeArena.Stock x : SturmaugeArena.Stock.values()) if (b.geladen(x)) {
                uhr[1]++;
                break;
            }
            if (t == 2000) {
                Kataklysmen.LOGGER.info("EBENE Sturmauge: {} Ticks gesperrt, {} Wechsel, Phase {}, hoechstens {} Ticks selbst dort", uhr[1], uhr[2], b.phase(), uhr[5]);
                check(h, uhr[1] > 250 && uhr[2] >= 4 && b.phase() == 3, "Zu wenig geprueft: " + uhr[1] + " Ticks, " + uhr[2] + " Wechsel, Phase " + b.phase());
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
            boss[0] = (SturmaugeEntity) f.bossEntity(l);
        });
    }

    /** Eine verfehlte Aufgabe nimmt jedem denselben Anteil, auch mit bester Ruestung, und toetet nie. */
    @GameTest(template = "leer", batch = "sturmauge_strafe", timeoutTicks = 600)
    public static void sturmauge_strafe(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        SturmaugeArena a = SturmaugeArena.klein(6);
        a.planen(o);
        BossFight f = new BossFight(91, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        h.onEachTick(() -> f.tick(l));
        ServerPlayer p = mock(h), q = mock(h);
        Testhilfe.zaeh(p, q);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(30);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(20);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2000, 2));
        f.betritt(p);
        f.betritt(q);
        f.gong(l);
        f.setWeltstufe(l, 4);
        SturmaugeEntity b = (SturmaugeEntity) f.bossEntity(l);
        b.angriffeAus = b.ortsfest = b.abschnitteAus = true;
        b.teleportTo(o.getX() + 0.5, o.getY() + 5, o.getZ() + 0.5);
        h.runAfterDelay(5, () -> {
            q.setHealth(120f);
            AufgabeFenster w = b.starteEinzeln(Aufgabe.FERNKAMPF);
            h.runAfterDelay(Skalierung.fensterTicks(Aufgabe.FERNKAMPF) + 14, () -> {
                check(h, w.beendet() && !w.erfuellt(), "Die Aufgabe ist verfehlt");
                check(h, ladungen(l, b).isEmpty(), "Der grosse Angriff ist eingeschlagen, die Ladung ist weg");
                check(h, Math.abs(p.getHealth() - 1000 * (1 - Skalierung.fehlschlag(4))) < 2, "Der Geruestete verliert " + Skalierung.fehlschlag(4) + " seines Lebens, hat noch " + p.getHealth());
                check(h, q.isAlive() && q.getHealth() >= KataklysmenConfig.DEBUFF_MIN_LEBEN.get() - 0.01, "Die Strafe toetet nie, Leben " + q.getHealth());
                f.beenden(l);
                Arena.testKampf = null;
                heilen(p, q);
                h.succeed();
            });
        });
    }

    /** Armschlag: Der Arm trifft, bleibt liegen und gibt Treffer an das Auge weiter. In der Luft ist er nicht zu treffen. */
    @GameTest(template = "leer", batch = "sturmauge_arm", timeoutTicks = 400 + KataklysmenGameTests.WARTEN)
    public static void sturmauge_arm(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        AngriffGameTests.chunks(l, o, true);
        SturmaugeArena a = SturmaugeArena.klein(7);
        BossFight f = new BossFight(97, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        h.onEachTick(() -> f.tick(l));
        KataklysmenGameTests.sobaldTickend(h, l, o, 9, () -> {
            a.bauePlatzhalter(l, o);
            ServerPlayer p = mock(h);
            Testhilfe.zaeh(p);
            p.teleportTo(l, o.getX() + 0.5, o.getY() + 1, o.getZ() - 4.5, 0f, 0f);
            f.betritt(p);
            f.gong(l);
            SturmaugeEntity b = (SturmaugeEntity) f.bossEntity(l);
            b.angriffeAus = b.ortsfest = b.abschnitteAus = true;
            Testhilfe.ohneRuestung(b);
            h.runAfterDelay(5, () -> {
                List<SturmaugeArm> arme = l.getEntitiesOfClass(SturmaugeArm.class, new AABB(o).inflate(20));
                check(h, arme.size() == 4 && arme.stream().noneMatch(x -> x.isPickable() || x.hurt(l.damageSources().playerAttack(p), 5f)), "Vier schwebende Arme, die nichts abfangen, sind " + arme.size());
                b.starteAngriff(l, "armschlag", p);
                h.runAfterDelay(65, () -> {
                    check(h, p.getHealth() < p.getMaxHealth(), "Der Arm trifft einen stehenden Spieler");
                    SturmaugeArm arm = arme.stream().filter(SturmaugeArm::liegt).findFirst().orElse(null);
                    check(h, arm != null && arm.isPickable(), "Der Arm bleibt liegen");
                    float vor = b.getHealth();
                    b.invulnerableTime = 0;
                    check(h, arm.hurt(l.damageSources().playerAttack(p), 10f) && (vor - b.getHealth()) * b.lebenFaktor() > 3, "Treffer am Arm schaden dem Auge: " + (vor - b.getHealth()) * b.lebenFaktor());
                    h.runAfterDelay(80, () -> {
                        check(h, arme.stream().allMatch(SturmaugeArm::frei), "Danach kehrt er zum Auge zurueck");
                        f.beenden(l);
                        Arena.testKampf = null;
                        for (BlockPos q : BlockPos.betweenClosed(o.offset(-7, 0, -7), o.offset(7, 2, 7))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
                        AngriffGameTests.chunks(l, o, false);
                        h.succeed();
                    });
                });
            });
        });
    }

    /** Das Sturmauge: Skalierung, Wolkenpanzer, Blitzlanze, Ladung abbauen, Schwachpunkt, Phasen, Sieg. */
    @GameTest(template = "leer", batch = "sturmauge_kampf", timeoutTicks = 400)
    public static void sturmauge_kampf(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        SturmaugeArena a = SturmaugeArena.klein(6);
        a.planen(o);
        BossFight f = new BossFight(98, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        h.onEachTick(() -> f.tick(l));
        ServerPlayer p = mock(h), q = mock(h);
        Testhilfe.zaeh(p, q);
        f.betritt(p);
        f.gong(l);
        check(h, f.bossEntity(l) instanceof SturmaugeEntity, "Gong: das Sturmauge muss erscheinen");
        SturmaugeEntity b = (SturmaugeEntity) f.bossEntity(l);
        b.angriffeAus = true;
        b.ortsfest = true;
        b.abschnitteAus = true;
        b.teleportTo(o.getX() + 0.5, o.getY() + 3, o.getZ() + 0.5);
        double basis = KataklysmenConfig.STURMAUGE_WERTE.leben().get();
        Testhilfe.staerke(h, b, KataklysmenConfig.STURMAUGE_WERTE, 1, 0);
        b.setHealth(b.getMaxHealth() * 0.9f);
        f.betritt(q);
        Testhilfe.staerke(h, b, KataklysmenConfig.STURMAUGE_WERTE, 2, 0);
        check(h, Math.abs(b.getHealth() / b.getMaxHealth() - 0.9f) < 0.01f, "Leben bleibt prozentual gleich");
        check(h, Math.abs(b.effektivesLeben() - basis * 0.9 * Skalierung.lebenFaktor(2)) < 1, "Effektives Leben steigt mit N, ist " + b.effektivesLeben());
        // Weltstufe: Leben und Schaden steigen, der Anteil bleibt
        f.setWeltstufe(l, 4);
        Testhilfe.staerke(h, b, KataklysmenConfig.STURMAUGE_WERTE, 2, 4);
        check(h, Math.abs(b.getHealth() / b.getMaxHealth() - 0.9f) < 0.01f, "Leben bleibt auch bei einer hoeheren Weltstufe prozentual gleich");
        f.setWeltstufe(l, 0);
        Testhilfe.staerke(h, b, KataklysmenConfig.STURMAUGE_WERTE, 2, 0);
        Testhilfe.ohneRuestung(b);

        // Debuffen: Wolkenpanzer senkt Schaden, Verlangsamung bricht ihn, danach verwundbar
        AufgabeFenster panzer = b.starteEinzeln(Aufgabe.DEBUFFEN);
        h.runAfterDelay(12, () -> {
            check(h, (b.flags() & SturmaugeEntity.PANZER) != 0, "Wolkenpanzer muss stehen");
            float vor = b.getHealth();
            b.invulnerableTime = 0;
            b.hurt(b.damageSources().playerAttack(p), 8f);
            float soll = (float) (8f * KataklysmenConfig.PANZER_SCHADEN_FAKTOR.get() / b.lebenFaktor());
            check(h, Math.abs(vor - b.getHealth() - soll) < 0.05f, "Panzer senkt den Schaden auf " + soll + ", war " + (vor - b.getHealth()));
            for (int i = 0; i < panzer.benoetigt; i++) {
                b.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                b.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100), p);
            }
            check(h, panzer.beendet() && panzer.erfuellt(), "Verlangsamung muss den Panzer brechen (" + panzer.fortschritt + "/" + panzer.benoetigt + ")");
        });
        h.runAfterDelay(14, () -> {
            check(h, (b.flags() & SturmaugeEntity.PANZER) == 0 && (b.flags() & SturmaugeEntity.VERWUNDBAR) != 0, "Nach dem Panzer: verwundbar");
            heilen(p, q);
            AufgabeFenster lanze = b.starteEinzeln(Aufgabe.BLOCKEN);
            int dauer = Skalierung.fensterTicks(Aufgabe.BLOCKEN) + 14;
            h.runAfterDelay(dauer, () -> {
                check(h, lanze.beendet() && !lanze.erfuellt(), "Ungeblockte Lanze ist ein Misserfolg");
                ServerPlayer ziel = l.getPlayerByUUID(lanze.ziel) instanceof ServerPlayer sp ? sp : null;
                ServerPlayer andere = ziel == p ? q : p;
                check(h, ziel != null && ziel.getHealth() < ziel.getMaxHealth() && ladung(ziel) >= 0.99f, "Lanze trifft und laedt das Ziel: Leben " + (ziel == null ? "-" : ziel.getHealth() + ", Ladung " + ladung(ziel) + ", Schwierigkeit " + l.getDifficulty() + ", ende " + lanze.ende + ", jetzt " + f.now()));
                check(h, andere.getHealth() < andere.getMaxHealth(), "Misserfolg: Splash-Schaden fuer Umstehende (Leben " + andere.getHealth() + ", Abstand " + andere.distanceTo(ziel)
                        + ", unverwundbar " + andere.invulnerableTime + ", lebende " + b.lebende(l).size() + ", Schwierigkeit " + l.getDifficulty() + ")");
                heilen(p, q);
                AufgabeFenster buff = b.starteEinzeln(Aufgabe.BUFFEN);
                h.runAfterDelay(12, () -> {
                    ServerPlayer t = (ServerPlayer) l.getPlayerByUUID(buff.ziel);
                    check(h, t != null && t.hasEffect(ModRegistry.UEBERLADEN) && ladung(t) > 1f, "Buffen: Ziel ist ueberladen");
                    t.removeEffect(ModRegistry.UEBERLADEN);
                    check(h, buff.beendet() && buff.erfuellt() && ladung(t) == 0f, "Entfernen (cleanse, Milch) baut die Ladung ab");
                    AufgabeFenster fern = b.starteEinzeln(Aufgabe.FERNKAMPF);
                    h.runAfterDelay(12, () -> {
                        check(h, (b.flags() & SturmaugeEntity.LEUCHTET) != 0, "Schwachpunkt muss leuchten");
                        // Fernkampf zaehlt ab fernkampfMinAbstand: Boss senkrecht ueber den Spieler (gleiche Chunks)
                        b.teleportTo(p.getX(), p.getY() + KataklysmenConfig.FERNKAMPF_MIN_ABSTAND.get() + 4, p.getZ());
                        // Man sieht, was er vorbereitet, und auch ein Treffer auf die Ladung zaehlt
                        var ladung = ladungen(l, b);
                        check(h, ladung.size() == 1, "Beim Fernkampf laedt er einen grossen Angriff, Ladungen: " + ladung.size());
                        for (int i = 0; i < fern.benoetigt; i++) {
                            b.invulnerableTime = 0;
                            (i == 0 ? ladung.get(0) : b).hurt(b.damageSources().playerAttack(p), 1f);
                        }
                        check(h, fern.beendet() && fern.erfuellt(), "Treffer aus der Ferne erfuellen den Schwachpunkt");
                        b.setHealth(b.getMaxHealth() * 0.5f);
                        h.runAfterDelay(3, () -> {
                            check(h, ladungen(l, b).isEmpty(), "Abgebrochen: Die Ladung ist geplatzt");
                            check(h, b.phase() == 2, "Unter phase2Ab: Phase 2, ist " + b.phase());
                            b.kill();
                            check(h, f.istBesiegt(), "Tod des Bosses = Sieg");
                            f.beenden(l);
                            Arena.testKampf = null;
                            heilen(p, q);
                            h.succeed();
                        });
                    });
                });
            });
        });
    }

    private static java.util.List<de.fantasyserver.kataklysmen.boss.EffektEntity> ladungen(ServerLevel l, SturmaugeEntity b) {
        return l.getEntitiesOfClass(de.fantasyserver.kataklysmen.boss.EffektEntity.class, b.getBoundingBox().inflate(30), e -> e.art() == de.fantasyserver.kataklysmen.boss.EffektEntity.Art.LADUNG && e.isAlive());
    }
}
