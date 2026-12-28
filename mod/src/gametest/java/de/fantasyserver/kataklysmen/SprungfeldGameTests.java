package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import de.fantasyserver.kataklysmen.asche.GlutfuerstArena;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Ebenen;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArena;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;

/** Wird eine Ebene gesperrt, muss von ueberall auf ihr ein Sprungfeld in der Naehe sein, das auf eine sichere Ebene wirft. */
@GameTestHolder(Kataklysmen.MODID + "_sprung")
@PrefixGameTestTemplate(false)
public class SprungfeldGameTests {
    /** Hoechstens so weit ist es (Luftlinie) von einem Landeplatz zum naechsten geladenen Feld, und so weit im Mittel. */
    private static final double WEIT = 26, MITTEL = 14;

    @GameTest(template = "leer", batch = "sprung_glutfuerst", timeoutTicks = 100)
    public static void sprung_glutfuerst(GameTestHelper h) {
        pruefe(h, EventType.ASCHESOMMER);
    }

    @GameTest(template = "leer", batch = "sprung_winterherz", timeoutTicks = 100)
    public static void sprung_winterherz(GameTestHelper h) {
        pruefe(h, EventType.EWIGER_WINTER);
    }

    @GameTest(template = "leer", batch = "sprung_sturmauge", timeoutTicks = 100)
    public static void sprung_sturmauge(GameTestHelper h) {
        pruefe(h, EventType.STURMFRONT);
    }

    @GameTest(template = "leer", batch = "sprung_urwuchs", timeoutTicks = 100)
    public static void sprung_urwuchs(GameTestHelper h) {
        pruefe(h, EventType.WUCHERUNG);
    }

    @GameTest(template = "leer", batch = "sprung_lichtschlinger", timeoutTicks = 100)
    public static void sprung_lichtschlinger(GameTestHelper h) {
        pruefe(h, EventType.EWIGE_NACHT);
    }

    private static void pruefe(GameTestHelper h, EventType e) {
        ServerLevel l = h.getLevel();
        PlanArena a = (PlanArena) ArenaLayout.fuer(e);
        BlockPos o = ArenaGameTests.bauen(h, e, a);
        BossFight f = new BossFight(97, e, o, a);
        Arena.testKampf = f;
        List<String> fehler = new ArrayList<>();
        if (a instanceof SturmaugeArena s) {
            ToIntFunction<Vec3> stock = q -> s.stock(q.y).ordinal();
            for (int i = 0; i < 3; i++) ebene(l, a, o, stock, Set.of(i), "vorher", fehler);
            s.umbau(l);
            for (int i = 0; i < s.umbauDauer() + 5; i++) s.tick(l, f);
            ebene(l, a, o, stock, Set.of(0, 1), "Phase 3", fehler);
            ebene(l, a, o, stock, Set.of(0, 2), "Phase 3", fehler);
        } else {
            ToIntFunction<Vec3> stock = q -> Ebenen.Stock.von(q.y - o.getY() + 0.1).ordinal();
            for (int i = 0; i < 4; i++) ebene(l, a, o, stock, Set.of(i), "vorher", fehler);
            // Beim Schmied faellt nach und nach alles, was fallen kann
            if (a instanceof GlutfuerstArena g) {
                for (int p : List.copyOf(g.bruechig())) g.versinke(l, p);
                for (String s : a.plan().kaesten().keySet()) a.einsturz(l, s);
                for (int i = 1; i < 4; i++) ebene(l, a, o, stock, Set.of(i), "zerfallen", fehler);
            }
            if (!(a instanceof GlutfuerstArena)) {
                umbauen(l, a, f, 2);
                for (int i = 0; i < 4; i++) ebene(l, a, o, stock, Set.of(i), "Phase 2 umgebaut", fehler);
                begehbar(h, l, a, o, "Phase 2", fehler);
            }
            a.pfeiler(l);
            for (int i = 0; i < a.pfeilerDauer() + 60; i++) a.tick(l, f);
            check(h, a.sprungfelder().size() > a.orte("duese").size(), "Auf den Pfeilern liegen Sprungfelder");
            ebene(l, a, o, stock, Set.of(0, 1), "Phase 3", fehler);
            ebene(l, a, o, stock, Set.of(0, 1, 2), "Phase 3", fehler);
            ebene(l, a, o, stock, Set.of(0, 1, 3), "Phase 3", fehler);
            umbauen(l, a, f, 3);
            ebene(l, a, o, stock, Set.of(0, 1), "Phase 3 umgebaut", fehler);
            ebene(l, a, o, stock, Set.of(0, 1, 2), "Phase 3 umgebaut", fehler);
            ebene(l, a, o, stock, Set.of(0, 1, 3), "Phase 3 umgebaut", fehler);
            begehbar(h, l, a, o, "Phase 3", fehler);
            if (a instanceof GlutfuerstArena g) flut(h, l, g, f, o);
            if (a instanceof de.fantasyserver.kataklysmen.winter.WinterherzArena) dach(h, l, o);
            if (a instanceof de.fantasyserver.kataklysmen.wucherung.UrwuchsArena u) gassen(h, l, u, o, fehler);
        }
        Arena.testKampf = null;
        check(h, fehler.isEmpty(), fehler.size() + ": " + String.join(" | ", fehler));
        h.succeed();
    }

