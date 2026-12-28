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
import de.fantasyserver.kataklysmen.nacht.AltarEntity;
import de.fantasyserver.kataklysmen.nacht.EwigeNacht;
import de.fantasyserver.kataklysmen.nacht.LichtschlingerArena;
import de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity;
import de.fantasyserver.kataklysmen.nacht.SchattenhandEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Automatische Tests fuer M6 (Ewige Nacht, Der Lichtschlinger). Wie M1-M5: eigener Batch je Test, Mock-Spieler ticken
 * nicht selbst, Boss-Chunks werden erzwungen. Die Kampf-Tests nutzen einen kleinen ebenen Platz (r = 8). Der Client-Teil
 * (Himmel, Licht, Nebel, Schatten) ist nicht per GameTest pruefbar.
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class NachtGameTests {
    private NachtGameTests() {}

    private static final float VOLL = 200f;
    private static final int R = 8;

    private static float schlaflos(ServerPlayer p) {
        return Debuffs.get(p).get(DebuffType.SCHLAFLOS);
    }

    private static void heilen(ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            p.clearFire();
            p.removeAllEffects();
            Debuffs.set(p, DebuffType.SCHLAFLOS, 0f);
        }
    }

    private static CataclysmData nacht(MinecraftServer s) {
        CataclysmData d = reset(s);
        d.eventType = EventType.EWIGE_NACHT;
        CataclysmManager.activate(s, d);
        return d;
    }

    /** Tageszeit setzen und die Himmelshelligkeit sofort neu rechnen (sonst erst im naechsten Tick). */
    private static void zeit(ServerLevel l, long t) {
        l.setDayTime(t);
        l.updateSkyBrightness();
    }

    private static void erzwingen(ServerLevel l, BlockPos o, int r, boolean an) {
        for (int cx = (o.getX() - r) >> 4; cx <= (o.getX() + r) >> 4; cx++)
            for (int cz = (o.getZ() - r) >> 4; cz <= (o.getZ() + r) >> 4; cz++) l.setChunkForced(cx, cz, an);
    }

    /** Schlaflos: Schlafen gesperrt (Spawnpunkt trotzdem gesetzt), Heilung schwaecher, Anstieg wie das Framework. */
    @GameTest(template = "leer", batch = "nacht_schlaflos", timeoutTicks = 40)
    public static void nacht_schlaflos(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        reset(s);
        ServerPlayer p = mock(h);
        heilen(p);
        BlockPos bett = h.absolutePos(new BlockPos(2, 1, 2));
        check(h, !EwigeNacht.schlafGesperrt(p), "Ohne Event darf man schlafen");
        CanPlayerSleepEvent ohne = NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(p, bett, null));
        check(h, ohne.getProblem() == null, "Ohne Event kein Problem beim Schlafen");

        nacht(s);
        check(h, l.dimension() == Level.OVERWORLD && EwigeNacht.schlafGesperrt(p), "Ewige Nacht: Schlafen gesperrt");
        CanPlayerSleepEvent mit = NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(p, bett, null));
        check(h, mit.getProblem() == Player.BedSleepingProblem.OTHER_PROBLEM, "Ewige Nacht: Schlafen verweigert, ist " + mit.getProblem());
        check(h, bett.equals(p.getRespawnPosition()), "Der Spawnpunkt wird trotzdem gesetzt, ist " + p.getRespawnPosition());
        // Ein anderes Problem (z. B. Monster in der Naehe) bleibt stehen
        CanPlayerSleepEvent monster = NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(p, bett, Player.BedSleepingProblem.NOT_SAFE));
        check(h, monster.getProblem() == Player.BedSleepingProblem.NOT_SAFE, "Vanilla-Problem bleibt");
        CanPlayerSleepEvent tag = NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(p, bett, Player.BedSleepingProblem.NOT_POSSIBLE_NOW));
        check(h, tag.getProblem() == Player.BedSleepingProblem.OTHER_PROBLEM, "Am echten Tag: Nacht-Meldung statt \"nur nachts\"");

        // Anstieg wie bei den anderen Debuffs (Bedingung: ueberall)
        float anstieg = KataklysmenConfig.DEBUFF_ANSTIEG.get().floatValue();
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(p);
        check(h, Math.abs(schlaflos(p) - anstieg) < 0.02f, "Nach einer Minute: debuffAnstieg, ist " + schlaflos(p));

        // Traumfaenger: Anstieg x traumfaengerFaktor
        ServerPlayer q = mock(h);
        var inv = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(q).orElse(null);
        check(h, inv != null && inv.getStacksHandler("charm").isPresent(), "Curios-Slot charm fehlt am Spieler");
        inv.setEquippedCurio("charm", 0, new ItemStack(ModRegistry.TRAUMFAENGER.get()));
        Debuffs.set(q, DebuffType.SCHLAFLOS, 0f);
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(q);
        float tf = KataklysmenConfig.TRAUMFAENGER_FAKTOR.get().floatValue();
        check(h, Math.abs(schlaflos(q) - anstieg * tf) < 0.02f, "Traumfaenger: Anstieg x" + tf + ", ist " + schlaflos(q));
        heilen(q);

        // Heilung je Stufe schwaecher
        float st = KataklysmenConfig.SCHLAFLOS_HEILUNG.get().floatValue();
        Debuffs.set(p, DebuffType.SCHLAFLOS, 2f);
        float soll = 1f - 2 * st;
        check(h, Math.abs(EwigeNacht.heilFaktor(p) - soll) < 1e-5f, "Heilfaktor bei Stufe 2: " + soll + ", ist " + EwigeNacht.heilFaktor(p));
        p.setHealth(4f);
        p.heal(10f);
        check(h, Math.abs(p.getHealth() - (4f + 10f * soll)) < 0.01f, "Heilung mit Schlaflos 2: " + (4f + 10f * soll) + ", ist " + p.getHealth());
        Debuffs.set(p, DebuffType.SCHLAFLOS, 0f);
        p.setHealth(4f);
        p.heal(10f);
        check(h, Math.abs(p.getHealth() - 14f) < 0.01f, "Ohne Schlaflos volle Heilung, ist " + p.getHealth());
        heilen(p);
        reset(s);
        h.succeed();
    }

    /** Tageslicht: Schaden der Origins und der Event-Mobs nur in der echten Sonne unterdrueckt, nicht in Lava. */
    @GameTest(template = "leer", batch = "nacht_tageslicht", timeoutTicks = 60)
    public static void nacht_tageslicht(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        long zeit = l.getDayTime();
        nacht(s);
        zeit(l, 6000);
        ServerPlayer p = mock(h), q = mock(h);
        heilen(p, q);
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        p.teleportTo(l, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0f, 0f);
        q.teleportTo(l, o.getX() + 2.5, o.getY(), o.getZ() + 0.5, 0f, 0f);
        EwigeNacht.tageslichtTest = m -> m == p;
        try {
            check(h, l.isDay() && EwigeNacht.inSonne(p), "Testaufbau: Tag und freier Himmel");
            check(h, EwigeNacht.geschuetzt(p) && !EwigeNacht.geschuetzt(q), "Nur Origins mit Tageslichtschaden sind geschuetzt");
            float vor = p.getHealth();
            p.hurt(l.damageSources().inFire(), 4f);
            p.invulnerableTime = 0;
            p.hurt(l.damageSources().onFire(), 4f);
            check(h, p.getHealth() == vor, "In der Sonne: kein in_fire/on_fire-Schaden, Leben " + p.getHealth());
            p.invulnerableTime = 0;
            p.hurt(l.damageSources().generic(), 2f);
            check(h, p.getHealth() < vor, "Anderer Schaden kommt durch");
            p.igniteForSeconds(5);
            EwigeNacht.feuerLoeschen(p);
            check(h, p.getRemainingFireTicks() <= 0, "Das Feuer wird geloescht");
            q.igniteForSeconds(5);
            EwigeNacht.feuerLoeschen(q);
            check(h, q.getRemainingFireTicks() > 0, "Ohne Origin bleibt das Feuer");
            q.clearFire();
            // In Lava (Block in der Hitbox) zaehlt die Unterdrueckung nicht
            l.setBlock(o, Blocks.LAVA.defaultBlockState(), 3);
            check(h, !EwigeNacht.inSonne(p) && !EwigeNacht.geschuetzt(p), "In Lava nicht geschuetzt");
            heilen(p);
            p.hurt(l.damageSources().inFire(), 4f);
            check(h, p.getHealth() < p.getMaxHealth(), "In Lava: in_fire-Schaden kommt durch");
            l.setBlock(o, Blocks.AIR.defaultBlockState(), 3);
            // Nachts keine Sonne
            zeit(l, 18000);
            check(h, !EwigeNacht.geschuetzt(p), "Nachts gibt es nichts zu unterdruecken");
            zeit(l, 6000);

            // Event-Mobs brennen nicht in der Sonne, andere schon
            Zombie z = EntityType.ZOMBIE.create(l), y = EntityType.ZOMBIE.create(l);
            z.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 2.5, 0f, 0f);
            y.moveTo(o.getX() + 2.5, o.getY(), o.getZ() + 2.5, 0f, 0f);
            z.addTag(EwigeNacht.MOB_TAG);
            l.addFreshEntity(z);
            l.addFreshEntity(y);
            check(h, EwigeNacht.geschuetzt(z) && !EwigeNacht.geschuetzt(y), "Nur Event-Mobs sind geschuetzt");
            float zv = z.getHealth();
            z.hurt(l.damageSources().onFire(), 3f);
            check(h, z.getHealth() == zv, "Event-Mob: kein Sonnenbrand");
            y.hurt(l.damageSources().onFire(), 3f);
            check(h, y.getHealth() < y.getMaxHealth(), "Andere Mobs brennen wie gewohnt");
            z.discard();
            y.discard();

            // Ohne Event wirkt nichts
            reset(s);
            check(h, !EwigeNacht.geschuetzt(p), "Ohne Event kein Schutz");
        } finally {
            EwigeNacht.tageslichtTest = null;
            zeit(l, zeit);
        }
        heilen(p, q);
        // Unter einem Dach keine Sonne (das Himmelslicht rechnet die Licht-Engine erst im Tick neu)
        zeit(l, 6000);
        l.setBlock(o.above(4), Blocks.STONE.defaultBlockState(), 3);
        h.runAfterDelay(20, log(() -> {
            zeit(l, 6000);
            check(h, !EwigeNacht.inSonne(p), "Unter einem Dach keine Sonne");
            l.setBlock(o.above(4), Blocks.AIR.defaultBlockState(), 3);
            zeit(l, zeit);
            h.succeed();
        }));
    }

    /** Eigener Spawner: Monster der Biom-Liste im Abstand, mit Tag, hoechstens spawnerMaxNahe je Spieler. */
    @GameTest(template = "leer", batch = "nacht_spawner", timeoutTicks = 200 + KataklysmenGameTests.WARTEN)
    public static void nacht_spawner(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        nacht(s);
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        int weit = KataklysmenConfig.SPAWNER_ABSTAND_MAX.get();
        erzwingen(l, o, weit + 16, true);
        KataklysmenGameTests.sobaldTickend(h, l, o, weit + 8, () -> spawner(h, s, l, o));
    }

    private static void spawner(GameTestHelper h, MinecraftServer s, ServerLevel l, BlockPos o) {
        ServerPlayer p = mock(h);
        heilen(p);
        p.teleportTo(l, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0f, 0f);
        int max = KataklysmenConfig.SPAWNER_MAX_NAHE.get();
        double min = KataklysmenConfig.SPAWNER_ABSTAND_MIN.get(), weit = KataklysmenConfig.SPAWNER_ABSTAND_MAX.get();
        List<Mob> neu = new ArrayList<>();
        for (int i = 0; i < 300 && neu.size() < max + 2; i++) {
            Mob m = EwigeNacht.spawnen(l, p);
            if (m != null) neu.add(m);
        }
        try {
            check(h, neu.size() == max, "Event-Mobs bis spawnerMaxNahe (" + max + "), sind " + neu.size());
            check(h, EwigeNacht.naheMobs(l, p) == max, "naheMobs zaehlt die Event-Mobs, ist " + EwigeNacht.naheMobs(l, p));
            for (Mob m : neu) {
                double d = Math.hypot(m.getX() - p.getX(), m.getZ() - p.getZ());
                check(h, m.getTags().contains(EwigeNacht.MOB_TAG) && m.getType().getCategory() == net.minecraft.world.entity.MobCategory.MONSTER,
                        "Monster mit Event-Tag, ist " + m.getType());
                check(h, d >= min - 1.5 && d <= weit + 1.5, "Abstand " + min + "-" + weit + ", ist " + d);
            }
            check(h, EwigeNacht.spawnen(l, p) == null, "Ueber spawnerMaxNahe kommt nichts mehr");
        } finally {
            neu.forEach(Mob::discard);
            erzwingen(l, o, KataklysmenConfig.SPAWNER_ABSTAND_MAX.get() + 16, false);
        }
        // Ohne Event kein Spawner
        reset(s);
        heilen(p);
        h.succeed();
    }

    /** Platz: Altaere auf 0,6 r, Sockel, Spawn, Grenze fuer den Lichtfrass, Altar entzuenden mit Licht. Die fertige Arena prueft ArenaGameTests. */
    @GameTest(template = "leer", batch = "lichtschlinger_arena", timeoutTicks = 40)
    public static void lichtschlinger_arena(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        reset(l.getServer());
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        LichtschlingerArena a = LichtschlingerArena.klein(R);
        a.planen(o);
        int n = KataklysmenConfig.ALTAR_ANZAHL.get();
        check(h, a.altaere().size() == n, n + " Altaere erwartet, sind " + a.altaere().size());
        for (Vec3 v : a.altaere()) {
            double d = Math.hypot(v.x - (o.getX() + 0.5), v.z - (o.getZ() + 0.5));
            check(h, Math.abs(d - R * 0.6) < 1.0, "Altar auf 0,6 r, Abstand " + d);
        }
        bauen(l, a, o);
        for (Vec3 v : a.altaere()) check(h, l.getBlockState(BlockPos.containing(v).below()).is(Blocks.LODESTONE), "Altar-Sockel (Leitstein) unter jedem Altar");
        check(h, a.spawn(o).equals(o.offset(0, 1, -R + 4)), "Spawn am Rand");
        check(h, a.inHalle(o.offset(R, 1, 0)) && !a.inHalle(o.offset(R + 2, 1, 0)) && !a.inHalle(o.offset(0, 30, 0)), "Hallengrenze");

        // Altar: Lichtblock, erloeschen, mit Licht (Item-Tag kataklysmen:licht) neu entzuenden
        ServerPlayer p = mock(h);
        heilen(p);
        Vec3 pos = a.altaere().get(0);
        AltarEntity al = AltarEntity.erzeuge(l, pos, UUID.randomUUID());
        check(h, al != null && al.brennt(), "Altar brennt zu Beginn");
        BlockPos licht = BlockPos.containing(pos.x, pos.y + 1.6, pos.z);
        check(h, l.getBlockState(licht).is(Blocks.LIGHT), "Brennender Altar: echtes Licht darueber");
        check(h, !ModRegistry.ALTAR.get().canSerialize() && !ModRegistry.SCHATTENHAND.get().canSerialize() && !ModRegistry.LICHTSCHLINGER.get().canSerialize(),
                "Altaere, Haende und Boss werden nicht gespeichert");
        check(h, al.isInvulnerable() && !al.hurt(l.damageSources().playerAttack(p), 100f), "Altaere sind unverwundbar");
        al.loeschen();
        check(h, !al.brennt() && !l.getBlockState(licht).is(Blocks.LIGHT), "Erloschen: kein Licht");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        al.interact(p, InteractionHand.MAIN_HAND);
        check(h, !al.brennt(), "Ohne Licht in der Hand bleibt er aus");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH, 3));
        al.interact(p, InteractionHand.MAIN_HAND);
        check(h, al.brennt() && l.getBlockState(licht).is(Blocks.LIGHT), "Mit einer Fackel neu entzuendet");
        check(h, p.getMainHandItem().getCount() == 3, "Die Fackel wird nicht verbraucht");
        al.discard();
        check(h, !l.getBlockState(licht).is(Blocks.LIGHT), "Entfernter Altar nimmt sein Licht mit");
        heilen(p);
        abbauen(l, o);
        h.succeed();
    }

    private static void bauen(ServerLevel l, LichtschlingerArena a, BlockPos o) {
        erzwingen(l, o, R + 6, true);
        a.bauePlatzhalter(l, o);
    }

    private static void abbauen(ServerLevel l, BlockPos o) {
        int r = R + 4;
        erzwingen(l, o, R + 6, false);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) for (int y = 0; y <= 8; y++)
            l.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
    }

    private record Kampf(BossFight f, LichtschlingerEntity b, ServerPlayer p, ServerPlayer q, BlockPos o, LichtschlingerArena a) {}

    private static void kampf(GameTestHelper h, int slot, java.util.function.Consumer<Kampf> weiter) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        LichtschlingerArena a = LichtschlingerArena.klein(R);
        a.planen(o);
        bauen(l, a, o);
        BossFight f = new BossFight(slot, EventType.EWIGE_NACHT, o, a);
        Arena.testKampf = f;
        h.onEachTick(log(() -> f.tick(l)));
        KataklysmenGameTests.sobaldTickend(h, l, o, R + 2, () -> weiter.accept(starten(h, f, o, a)));
    }

    private static Kampf starten(GameTestHelper h, BossFight f, BlockPos o, LichtschlingerArena a) {
        ServerLevel l = h.getLevel();
        ServerPlayer p = mock(h), q = mock(h);
        for (ServerPlayer m : List.of(p, q)) {
            m.teleportTo(l, o.getX() + 2.5, o.getY() + 1, o.getZ() + 2.5, 0f, 0f);
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VOLL);
        }
        heilen(p, q);
        f.betritt(p);
        f.gong(l);
        LichtschlingerEntity b = f.bossEntity(l) instanceof LichtschlingerEntity u ? u : null;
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

    private static float treffer(LichtschlingerEntity b, ServerPlayer p, float dmg) {
        float vor = b.getHealth();
        b.invulnerableTime = 0;
        b.hurt(b.damageSources().playerAttack(p), dmg);
        return vor - b.getHealth();
    }

    /** Der Lichtschlinger: Altaere halten ihn schwach, Fressen und Entzuenden, Lichtfrass, Aufgaben, Phasen, Sieg. */
    @GameTest(template = "leer", batch = "lichtschlinger_kampf", timeoutTicks = 1800 + KataklysmenGameTests.WARTEN)
    public static void lichtschlinger_kampf(GameTestHelper h) {
        kampf(h, 95, k -> kampfLicht(h, k));
    }

    private static void kampfLicht(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        LichtschlingerEntity b = k.b;
        ServerPlayer p = k.p;
        check(h, b != null, "Gong: der Lichtschlinger muss erscheinen");
        Testhilfe.staerke(h, b, KataklysmenConfig.LICHTSCHLINGER_WERTE, 1, 0);
        Testhilfe.ohneRuestung(b);
        int n = KataklysmenConfig.ALTAR_ANZAHL.get();
        List<AltarEntity> altaere = b.altarListe(l);
        check(h, altaere.size() == n && b.brennende(l) == n, "Alle " + n + " Altaere brennen, " + b.brennende(l) + "/" + altaere.size());
        for (AltarEntity a : altaere) check(h, k.f.istBoss(a), "Altaere gehoeren zum Kampf");
        check(h, b.hunger() == 0f, "Zu Beginn nichts gefressen");

        // Brennende Altaere halten ihn schwach
        float mit = treffer(b, p, 4f);
        float hell = KataklysmenConfig.ALTAR_HELL.get().floatValue(), dunkel = KataklysmenConfig.ALTAR_DUNKEL.get().floatValue();
        for (AltarEntity a : altaere) b.altarFressen(l, a);
        check(h, b.brennende(l) == 0, "Alle Altaere gefressen");
        float licht = KataklysmenConfig.ALTAR_LICHT.get().floatValue();
        float soll = Math.min(1f, n * licht);
        check(h, Math.abs(b.hunger() - soll) < 1e-4f, "Gefressenes Licht " + soll + ", ist " + b.hunger());
        double wachstum = 1 + KataklysmenConfig.HUNGER_WACHSTUM.get() * soll;
        check(h, Math.abs(b.getAttributeValue(Attributes.SCALE) - wachstum) < 1e-4, "Er waechst mit dem Licht, scale " + b.getAttributeValue(Attributes.SCALE));
        double schaden = KataklysmenConfig.LICHTSCHLINGER_WERTE.schaden().get() * (1 + de.fantasyserver.kataklysmen.boss.Skalierung.schaerfeSchaden(0)) * (1 + KataklysmenConfig.HUNGER_STAERKE.get() * soll);
        check(h, Math.abs(b.getAttributeValue(Attributes.ATTACK_DAMAGE) - schaden) < 1e-3, "Er wird staerker, Schaden " + b.getAttributeValue(Attributes.ATTACK_DAMAGE));
        float ohne = treffer(b, p, 4f);
        check(h, ohne > 0 && Math.abs(mit / ohne - hell / dunkel) < 0.02f, "Altaere hell gegen dunkel: x" + hell / dunkel + ", ist " + (mit / ohne));

        // Neu entzuenden gibt das Licht zurueck
        AltarEntity erster = altaere.get(0);
        check(h, erster.entzuenden(p) && erster.brennt(), "Altar laesst sich neu entzuenden");
        check(h, Math.abs(b.hunger() - Math.max(0f, soll - licht)) < 1e-4f, "Entzuenden: Licht zurueck, ist " + b.hunger());
        for (AltarEntity a : altaere) a.entzuenden(p);
        b.setHunger(0f);
        check(h, b.brennende(l) == n && Math.abs(b.getAttributeValue(Attributes.SCALE) - 1.0) < 1e-6, "Alle brennen wieder, Groesse normal");

        // Lichtfrass: nur Lichtquellen der Whitelist in der Halle
        BlockPos o = k.o;
        BlockPos f1 = o.offset(2, 1, -2), f2 = o.offset(-2, 1, 2), aussen = o.offset(R + 3, 1, 0), stein = o.offset(-3, 1, -1);
        l.setBlock(aussen.below(), Blocks.STONE.defaultBlockState(), 3);
        l.setBlock(f1, Blocks.TORCH.defaultBlockState(), 3);
        l.setBlock(f2, Blocks.LANTERN.defaultBlockState(), 3);
        l.setBlock(aussen, Blocks.TORCH.defaultBlockState(), 3);
        l.setBlock(stein, Blocks.GLOWSTONE.defaultBlockState(), 3);
        int weg = b.lichtfrass(l, Vec3.atBottomCenterOf(o), R + 5, false);
        check(h, weg == 2 && l.getBlockState(f1).isAir() && l.getBlockState(f2).isAir(), "Lichtfrass: Fackel und Laterne in der Halle weg, " + weg);
        check(h, l.getBlockState(aussen).is(Blocks.TORCH), "Ausserhalb der Halle bleibt die Fackel");
        check(h, l.getBlockState(stein).is(Blocks.GLOWSTONE), "Nur die Whitelist (Fackeln, Laternen) wird gefressen");
        check(h, b.brennende(l) == n, "Ohne altaereAuch bleiben die Altaere");
        float fackel = KataklysmenConfig.FACKEL_LICHT.get().floatValue();
        check(h, Math.abs(b.hunger() - 2 * fackel) < 1e-4f, "Jede Lichtquelle: fackelLicht, ist " + b.hunger());
        l.setBlock(aussen, Blocks.AIR.defaultBlockState(), 3);
        l.setBlock(aussen.below(), Blocks.AIR.defaultBlockState(), 3);
        l.setBlock(stein, Blocks.AIR.defaultBlockState(), 3);
        b.lichtfrass(l, erster.position(), 1.0, true);
        check(h, !erster.brennt() && b.brennende(l) == n - 1, "Lichtfrass mit Altaeren: der Altar im Umkreis erlischt");
        erster.entzuenden(p);
        b.setHunger(0f);

        // Er visiert einen Altar an, kriecht hin und saugt ihn in der Warnzeit aus
        AltarEntity ziel = b.altarAnvisieren(l);
        check(h, ziel != null && ziel.getUUID().equals(b.frassZiel()), "Er visiert einen brennenden Altar an");
        int warn = KataklysmenConfig.ALTAR_FRASS_WARNUNG_TICKS.get();
        sobald(h, () -> b.hat(LichtschlingerEntity.FRISST), () -> {
            check(h, ziel.brennt() && b.position().distanceTo(ziel.position()) < 6, "Er saugt am Altar, der noch brennt, Abstand " + b.position().distanceTo(ziel.position()));
            h.runAfterDelay(warn / 2, log(() -> check(h, ziel.brennt(), "Waehrend der Warnzeit brennt der Altar noch")));
            sobald(h, () -> !ziel.brennt(), () -> {
                check(h, b.frassZiel() == null && !b.hat(LichtschlingerEntity.FRISST), "Danach ist er mit dem Altar fertig");
                check(h, Math.abs(b.hunger() - licht) < 1e-4f, "Gefressener Altar: altarLicht, ist " + b.hunger());
                ziel.entzuenden(p);
                heilen(k.p, k.q);
                stoeren(h, k);
            });
        });
    }

    /** Wer ihn beim Saugen oft genug trifft, rettet den Altar und macht ihn verwundbar. */
    private static void stoeren(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        LichtschlingerEntity b = k.b;
        sobald(h, () -> !b.angriffLaeuft() && b.aktionName().isEmpty(), () -> {
            AltarEntity ziel = b.altarAnvisieren(l);
            check(h, treffer(b, k.p, 1f) > 0 && ziel.brennt(), "Auf dem Weg zum Altar zaehlen Treffer nur als Schaden");
            sobald(h, () -> b.hat(LichtschlingerEntity.FRISST), () -> {
                int n = b.stoerTreffer(l);
                for (int i = 0; i < n; i++) {
                    check(h, ziel.getUUID().equals(b.frassZiel()) && !b.verwundbar(), "Nach " + i + " Treffern saugt er noch");
                    treffer(b, k.p, 1f);
                }
                check(h, b.frassZiel() == null && b.verwundbar() && !b.hat(LichtschlingerEntity.FRISST), "Nach " + n + " Treffern verschluckt er sich und ist verwundbar");
                h.runAfterDelay(KataklysmenConfig.ALTAR_FRASS_WARNUNG_TICKS.get() + 5, log(() -> {
                    check(h, ziel.brennt() && b.hunger() == 0f, "Der Altar brennt weiter, gefressen " + b.hunger());
                    sobald(h, () -> !b.verwundbar(), () -> {
                        heilen(k.p, k.q);
                        debuffen(h, k);
                    });
                }));
            });
        });
    }

    /** Wartet, bis die Bedingung gilt (jeden Tick geprueft), hoechstens bis zum Ende des Tests. */
    private static void sobald(GameTestHelper h, java.util.function.BooleanSupplier wann, Runnable weiter) {
        h.runAfterDelay(1, log(() -> {
            if (wann.getAsBoolean()) weiter.run();
            else sobald(h, wann, weiter);
        }));
    }

    /** Debuffen: Die Schattenhaut bricht nur durch Leuchten-Treffer (Spektralpfeil), normale Pfeile zaehlen nicht. */
    private static void debuffen(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        LichtschlingerEntity b = k.b;
        ServerPlayer p = k.p;
        AufgabeFenster panzer = b.starteEinzeln(Aufgabe.DEBUFFEN);
        h.runAfterDelay(12, log(() -> {
            check(h, b.hat(AufgabenBoss.PANZER), "Schattenhaut muss stehen (flags " + b.flags() + ")");
            Arrow pfeil = new Arrow(l, p, new ItemStack(Items.ARROW), null);
            b.invulnerableTime = 0;
            b.hurt(b.damageSources().arrow(pfeil, p), 1f);
            treffer(b, p, 1f);
            check(h, panzer.fortschritt == 0, "Normale Pfeile und Schlaege zaehlen nicht, " + panzer.fortschritt);
            for (int i = 0; i < panzer.benoetigt; i++) {
                SpectralArrow sp = new SpectralArrow(l, p, new ItemStack(Items.SPECTRAL_ARROW), null);
                b.invulnerableTime = 0;
                b.hurt(b.damageSources().arrow(sp, p), 1f);
            }
            check(h, panzer.beendet() && panzer.erfuellt(), "Leuchtpfeile brechen die Schattenhaut (" + panzer.fortschritt + "/" + panzer.benoetigt + ")");
            check(h, !b.hat(AufgabenBoss.PANZER), "Schattenhaut weg");
            heilen(k.p, k.q);
            buffen(h, k);
        }));
    }

    /** Buffen: Der Dunkelheitspuls raubt die Sicht; Nachtsicht oder Milch hilft, sonst Misserfolg mit Schlaflos. */
    private static void buffen(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        LichtschlingerEntity b = k.b;
        k.f.betritt(k.q);
        AufgabeFenster nacht = b.starteEinzeln(Aufgabe.BUFFEN);
        h.runAfterDelay(12, log(() -> {
            ServerPlayer t = (ServerPlayer) l.getPlayerByUUID(nacht.ziel);
            check(h, t != null && t.hasEffect(MobEffects.DARKNESS), "Dunkelheitspuls: Darkness auf dem Ziel");
            t.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400));
            check(h, nacht.beendet() && nacht.erfuellt(), "Nachtsicht-Trank: Erfolg");
            check(h, !t.hasEffect(MobEffects.DARKNESS), "Danach ist die Darkness weg");
            heilen(k.p, k.q);
            AufgabeFenster milch = b.starteEinzeln(Aufgabe.BUFFEN);
            h.runAfterDelay(12, log(() -> {
                ServerPlayer t2 = (ServerPlayer) l.getPlayerByUUID(milch.ziel);
                check(h, t2.hasEffect(MobEffects.DARKNESS), "Wieder Darkness");
                t2.removeEffectsCuredBy(EffectCures.MILK);
                check(h, milch.beendet() && milch.erfuellt(), "Milch entfernt die Darkness: Erfolg");
                heilen(k.p, k.q);
                AufgabeFenster nichts = b.starteEinzeln(Aufgabe.BUFFEN);
                h.runAfterDelay(Skalierung.fensterTicks(Aufgabe.BUFFEN) + 14, log(() -> {
                    ServerPlayer t3 = (ServerPlayer) l.getPlayerByUUID(nichts.ziel);
                    check(h, nichts.beendet() && !nichts.erfuellt(), "Ohne Hilfe: Misserfolg");
                    check(h, t3.getHealth() < VOLL && schlaflos(t3) >= 0.99f, "Misserfolg: Schaden und Schlaflos, " + t3.getHealth() + " / " + schlaflos(t3));
                    check(h, !t3.hasEffect(MobEffects.DARKNESS), "Nach dem Fenster keine Darkness mehr");
                    heilen(k.p, k.q);
                    fernNah(h, k);
                }));
            }));
        }));
    }

    /** Fernkampf auf den freien Kern; Nahkampf nur an den Schattenhaenden (Pfeile und Treffer am Boss zaehlen nicht). */
    private static void fernNah(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        LichtschlingerEntity b = k.b;
        ServerPlayer p = k.p, q = k.q;
        AufgabeFenster fern = b.starteEinzeln(Aufgabe.FERNKAMPF);
        h.runAfterDelay(12, log(() -> {
            check(h, b.hat(AufgabenBoss.LEUCHTET), "Der Kern muss frei liegen");
            Vec3 alt = b.position();
            b.teleportTo(p.getX(), p.getY() + KataklysmenConfig.FERNKAMPF_MIN_ABSTAND.get() + 4, p.getZ());
            for (int i = 0; i < fern.benoetigt; i++) treffer(b, p, 1f);
            check(h, fern.beendet() && fern.erfuellt(), "Treffer aus der Ferne auf den Kern");
            b.teleportTo(alt.x, alt.y, alt.z);
            AufgabeFenster nah = b.starteEinzeln(Aufgabe.NAHKAMPF);
            h.runAfterDelay(24, log(() -> {
                List<UUID> hs = b.haende(nah);
                check(h, !hs.isEmpty(), "Schattenhaende greifen zu");
                SchattenhandEntity hand = (SchattenhandEntity) l.getEntity(hs.get(0));
                check(h, hand != null && k.f.istBoss(hand), "Hand gehoert zum Kampf");
                ServerPlayer gepackt = (ServerPlayer) l.getPlayerByUUID(hand.ziel());
                check(h, gepackt != null && gepackt.hasEffect(ModRegistry.FESTGEHALTEN), "Die Hand haelt ihr Ziel fest");
                // Schlaege auf den Boss zaehlen nicht
                p.teleportTo(l, b.getX() + 1.5, b.getY(), b.getZ(), 0f, 0f);
                treffer(b, p, 1f);
                check(h, nah.fortschritt == 0, "Treffer am Boss zaehlen nicht fuer Nahkampf");
                // Pfeile prallen an den Haenden ab
                p.teleportTo(l, hand.getX() + 0.8, hand.getY(), hand.getZ(), 0f, 0f);
                Arrow pfeil = new Arrow(l, p, new ItemStack(Items.ARROW), null);
                float hv = hand.getHealth();
                check(h, !hand.hurt(l.damageSources().arrow(pfeil, p), 5f) && hand.getHealth() == hv, "Haende lassen sich nur im Nahkampf zerschlagen");
                for (int i = 0; i < nah.benoetigt; i++) {
                    List<UUID> jetzt = b.haende(nah);
                    if (jetzt.isEmpty() || !(l.getEntity(jetzt.get(0)) instanceof SchattenhandEntity hh)) break;
                    p.teleportTo(l, hh.getX() + 0.8, hh.getY(), hh.getZ(), 0f, 0f);
                    hh.invulnerableTime = 0;
                    hh.hurt(l.damageSources().playerAttack(p), 0.5f);
                }
                check(h, nah.beendet() && nah.erfuellt(), "Nahkampf an den Haenden (" + nah.fortschritt + "/" + nah.benoetigt + ")");
                check(h, b.haende(nah).isEmpty() && !gepackt.hasEffect(ModRegistry.FESTGEHALTEN), "Danach sind die Haende weg, das Ziel frei");
                for (ServerPlayer m : List.of(p, q)) m.teleportTo(l, k.o.getX() + 2.5, k.o.getY() + 1, k.o.getZ() + 2.5, 0f, 0f);
                heilen(p, q);
                AufgabeFenster maul = b.starteEinzeln(Aufgabe.BLOCKEN);
                h.runAfterDelay(12, log(() -> check(h, b.hat(LichtschlingerEntity.MAUL), "Zunge: Das Maul ist offen")));
                h.runAfterDelay(Skalierung.fensterTicks(Aufgabe.BLOCKEN) + 14, log(() -> {
                    check(h, maul.beendet() && !maul.erfuellt(), "Ungeblocktes Verschlingen ist ein Misserfolg");
                    ServerPlayer opfer = (ServerPlayer) l.getPlayerByUUID(maul.ziel);
                    ServerPlayer andere = opfer == p ? q : p;
                    check(h, opfer.getHealth() < VOLL, "Verschlingen trifft");
                    check(h, andere.getHealth() < VOLL, "Misserfolg: Splash-Schaden fuer Umstehende, Leben " + andere.getHealth());
                    heilen(p, q);
                    phase2(h, k);
                }));
            }));
        }));
    }

    private static void phase2(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        LichtschlingerEntity b = k.b;
        BlockPos o = k.o;
        b.setHunger(0f);
        BlockPos f1 = o.offset(3, 1, 3), f2 = o.offset(-3, 1, -3);
        l.setBlock(f1, Blocks.TORCH.defaultBlockState(), 3);
        l.setBlock(f2, Blocks.SOUL_LANTERN.defaultBlockState(), 3);
        int n = KataklysmenConfig.ALTAR_ANZAHL.get();
        b.setHealth(b.getMaxHealth() * 0.5f);
        h.runAfterDelay(3, log(() -> {
            check(h, b.phase() == 2, "Unter phase2Ab: Phase 2, ist " + b.phase());
            check(h, l.getBlockState(f1).isAir() && l.getBlockState(f2).isAir(), "Phase 2: Die Fackeln gehen aus");
            check(h, b.brennende(l) == n, "Phase 2: Altaere brennen weiter");
            check(h, Math.abs(b.hunger() - 2 * KataklysmenConfig.FACKEL_LICHT.get().floatValue()) < 1e-4f, "Gefressenes Licht aus den Fackeln, " + b.hunger());
            phase3(h, k);
        }));
    }

    private static void phase3(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        LichtschlingerEntity b = k.b;
        ServerPlayer p = k.p;
        b.setHealth(b.getMaxHealth() * 0.2f);
        h.runAfterDelay(3, log(() -> {
            check(h, b.phase() == 3, "Unter phase3Ab: Phase 3, ist " + b.phase());
            check(h, b.brennende(l) == 0, "Phase 3: Alle Altaere erloschen");
            // Kern als Schwachpunkt: Geschoss auf Kernhoehe gegen Geschoss an den Fuessen
            float d1 = geschoss(l, b, p, 0.55), d2 = geschoss(l, b, p, 0.1);
            float faktor = KataklysmenConfig.KERN_FAKTOR.get().floatValue();
            check(h, d2 > 0 && Math.abs(d1 - d2 * faktor) < 0.05f, "Kern: x" + faktor + " (" + d1 + " gegen " + d2 + ")");
            b.kill();
            check(h, k.f.istBesiegt(), "Tod des Bosses = Sieg");
            ende(h, k);
            h.succeed();
        }));
    }

    private static float geschoss(ServerLevel l, LichtschlingerEntity b, ServerPlayer p, double hoehe) {
        Snowball sb = new Snowball(EntityType.SNOWBALL, l);
        sb.setOwner(p);
        sb.setPos(b.getX(), b.getY() + b.getBbHeight() * hoehe, b.getZ());
        float vor = b.getHealth();
        b.invulnerableTime = 0;
        b.hurt(b.damageSources().thrown(sb, p), 4f);
        return vor - b.getHealth();
    }

    /** Koop-Angriffe: Reihenfolgen 2-5, Lichtraub frisst einen Altar, Finsternis alle, Der grosse Hunger alles Licht. */
    @GameTest(template = "leer", batch = "lichtschlinger_koop", timeoutTicks = 500 + KataklysmenGameTests.WARTEN)
    public static void lichtschlinger_koop(GameTestHelper h) {
        kampf(h, 94, k -> koop(h, k));
    }

    private static void koop(GameTestHelper h, Kampf k) {
        ServerLevel l = h.getLevel();
        LichtschlingerEntity b = k.b;
        check(h, b != null, "Gong: der Lichtschlinger muss erscheinen");
        k.f.betritt(k.q);
        int n = KataklysmenConfig.ALTAR_ANZAHL.get();
        List<Aufgabe> k2 = folge(b, 2);
        check(h, k2.equals(List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN)), "Verschlingen: Blocken + Buffen, ist " + k2);
        check(h, b.brennende(l) == n, "Stufe 2 frisst keinen Altar");
        h.runAfterDelay(60, log(() -> {
            heilen(k.p, k.q);
            List<Aufgabe> k3 = folge(b, 3);
            check(h, k3.equals(List.of(Aufgabe.BUFFEN, Aufgabe.DEBUFFEN, Aufgabe.FERNKAMPF)), "Lichtraub: Buffen + Debuffen + Fernkampf, ist " + k3);
            check(h, b.brennende(l) == n - 1, "Lichtraub: ein Altar erlischt, brennen " + b.brennende(l));
            h.runAfterDelay(60, log(() -> {
                heilen(k.p, k.q);
                List<Aufgabe> k4 = folge(b, 4);
                check(h, k4.equals(List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF)), "Finsternis: Blocken + Buffen + Fernkampf + Nahkampf, ist " + k4);
                check(h, b.brennende(l) == 0, "Finsternis: alle Altaere erloschen");
                h.runAfterDelay(80, log(() -> {
                    heilen(k.p, k.q);
                    for (AltarEntity a : b.altarListe(l)) a.entzuenden(k.p);
                    b.setHunger(0f);
                    BlockPos fackel = k.o.offset(2, 1, -3);
                    l.setBlock(fackel, Blocks.TORCH.defaultBlockState(), 3);
                    List<Aufgabe> k5 = folge(b, 5);
                    check(h, k5.equals(List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF)), "Der grosse Hunger: alle fuenf, ist " + k5);
                    check(h, b.brennende(l) == 0 && l.getBlockState(fackel).isAir(), "Der grosse Hunger frisst alles Licht der Arena");
                    check(h, b.hat(LichtschlingerEntity.GIER) && b.hunger() >= 0.999f, "Der Kern leuchtet am hellsten, gefressen " + b.hunger());
                    ende(h, k);
                    h.succeed();
                }));
            }));
        }));
    }

    private static List<Aufgabe> folge(LichtschlingerEntity b, int stufe) {
        return b.starteKoop(stufe).stream().map(x -> x.aufgabe).toList();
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
}
