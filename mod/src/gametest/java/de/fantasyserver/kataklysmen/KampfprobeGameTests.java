package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import de.fantasyserver.kataklysmen.asche.GlutfuerstArena;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Boden;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.nacht.LichtschlingerArena;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArena;
import de.fantasyserver.kataklysmen.winter.WinterherzArena;
import de.fantasyserver.kataklysmen.wucherung.SetzlingEntity;
import de.fantasyserver.kataklysmen.wucherung.UrwuchsArena;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Kampfprobe: Jeder Boss kaempft in seiner fertigen Arena ganz von selbst, vom Auftritt bis zum Tod, in der ersten Phase gegen
 * einen Spieler, danach gegen fuenf, die immer wieder auf anderen Ebenen stehen. Jeder Schaden muss angesagt gewesen sein, der
 * Boss muss die Ebenen benutzen, darf nirgends haengen bleiben und nicht ins Leere laufen.
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class KampfprobeGameTests {
    private KampfprobeGameTests() {}

    /** Ticks je Phase, so lange bleibt der Spieler an einer Stelle, so lange vor dem Schaden muss das Zeichen da sein. */
    private static final int PHASE = 1300, BLEIBT = 130, WARNUNG = 12;
    private static final int ZEIT = 3 * PHASE + 1200 + KataklysmenGameTests.WARTEN;

    @GameTest(template = "leer", batch = "kampfprobe_glutfuerst", timeoutTicks = ZEIT)
    public static void kampfprobe_glutfuerst(GameTestHelper h) {
        probe(h, EventType.ASCHESOMMER, new GlutfuerstArena());
    }

    @GameTest(template = "leer", batch = "kampfprobe_winterherz", timeoutTicks = ZEIT)
    public static void kampfprobe_winterherz(GameTestHelper h) {
        probe(h, EventType.EWIGER_WINTER, new WinterherzArena());
    }

    @GameTest(template = "leer", batch = "kampfprobe_sturmauge", timeoutTicks = ZEIT)
    public static void kampfprobe_sturmauge(GameTestHelper h) {
        probe(h, EventType.STURMFRONT, new SturmaugeArena());
    }

    @GameTest(template = "leer", batch = "kampfprobe_urwuchs", timeoutTicks = ZEIT)
    public static void kampfprobe_urwuchs(GameTestHelper h) {
        probe(h, EventType.WUCHERUNG, new UrwuchsArena());
    }

    @GameTest(template = "leer", batch = "kampfprobe_lichtschlinger", timeoutTicks = ZEIT)
    public static void kampfprobe_lichtschlinger(GameTestHelper h) {
        probe(h, EventType.EWIGE_NACHT, new LichtschlingerArena());
    }

    /** Was waehrend des Kampfes auffaellt. */
    private static final class Bericht {
        final Map<String, Integer> angriffe = new TreeMap<>(), treffer = new TreeMap<>();
        final Map<Integer, Integer> ebenen = new TreeMap<>();
        final Map<String, Integer> fest = new TreeMap<>();
        /** Jedes Aufgabenfenster mit seinem Ende: Ein verfehltes schadet dann, das Fenster selbst war die Ansage. */
        final Set<Long> fensterEnden = new HashSet<>();
        /** Aufgaben, die an ihrer Stelle in der Arena nicht zu schaffen waren, und die Zahl der geprueften. */
        final List<String> unerreichbar = new ArrayList<>();
        final Set<AufgabeFenster> geprueft = new HashSet<>();
        int nahkampf, fernkampf;
        final List<Integer> warten = new ArrayList<>();
        final List<String> beispiele = new ArrayList<>();
        /** Wann ein Diener (oder sein Geschoss) diesen Spieler zuletzt traf. */
        final Map<Integer, Long> gestossen = new HashMap<>();
        String angriff = "";
        final Map<String, Integer> lagen = new java.util.TreeMap<>();
        String warum = "";
        int pause, laengstePause, imBlock, schwebt, ticks;
        /** Seit dem letzten Ortswechsel des Spielers; -1 = der Boss hat ihn schon erreicht. */
        int seit = -1;
    }

    private static void probe(GameTestHelper h, EventType typ, PlanArena a) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        Random zufall = new Random();
        BlockPos o = new BlockPos(100_000 + zufall.nextInt(4000) * 400, 150, 102_000 + zufall.nextInt(250) * 4000 + typ.ordinal() * 400);
        chunks(l, o, true);
        check(h, Arena.vorlageSetzen(l, typ, o, a), "Vorlage fehlt: " + typ.boss);
        BossFight f = new BossFight(80 + typ.ordinal(), typ, o, a);
        Arena.testKampf = f;
        List<List<Vec3>> stellen = new ArrayList<>(stellen(l, a));
        check(h, stellen.size() >= 3, "Der Spieler braucht mindestens drei Ebenen, sind " + stellen);
        AufgabenBoss[] boss = new AufgabenBoss[1];
        List<ServerPlayer> spieler = new ArrayList<>();
        Bericht r = new Bericht();
        int[] uhr = {0, 0, 0};
        h.onEachTick(() -> {
            AufgabenBoss b = boss[0];
            if (b == null) return;
            f.tick(l);
            a.tick(l, f);
            int t = uhr[0]++;
            boolean versetzen = false;
            // Beim Sturmauge bricht in Phase 3 der Platz: Danach steht man woanders, und wer noch im Leeren haengt, faellt
            if (a instanceof SturmaugeArena s && s.umgebaut() && uhr[2]++ == s.umbauDauer() + 5) {
                stellen.clear();
                stellen.addAll(stellen(l, a));
                check(h, stellen.size() >= 3, "Nach dem Umbau fehlen Ebenen: " + stellen);
                versetzen = true;
            }
            if (f.istBesiegt()) {
                // Nach dem Sterben bleibt nichts zurueck
                if (++uhr[1] < 200) return;
                check(h, !b.isAlive() && b.isRemoved(), "Nach dem Sieg ist der Boss noch da");
                fertig(h, l, o, f, typ, r);
                return;
            }
            if (t == PHASE) for (int i = 0; i < 4; i++) spieler.add(dazu(h, l, f, a));
            if (b.ablauf() == AufgabenBoss.Ablauf.KAMPF) beobachten(h, l, o, f, b, spieler, r);
            for (int i = 0; i < spieler.size(); i++) {
                ServerPlayer p = spieler.get(i);
                p.setHealth(p.getMaxHealth());
                p.clearFire();
                p.setTicksFrozen(0);
                for (DebuffType d : DebuffType.values()) Debuffs.set(p, d, 0f);
                if ((t + i * 26) % BLEIBT == 0 || versetzen) {
                    List<Vec3> ebene = stellen.get(zufall.nextInt(stellen.size()));
                    Vec3 q = ebene.get(zufall.nextInt(ebene.size()));
                    p.teleportTo(l, q.x, q.y, q.z, 0f, 0f);
                    p.setOnGround(true);
                    if (i == 0) r.seit = 0;
                }
                p.setDeltaMovement(Vec3.ZERO);
            }
            if (t == PHASE) b.setHealth(b.getMaxHealth() * 0.45f);
            if (t == 2 * PHASE) b.setHealth(b.getMaxHealth() * 0.15f);
            if (t == 3 * PHASE) b.hurt(b.damageSources().genericKill(), Float.MAX_VALUE);
        });
        KataklysmenGameTests.sobaldTickend(h, l, o, 40, () -> {
            spieler.add(dazu(h, l, f, a));
            f.gong(l);
            AufgabenBoss b = (AufgabenBoss) f.bossEntity(l);
            check(h, b != null, "Der Boss muss erscheinen");
            b.protokoll = true;
            boss[0] = b;
        });
    }

    private static ServerPlayer dazu(GameTestHelper h, ServerLevel l, BossFight f, PlanArena a) {
        ServerPlayer p = mock(h);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        p.setHealth(1000);
        Vec3 s = a.ort("start");
        p.teleportTo(l, s.x, s.y, s.z, 0f, 0f);
        f.betritt(p);
        return p;
    }

    /** Alle Orte des Plans, an denen ein Spieler stehen kann, nach Hoehe sortiert. */
    private static List<List<Vec3>> stellen(ServerLevel l, PlanArena a) {
        Map<Long, List<Vec3>> m = new TreeMap<>();
        a.plan().punkte().keySet().stream().filter(n -> !n.startsWith("duese")).forEach(n -> {
            for (Vec3 p : a.orte(n)) {
                BlockPos q = BlockPos.containing(p);
                double y = Boden.unter(l, p.x, p.y + 0.5, p.z, 2);
                if (Math.abs(y - p.y) < 0.6 && l.getBlockState(q).getCollisionShape(l, q).isEmpty() && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty())
                    m.computeIfAbsent(Math.round(y / 2), k -> new ArrayList<>()).add(new Vec3(p.x, y, p.z));
            }
        });
        return List.copyOf(m.values());
    }

    private static void beobachten(GameTestHelper h, ServerLevel l, BlockPos o, BossFight f, AufgabenBoss b, List<ServerPlayer> spieler, Bericht r) {
        r.ticks++;
        Vec3 wo = b.position().subtract(o.getX(), o.getY(), o.getZ());
        check(h, Math.hypot(wo.x, wo.z) < 62 && wo.y > -18 && wo.y < 55, "Der Boss ist nicht mehr in der Arena: " + wo + " bei " + r.angriff);
        // Wer schwebt, nutzt die Hoehe selbst, alle anderen die Ebene unter ihren Fuessen
        boolean schwebt = f.type == EventType.EWIGER_WINTER || f.type == EventType.STURMFRONT;
        double y = schwebt ? b.getY() : Boden.unter(l, b.getX(), b.getY() + 1.2, b.getZ(), 40);
        if (!Double.isNaN(y)) r.ebenen.merge((int) Math.floor((y - o.getY()) / 4) * 4, 1, Integer::sum);
        // Bis zur Huefte darf etwas herumliegen, darueber steckt er fest
        if (!b.unterwegs() && !b.verborgen()) for (VoxelShape s : l.getBlockCollisions(b, b.getBoundingBox().deflate(0.4, 0, 0.4).contract(0, -1.2, 0))) {
            r.imBlock++;
            BlockPos q = BlockPos.containing(s.bounds().getCenter());
            r.fest.merge(BlockPos.containing(wo).toShortString() + " an " + q.subtract(o).toShortString() + " " + l.getBlockState(q).getBlock().getDescriptionId().replace("block.minecraft.", ""), 1, Integer::sum);
            break;
        }
        // Wer Beine hat, steht auf etwas. Steigt die Lava, steht der Schmied noch kurz bis zur Huefte darin
        if ((f.type == EventType.ASCHESOMMER || f.type == EventType.WUCHERUNG) && !b.unterwegs() && !b.verborgen() && !Boden.lava(l, b.position()) && !(Math.abs(y - b.getY()) < 1.6)) r.schwebt++;
        for (AufgabeFenster w : f.alleFenster()) {
            r.fensterEnden.add(w.ende);
            if (f.now() >= w.start + 30 && f.now() < w.ende && r.geprueft.add(w)) erreichbar(l, o, b, spieler, w, r);
        }
        // Angriffe zaehlen, Pausen messen
        String n = b.angriffName();
        if (!n.equals(r.angriff) && !n.isEmpty()) r.angriffe.merge(n, 1, Integer::sum);
        // Solange die Spieler seine Splitter jagen, ruht das Winterherz mit Absicht
        boolean jagd = b instanceof de.fantasyserver.kataklysmen.winter.WinterherzEntity w && w.splitterJagd();
        r.pause = n.isEmpty() && !jagd ? r.pause + 1 : 0;
        if (r.pause == 0) r.lagen.clear();
        else r.lagen.merge(b.lage() + (b instanceof de.fantasyserver.kataklysmen.winter.WinterherzEntity ? "/" + b.phase() : ""), 1, Integer::sum);
        if (r.pause > r.laengstePause) {
            r.laengstePause = r.pause;
            r.warum = r.lagen.toString();
        }
        if (!n.isEmpty()) r.angriff = n;
        if (r.seit >= 0) r.seit++;
        for (ServerPlayer p : spieler) {
            float weg = p.getMaxHealth() - p.getHealth();
            boolean da = Math.abs(p.getY() - b.getY()) < 4 && Math.hypot(p.getX() - b.getX(), p.getZ() - b.getZ()) < 9;
            if (p == spieler.get(0) && r.seit > 0 && (da || weg > 0.01f)) {
                r.warten.add(r.seit);
                r.seit = -1;
            }
            if (weg <= 0.01f) continue;
            r.treffer.merge(r.angriff, 1, Integer::sum);
            // Dornen und Setzlinge sieht man selbst, dort steht kein Zeichen. Der Spieler kann mitten in sie hinein versetzt worden sein
            DamageSource s = p.getLastDamageSource();
            // Pfeile sieht man fliegen; ist der Schuetze schon weg, kennt der Schaden ihn nicht mehr
            boolean sichtbar = s != null && (s.getMsgId().equals("thorns") || s.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile g && g.getOwner() == null || s.getDirectEntity() instanceof SetzlingEntity || de.fantasyserver.kataklysmen.boss.Diener.ist(s.getEntity()));
            if (sichtbar) r.gestossen.put(p.getId(), b.uhr());
            // Der Stoss eines Dieners kann ihn von einer Kante werfen
            if (s != null && s.getMsgId().equals("fall") && b.uhr() - r.gestossen.getOrDefault(p.getId(), -1000L) < 60) sichtbar = true;
            boolean aufgabe = r.fensterEnden.stream().anyMatch(w -> Math.abs(w - f.now()) <= 2);
            if (sichtbar || aufgabe || angesagt(b, p) || r.beispiele.size() >= 12) continue;
            r.beispiele.add("Tick " + b.uhr() + " Phase " + b.phase() + " " + r.angriff + ": " + weg + " Schaden (" + (s == null ? "?" : s.getMsgId()) + ", Diener traf vor " + (b.uhr() - r.gestossen.getOrDefault(p.getId(), -1000L)) + " Ticks) bei " + p.position().subtract(o.getX(), o.getY(), o.getZ()) + ", Boss " + wo
                    + ", Zeichen " + b.zeichenProtokoll.stream().filter(z -> b.uhr() - z.getKey() < 70 && Math.hypot(z.getValue().x() - p.getX(), z.getValue().z() - p.getZ()) < 12)
                    .map(z -> (b.uhr() - z.getKey()) + ":" + z.getValue().art() + "@" + String.format(Locale.ROOT, "%.1f %.1f %.1f r%.1f", z.getValue().x() - o.getX(), z.getValue().y() - o.getY(), z.getValue().z() - o.getZ(), z.getValue().a())).toList());
        }
    }

    /** Nahkampf: Neben einem der Ziele muss man stehen koennen. Fernkampf: Nahe einem Spieler gibt es eine Stelle, von der man den Boss sieht. */
    private static void erreichbar(ServerLevel l, BlockPos o, AufgabenBoss b, List<ServerPlayer> spieler, AufgabeFenster w, Bericht r) {
        String wo = b.position().subtract(o.getX(), o.getY(), o.getZ()).toString();
        if (w.aufgabe == Aufgabe.FERNKAMPF) {
            r.fernkampf++;
            if (spieler.stream().noneMatch(p -> sichtBei(l, p.position(), b))) r.unerreichbar.add("Phase " + b.phase() + " Fernkampf: Niemand kann den Boss sehen bei " + wo);
        }
        if (w.aufgabe != Aufgabe.NAHKAMPF) return;
        r.nahkampf++;
        // Schattenhaende stehen bei den Spielern, der Boss kann am anderen Ende der Arena sein
        List<Entity> ziele = l.getEntities((Entity) null, b.getBoundingBox().inflate(90), e -> b.zaehltTreffer(Aufgabe.NAHKAMPF, e, b.damageSources().generic()));
        if (ziele.stream().noneMatch(e -> platzAn(l, e))) r.unerreichbar.add("Phase " + b.phase() + " Nahkampf: kein Platz an " + ziele.stream().map(e -> e.getType().toShortString() + " " + e.position().subtract(o.getX(), o.getY(), o.getZ())).toList() + ", Boss " + wo + ", Spieler "
                + spieler.stream().map(p -> p.position().subtract(o.getX(), o.getY(), o.getZ()).toString()).toList());
    }

    /** Sieht man die Mitte des Bosses von einer Stelle, die in drei bis vier Sekunden zu erreichen ist, auf irgendeiner Ebene? */
    private static boolean sichtBei(ServerLevel l, Vec3 p, AufgabenBoss b) {
        Vec3 mitte = b.getBoundingBox().getCenter();
        for (int x = -18; x <= 18; x += 2) for (int z = -18; z <= 18; z += 2) for (int y = -9; y <= 9; y++) {
            BlockPos q = BlockPos.containing(p.x + x, p.y + y, p.z + z);
            if (stehplatz(l, q) && l.clip(new ClipContext(Vec3.atBottomCenterOf(q).add(0, 1.62, 0), mitte, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, b)).getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }

    private static boolean stehplatz(ServerLevel l, BlockPos p) {
        return !l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty() && l.getBlockState(p).getCollisionShape(l, p).isEmpty() && l.getBlockState(p.above()).getCollisionShape(l, p.above()).isEmpty();
    }

    /** Gibt es eine Stelle, von der ein Spieler dieses Ziel mit der Hand trifft (drei Bloecke vom Auge, nichts dazwischen)? */
    private static boolean platzAn(ServerLevel l, Entity e) {
        AABB k = e.getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(k.minX - 3, k.minY - 3, k.minZ - 3), BlockPos.containing(k.maxX + 3, k.maxY + 1, k.maxZ + 3))) {
            if (!stehplatz(l, p)) continue;
            Vec3 auge = Vec3.atBottomCenterOf(p).add(0, 1.62, 0), nah = new Vec3(Mth.clamp(auge.x, k.minX, k.maxX), Mth.clamp(auge.y, k.minY, k.maxY), Mth.clamp(auge.z, k.minZ, k.maxZ));
            if (auge.distanceTo(nah) <= 2.9 && (auge.distanceTo(nah) < 0.1 || l.clip(new ClipContext(auge, nah, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS)) return true;
        }
        return false;
    }

    private static boolean angesagt(AufgabenBoss b, ServerPlayer p) {
        b.zeichenProtokoll.removeIf(z -> b.uhr() - z.getKey() > Math.max(200, z.getValue().ticks() + 60));
        if (AngriffGameTests.angesagt(b, p.position())) return true;
        for (Map.Entry<Long, KampfEffekt> z : b.zeichenProtokoll) {
            KampfEffekt e = z.getValue();
            long her = b.uhr() - z.getKey();
            // Aufgaben zielen auf einen Spieler, nicht auf eine Stelle; der Hitzering wandert mit dem Boss
            if (her < WARNUNG || her > e.ticks() + 10) continue;
            if (e.art() == KampfEffekt.Art.ZIEL && e.wen() == p.getId()) return true;
            if (e.art() == KampfEffekt.Art.RING && e.wen() == b.getId() && Math.hypot(p.getX() - b.getX(), p.getZ() - b.getZ()) <= e.a() + 0.4 && Math.abs(p.getY() - b.getY()) < 2.6) return true;
        }
        return false;
    }

    private static void fertig(GameTestHelper h, ServerLevel l, BlockPos o, BossFight f, EventType typ, Bericht r) {
        f.beenden(l);
        Arena.testKampf = null;
        chunks(l, o, false);
        r.warten.sort(null);
        int n = r.warten.size();
        Kataklysmen.LOGGER.info("Kampfprobe {}: Hoehen {}, Angriffe {}, Treffer {}, laengste Pause {} {}, im Block {} von {} {}, beim Spieler nach {} (Mitte) bis {} Ticks",
                typ.boss, r.ebenen, r.angriffe, r.treffer, r.laengstePause, r.warum, r.imBlock, r.ticks, r.fest, n == 0 ? "?" : r.warten.get(n / 2), n == 0 ? "?" : r.warten.get(n - 1));
        Kataklysmen.LOGGER.info("Kampfprobe {}: {} Nahkampf- und {} Fernkampf-Aufgaben, nicht zu schaffen {}", typ.boss, r.nahkampf, r.fernkampf, r.unerreichbar);
        check(h, r.beispiele.isEmpty(), "Schaden ohne Zeichen: " + r.beispiele);
        check(h, r.unerreichbar.isEmpty(), "Aufgaben nicht zu schaffen: " + r.unerreichbar);
        check(h, r.ebenen.values().stream().filter(t -> t > r.ticks * 0.05).count() >= 2, "Der Boss nutzt die Ebenen nicht: " + r.ebenen);
        check(h, r.imBlock < r.ticks * 0.05, "Der Boss steckt zu oft in Bloecken: " + r.fest);
        check(h, r.schwebt < 8, "Der Boss steht in der Luft: " + r.schwebt + " Ticks");
        check(h, r.laengstePause < 160, "So lange tat der Boss nichts: " + r.laengstePause + " " + r.warum);
        check(h, r.angriffe.size() >= 8 && r.angriffe.keySet().stream().filter(x -> !x.startsWith("einzeln") && !x.startsWith("koop")).count() >= 3, "Zu eintoenig: " + r.angriffe);
        check(h, r.angriffe.keySet().stream().anyMatch(x -> x.startsWith("koop")), "Mit fuenf Spielern kam kein Koop-Angriff: " + r.angriffe);
        h.succeed();
    }

    static void chunks(ServerLevel l, BlockPos o, boolean an) {
        for (int x = o.getX() - 64 >> 4; x <= o.getX() + 64 >> 4; x++) for (int z = o.getZ() - 64 >> 4; z <= o.getZ() + 64 >> 4; z++) l.setChunkForced(x, z, an);
    }
}