    private static void umbauen(ServerLevel l, PlanArena a, BossFight f, int phase) {
        a.umbau(l, phase);
        long ab = System.nanoTime(), laengster = 0;
        int n = 0;
        while (n < 700 && (n < 5 || a.bautUm())) {
            long von = System.nanoTime();
            a.tick(l, f);
            laengster = Math.max(laengster, System.nanoTime() - von);
            n++;
        }
        Kataklysmen.LOGGER.info("UMBAU {} Phase {}: {} Ticks, {} ms, laengster {} ms, fertig {}", a.getClass().getSimpleName(), phase, n, (System.nanoTime() - ab) / 1_000_000, laengster / 1_000_000, !a.bautUm());
    }

    /** Auf jedem Platz, den die Arena noch nennt, kann man nach dem Umbau stehen. */
    private static void begehbar(GameTestHelper h, ServerLevel l, PlanArena a, BlockPos o, String wann, List<String> fehler) {
        List<Vec3> alle = new ArrayList<>(a.orte("landung"));
        alle.addAll(a.sprungfelder());
        alle.addAll(a.bossPlaetze());
        alle.add(Vec3.atBottomCenterOf(a.spawn(o)));
        for (Vec3 q : alle) {
            // Was der Kampf mit Absicht zum Einsturz bringt, zaehlt nicht
            if (Double.isNaN(de.fantasyserver.kataklysmen.boss.Boden.unter(l, q.x, q.y + 0.5, q.z, 1)) && l.getBlockState(BlockPos.containing(q)).isAir() && !q.equals(Vec3.atBottomCenterOf(a.spawn(o)))) continue;
            BlockPos p = BlockPos.containing(q.x, q.y + 0.1, q.z);
            boolean frei = l.getBlockState(p.above()).getCollisionShape(l, p.above()).isEmpty() && !l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH);
            if (!frei || de.fantasyserver.kataklysmen.boss.Boden.lava(l, q) || Double.isNaN(de.fantasyserver.kataklysmen.boss.Boden.unter(l, q.x, q.y + 0.5, q.z, 1)))
                fehler.add(wann + ": nicht begehbar " + q.subtract(Vec3.atLowerCornerOf(o)) + " " + l.getBlockState(p));
        }
    }

    private static void flut(GameTestHelper h, ServerLevel l, GlutfuerstArena g, BossFight f, BlockPos o) {
        int lava = 0, kruste = 0;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-40, 2, -45), o.offset(40, 2, 36))) if (l.getFluidState(p).isSource()) lava++;
        check(h, lava > 4000, "Die Lava muss in der ganzen Halle steigen, nur " + lava + " Felder");
        check(h, g.spawn(o).getY() - o.getY() >= 4, "Wer jetzt kommt, landet ueber der Lava, nicht bei " + g.spawn(o).subtract(o));
        for (Vec3 q : g.bossPlaetze()) check(h, q.y - o.getY() >= GlutfuerstArena.TROCKEN, "Der Boss will in die Lava");
        f.besiegt();
        g.tick(l, f);
        // An den Mauern und aus der Esse faellt zur Zierde Lava herab
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-40, 2, -45), o.offset(40, 2, 34))) {
            if (l.getFluidState(p).isEmpty() && l.getBlockState(p).isCollisionShapeFullBlock(l, p)) kruste++;
            else check(h, l.getFluidState(p).isEmpty(), "Nach dem Sieg darf oben keine Lava mehr offen liegen, bei " + p.subtract(o) + " " + l.getBlockState(p) + ", darueber " + l.getBlockState(p.above()));
        }
        BlockPos s = g.spawn(o);
        check(h, l.getBlockState(s).getCollisionShape(l, s).isEmpty() && l.getBlockState(s.above()).getCollisionShape(l, s.above()).isEmpty() && l.getBlockState(s.below()).isFaceSturdy(l, s.below(), net.minecraft.core.Direction.UP), "Der Ausgang steht auf der Kruste, nicht bei " + l.getBlockState(s.below()));
        Kataklysmen.LOGGER.info("FLUT: {} Felder Lava, {} Felder Kruste", lava, kruste);
    }

    private static void dach(GameTestHelper h, ServerLevel l, BlockPos o) {
        int offen = 0, alle = 0;
        for (int x = -20; x <= 20; x++) for (int z = -35; z <= 35; z++) {
            boolean frei = true;
            for (int y = 20; y < 48; y++) {
                var s = l.getBlockState(o.offset(x, y, z));
                frei &= s.isAir() || s.is(net.minecraft.world.level.block.Blocks.BARRIER);
            }
            alle++;
            if (frei) offen++;
        }
        check(h, offen > alle * 0.97, "Das Dach steht noch: " + offen + " von " + alle);
    }

    /** Trotz Dornen fuehrt vom Boden ein Weg zu einem Sprungfeld, auf dem man hoechstens kurz durch Buesche muss. */
    private static void gassen(GameTestHelper h, ServerLevel l, PlanArena a, BlockPos o, List<String> fehler) {
        int dornen = 0;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-46, -4, -46), o.offset(46, 24, 46))) if (l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH)) dornen++;
        List<BlockPos> ziele = a.sprungfelder().stream().filter(q -> q.y == o.getY() + 1).map(BlockPos::containing).toList();
        int schlimm = 0, wege = 0;
        for (Vec3 q : a.orte("landung")) {
            if (q.y != o.getY() + 1) continue;
            // Kuerzester Weg, bei dem ein Busch so viel kostet wie acht freie Schritte
            java.util.Map<BlockPos, Integer> kosten = new java.util.HashMap<>();
            java.util.PriorityQueue<java.util.Map.Entry<Integer, BlockPos>> s = new java.util.PriorityQueue<>(java.util.Map.Entry.comparingByKey());
            s.add(java.util.Map.entry(0, BlockPos.containing(q)));
            int da = -1;
            while (!s.isEmpty() && kosten.size() < 6000) {
                var e = s.poll();
                BlockPos p = e.getValue();
                if (kosten.containsKey(p)) continue;
                kosten.put(p, e.getKey());
                if (ziele.stream().anyMatch(z -> z.distSqr(p) <= 2)) {
                    da = e.getKey();
                    break;
                }
                for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    BlockPos n = p.relative(d);
                    if (kosten.containsKey(n) || !l.getBlockState(n).getCollisionShape(l, n).isEmpty() || !l.getBlockState(n.above()).getCollisionShape(l, n.above()).isEmpty() || l.getBlockState(n.below()).getCollisionShape(l, n.below()).isEmpty()) continue;
                    s.add(java.util.Map.entry(e.getKey() + (l.getBlockState(n).is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH) ? 8 : 1), n));
                }
            }
            wege++;
            if (da < 0 || da > 60) schlimm++;
        }
        Kataklysmen.LOGGER.info("DORNEN: {} Buesche, {} von {} Wegen am Boden sind lang", dornen, schlimm, wege);
        check(h, dornen > 400, "Zu wenig Dornen: " + dornen);
        if (schlimm > wege / 8) fehler.add(schlimm + " von " + wege + " Wegen zu einem Sprungfeld sind zugewuchert");
    }

    private static void ebene(ServerLevel l, PlanArena a, BlockPos o, ToIntFunction<Vec3> stock, Set<Integer> zu, String wann, List<String> fehler) {
        Vec3 null0 = Vec3.atLowerCornerOf(o);
        List<Vec3> da = new ArrayList<>(a.orte("landung"));
        da.addAll(a.orte("arm"));
        da.removeIf(q -> !zu.contains(stock.applyAsInt(q)) || Double.isNaN(de.fantasyserver.kataklysmen.boss.Boden.unter(l, q.x, q.y + 0.5, q.z, 1)));
        if (da.isEmpty()) return;
        a.felderEntladen();
        long ab = System.nanoTime(), laengster = 0;
        for (int i = 0; i < 100; i++) {
            long von = System.nanoTime();
            a.felderLaden(l, q -> zu.contains(stock.applyAsInt(q)), Vec3::distanceTo);
            laengster = Math.max(laengster, System.nanoTime() - von);
        }
        double ms = (System.nanoTime() - ab) / 1e6;
        List<Vec3> an = a.geladeneFelder().stream().map(PlanArena.Wurf::ort).toList(), leer = new ArrayList<>(a.sprungfelder());
        leer.removeIf(q -> !zu.contains(stock.applyAsInt(q)) || an.contains(q));
        String name = wann + " Ebene " + zu;
        double summe = 0, max = 0;
        Vec3 fern = da.get(0);
        for (Vec3 q : da) {
            double d = an.stream().mapToDouble(x -> x.distanceTo(q)).min().orElse(99);
            summe += d;
            if (d > max) {
                max = d;
                fern = q;
            }
        }
        Kataklysmen.LOGGER.info("SPRUNG {} {}: {} geladen, ohne Bahn {}, weit {} bei {}, Mittel {}, {} ms, laengster {} ms", a.getClass().getSimpleName(), name, an.size(),
                leer.stream().map(q -> q.subtract(null0)).toList(), Math.round(max), fern.subtract(null0), Math.round(summe / da.size()), Math.round(ms), Math.round(laengster / 1e6));
        if (max > WEIT || summe / da.size() > MITTEL) fehler.add(name + ": " + an.size() + " Felder, weit " + Math.round(max) + " bei " + fern.subtract(null0) + ", Mittel " + Math.round(summe / da.size()));
        a.felderEntladen();
    }
}
