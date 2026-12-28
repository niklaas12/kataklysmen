package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.ArenaEvents;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import de.fantasyserver.kataklysmen.boss.Boden;
import net.minecraft.server.level.ServerPlayer;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.asche.GlutfuerstArena;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.nacht.LichtschlingerArena;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArena;
import de.fantasyserver.kataklysmen.winter.WinterherzArena;
import de.fantasyserver.kataklysmen.wucherung.UrwuchsArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Die fertigen Arenen aus gen/arenen.py, gebaut wie im Kampf ({@link Arena#vorlageSetzen}): Der Mod findet alle Plaetze dort,
 * wo auch sein fester Plan sie erwartet, der Kampfplatz ist eben und frei, und niemand kommt hinaus.
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class ArenaGameTests {
    private ArenaGameTests() {}

    /** Baut weit weg von den anderen Tests und bei jedem Lauf woanders, damit nie Reste eines alten Laufs stehen. */
    static BlockPos bauen(GameTestHelper h, EventType e, ArenaLayout a) {
        reset(h.getLevel().getServer());
        // Nicht weiter als 2 Millionen Bloecke hinaus: Die Zeichen rechnen mit float und werden sonst ungenau
        Random r = new Random();
        BlockPos o = new BlockPos(100_000 + r.nextInt(4000) * 400, 150, 100_000 + r.nextInt(250) * 4000 + e.ordinal() * 400);
        check(h, Arena.vorlageSetzen(h.getLevel(), e, o, a), "Vorlage fehlt: " + e.boss);
        ServerLevel l = h.getLevel();
        BlockPos s = a.spawn(o);
        check(h, !leer(l, s.below()) && leer(l, s) && leer(l, s.above()), "Spawn " + s.subtract(o) + " muss frei sein und Boden haben");
        int glocken = 0;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-60, 1, -60), o.offset(60, 1, 60))) if (l.getBlockState(p).getBlock() instanceof BellBlock) glocken++;
        check(h, glocken == 1, "Genau ein Gong erwartet, sind " + glocken);
        return o;
    }

    /** Hat der Block keine Kollision? */
    private static boolean leer(ServerLevel l, BlockPos p) {
        return l.getBlockState(p).getCollisionShape(l, p).isEmpty();
    }

    /**
     * Vom Spawn aus kommt niemand weiter als {@code weit} von der Mitte weg, auch nicht schwimmend, kletternd oder im Flug bis
     * {@code hoch}. Streng gerechnet: Nur volle Bloecke halten auf.
     */
    private static void dicht(GameTestHelper h, ArenaLayout a, BlockPos o, double weit, int hoch) {
        ServerLevel l = h.getLevel();
        ArrayDeque<BlockPos> offen = new ArrayDeque<>(List.of(a.spawn(o)));
        Set<BlockPos> gesehen = new HashSet<>(offen);
        while (!offen.isEmpty()) {
            BlockPos c = offen.poll();
            double d = Math.hypot(c.getX() - o.getX(), c.getZ() - o.getZ());
            check(h, d <= weit, "Luecke in der Wand: Spieler kommen nach " + c.subtract(o));
            for (Direction r : Direction.values()) {
                BlockPos n = c.relative(r);
                if (n.getY() < o.getY() || n.getY() > o.getY() + hoch || !gesehen.add(n)) continue;
                if (!l.getBlockState(n).isCollisionShapeFullBlock(l, n) && !l.getBlockState(n.above()).isCollisionShapeFullBlock(l, n.above())) offen.add(n);
            }
        }
        check(h, gesehen.size() > 10_000, "Suche nach Luecken endet zu frueh: " + gesehen.size());
    }

    /** Im Kampf fliegt niemand: kein Gleiten, kein Flug-Attribut, kein Flugrecht. Danach geht alles wieder. */
    @GameTest(template = "leer", batch = "arena_flugverbot", timeoutTicks = 60)
    public static void arena_flugverbot(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerPlayer p = KataklysmenGameTests.mock(h);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var flug = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT);
        flug.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(Kataklysmen.id("test"), 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        check(h, p.mayFly(), "Ausserhalb der Arena darf er fliegen");
        p.startFallFlying();
        check(h, p.isFallFlying(), "Ausserhalb der Arena kann er gleiten");
        p.getAbilities().mayfly = p.getAbilities().flying = true;
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        Arena.testKampf = new BossFight(95, EventType.STURMFRONT, o, SturmaugeArena.klein(4));
        p.doTick();
        check(h, !p.isFallFlying() && !p.getAbilities().flying && !p.mayFly(), "In der Arena endet jeder Flug: gleitet " + p.isFallFlying() + ", fliegt " + p.getAbilities().flying + ", darf " + p.mayFly());
        p.startFallFlying();
        check(h, !p.isFallFlying(), "Ein neues Gleiten beginnt gar nicht erst");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
        p.setOnGround(false);
        p.tryToStartFallFlying();
        check(h, !p.isFallFlying(), "Auch nicht mit Elytren");
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        p.doTick();
        check(h, p.mayFly(), "Im Kreativmodus bleibt das Fliegen erlaubt");
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.doTick();
        Arena.testKampf = null;
        p.doTick();
        check(h, p.mayFly(), "Nach der Arena gilt das Flug-Attribut wieder");
        h.succeed();
    }

    @GameTest(template = "leer", batch = "arena_winterherz", timeoutTicks = 100)
    public static void arena_winterherz(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        WinterherzArena a = new WinterherzArena();
        BlockPos o = bauen(h, EventType.EWIGER_WINTER, a);
        plan(h, a, o, ModRegistry.WINTERHERZ_SAEULE.get(), 5, 42, "saeule");
        schwebt(h, a, ModRegistry.WINTERHERZ.get(), 2, "auftritt", "schwebe");
        check(h, a.becken().size() == 10 && a.becken().stream().allMatch(b -> WinterherzArena.brennt(l, b)), "10 brennende Waermebecken, sind " + a.becken());
        // Jede weitere Waermequelle waere ein Becken, das der Boss nie loeschen kann
        TagKey<Block> warm = TagKey.create(Registries.BLOCK, Kataklysmen.id("waermequelle"));
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-36, -8, -39), o.offset(36, 20, 39)))
            check(h, !h.getLevel().getBlockState(p).is(warm) || a.becken().contains(p), "Fremde Waermequelle bei " + p.subtract(o));
        check(h, a.einsturz(l, "boden") > 80 && a.einsturz(l, "fenster") > 400 && a.einsturz(l, "leuchter") > 60, "Der Boden ueber den Hoehlen, die Fenster und der Leuchter brechen");
        h.succeed();
    }

    /** Platz fuer einen Boss, der so hoch ueber diesen Orten schwebt. */
    private static void schwebt(GameTestHelper h, PlanArena a, EntityType<?> boss, double hoch, String... orte) {
        for (String n : orte) {
            check(h, !a.orte(n).isEmpty(), "Keine Orte " + n);
            for (Vec3 p : a.orte(n))
                check(h, h.getLevel().noCollision(boss.getDimensions().makeBoundingBox(p.x, p.y + hoch, p.z).deflate(0.05)), "Kein Platz fuer den Boss: " + n + " " + p.subtract(Vec3.atLowerCornerOf(a.ursprung())));
        }
    }

    /**
     * Arena mit mehreren Ebenen: Der Eingang ist begehbar, an jedem dieser Orte hat der Boss Platz und festen Boden, und die
     * unsichtbare Wand haelt. Ob man zu Fuss ueberall hin- und wieder wegkommt, prueft gen/arenen.py beim Bauen.
     *
     * @param ebenen auf so vielen Hoehen kann man mindestens stehen (je 25 Stellen)
     * @param weit   so weit von der Mitte haelt die unsichtbare Wand, 0 = es gibt keine
     */
    private static void plan(GameTestHelper h, PlanArena a, BlockPos o, EntityType<?> boss, int ebenen, double weit, String... orte) {
        ServerLevel l = h.getLevel();
        BlockPos s = a.spawn(o);
        check(h, !leer(l, s.below()) && leer(l, s) && leer(l, s.above()), "Der Eingang ist verbaut: " + l.getBlockState(s) + " auf " + l.getBlockState(s.below()));
        for (String n : orte) {
            check(h, !a.orte(n).isEmpty(), "Keine Orte " + n);
            for (Vec3 p : a.orte(n)) {
                AABB b = boss.getDimensions().makeBoundingBox(p.x, p.y + 0.05, p.z).deflate(0.05);
                check(h, l.noCollision(b), "Kein Platz fuer den Boss: " + n + " " + p.subtract(o.getX(), o.getY(), o.getZ()));
                check(h, Math.abs(Boden.unter(l, p.x, p.y + 0.5, p.z, 2) - p.y) < 0.6, "Kein Boden unter " + n + " " + p.subtract(o.getX(), o.getY(), o.getZ()));
            }
        }
        Map<Integer, Integer> hoehen = new TreeMap<>();
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-36, -14, -36), o.offset(36, 44, 36)))
            if (l.getBlockState(p).isCollisionShapeFullBlock(l, p) && !l.getBlockState(p).is(Blocks.BARRIER) && leer(l, p.above()) && leer(l, p.above(2))) hoehen.merge(p.getY() - o.getY(), 1, Integer::sum);
        long genug = hoehen.values().stream().filter(n -> n >= 25).count();
        check(h, genug >= ebenen, "Nur " + genug + " Ebenen: " + hoehen);
        if (weit > 0) dicht(h, a, o, weit, 28);
    }

    @GameTest(template = "leer", batch = "arena_glutfuerst", timeoutTicks = 100)
    public static void arena_glutfuerst(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        GlutfuerstArena a = new GlutfuerstArena();
        BlockPos o = bauen(h, EventType.ASCHESOMMER, a);
        plan(h, a, o, ModRegistry.GLUTFUERST.get(), 6, 50, "mitte", "boden", "amboss", "turm");
        // Lavaschub ueber alles und zurueck: Danach sieht der Boden aus wie vorher
        Map<BlockPos, BlockState> vorher = new HashMap<>();
        for (BlockPos p : a.alles()) vorher.put(p, l.getBlockState(p));
        int n = a.zuLava(l, a.alles());
        check(h, n == vorher.size() && n > 1200, "Lavaschub fuellt " + n + " von " + vorher.size() + " Bloecken");
        a.zurueck(l, a.alles());
        vorher.forEach((p, s) -> check(h, l.getBlockState(p) == s, "Boden nach dem Lavaschub: " + l.getBlockState(p) + " statt " + s));
        check(h, a.einsturz(l, "kran") > 150 && a.einsturz(l, "bruecke") > 60, "Kran und Bogenbruecke stuerzen ein");
        for (String s : List.of("steg0", "steg1", "steg2", "steg3", "bahn0", "bahn1")) check(h, a.einsturz(l, s) > 20, "Kein Teil zum Wegbrechen: " + s);
        // Eine versunkene Platte kommt nach dem naechsten Lavaschub nicht wieder
        check(h, a.bruechig().size() >= 5, "Zu wenige bruechige Platten: " + a.bruechig());
        int platte = a.bruechig().get(0);
        check(h, a.versinke(l, platte) > 20 && !a.bruechig().contains(platte), "Die Platte versinkt");
        a.zuLava(l, a.alles());
        a.zurueck(l, a.alles());
        BlockPos weg = a.platte(platte).get(a.platte(platte).size() / 2);
        check(h, l.getFluidState(weg).is(net.minecraft.tags.FluidTags.LAVA), "Sie bleibt versunken, ist " + l.getBlockState(weg));
        h.succeed();
    }

    /** Arenen kommen nie auf die Platte, andere Welten schon. */
    @GameTest(template = "leer", batch = "arena_speicher", timeoutTicks = 100)
    public static void arena_speicher(GameTestHelper h) throws Exception {
        for (var d : List.of(Arena.DIMENSION, net.minecraft.world.level.Level.OVERWORLD)) {
            java.nio.file.Path ordner = java.nio.file.Files.createTempDirectory("kataklysmen");
            var k = net.minecraft.world.level.chunk.storage.RegionFileStorage.class.getDeclaredConstructor(net.minecraft.world.level.chunk.storage.RegionStorageInfo.class, java.nio.file.Path.class, boolean.class);
            k.setAccessible(true);
            net.minecraft.nbt.CompoundTag n = new net.minecraft.nbt.CompoundTag(), wieder;
            n.putInt("probe", 7);
            var p = new net.minecraft.world.level.ChunkPos(3, 4);
            try (var s = k.newInstance(new net.minecraft.world.level.chunk.storage.RegionStorageInfo("test", d, "chunk"), ordner, false)) {
                var schreibt = s.getClass().getDeclaredMethod("write", net.minecraft.world.level.ChunkPos.class, net.minecraft.nbt.CompoundTag.class);
                schreibt.setAccessible(true);
                schreibt.invoke(s, p, n);
                wieder = s.read(p);
            }
            long dateien;
            try (var alle = java.nio.file.Files.list(ordner)) {
                dateien = alle.count();
            }
            boolean arena = d == Arena.DIMENSION;
            check(h, arena ? wieder == null && dateien == 0 : wieder != null && wieder.getInt("probe") == 7 && dateien == 1, d.location() + ": " + dateien + " Dateien, gelesen " + wieder);
            try (var alle = java.nio.file.Files.list(ordner)) {
                for (var x : alle.toList()) java.nio.file.Files.delete(x);
            }
            java.nio.file.Files.delete(ordner);
        }
        h.succeed();
    }

    @GameTest(template = "leer", batch = "arena_sturmauge", timeoutTicks = 100)
    public static void arena_sturmauge(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        SturmaugeArena a = new SturmaugeArena();
        BlockPos o = bauen(h, EventType.STURMFRONT, a);
        plan(h, a, o, ModRegistry.STURMAUGE.get(), 6, 0, "landung");
        schwebt(h, a, ModRegistry.STURMAUGE.get(), 0, "auftritt", "mitte", "schwebe");
        for (String n : List.of("arm", "duese", "landung", "schwebe")) for (Vec3 p : a.orte(n)) {
            check(h, !a.draussen(p), "Liegt schon im Sturm: " + n + " " + p.subtract(Vec3.atLowerCornerOf(o)));
            check(h, n.equals("schwebe") || Math.abs(Boden.unter(l, p.x, p.y + 0.5, p.z, 2) - p.y) < 0.6, "Kein Boden unter " + n + " " + p.subtract(Vec3.atLowerCornerOf(o)));
        }
        // Blitzableiter gehoeren den Spielern: Einer in der Kulisse waere eine Aufgabe, die sich selbst loest
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-44, -12, -44), o.offset(44, 50, 44)))
            check(h, !l.getBlockState(p).is(Blocks.LIGHTNING_ROD), "Blitzableiter in der Kulisse bei " + p.subtract(o));
        check(h, a.einsturz(l, "dach") > 60 && a.einsturz(l, "bruecke") > 40, "Das Dach und die Bruecke brechen");
        // Stockwerke: neben jedem Anlegeplatz ist die Luft frei
        schwebt(h, a, ModRegistry.STURMAUGE.get(), 0, "anlege_unten", "anlege_mitte", "anlege_oben");
        // Phase 3: Die Mitte bricht weg, vier Schollen steigen mit allem, was auf ihnen steht
        BossFight f = new BossFight(96, EventType.STURMFRONT, o, a);
        Arena.testKampf = f;
        Vec3 insel = a.orte("landung3").get(0);
        ServerPlayer p = KataklysmenGameTests.mock(h);
        p.teleportTo(l, insel.x, o.getY() + 1, insel.z, 0f, 0f);
        check(h, a.umbau(l) > 1000, "Der Krater ist zu klein");
        long laengster = 0;
        int ticks = 0;
        for (; ticks <= a.umbauDauer() + 5; ticks++) {
            long ab = System.nanoTime();
            a.tick(l, f);
            laengster = Math.max(laengster, System.nanoTime() - ab);
        }
        Kataklysmen.LOGGER.info("Umbau des Platzes: {} Ticks, laengster {} ms", ticks, laengster / 1_000_000);
        check(h, a.orte("duese").size() > a.plan().punkte().get("duese").size(), "Nach dem Umbau wehen die Aufwinde auf den Schollen");
        check(h, Math.abs(p.getX() - insel.x) < 0.1 && Math.abs(p.getY() - insel.y) < 0.1, "Der Spieler steigt mit der Scholle, steht bei " + p.position().subtract(Vec3.atLowerCornerOf(o)));
        plan(h, a, o, ModRegistry.STURMAUGE.get(), 6, 0, "landung3", "landung");
        schwebt(h, a, ModRegistry.STURMAUGE.get(), 0, "anlege3_mitte", "anlege3_oben");
        for (String n : List.of("arm", "duese", "schutz")) for (Vec3 q : a.orte(n))
            check(h, Math.abs(Boden.unter(l, q.x, q.y + 0.5, q.z, 2) - q.y) < 0.6, "Nach dem Umbau kein Boden unter " + n + " " + q.subtract(Vec3.atLowerCornerOf(o)));
        for (Vec3 q : a.orte("schutz")) {
            boolean dach = false;
            for (int y = 2; y <= 20; y++) dach |= !leer(l, BlockPos.containing(q).above(y));
            check(h, dach, "Nach dem Umbau kein Dach ueber " + q.subtract(Vec3.atLowerCornerOf(o)));
        }
        // Der Schacht: Wer hineinfaellt, fliegt wieder heraus statt an den Eingang
        p.teleportTo(l, o.getX() + 0.5, o.getY() - 7, o.getZ() + 0.5, 0f, 0f);
        p.setDeltaMovement(Vec3.ZERO);
        for (int i = 0; i < 101; i++) a.tick(l, f);
        Vec3 raus = p.position();
        check(h, p.getDeltaMovement().y > 1.2 || raus.y > o.getY() + 6 && raus.y - Boden.unter(l, raus.x, raus.y, raus.z, 6) < 4 && l.noCollision(p),
                "Aus dem Schacht traegt der Wind auf eine Scholle, steht bei " + raus.subtract(Vec3.atLowerCornerOf(o)) + ", Schwung " + p.getDeltaMovement());
        Arena.testKampf = null;
        h.succeed();
    }

    @GameTest(template = "leer", batch = "arena_urwuchs", timeoutTicks = 100)
    public static void arena_urwuchs(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        UrwuchsArena a = new UrwuchsArena();
        BlockPos o = bauen(h, EventType.WUCHERUNG, a);
        plan(h, a, o, ModRegistry.URWUCHS.get(), 6, 46, "auftritt", "erde");
        plan(h, a, o, ModRegistry.WURZELKNOTEN.get(), 5, 0, "knoten");
        // Ab Phase 2 ist er groesser: Er muss trotzdem auf jede Ebene kommen, auf der er vorher war
        EntityDimensions gross = ModRegistry.URWUCHS.get().getDimensions().scale(KataklysmenConfig.URWUCHS_WACHSTUM.get().floatValue());
        List<Vec3> frei = a.orte("erde").stream().filter(p -> l.noCollision(gross.makeBoundingBox(p.x, p.y + 0.2, p.z).deflate(0.3, 0, 0.3))).toList();
        check(h, frei.size() >= 8 && frei.stream().map(p -> p.y).distinct().count() == a.orte("erde").stream().map(p -> p.y).distinct().count(), "Zu wenig Platz fuer den gewachsenen Boss: " + frei);
        for (int i = 0; i < a.zonen(); i++) WucherungGameTests.dornenzone(h, a, i, 15);
        check(h, a.einsturz(l, "glas", s -> s.is(Tags.Blocks.GLASS_BLOCKS), (p, s, n) -> {}) > 800, "Das Glas birst");
        check(h, a.einsturz(l, "galerie") > 60, "Der Laufsteg bricht");
        h.succeed();
    }

    @GameTest(template = "leer", batch = "arena_lichtschlinger", timeoutTicks = 100)
    public static void arena_lichtschlinger(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        LichtschlingerArena a = new LichtschlingerArena();
        BlockPos o = bauen(h, EventType.EWIGE_NACHT, a);
        plan(h, a, o, ModRegistry.LICHTSCHLINGER.get(), 6, 60, "mitte", "auftritt", "gipfel", "frass", "schatten");
        plan(h, a, o, ModRegistry.ALTAR.get(), 5, 0, "altar");
        check(h, a.altaere().size() == KataklysmenConfig.ALTAR_ANZAHL.get(), "Altaere wie eingestellt, sind " + a.altaere());
        check(h, a.altaere().stream().map(p -> p.y).distinct().count() >= 4, "Die Altaere stehen auf vier Ebenen, sind " + a.altaere());
        for (int i = 0; i < a.orte("altar").size(); i++) {
            Vec3 p = a.orte("altar").get(i);
            check(h, l.getBlockState(BlockPos.containing(p).below()).is(Blocks.LODESTONE), "Altar-Sockel (Leitstein) unter " + p.subtract(Vec3.atLowerCornerOf(o)));
            check(h, a.frassOrt(i).distanceTo(p) <= 4.5, "Der Boss kommt an den Altar heran: " + p.subtract(Vec3.atLowerCornerOf(o)));
        }
        // Auch ganz satt passt er noch ueberall hin
        EntityDimensions gross = ModRegistry.LICHTSCHLINGER.get().getDimensions().scale(1 + KataklysmenConfig.HUNGER_WACHSTUM.get().floatValue());
        for (String n : List.of("gipfel", "frass", "schatten")) for (Vec3 p : a.orte(n))
            check(h, l.noCollision(gross.makeBoundingBox(p.x, p.y + 0.2, p.z).deflate(0.3, 0, 0.3)), "Kein Platz fuer den satten Boss: " + n + " " + p.subtract(Vec3.atLowerCornerOf(o)));
        // Er haengt unter einem festen Balken, darunter ist alles frei
        for (Vec3 p : a.orte("decke")) {
            check(h, !leer(l, BlockPos.containing(p)), "Kein Balken ueber " + p.subtract(Vec3.atLowerCornerOf(o)));
            check(h, l.noCollision(gross.makeBoundingBox(p.x, p.y - gross.height() - 0.6, p.z)), "Kein Platz zum Haengen: " + p.subtract(Vec3.atLowerCornerOf(o)));
        }
        // Sonst frisst der Boss die Kulisse und wird davon staerker
        TagKey<Block> frisst = ArenaEvents.whitelist(EventType.EWIGE_NACHT.boss);
        List<BlockPos> futter = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-50, -8, -50), o.offset(50, 30, 50))) if (l.getBlockState(p).is(frisst)) futter.add(p.subtract(o));
        check(h, futter.isEmpty(), "Licht, das der Boss frisst: " + futter);
        // Alles Licht der Kulisse geht aus und genauso wieder an
        Map<BlockPos, BlockState> vorher = new HashMap<>();
        for (String n : List.of("lampe", "licht")) for (Vec3 p : a.orte(n)) vorher.put(BlockPos.containing(p), l.getBlockState(BlockPos.containing(p)));
        int aus = a.lampen(l, Vec3.atCenterOf(o), 0, 100, false);
        check(h, aus == vorher.size() && aus > 100, "Lampen aus: " + aus + " von " + vorher.size());
        check(h, vorher.keySet().stream().allMatch(p -> l.getBlockState(p).getLightEmission(l, p) < 6), "Danach leuchtet nichts mehr hell");
        a.lampen(l, Vec3.atCenterOf(o), 0, 100, true);
        vorher.forEach((p, s) -> check(h, l.getBlockState(p) == s, "Lampe nach dem Entzuenden: " + l.getBlockState(p) + " statt " + s));
        // Phase 2: Unter der Bruecke ist danach Platz fuer ihn. Phase 3: Ein Stueck des Sonnenrings bricht
        check(h, a.einsturz(l, "bruecke") > 60, "Die Bruecke stuerzt ein");
        Vec3 k = a.ort("kern");
        check(h, l.noCollision(gross.makeBoundingBox(k.x, k.y + 0.2, k.z)) && Math.abs(Boden.unter(l, k.x, k.y + 0.5, k.z, 2) - k.y) < 0.6, "Die Grube unter der Bruecke ist frei");
        check(h, a.orte("sonne").size() > 30 && a.einsturz(l, "ring") > 60, "Der Sonnenring leuchtet und bricht");
        h.succeed();
    }
}
