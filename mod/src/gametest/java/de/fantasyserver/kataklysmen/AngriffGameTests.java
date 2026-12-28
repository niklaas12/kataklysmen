package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import de.fantasyserver.kataklysmen.asche.GlutfuerstArena;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.nacht.LichtschlingerArena;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArena;
import de.fantasyserver.kataklysmen.winter.WinterherzArena;
import de.fantasyserver.kataklysmen.wucherung.UrwuchsArena;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Jeder eigene Angriff jedes Bosses in jeder Phase gegen einen Spieler, der stehen bleibt: Der Angriff trifft ihn, und vor
 * jedem Schaden lag dort lange genug ein Zeichen am Boden. Angriffe, die jede Ebene erreichen, muessen auch auf einem Podest
 * treffen.
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class AngriffGameTests {
    private AngriffGameTests() {}

    private static final int R = 9, PODEST = 5, WARNUNG = 12;

    /** Ein Durchlauf: Phase, Angriff, ob das Ziel oben steht. */
    private record Lauf(int phase, String name, boolean oben) {}

    @GameTest(template = "leer", batch = "angriffe_glutfuerst", timeoutTicks = 6000 + KataklysmenGameTests.WARTEN)
    public static void angriffe_glutfuerst(GameTestHelper h) {
        GlutfuerstArena a = GlutfuerstArena.klein(R);
        // Das Podest ist hier der Turm, auf den er springt
        a.plan().punkte().put("turm", List.of(new Vec3(0.5, PODEST + 1, -3.5)));
        pruefe(h, EventType.ASCHESOMMER, a, Set.of("wurf", "hoch", "sprung", "haken", "regen"), Set.of("hoch"), 4);
    }

    @GameTest(template = "leer", batch = "angriffe_winterherz", timeoutTicks = 10000 + KataklysmenGameTests.WARTEN)
    public static void angriffe_winterherz(GameTestHelper h) {
        pruefe(h, EventType.EWIGER_WINTER, WinterherzArena.klein(R), Set.of("salve", "absturz", "stacheln", "zapfen", "kiefer", "frost"), Set.of(), 5);
    }

    @GameTest(template = "leer", batch = "angriffe_sturmauge", timeoutTicks = 16000 + KataklysmenGameTests.WARTEN)
    public static void angriffe_sturmauge(GameTestHelper h) {
        pruefe(h, EventType.STURMFRONT, SturmaugeArena.klein(R), Set.of("blitz", "stoss", "armschlag", "sturz", "kette", "blick", "windhose", "trommel", "truemmer", "sog", "himmel"), Set.of(), 7);
    }

    @GameTest(template = "leer", batch = "angriffe_urwuchs", timeoutTicks = 16000 + KataklysmenGameTests.WARTEN)
    public static void angriffe_urwuchs(GameTestHelper h) {
        pruefe(h, EventType.WUCHERUNG, UrwuchsArena.klein(R), Set.of("ranke", "wurzelbruch", "dornenwurf", "pollen", "peitsche", "knaeuel", "fruehling"), Set.of(), 4);
    }

    @GameTest(template = "leer", batch = "angriffe_lichtschlinger", timeoutTicks = 18000 + KataklysmenGameTests.WARTEN)
    public static void angriffe_lichtschlinger(GameTestHelper h) {
        pruefe(h, EventType.EWIGE_NACHT, LichtschlingerArena.klein(R), Set.of("schattenhaende", "sturz", "speere", "lichtfrass", "schere", "hatz", "flut", "finsternis"), Set.of(), 4);
    }

    /**
     * @param oben    diese Angriffe erreichen ein Ziel auf einer anderen Ebene
     * @param nurOben diese treffen nur dort
     * @param abstand so weit vor dem Boss steht das Ziel
     */
    private static void pruefe(GameTestHelper h, EventType typ, PlanArena a, Set<String> oben, Set<String> nurOben, double abstand) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        chunks(l, o, true);
        BossFight f = new BossFight(94, typ, o, a);
        Arena.testKampf = f;
        List<Lauf> laeufe = new ArrayList<>();
        AufgabenBoss[] boss = new AufgabenBoss[1];
        ServerPlayer[] ziel = new ServerPlayer[1];
        // Lauf-Zustand: Nummer, Beginn, Leben im letzten Tick, Treffer
        int[] nr = {-1, 0, 0};
        float[] leben = {0};
        h.onEachTick(() -> {
            f.tick(l);
            AufgabenBoss b = boss[0];
            if (b == null || nr[0] >= laeufe.size()) return;
            ServerPlayer p = ziel[0];
            Lauf w = nr[0] < 0 ? null : laeufe.get(nr[0]);
            if (w != null) {
                if (p.getHealth() < leben[0] - 0.01f) {
                    nr[2]++;
                    check(h, angesagt(b, p.position()), w + ": Schaden ohne Zeichen nach " + (b.tickCount - nr[1]) + " Ticks bei " + p.position().subtract(Vec3.atLowerCornerOf(o)) + ", Zeichen " + b.zeichenProtokoll);
                }
                leben[0] = p.getHealth();
                if (b.tickCount - nr[1] < 10 || !b.aktionName().isEmpty() || b.unterwegs() || b.angriffLaeuft()) return;
                check(h, nr[2] > 0, w + " trifft einen stehenden Spieler nicht, Zeichen " + b.zeichenProtokoll);
                if (!b.nachwirkung()) Kataklysmen.LOGGER.info("Angriffstest {}: {} Treffer in {} Ticks", w, nr[2], b.tickCount - nr[1]);
            }
            // Feuerstellen und Wolken des letzten Angriffs erst vergehen lassen
            if (b.nachwirkung()) return;
            if (++nr[0] >= laeufe.size()) {
                f.beenden(l);
                Arena.testKampf = null;
                abbauen(l, o);
                chunks(l, o, false);
                h.succeed();
                return;
            }
            w = laeufe.get(nr[0]);
            // Neuer Lauf: Boss zurueck in die Mitte, Spieler vor ihn oder aufs Podest
            Vec3 m = a.ort("mitte");
            for (int x = -3; x <= 3; x++) for (int z = -7; z <= -1; z++) l.setBlock(o.offset(x, PODEST, z), (w.oben ? Blocks.DEEPSLATE_TILES : Blocks.AIR).defaultBlockState(), 2);
            // Das Sturmauge steigt immer auf die Hoehe seines Ziels
            b.moveTo(m.x, m.y + (typ == EventType.EWIGER_WINTER ? 2 : typ == EventType.STURMFRONT ? w.oben ? 2 + PODEST : 2 : 0), m.z, 180f, 0f);
            b.setHealth(b.getMaxHealth() * (w.phase == 1 ? 1f : w.phase == 2 ? 0.5f : 0.2f));
            p.teleportTo(l, m.x, m.y + (w.oben ? PODEST : 0), m.z - (nurOben.contains(w.name) ? 2 : abstand), 0f, 0f);
            p.setDeltaMovement(Vec3.ZERO);
            p.setOnGround(true);
            p.invulnerableTime = 0;
            p.clearFire();
            p.setHealth(p.getMaxHealth());
            // Volle Debuffs schaden von selbst
            for (DebuffType d : DebuffType.values()) Debuffs.set(p, d, 0f);
            leben[0] = p.getHealth();
            nr[1] = b.tickCount;
            nr[2] = 0;
            // Ringe um dauernde Zonen (Hitze, Frost) gelten weiter, alles andere gehoert zum letzten Angriff
            b.zeichenProtokoll.removeIf(z -> z.getValue().art() != KampfEffekt.Art.RING);
            b.starteAngriff(l, w.name, p);
        });
        KataklysmenGameTests.sobaldTickend(h, l, o, R + 2, () -> {
            a.bauePlatzhalter(l, o);
            // Fester Boden fuer alle Bosse
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) l.setBlock(o.offset(x, 0, z), Blocks.DEEPSLATE_TILES.defaultBlockState(), 2);
            ServerPlayer p = mock(h);
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            p.setHealth(1000);
            f.betritt(p);
            f.gong(l);
            AufgabenBoss b = (AufgabenBoss) f.bossEntity(l);
            check(h, b != null, "Der Boss muss erscheinen");
            b.angriffeAus = b.ortsfest = b.abschnitteAus = true;
            check(h, !b.angriffsNamen().isEmpty(), "Der Boss nennt seine Angriffe nicht");
            for (int ph = 1; ph <= 3; ph++) for (String n : b.angriffsNamen()) {
                if (!nurOben.contains(n)) laeufe.add(new Lauf(ph, n, false));
                if (oben.contains(n)) laeufe.add(new Lauf(ph, n, true));
            }
            ziel[0] = p;
            h.runAfterDelay(5, () -> boss[0] = b);
        });
    }

    /** Lag an dieser Stelle mindestens {@link #WARNUNG} Ticks lang ein Zeichen? Eine Welle kuendigt sich durch ihr Kommen an. */
    static boolean angesagt(AufgabenBoss b, Vec3 p) {
        for (Map.Entry<Long, KampfEffekt> z : b.zeichenProtokoll) {
            KampfEffekt e = z.getValue();
            long her = b.tickCount - z.getKey();
            if (Math.abs(e.y() - p.y) > 2.4 || her < (e.art() == KampfEffekt.Art.WELLE ? 3 : WARNUNG)) continue;
            double x = p.x - e.x(), y = p.z - e.z(), weit = Math.hypot(x, y);
            Vec3 v = Vec3.directionFromRotation(0, e.yaw());
            boolean da = switch (e.art()) {
                case KREIS, RING, FELD -> weit <= e.a() + 0.4;
                case KEGEL -> weit <= e.a() + 0.4 && (weit < 0.8 || (x * v.x + y * v.z) / weit >= Math.cos(Math.toRadians(e.b() + 4)));
                case STREIFEN -> x * v.x + y * v.z >= -0.4 && x * v.x + y * v.z <= e.a() + 0.4 && Math.abs(x * v.z - y * v.x) <= e.b() + 0.4;
                case WELLE -> weit <= e.b() + 1;
                case BEBEN, ZIEL, EBENE, STURM -> false;
            };
            if (da) return true;
        }
        return false;
    }

    /** Mock-Spieler laden keine Chunks, in denen der Boss tickt: fuer die Dauer des Tests erzwingen. */
    static void chunks(ServerLevel l, BlockPos o, boolean an) {
        for (int x = (o.getX() - R - 3) >> 4; x <= (o.getX() + R + 3) >> 4; x++) for (int z = (o.getZ() - R - 3) >> 4; z <= (o.getZ() + R + 3) >> 4; z++) l.setChunkForced(x, z, an);
    }

    private static void abbauen(ServerLevel l, BlockPos o) {
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-R, 0, -R), o.offset(R, PODEST + 1, R))) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
    }
}
