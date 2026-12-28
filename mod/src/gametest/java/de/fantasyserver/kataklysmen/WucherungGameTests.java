package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.item.Raeucherwerk;
import de.fantasyserver.kataklysmen.season.SeasonBridge;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import de.fantasyserver.kataklysmen.wucherung.Pollen;
import de.fantasyserver.kataklysmen.wucherung.RankeEntity;
import de.fantasyserver.kataklysmen.wucherung.SetzlingEntity;
import de.fantasyserver.kataklysmen.wucherung.UrwuchsArena;
import de.fantasyserver.kataklysmen.wucherung.UrwuchsEntity;
import de.fantasyserver.kataklysmen.wucherung.Wucherung;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Automatische Tests fuer M5 (Wucherung, Der Urwuchs). Wie M1-M4: eigener Batch je Test, Mock-Spieler ticken nicht
 * selbst, Boss-Chunks werden erzwungen. Die Kampf-Tests nutzen eine kleine Arena (r = 7).
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class WucherungGameTests {
    private WucherungGameTests() {}

    private static final float VOLL = 200f;
    private static final int R = 7;

    private static float pollen(ServerPlayer p) {
        return Debuffs.get(p).get(DebuffType.POLLEN);
    }

    private static void heilen(ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            p.clearFire();
            p.removeAllEffects();
            Debuffs.set(p, DebuffType.POLLEN, 0f);
        }
    }

    private static CataclysmData wucherung(MinecraftServer s) {
        CataclysmData d = reset(s);
        d.eventType = EventType.WUCHERUNG;
        CataclysmManager.activate(s, d);
        return d;
    }

    private static void erzwingen(ServerLevel l, BlockPos o, int r, boolean an) {
        for (int cx = (o.getX() - r) >> 4; cx <= (o.getX() + r) >> 4; cx++)
            for (int cz = (o.getZ() - r) >> 4; cz <= (o.getZ() + r) >> 4; cz++) l.setChunkForced(cx, cz, an);
    }

    /** Pollen: Anstieg, Maske (Curios-Kopf), Raeucherwerk stoppt den Anstieg, Quellen im Kampf, Niesen, Atemnot. */
    @GameTest(template = "leer", batch = "wucherung_pollen", timeoutTicks = 40)
    public static void wucherung_pollen(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        wucherung(s);
        ServerPlayer p = mock(h), q = mock(h);
        heilen(p, q);
        float anstieg = KataklysmenConfig.DEBUFF_ANSTIEG.get().floatValue();
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(p);
        check(h, Math.abs(pollen(p) - anstieg) < 0.02f, "Nach einer Minute: debuffAnstieg, ist " + pollen(p));

        // Pollenmaske im Curios-Kopfplatz
        var inv = CuriosApi.getCuriosInventory(q).orElse(null);
        check(h, inv != null && inv.getStacksHandler("head").isPresent(), "Curios-Slot head fehlt am Spieler");
        inv.setEquippedCurio("head", 0, new ItemStack(ModRegistry.POLLENMASKE.get()));
        double maske = KataklysmenConfig.MASKE_FAKTOR.get();
        check(h, Math.abs(Pollen.anstiegFaktor(q) - maske) < 1e-6, "Maske: Faktor " + maske + ", ist " + Pollen.anstiegFaktor(q));
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(q);
        check(h, Math.abs(pollen(q) - anstieg * maske) < 0.02f, "Anstieg mit Maske, ist " + pollen(q));
        Debuffs.set(q, DebuffType.POLLEN, 0f);
        Pollen.belasten(q, 1f);
        check(h, Math.abs(pollen(q) - maske) < 0.01f, "Pollenwolke mit Maske: halbe Stufe, ist " + pollen(q));
        inv.setEquippedCurio("head", 0, ItemStack.EMPTY);

        // Raeucherwerk: Duft stoppt den Anstieg und schuetzt vor Pollenwolken
        Raeucherwerk.anzuenden(p);
        check(h, Pollen.geraeuchert(p), "Raeucherduft muss wirken");
        float vor = pollen(p);
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(p);
        check(h, pollen(p) <= vor + 1e-4f, "Mit Raeucherduft steigt nichts, " + vor + " -> " + pollen(p));
        vor = pollen(p);
        Pollen.belasten(p, 1f);
        check(h, Math.abs(pollen(p) - vor) < 1e-4f, "Raeucherduft schuetzt vor Pollenwolken");
        p.removeEffect(ModRegistry.RAEUCHERDUFT);
        Pollen.belasten(p, 1f);
        check(h, Math.abs(pollen(p) - vor - 1f) < 0.01f, "Ohne Duft: eine Stufe, ist " + pollen(p));
        // Benutzen: Stapel wird kleiner, Duft wirkt
        ItemStack st = new ItemStack(ModRegistry.RAEUCHERWERK.get(), 2);
        ItemStack rest = st.finishUsingItem(l, q);
        check(h, rest.getCount() == 1 && q.hasEffect(ModRegistry.RAEUCHERDUFT), "Raeucherwerk benutzen: verbraucht, Duft, Stapel " + rest.getCount());
        check(h, q.getEffect(ModRegistry.RAEUCHERDUFT).getDuration() > KataklysmenConfig.RAEUCHERWERK_SEK.get() * 20 - 5, "Duft haelt raeucherwerkSek");

        // Niesen
        p.setSprinting(true);
        Pollen.niesen(p);
        check(h, !p.isSprinting() && p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Niesen: Sprint aus, kurz langsamer");

        // Atemnot nur im Wald
        var biome = l.registryAccess().registryOrThrow(Registries.BIOME);
        check(h, Pollen.wald(biome.getHolderOrThrow(Biomes.FOREST)) && Pollen.wald(biome.getHolderOrThrow(Biomes.JUNGLE))
                && Pollen.wald(biome.getHolderOrThrow(Biomes.TAIGA)) && !Pollen.wald(biome.getHolderOrThrow(Biomes.PLAINS))
                && !Pollen.wald(biome.getHolderOrThrow(Biomes.DESERT)), "Wald = Wald, Dschungel, Taiga");
        p.removeAllEffects();
        Debuffs.set(p, DebuffType.POLLEN, KataklysmenConfig.ATEMNOT_AB.get() + 0.2f);
        boolean imWald = Pollen.wald(l.getBiome(p.blockPosition()));
        check(h, Pollen.atemnot(p) == imWald, "Atemnot ab atemnotAb nur im Wald (hier Wald: " + imWald + ")");
        Pollen.anwenden(p);
        check(h, Pollen.atemnotAktiv(p) == imWald, "Atemnot-Modifier passt zum Biom");
        Debuffs.set(p, DebuffType.POLLEN, 0f);
        Pollen.anwenden(p);
        check(h, !Pollen.atemnotAktiv(p), "Ohne Pollen keine Atemnot");
        heilen(p, q);
        reset(s);
        h.succeed();
    }

    /** Ranken: erscheinen ausserhalb von Kolonien (hoechstens rankenMaxProSpieler), halten fest, Dornen, Lebensdauer, kappen. */
    @GameTest(template = "leer", batch = "wucherung_ranken", timeoutTicks = 120 + KataklysmenGameTests.WARTEN)
    public static void wucherung_ranken(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        wucherung(s);
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        erzwingen(l, o, 24, true);
        KataklysmenGameTests.sobaldTickend(h, l, o, 16, () -> ranken(h, s, l, o));
    }

    private static void ranken(GameTestHelper h, MinecraftServer s, ServerLevel l, BlockPos o) {
        ServerPlayer p = mock(h);
        heilen(p);
        // Spawn neben dem Spieler
        List<RankeEntity> neu = new ArrayList<>();
        int max = KataklysmenConfig.RANKEN_MAX_PRO_SPIELER.get();
        for (int i = 0; i < 80 && neu.size() < max + 2; i++) {
            RankeEntity r = Wucherung.rankeSpawnen(l, p);
            if (r != null) neu.add(r);
        }
        check(h, neu.size() == max, "Ranken erscheinen bis rankenMaxProSpieler (" + max + "), sind " + neu.size());
        double min = KataklysmenConfig.RANKEN_ABSTAND_MIN.get(), weit = KataklysmenConfig.RANKEN_ABSTAND_MAX.get();
        for (RankeEntity r : neu) {
            double d = Math.hypot(r.getX() - p.getX(), r.getZ() - p.getZ());
            check(h, r.besitzer() == null && d >= min - 1.5 && d <= weit + 1.5, "Ranke im Abstand " + min + "-" + weit + ", ist " + d);
            check(h, r.art() == RankeEntity.Art.RANKE || r.art() == RankeEntity.Art.DORNEN, "Event-Ranken sind Ranke oder Dornenranke");
        }
        check(h, !ModRegistry.RANKE.get().canSerialize() && !ModRegistry.DORNEN.get().canSerialize(), "Ranken werden nicht gespeichert");
        neu.forEach(RankeEntity::discard);

        // Festhalten
        ServerPlayer q = mock(h);
        heilen(q);
        BlockPos qp = h.absolutePos(new BlockPos(2, 1, 12));
        q.teleportTo(l, qp.getX() + 0.5, qp.getY(), qp.getZ() + 0.5, 0f, 0f);
        RankeEntity ranke = RankeEntity.erzeuge(l, ModRegistry.RANKE.get(), p.position().add(1, 0, 0), null, KataklysmenConfig.RANKEN_LEBEN.get());
        RankeEntity dornen = RankeEntity.erzeuge(l, ModRegistry.DORNEN.get(), q.position().add(0.8, 0, 0), null, KataklysmenConfig.RANKEN_LEBEN.get());
        RankeEntity alt = RankeEntity.erzeuge(l, ModRegistry.DORNEN.get(), Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(12, 1, 2))), null, 6);
        check(h, ranke != null && dornen != null && alt != null, "Ranken muessen entstehen");
        alt.setAlter(KataklysmenConfig.RANKEN_LEBENSDAUER_SEK.get() * 20 - 3);
        h.runAfterDelay(10, () -> {
            check(h, p.hasEffect(ModRegistry.FESTGEHALTEN) && ranke.haelt(p), "Ranke haelt den Spieler fest");
            check(h, p.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1e-6, "Festgehalten: keine Bewegung, ist " + p.getAttributeValue(Attributes.MOVEMENT_SPEED));
            check(h, !q.hasEffect(ModRegistry.FESTGEHALTEN), "Dornenranken halten nicht fest");
            check(h, alt.isRemoved(), "Nach rankenLebensdauerSek verschwindet die Ranke");
        });
        h.runAfterDelay(30, () -> {
            check(h, p.getHealth() < p.getMaxHealth(), "Festgehalten: Dornenschaden, Leben " + p.getHealth());
            check(h, q.getHealth() < q.getMaxHealth() && q.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Dornenranke: Schaden und Verlangsamung (Leben " + q.getHealth()
                    + ", Effekte " + q.getActiveEffects() + ", Dornen lebt " + dornen.isAlive() + " entfernt " + dornen.isRemoved() + " alter " + dornen.alter()
                    + ", Abstand " + dornen.distanceTo(q) + ", q " + q.position() + ", d " + dornen.position() + ")");
            ranke.hurt(l.damageSources().playerAttack(p), 100f);
            check(h, !ranke.isAlive(), "Ranke laesst sich kappen");
            dornen.discard();
            heilen(p, q);
            erzwingen(l, o, 24, false);
            reset(s);
            h.succeed();
        });
    }

    /** Wachstum: Faktor 1,25 = im Mittel 0,25 Extra-Ticks; Vorzeichen: Pflanzen wachsen schneller. */
    @GameTest(template = "leer", batch = "wucherung_wachstum", timeoutTicks = 100)
    public static void wucherung_wachstum(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        reset(l.getServer());
        RandomSource r = RandomSource.create(5);
        long summe = 0;
        for (int i = 0; i < 20000; i++) summe += Wucherung.extraTicks(1.25, r);
        double mittel = summe / 20000.0;
        check(h, Math.abs(mittel - 0.25) < 0.02, "extraTicks(1,25) im Mittel 0,25, ist " + mittel);
        check(h, Wucherung.extraTicks(1.0, r) == 0 && Wucherung.extraTicks(2.0, r) == 1, "extraTicks(1) = 0, extraTicks(2) = 1");

        // Feld 5 x 5 mit Weizen (Alter 0) auf nassem Ackerboden
        List<BlockPos> feld = new ArrayList<>();
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) {
            BlockPos b = h.absolutePos(new BlockPos(4 + x, 1, 4 + z));
            l.setBlock(b, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), 3);
            l.setBlock(b.above(), Blocks.WHEAT.defaultBlockState(), 3);
            feld.add(b.above());
        }
        BlockPos mitte = feld.get(12);
        // Ecliptic Seasons bremst Feldfruechte ausserhalb ihrer Jahreszeit (nach winter_stufen steht der Kalender im
        // Winter): fuer den Test mitten in den Fruehling stellen und danach zuruecksetzen.
        int altTag = SeasonBridge.day(l), len = SeasonBridge.seasonLength(l);
        if (SeasonBridge.seasonsEnabled(l) && len > 0) SeasonBridge.setDay(l, (altTag / (4 * len) + 1) * 4 * len + len / 2);
        // Weizen waechst erst ab Licht 9: einige Ticks warten, bis die Licht-Engine das neue Feld berechnet hat
        warteAufLicht(h, l, mitte, 0, () -> {
            // Ab der Pflanzenhoehe suchen (darunter liegt Gras, das auch waechst)
            int getroffen = Wucherung.schnellesWachstum(l, mitte.above(3), 30000);
            int alter = 0;
            for (BlockPos b : feld) alter += l.getBlockState(b).getValue(CropBlock.AGE);
            int js = SeasonBridge.currentSeason(l);
            if (getroffen <= 0 || alter <= 0) SeasonBridge.setDay(l, altTag);
            check(h, getroffen > 0 && alter > 0, "Schnelles Wachstum: Pflanzen getroffen " + getroffen + ", Alter gesamt " + alter + ", Licht " + l.getRawBrightness(mitte, 0)
                    + ", Jahreszeit " + js);
            for (BlockPos b : feld) {
                l.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
                l.setBlock(b.below(), Blocks.AIR.defaultBlockState(), 3);
            }
            if (SeasonBridge.seasonsEnabled(l)) SeasonBridge.setDay(l, altTag);
            h.succeed();
        });
    }

    /** Wartet hoechstens 60 Ticks, bis an der Stelle Licht 9 ankommt (frisch erzeugte Test-Chunks sind anfangs dunkel). */
    private static void warteAufLicht(GameTestHelper h, ServerLevel l, BlockPos p, int n, Runnable weiter) {
        if (l.getRawBrightness(p, 0) >= 9 || n >= 60) {
            weiter.run();
            return;
        }
        h.runAfterDelay(1, () -> warteAufLicht(h, l, p, n + 1, weiter));
    }

    /** Kleine Arena: Knoten, und eine Dornenzone, die keimt, sticht und spurlos wieder welkt. */
    @GameTest(template = "leer", batch = "urwuchs_arena", timeoutTicks = 40)
    public static void urwuchs_arena(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        reset(l.getServer());
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        UrwuchsArena a = UrwuchsArena.klein(R);
        a.planen(o);
        int n = KataklysmenConfig.KNOTEN_ANZAHL.get();
        check(h, a.knoten().size() == n, n + " Wurzelknoten erwartet, sind " + a.knoten().size());
        bauen(l, a, o);
        dornenzone(h, a, 0, 9);
        abbauen(l, o);
        h.succeed();
    }

    /** Keime stechen nicht, Dornen schon, danach ist alles wie vorher. */
    static void dornenzone(GameTestHelper h, UrwuchsArena a, int nr, int mindestens) {
        ServerLevel l = h.getLevel();
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> vorher = new java.util.HashMap<>();
        for (BlockPos p : a.zellen(nr)) vorher.put(p, l.getBlockState(p));
        a.keimen(l, nr);
        List<BlockPos> keime = vorher.keySet().stream().filter(p -> l.getBlockState(p).is(Blocks.SWEET_BERRY_BUSH)).toList();
        check(h, keime.size() >= mindestens, "Zone " + nr + ": nur " + keime.size() + " von " + vorher.size() + " Zellen keimen");
        for (BlockPos p : keime) check(h, !a.inDornen(l, Vec3.atBottomCenterOf(p)), "Keime stechen noch nicht");
        check(h, a.dornen(l, nr).size() == keime.size(), "Aus jedem Keim wird ein Dorn");
        for (BlockPos p : keime) check(h, a.inDornen(l, Vec3.atBottomCenterOf(p)), "Dornen stechen bei " + p);
        a.welken(l, nr);
        vorher.forEach((p, s) -> check(h, l.getBlockState(p) == s, "Nach dem Welken: " + l.getBlockState(p) + " statt " + s));
    }

    private static void bauen(ServerLevel l, UrwuchsArena a, BlockPos o) {
        erzwingen(l, o, R + 4, true);
        a.bauePlatzhalter(l, o);
    }

    private static void abbauen(ServerLevel l, BlockPos o) {
        int r = R + 2;
        erzwingen(l, o, R + 4, false);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) for (int y = 0; y <= 8; y++)
            l.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
    }

    private record Kampf(BossFight f, UrwuchsEntity b, ServerPlayer p, ServerPlayer q, BlockPos o, UrwuchsArena a) {}

    private static void kampf(GameTestHelper h, int slot, java.util.function.Consumer<Kampf> weiter) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        UrwuchsArena a = UrwuchsArena.klein(R);
        a.planen(o);
        bauen(l, a, o);
        BossFight f = new BossFight(slot, EventType.WUCHERUNG, o, a);
        Arena.testKampf = f;
        h.onEachTick(log(() -> f.tick(l)));
        KataklysmenGameTests.sobaldTickend(h, l, o, R + 2, () -> weiter.accept(starten(h, f, o, a)));
    }

    private static Kampf starten(GameTestHelper h, BossFight f, BlockPos o, UrwuchsArena a) {
        ServerLevel l = h.getLevel();
        ServerPlayer p = mock(h), q = mock(h);
        for (ServerPlayer m : List.of(p, q)) {
            m.teleportTo(l, o.getX() + 3.5, o.getY() + 1, o.getZ() + 1.5, 0f, 0f);
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VOLL);
        }
        heilen(p, q);
        f.betritt(p);
        f.gong(l);
        UrwuchsEntity b = f.bossEntity(l) instanceof UrwuchsEntity u ? u : null;
        if (b != null) {
            b.angriffeAus = true;
            b.ortsfest = true;
            b.abschnitteAus = true;
        }
        return new Kampf(f, b, p, q, o, a);
    }

    private static void ende(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        k.f.beenden(l);
        Arena.testKampf = null;
        heilen(k.p, k.q);
        abbauen(l, k.o);
    }

    /** Der Urwuchs: Knoten und Regeneration, Feuer-Schwaeche, Aufgaben, Phase 2 (Wachstum, Ring, Setzlinge), Bluete, Sieg. */
    @GameTest(template = "leer", batch = "urwuchs_kampf", timeoutTicks = 900 + KataklysmenGameTests.WARTEN)
    public static void urwuchs_kampf(GameTestHelper h) {
        kampf(h, 93, k -> kampfPhase1(h, k));
    }

    private static void kampfPhase1(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        UrwuchsEntity b = k.b;
        ServerPlayer p = k.p, q = k.q;
        check(h, b != null, "Gong: der Urwuchs muss erscheinen");
        check(h, !b.fireImmune(), "Der Urwuchs ist nicht feuerfest");
        Testhilfe.staerke(h, b, KataklysmenConfig.URWUCHS_WERTE, 1, 0);
        Testhilfe.ohneRuestung(b);
        int n = KataklysmenConfig.KNOTEN_ANZAHL.get();
        check(h, b.knoten().size() == n, "Wurzelknoten erscheinen, " + b.knoten().size());
        for (UUID id : b.knoten()) check(h, k.f.istBoss(l.getEntity(id)), "Knoten gehoeren zum Kampf");
        // Schwach gegen Feuer
        float vor = b.getHealth();
        b.invulnerableTime = 0;
        b.hurt(b.damageSources().inFire(), 8f);
        float soll = (float) (8f * KataklysmenConfig.SCHULE_SCHWAECHE.get() / b.lebenFaktor());
        check(h, Math.abs(vor - b.getHealth() - soll) < 0.05f, "Feuer-Schwaeche: " + soll + ", war " + (vor - b.getHealth()));
        b.clearFire();
        // Regeneration ueber die Knoten
        b.setHealth(b.getMaxHealth() * 0.8f);
        check(h, b.regeneriert(), "Phase 1 mit Knoten: Regeneration");
        float start = b.getHealth();
        h.runAfterDelay(45, () -> {
            float soll2 = (float) (b.getMaxHealth() * KataklysmenConfig.REGEN_PRO_KNOTEN.get() * n);
            check(h, b.getHealth() - start >= soll2 * 1.5f, "Regeneration je Sekunde " + soll2 + ", in 2 s: " + (b.getHealth() - start));
            check(h, b.geheilt() > 0, "geheilt zaehlt");
            f1Gift(h, k);
        });
    }

    /** Debuffen: Rindenpanzer bricht durch Gift; Gift stoppt die Regeneration. */
    private static void f1Gift(GameTestHelper h, Kampf k) {
        UrwuchsEntity b = k.b;
        ServerPlayer p = k.p;
        AufgabeFenster panzer = b.starteEinzeln(Aufgabe.DEBUFFEN);
        h.runAfterDelay(12, () -> {
            check(h, b.hat(AufgabenBoss.PANZER), "Rindenpanzer muss stehen (flags " + b.flags() + ")");
            b.invulnerableTime = 0;
            b.hurt(b.damageSources().playerAttack(p), 1f);
            check(h, panzer.fortschritt == 0, "Normale Treffer zaehlen nicht fuer den Panzer");
            b.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100), p);
            check(h, panzer.fortschritt == 0, "Verlangsamung zaehlt nicht, nur Gift");
            for (int i = 0; i < panzer.benoetigt; i++) {
                b.removeEffect(MobEffects.POISON);
                b.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 100), p);
            }
            b.removeEffect(MobEffects.POISON);
            check(h, panzer.beendet() && panzer.erfuellt(), "Gift bricht den Panzer (" + panzer.fortschritt + "/" + panzer.benoetigt + ")");
            check(h, !b.hat(AufgabenBoss.PANZER) && !b.regeneriert(), "Panzer weg, Gift stoppt die Regeneration");
        });
        h.runAfterDelay(14 + KataklysmenConfig.REGEN_STOP_SEK.get() * 20, () -> {
            check(h, b.regeneriert(), "Nach regenStopSek regeneriert er wieder");
            // Knoten kappen
            for (UUID id : List.copyOf(b.knoten()))
                if (h.getLevel().getEntity(id) instanceof RankeEntity knoten) knoten.hurt(h.getLevel().damageSources().playerAttack(p), 1000f);
            check(h, b.knoten().isEmpty() && !b.regeneriert(), "Alle Knoten gekappt: keine Regeneration, uebrig " + b.knoten().size());
            heilen(k.p, k.q);
            buffen(h, k);
        });
    }

    /** Buffen: Wurzelnetz haelt einen Spieler; kappen der Wurzel oder Milch/cleanse befreit, sonst Misserfolg. */
    private static void buffen(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        UrwuchsEntity b = k.b;
        k.f.betritt(k.q);
        AufgabeFenster buff = b.starteEinzeln(Aufgabe.BUFFEN);
        h.runAfterDelay(12, () -> {
            ServerPlayer t = (ServerPlayer) l.getPlayerByUUID(buff.ziel);
            check(h, t != null && t.hasEffect(ModRegistry.FESTGEHALTEN), "Wurzelnetz haelt das Ziel fest");
            UUID wid = b.wurzel(buff);
            check(h, wid != null && l.getEntity(wid) instanceof RankeEntity w && w.art() == RankeEntity.Art.WURZEL, "Wurzel steht beim Ziel");
            KampfEffekt an = zielZeichen(b);
            check(h, an != null && an.wen() == t.getId() && Math.abs(an.ticks() - Skalierung.fensterTicks(Aufgabe.BUFFEN)) < 3, "Zielzeichen haengt am Festgehaltenen, solange das Fenster offen ist: " + an);
            ServerPlayer andere = t == k.p ? k.q : k.p;
            l.getEntity(wid).hurt(l.damageSources().playerAttack(andere), 1000f);
            check(h, buff.beendet() && buff.erfuellt(), "Wurzel gekappt: Ziel befreit (" + buff.fortschritt + "/" + buff.benoetigt + ")");
            check(h, !t.hasEffect(ModRegistry.FESTGEHALTEN), "Nach dem Kappen nicht mehr festgehalten");
            heilen(k.p, k.q);
            h.runAfterDelay(2, () -> check(h, zielZeichen(b).ticks() == 0 && zielZeichen(b).wen() == t.getId(), "Geschafft: Das Zielzeichen verschwindet, zuletzt " + zielZeichen(b)));
            AufgabeFenster milch = b.starteEinzeln(Aufgabe.BUFFEN);
            h.runAfterDelay(12, () -> {
                ServerPlayer t2 = (ServerPlayer) l.getPlayerByUUID(milch.ziel);
                // Wie ein Eimer Milch: alle Effekte in einer Schleife (der Erfolg darf die Schleife nicht stoeren)
                t2.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
                t2.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK);
                check(h, milch.beendet() && milch.erfuellt(), "Milch entfernt Festgehalten: Erfolg");
                check(h, !t2.hasEffect(ModRegistry.FESTGEHALTEN) && !t2.hasEffect(MobEffects.MOVEMENT_SPEED), "Milch: alle Effekte weg");
                check(h, b.wurzel(milch) == null, "Danach ist die Wurzel weg");
                heilen(k.p, k.q);
                AufgabeFenster nichts = b.starteEinzeln(Aufgabe.BUFFEN);
                h.runAfterDelay(Skalierung.fensterTicks(Aufgabe.BUFFEN) + 14, () -> {
                    ServerPlayer t3 = (ServerPlayer) l.getPlayerByUUID(nichts.ziel);
                    check(h, nichts.beendet() && !nichts.erfuellt(), "Ohne Hilfe: Misserfolg");
                    var stand = b.anzeigeProtokoll.get(b.anzeigeProtokoll.size() - 1);
                    check(h, stand.aufgabe() == Aufgabe.BUFFEN && stand.ziel() == t3.getId() && stand.stand() == de.fantasyserver.kataklysmen.net.AufgabeAnzeige.Stand.VERFEHLT, "Buffen steht beim Ziel am Bildschirm, am Ende verfehlt: " + stand);
                    check(h, t3.getHealth() < VOLL && pollen(t3) >= 0.99f, "Misserfolg: Schaden und Pollen, " + t3.getHealth() + " / " + pollen(t3));
                    check(h, !t3.hasEffect(ModRegistry.FESTGEHALTEN), "Nach dem Fenster frei");
                    heilen(k.p, k.q);
                    fernNah(h, k);
                });
            });
        });
    }

    /** Das letzte Zeichen, das der Boss einem Ziel angehaengt hat. */
    private static KampfEffekt zielZeichen(UrwuchsEntity b) {
        return b.zeichenProtokoll.stream().map(java.util.Map.Entry::getValue).filter(e -> e.art() == KampfEffekt.Art.ZIEL).reduce((x, y) -> y).orElse(null);
    }

    private static void fernNah(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        UrwuchsEntity b = k.b;
        ServerPlayer p = k.p, q = k.q;
        AufgabeFenster fern = b.starteEinzeln(Aufgabe.FERNKAMPF);
        h.runAfterDelay(12, () -> {
            check(h, b.hat(AufgabenBoss.LEUCHTET), "Bluete muss offen sein");
            Vec3 alt = b.position();
            b.teleportTo(p.getX(), p.getY() + KataklysmenConfig.FERNKAMPF_MIN_ABSTAND.get() + 4, p.getZ());
            for (int i = 0; i < fern.benoetigt; i++) {
                b.invulnerableTime = 0;
                b.hurt(b.damageSources().playerAttack(p), 1f);
            }
            check(h, fern.beendet() && fern.erfuellt(), "Treffer aus der Ferne auf die Bluete");
            b.teleportTo(alt.x, alt.y, alt.z);
            AufgabeFenster nah = b.starteEinzeln(Aufgabe.NAHKAMPF);
            h.runAfterDelay(12, () -> {
                check(h, b.hat(UrwuchsEntity.STOCK), "Wurzelstock muss offen sein");
                p.teleportTo(l, b.getX() + 2.5, b.getY(), b.getZ(), 0f, 0f);
                for (int i = 0; i < nah.benoetigt; i++) {
                    b.invulnerableTime = 0;
                    b.hurt(b.damageSources().playerAttack(p), 1f);
                }
                check(h, nah.beendet() && nah.erfuellt(), "Nahkampf am Wurzelstock (" + nah.fortschritt + "/" + nah.benoetigt + ")");
                check(h, !b.hat(UrwuchsEntity.STOCK), "Danach schliesst der Wurzelstock");
                for (ServerPlayer m : List.of(p, q)) m.teleportTo(l, k.o.getX() + 3.5, k.o.getY() + 1, k.o.getZ() + 1.5, 0f, 0f);
                heilen(p, q);
                AufgabeFenster hieb = b.starteEinzeln(Aufgabe.BLOCKEN);
                h.runAfterDelay(Skalierung.fensterTicks(Aufgabe.BLOCKEN) + 14, () -> {
                    check(h, hieb.beendet() && !hieb.erfuellt(), "Ungeblockter Wurzelhieb ist ein Misserfolg");
                    ServerPlayer ziel = (ServerPlayer) l.getPlayerByUUID(hieb.ziel);
                    ServerPlayer andere = ziel == p ? q : p;
                    check(h, ziel.getHealth() < VOLL, "Wurzelhieb trifft");
                    check(h, andere.getHealth() < VOLL, "Misserfolg: Splash-Schaden fuer Umstehende, Leben " + andere.getHealth());
                    heilen(p, q);
                    phase2(h, k);
                });
            });
        });
    }

    private static void phase2(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        UrwuchsEntity b = k.b;
        ServerPlayer p = k.p, q = k.q;
        BlockPos o = k.o;
        UrwuchsArena a = k.a;
        b.setHealth(b.getMaxHealth() * 0.5f);
        h.runAfterDelay(3, () -> {
            check(h, b.phase() == 2, "Unter phase2Ab: Phase 2, ist " + b.phase());
            double wachstum = KataklysmenConfig.URWUCHS_WACHSTUM.get();
            check(h, Math.abs(b.getAttributeValue(Attributes.SCALE) - wachstum) < 1e-6 && Math.abs(b.getScale() - wachstum) < 1e-4, "Phase 2: der Urwuchs waechst, scale " + b.getScale());
            // Dornenzonen: Bei vier Zonen und 55 Prozent frei steht hoechstens eine, die naechste laesst sie welken
            int erste = b.wuchern(l), zweite = b.wuchern(l);
            check(h, erste >= 0 && zweite >= 0 && zweite != erste && b.zonen().equals(List.of(zweite)), "Eine Zone nach der anderen: " + erste + ", " + zweite + ", offen " + b.zonen());
            check(h, a.zellen(erste).stream().noneMatch(z -> l.getBlockState(z).is(Blocks.SWEET_BERRY_BUSH)), "Die aelteste Zone ist verwelkt");
            Vec3 drin = Vec3.atBottomCenterOf(a.zellen(zweite).get(4));
            p.teleportTo(l, drin.x, drin.y, drin.z, 0f, 0f);
            q.teleportTo(l, o.getX() + 0.5, o.getY() + 1, o.getZ() + 3.5, 0f, 0f);
            heilen(p, q);
            h.runAfterDelay(40, () -> check(h, p.getHealth() == VOLL, "Keime tun noch nicht weh, Leben " + p.getHealth()));
            h.runAfterDelay(80, () -> {
                check(h, p.getHealth() < VOLL, "In den Dornen: Schaden, Leben " + p.getHealth());
                check(h, q.getHealth() == VOLL, "Neben den Dornen: kein Schaden, Leben " + q.getHealth());
                p.teleportTo(l, o.getX() + 3.5, o.getY() + 1, o.getZ() + 0.5, 0f, 0f);
                heilen(p, q);
                // Samenkapseln: hoechstens setzlingeMax Setzlinge
                int max = KataklysmenConfig.SETZLINGE_MAX.get();
                Vec3 ort = new Vec3(o.getX() - 2.5, o.getY() + 1, o.getZ() + 0.5);
                for (int i = 0; i < max + 3; i++) b.kapselPlatzt(ort);
                check(h, b.setzlinge().size() == max, "Setzlinge hoechstens setzlingeMax (" + max + "), sind " + b.setzlinge().size());
                SetzlingEntity s = (SetzlingEntity) l.getEntity(b.setzlinge().get(0));
                check(h, s != null && Math.abs(s.getMaxHealth() - KataklysmenConfig.SETZLING_LEBEN.get()) < 0.01 && b.getUUID().equals(s.besitzer()), "Setzling mit setzlingLeben und Besitzer");
                float sv = s.getHealth();
                s.invulnerableTime = 0;
                s.hurt(s.damageSources().inFire(), 1f);
                float fs = KataklysmenConfig.SETZLING_FEUER_FAKTOR.get().floatValue();
                check(h, Math.abs(sv - s.getHealth() - fs) < 0.01f && s.getRemainingFireTicks() > 100, "Feuer: Setzling nimmt x" + fs + " und brennt, " + (sv - s.getHealth()));
                // Pollenwolke: Pollen steigen darin
                b.pollenwolke(l, new Vec3(q.getX(), o.getY() + 1, q.getZ()), 2.0, 60);
                check(h, b.wolken() == 1, "Pollenwolke entsteht");
                h.runAfterDelay(25, () -> {
                    check(h, pollen(q) > 0f && pollen(p) == 0f, "In der Pollenwolke steigen die Pollen, " + pollen(q) + " / " + pollen(p));
                    phase3(h, k);
                });
            });
        });
    }

    private static void phase3(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        UrwuchsEntity b = k.b;
        ServerPlayer p = k.p;
        for (ServerPlayer m : List.of(k.p, k.q)) m.teleportTo(l, k.o.getX() + 2.5, k.o.getY() + 1, k.o.getZ() + 0.5, 0f, 0f);
        heilen(k.p, k.q);
        b.setHealth(b.getMaxHealth() * 0.2f);
        h.runAfterDelay(3, () -> {
            check(h, b.phase() == 3, "Unter phase3Ab: Phase 3, ist " + b.phase());
            // Bluete als Schwachpunkt: Geschoss auf Bluetenhoehe gegen Geschoss an den Fuessen
            float d1 = geschoss(l, b, p, 0.48), d2 = geschoss(l, b, p, 0.1);
            float faktor = KataklysmenConfig.BLUETE_FAKTOR.get().floatValue();
            check(h, d2 > 0 && Math.abs(d1 - d2 * faktor) < 0.05f, "Bluete: x" + faktor + " (" + d1 + " gegen " + d2 + ")");
            b.kill();
            check(h, k.f.istBesiegt(), "Tod des Bosses = Sieg");
            ende(h, k);
            h.succeed();
        });
    }

    private static float geschoss(ServerLevel l, UrwuchsEntity b, ServerPlayer p, double hoehe) {
        Snowball sb = new Snowball(EntityType.SNOWBALL, l);
        sb.setOwner(p);
        sb.setPos(b.getX(), b.getY() + b.getBbHeight() * hoehe, b.getZ());
        float vor = b.getHealth();
        b.invulnerableTime = 0;
        b.hurt(b.damageSources().thrown(sb, p), 4f);
        return vor - b.getHealth();
    }

    /** Graben: Unter der Erde ist er nicht zu treffen, an der Stelle neben dem Ziel bricht er wieder hervor. */
    @GameTest(template = "leer", batch = "urwuchs_graben", timeoutTicks = 400 + KataklysmenGameTests.WARTEN)
    public static void urwuchs_graben(GameTestHelper h) {
        Kampf[] kampf = {null};
        boolean[] unten = {false};
        h.onEachTick(log(() -> {
            if (kampf[0] == null || unten[0] || !kampf[0].b.hat(UrwuchsEntity.EINGEGRABEN)) return;
            unten[0] = true;
            UrwuchsEntity b = kampf[0].b;
            float vor = b.getHealth();
            b.invulnerableTime = 0;
            check(h, !b.hurt(b.damageSources().playerAttack(kampf[0].p), 20f) && b.getHealth() == vor && !b.isPickable(), "Unter der Erde ist er nicht zu treffen");
        }));
        kampf(h, 91, k -> {
            kampf[0] = k;
            UrwuchsEntity b = k.b;
            ServerLevel l = h.getLevel();
            Vec3 ziel = Vec3.atBottomCenterOf(k.o.offset(4, 1, 0));
            k.p.teleportTo(l, ziel.x, ziel.y, ziel.z, 0f, 0f);
            b.starteAngriff(l, "graben", k.p);
            h.runAfterDelay(150, log(() -> {
                check(h, unten[0], "Er muss sich eingegraben haben");
                check(h, !b.hat(UrwuchsEntity.EINGEGRABEN) && b.position().distanceTo(ziel) < 0.1 && b.isPickable(), "Er bricht beim Ziel hervor, ist bei " + b.position().subtract(ziel));
                check(h, k.p.getHealth() < VOLL, "Der Ausbruch trifft, wer im Kreis steht");
                ende(h, k);
                h.succeed();
            }));
        });
    }

    /** Koop-Angriffe: Wurzelhieb (2) und Vollbluete (5) mit Reihenfolge, Vollbluete legt eine Pollenwolke ueber die Arena. */
    @GameTest(template = "leer", batch = "urwuchs_koop", timeoutTicks = 400 + KataklysmenGameTests.WARTEN)
    public static void urwuchs_koop(GameTestHelper h) {
        kampf(h, 92, k -> koop(h, k));
    }

    private static void koop(GameTestHelper h, Kampf k) {
        UrwuchsEntity b = k.b;
        check(h, b != null, "Gong: der Urwuchs muss erscheinen");
        k.f.betritt(k.q);
        List<Aufgabe> k2 = b.starteKoop(2).stream().map(x -> x.aufgabe).toList();
        check(h, k2.equals(List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN)), "Wurzelhieb: Blocken + Debuffen, ist " + k2);
        check(h, !b.hat(UrwuchsEntity.VOLLBLUETE) && b.wolken() == 0, "Stufe 2 ohne Vollbluete");
        h.runAfterDelay(60, log(() -> {
            heilen(k.p, k.q);
            List<Aufgabe> k3 = koopFolge(b, 3);
            check(h, k3.equals(List.of(Aufgabe.BUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF)), "Wurzelnetz: Buffen + Nahkampf + Fernkampf, ist " + k3);
            h.runAfterDelay(60, log(() -> {
                heilen(k.p, k.q);
                List<Aufgabe> k5 = b.starteKoop(5).stream().map(x -> x.aufgabe).toList();
                check(h, k5.equals(List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF)),
                        "Vollbluete: alle fuenf, ist " + k5);
                check(h, b.hat(UrwuchsEntity.VOLLBLUETE) && b.wolken() == 0, "Vollbluete: Die Bluete ist offen, die Pollen kommen nach der Warnung");
                h.runAfterDelay(55, log(() -> {
                    check(h, b.wolken() == 1, "Vollbluete: Pollenwolke ueber der Arena");
                    check(h, pollen(k.p) > 0f && pollen(k.q) > 0f, "Pollenwolke der Vollbluete trifft alle, " + pollen(k.p) + " / " + pollen(k.q));
                    ende(h, k);
                    h.succeed();
                }));
            }));
        }));
    }

    /** Fehler in Callbacks mit Stacktrace ins Log schreiben (GameTest meldet nur die Meldung). */
    private static Runnable log(Runnable r) {
        return () -> {
            try {
                r.run();
            } catch (RuntimeException e) {
                if (!(e instanceof net.minecraft.gametest.framework.GameTestAssertException)) Kataklysmen.LOGGER.error("GameTest-Callback", e);
                throw e;
            }
        };
    }

    private static List<Aufgabe> koopFolge(UrwuchsEntity b, int stufe) {
        return b.starteKoop(stufe).stream().map(x -> x.aufgabe).toList();
    }
}
