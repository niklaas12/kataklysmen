package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.net.AufgabeAnzeige;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.winter.EwigerWinter;
import de.fantasyserver.kataklysmen.winter.Unterkuehlung;
import de.fantasyserver.kataklysmen.winter.WinterherzArena;
import de.fantasyserver.kataklysmen.winter.WinterherzEntity;
import de.fantasyserver.kataklysmen.winter.WinterherzTeil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Automatische Tests fuer M3 (Ewiger Winter, Das Winterherz). Wie M1/M2: eigener Batch je Test, Mock-Spieler ticken
 * nicht selbst (Debuff-Sekunden werden von Hand ausgeloest).
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class WinterGameTests {
    private WinterGameTests() {}

    private static float kaelte(ServerPlayer p) {
        return Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG);
    }

    private static void heilen(ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            Debuffs.set(p, DebuffType.UNTERKUEHLUNG, 0f);
        }
    }

    private static void minute(ServerPlayer p) {
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(p);
    }

    /** Feuer-Schaden mit Spieler als Verursacher (wie ein Feuerzauber oder brennender Pfeil). */
    private static DamageSource feuer(ServerLevel l, ServerPlayer p) {
        return new DamageSource(l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.IN_FIRE), p);
    }

    private static CataclysmData winter(MinecraftServer s) {
        CataclysmData d = reset(s);
        d.eventType = EventType.EWIGER_WINTER;
        CataclysmManager.activate(s, d);
        return d;
    }

    /** Unterkuehlung: Anstieg, Waermestein, Waermequelle (brennend / geloescht), Feuerzauber-Waerme, warme Mahlzeit. */
    @GameTest(template = "leer", batch = "winter_gegenmittel", timeoutTicks = 60)
    public static void winter_gegenmittel(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        winter(s);
        ServerPlayer p = mock(h), q = mock(h);
        heilen(p, q);
        float anstieg = KataklysmenConfig.DEBUFF_ANSTIEG.get().floatValue();
        check(h, !Unterkuehlung.warm(p), "Ohne Waermequelle ist dem Spieler nicht warm");
        check(h, Math.abs(Unterkuehlung.anstiegFaktor(p) - 1.0) < 1e-6, "Ohne Fell und Stein: Faktor 1, ist " + Unterkuehlung.anstiegFaktor(p));
        minute(p);
        check(h, Math.abs(kaelte(p) - anstieg) < 0.02f, "Nach einer Minute: debuffAnstieg, ist " + kaelte(p));

        var inv = CuriosApi.getCuriosInventory(q).orElse(null);
        check(h, inv != null && inv.getStacksHandler("charm").isPresent(), "Curios-Slot charm fehlt am Spieler");
        inv.setEquippedCurio("charm", 0, new ItemStack(ModRegistry.WAERMESTEIN.get()));
        double stein = KataklysmenConfig.WAERMESTEIN_FAKTOR.get();
        check(h, Math.abs(Unterkuehlung.anstiegFaktor(q) - stein) < 1e-6, "Waermestein: Faktor " + stein + ", ist " + Unterkuehlung.anstiegFaktor(q));
        minute(q);
        check(h, Math.abs(kaelte(q) - anstieg * stein) < 0.02f, "Waermestein senkt den Anstieg, ist " + kaelte(q));

        // Ohne Slot: Nebenhand und Schnellleiste zaehlen, der Rucksack nicht. Eigener Spieler, weil Curios seine Antwort
        // einen Tick lang behaelt
        ServerPlayer r = mock(h);
        heilen(r);
        check(h, Math.abs(Unterkuehlung.anstiegFaktor(r) - 1.0) < 1e-6, "Ohne Waermestein: Faktor 1");
        r.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModRegistry.WAERMESTEIN.get()));
        check(h, Math.abs(Unterkuehlung.anstiegFaktor(r) - stein) < 1e-6, "Waermestein wirkt in der Nebenhand");
        r.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        r.getInventory().setItem(8, new ItemStack(ModRegistry.WAERMESTEIN.get()));
        check(h, Math.abs(Unterkuehlung.anstiegFaktor(r) - stein) < 1e-6, "Waermestein wirkt in der Schnellleiste");
        r.getInventory().setItem(8, ItemStack.EMPTY);
        r.getInventory().setItem(9, new ItemStack(ModRegistry.WAERMESTEIN.get()));
        check(h, Math.abs(Unterkuehlung.anstiegFaktor(r) - 1.0) < 1e-6, "Im Rucksack wirkt der Waermestein nicht");
        r.getInventory().setItem(9, ItemStack.EMPTY);

        // Warme Kleidung: Leder ist die leichte Stufe (0,1 je Teil)
        r.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        r.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        check(h, Math.abs(Unterkuehlung.fellAnteil(r) - 0.2f) < 1e-6, "Zwei Lederteile: 0,2, ist " + Unterkuehlung.fellAnteil(r));

        // Kalter Biss: sofort ein Stueck, gemindert durch die Kleidung, der naechste zaehlt erst nach einer Pause
        Debuffs.set(r, DebuffType.UNTERKUEHLUNG, 1f);
        Unterkuehlung.gebissen(r);
        float biss = 1f + (float) (KataklysmenConfig.FROSTBISS_ANSTIEG.get() * Unterkuehlung.anstiegFaktor(r));
        check(h, Math.abs(kaelte(r) - biss) < 0.01f, "Kalter Biss: " + biss + ", ist " + kaelte(r));
        Unterkuehlung.gebissen(r);
        check(h, Math.abs(kaelte(r) - biss) < 0.01f, "Der naechste Biss zaehlt erst nach einer Pause, ist " + kaelte(r));

        // Suppen aus Vanilla sind warme Mahlzeiten
        check(h, new ItemStack(Items.RABBIT_STEW).is(Unterkuehlung.WARME_MAHLZEIT) && !new ItemStack(Items.BREAD).is(Unterkuehlung.WARME_MAHLZEIT), "Kaninchenragout waermt, Brot nicht");

        // Brennendes Lagerfeuer im Umkreis: warm, Abbau; geloescht: kalt
        BlockPos feuer = p.blockPosition().offset(2, 0, 0);
        l.setBlock(feuer, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
        check(h, Unterkuehlung.warm(p), "Brennendes Lagerfeuer waermt");
        float vor = kaelte(p);
        minute(p);
        check(h, kaelte(p) < vor - 0.1f, "Am Feuer baut die Unterkuehlung ab, ist " + kaelte(p));
        WinterherzArena.loeschen(l, feuer);
        check(h, !Unterkuehlung.warm(p), "Geloeschtes Lagerfeuer waermt nicht");
        l.setBlock(feuer, Blocks.AIR.defaultBlockState(), 3);

        // Feuer-Zauber: kurz warm
        Unterkuehlung.waermen(p, KataklysmenConfig.FEUERZAUBER_WAERME_SEK.get());
        check(h, Unterkuehlung.warm(p), "Nach einem Feuer-Zauber ist dem Spieler kurz warm");

        // Warme Mahlzeit
        Debuffs.set(q, DebuffType.UNTERKUEHLUNG, 2.5f);
        Unterkuehlung.mahlzeit(q);
        float soll = 2.5f - KataklysmenConfig.WARME_MAHLZEIT_ABBAU.get().floatValue();
        check(h, Math.abs(kaelte(q) - soll) < 0.01f, "Warme Mahlzeit senkt die Unterkuehlung auf " + soll + ", ist " + kaelte(q));
        heilen(p, q);
        reset(s);
        h.succeed();
    }

    /** Wirkung je Stufe: Verlangsamung, Hunger, Sprintsperre; zurueck bei Stufe 0. */
    @GameTest(template = "leer", batch = "winter_stufen", timeoutTicks = 40)
    public static void winter_stufen(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        winter(s);
        ServerPlayer p = mock(h);
        heilen(p);
        var tempo = p.getAttribute(Attributes.MOVEMENT_SPEED);
        var id = Kataklysmen.id("unterkuehlung_tempo");
        Debuffs.set(p, DebuffType.UNTERKUEHLUNG, 1.2f);
        Unterkuehlung.anwenden(p);
        check(h, tempo.getModifier(id) == null, "Stufe 1: noch keine Verlangsamung");
        Debuffs.set(p, DebuffType.UNTERKUEHLUNG, 3.2f);
        float hunger = p.getFoodData().getExhaustionLevel();
        Unterkuehlung.anwenden(p);
        AttributeModifier m = tempo.getModifier(id);
        double soll = -KataklysmenConfig.UNTERKUEHLUNG_LANGSAM.get() * 2;
        check(h, m != null && Math.abs(m.amount() - soll) < 1e-6, "Stufe 3: Verlangsamung " + soll + ", ist " + (m == null ? "-" : m.amount()));
        check(h, p.getFoodData().getExhaustionLevel() > hunger, "Stufe 3: mehr Hunger");
        check(h, Unterkuehlung.sprintGesperrt(3) && !Unterkuehlung.sprintGesperrt(2), "Sprintsperre ab sprintGesperrtAb");
        p.setSprinting(true);
        EwigerWinter.onPlayerTick(new PlayerTickEvent.Pre(p));
        check(h, !p.isSprinting(), "Stufe 3: Sprinten wird beendet");
        Debuffs.set(p, DebuffType.UNTERKUEHLUNG, 0f);
        Unterkuehlung.anwenden(p);
        check(h, tempo.getModifier(id) == null, "Stufe 0: Verlangsamung weg");
        heilen(p);
        reset(s);
        h.succeed();
    }

    /** Eingefroren: keine Bewegung, kein Sprung. */
    @GameTest(template = "leer", batch = "winter_eingefroren", timeoutTicks = 40)
    public static void winter_eingefroren(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerPlayer p = mock(h);
        heilen(p);
        p.addEffect(new MobEffectInstance(ModRegistry.EINGEFROREN, 100));
        check(h, p.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1e-6, "Eingefroren: Tempo 0, ist " + p.getAttributeValue(Attributes.MOVEMENT_SPEED));
        check(h, p.getAttributeValue(Attributes.JUMP_STRENGTH) < 1e-6, "Eingefroren: Sprungkraft 0");
        p.removeEffect(ModRegistry.EINGEFROREN);
        check(h, p.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05, "Nach dem Effekt: Tempo zurueck");
        h.succeed();
    }

    /** Feldfruechte im Ewigen Winter: ausserhalb von Kolonien kein Wachstum, im Kolonie-Gebiet mit koloniewachstumWinter. */
    @GameTest(template = "leer", batch = "winter_feld", timeoutTicks = 40)
    public static void winter_feld(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        RandomSource r = RandomSource.create(42);
        check(h, EwigerWinter.wachstum(false, r) == net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre.Result.DO_NOT_GROW,
                "Ausserhalb einer Kolonie waechst nichts");
        int ja = 0, n = 4000;
        for (int i = 0; i < n; i++)
            if (EwigerWinter.wachstum(true, r) == net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre.Result.DEFAULT) ja++;
        double soll = KataklysmenConfig.KOLONIEWACHSTUM_WINTER.get();
        check(h, Math.abs(ja / (double) n - soll) < 0.05, "Kolonie: Anteil " + soll + " erwartet, ist " + ja / (double) n);
        // Ende-zu-Ende: das Ereignis (nach Ecliptic) verbietet das Wachstum ausserhalb einer Kolonie
        BlockPos feld = h.absolutePos(new BlockPos(3, 1, 3));
        l.setBlock(feld.below(), Blocks.FARMLAND.defaultBlockState(), 3);
        BlockState weizen = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 0);
        l.setBlock(feld, weizen, 3);
        winter(s);
        check(h, !CommonHooks.canCropGrow(l, feld, weizen, true), "Ewiger Winter: CropGrowEvent muss das Wachstum verbieten");
        reset(s);
        h.succeed();
    }

    /** Der Plan des Doms: Becken und Saeulen auf mehreren Ebenen, Loeschen und Entzuenden trifft nur das eine Becken. */
    @GameTest(template = "leer", batch = "winterherz_arena", timeoutTicks = 40)
    public static void winterherz_arena(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        WinterherzArena dom = new WinterherzArena();
        dom.planen(o);
        check(h, dom.becken().size() == 10 && dom.saeulen().size() == 4, "10 Becken und 4 Saeulen erwartet");
        check(h, dom.becken().stream().map(BlockPos::getY).distinct().count() >= 4 && dom.saeulen().stream().map(v -> v.y).distinct().count() >= 3, "Becken und Saeulen verteilen sich auf die Ebenen");
        WinterherzArena a = testArena(h, o);
        BlockPos b0 = a.becken().get(0), b1 = a.becken().get(1);
        check(h, WinterherzArena.brennt(l, b0) && WinterherzArena.brennt(l, b1), "Die Becken brennen zu Beginn");
        WinterherzArena.loeschen(l, b0);
        check(h, !WinterherzArena.brennt(l, b0) && WinterherzArena.brennt(l, b1), "Loeschen trifft nur das eine Becken");
        WinterherzArena.entzuenden(l, b0);
        check(h, WinterherzArena.brennt(l, b0), "Becken laesst sich wieder entzuenden");
        abbauen(l, o);
        h.succeed();
    }

    private static final int R = 8;

    /** Kampf-Aufbau im Test: kleine Halle, Saeulen und Becken nah am Ursprung (Chunks der Testwelt). */
    private static WinterherzArena testArena(GameTestHelper h, BlockPos o) {
        WinterherzArena a = WinterherzArena.klein(R);
        a.bauePlatzhalter(h.getLevel(), o);
        return a;
    }

    private static void abbauen(ServerLevel l, BlockPos o) {
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-R, 0, -R), o.offset(R, 3, R))) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
    }

    private static List<WinterherzTeil> teile(ServerLevel l, List<UUID> ids) {
        List<WinterherzTeil> r = new ArrayList<>();
        for (UUID id : ids) if (l.getEntity(id) instanceof WinterherzTeil t) r.add(t);
        return r;
    }

    /** Das Winterherz: Huelle und Saeulen, Frostzone, die vier Einzel-Auspraegungen, Becken, Splitter, Sieg. */
    @GameTest(template = "leer", batch = "winterherz_kampf", timeoutTicks = 800)
    public static void winterherz_kampf(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        WinterherzArena a = testArena(h, o);
        BossFight f = new BossFight(97, EventType.EWIGER_WINTER, o, a);
        Arena.testKampf = f;
        h.onEachTick(() -> f.tick(l));
        ServerPlayer p = mock(h), q = mock(h);
        Testhilfe.zaeh(p, q);
        f.betritt(p);
        f.gong(l);
        check(h, f.bossEntity(l) instanceof WinterherzEntity, "Gong: das Winterherz muss erscheinen");
        WinterherzEntity b = (WinterherzEntity) f.bossEntity(l);
        b.angriffeAus = true;
        b.ortsfest = true;
        b.abschnitteAus = true;
        check(h, b.saeulenUebrig() == 4 && teile(l, b.saeulen()).size() == 4, "4 Frostsaeulen erwartet, sind " + b.saeulenUebrig());
        check(h, teile(l, b.adern()).size() == 3 && teile(l, b.adern()).stream().noneMatch(WinterherzTeil::isPickable), "3 Adern erwartet, vor der Aufgabe nicht zu treffen");
        Testhilfe.staerke(h, b, KataklysmenConfig.WINTERHERZ_WERTE, 1, 0);
        check(h, b.herzschlagTicks() == KataklysmenConfig.HERZSCHLAG_MIN_TICKS.get(), "Volles Leben: schnellster Herzschlag");
        f.betritt(q);
        Testhilfe.staerke(h, b, KataklysmenConfig.WINTERHERZ_WERTE, 2, 0);
        Testhilfe.ohneRuestung(b);

        // Eishuelle: Phase 1 nimmt nur einen Teil des Schadens, jede geschmolzene Saeule oeffnet sie
        float huelle = KataklysmenConfig.HUELLE_SCHADEN_FAKTOR.get().floatValue();
        float vor = b.getHealth();
        b.invulnerableTime = 0;
        b.hurt(b.damageSources().playerAttack(p), 8f);
        float soll = (float) (8f * huelle / b.lebenFaktor());
        check(h, Math.abs(vor - b.getHealth() - soll) < 0.05f, "Huelle senkt den Schaden auf " + soll + ", war " + (vor - b.getHealth()));
        WinterherzTeil s0 = teile(l, b.saeulen()).get(0);
        s0.hurt(s0.damageSources().playerAttack(p), 100f);
        check(h, s0.isAlive() && s0.getHealth() == s0.getMaxHealth(), "Saeule nimmt nur Feuer-Schaden");
        s0.hurt(feuer(l, p), 100f);
        check(h, !s0.isAlive() && b.geschmolzen() == 1 && b.saeulenUebrig() == 3, "Feuer schmilzt die Saeule, geschmolzen " + b.geschmolzen());
        vor = b.getHealth();
        b.invulnerableTime = 0;
        b.hurt(b.damageSources().playerAttack(p), 8f);
        soll = (float) (8f * (huelle + (1 - huelle) / 4f) / b.lebenFaktor());
        check(h, Math.abs(vor - b.getHealth() - soll) < 0.05f, "Eine Saeule weg: Huelle " + soll + ", war " + (vor - b.getHealth()));

        // Frostzone um eine Saeule
        WinterherzTeil s1 = teile(l, b.saeulen()).get(0);
        p.teleportTo(l, s1.getX() + 1.5, s1.getY(), s1.getZ(), 0f, 0f);
        h.runAfterDelay(22, () -> {
            check(h, kaelte(p) > 0f && kaelte(q) == 0f, "Frostzone kuehlt nur in der Naehe der Saeule, " + kaelte(p) + " / " + kaelte(q));
            p.teleportTo(l, o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, 0f, 0f);
            heilen(p, q);

            // Debuffen: Eishuelle schmilzt nur durch Feuer-Treffer
            AufgabeFenster panzer = b.starteEinzeln(Aufgabe.DEBUFFEN);
            h.runAfterDelay(12, () -> {
                check(h, b.hat(AufgabenBoss.PANZER), "Eis-Panzer muss stehen");
                b.invulnerableTime = 0;
                b.hurt(b.damageSources().playerAttack(p), 1f);
                check(h, panzer.fortschritt == 0, "Normale Treffer zaehlen nicht fuer den Eis-Panzer");
                for (int i = 0; i < panzer.benoetigt; i++) {
                    b.invulnerableTime = 0;
                    b.hurt(feuer(l, p), 1f);
                }
                check(h, panzer.beendet() && panzer.erfuellt(), "Feuer bricht den Eis-Panzer (" + panzer.fortschritt + "/" + panzer.benoetigt + ")");
            });
            h.runAfterDelay(14, () -> {
                check(h, !b.hat(AufgabenBoss.PANZER) && b.verwundbar(), "Nach dem Panzer: verwundbar");
                heilen(p, q);

                // Buffen: Ziel eingefroren, Entfernen (Milch, Cleanse) rettet
                AufgabeFenster buff = b.starteEinzeln(Aufgabe.BUFFEN);
                h.runAfterDelay(12, () -> {
                    ServerPlayer t = (ServerPlayer) l.getPlayerByUUID(buff.ziel);
                    check(h, t != null && t.hasEffect(ModRegistry.EINGEFROREN) && t.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1e-6,
                            "Buffen: Ziel ist eingefroren");
                    t.removeEffect(ModRegistry.EINGEFROREN);
                    check(h, buff.beendet() && buff.erfuellt(), "Entfernen des Effekts erfuellt Buffen");

                    // Fernkampf: Kern leuchtet, Treffer aus der Ferne
                    AufgabeFenster fern = b.starteEinzeln(Aufgabe.FERNKAMPF);
                    h.runAfterDelay(12, () -> {
                        check(h, b.hat(AufgabenBoss.LEUCHTET), "Kern muss leuchten");
                        Vec3 alt = b.position();
                        b.teleportTo(p.getX(), p.getY() + KataklysmenConfig.FERNKAMPF_MIN_ABSTAND.get() + 4, p.getZ());
                        for (int i = 0; i < fern.benoetigt; i++) {
                            b.invulnerableTime = 0;
                            b.hurt(b.damageSources().playerAttack(p), 1f);
                        }
                        check(h, fern.beendet() && fern.erfuellt(), "Treffer aus der Ferne erfuellen den Kern");
                        b.teleportTo(alt.x, alt.y, alt.z);

                        // Nahkampf: Adern sinken leuchtend zu Boden, Treffer an den Adern zaehlen
                        AufgabeFenster nah = b.starteEinzeln(Aufgabe.NAHKAMPF);
                        h.runAfterDelay(30, () -> {
                            List<WinterherzTeil> adern = teile(l, b.adern());
                            check(h, !adern.isEmpty() && adern.stream().allMatch(x -> x.leuchtet() && x.isPickable() && Math.abs(x.getY() - o.getY() - 1) < 0.1), "Adern muessen leuchtend im Boden stecken");
                            var an = anzeige(b);
                            check(h, an.aufgabe() == Aufgabe.NAHKAMPF && an.ziel() == -1 && an.rest() > 0 && an.stand() == AufgabeAnzeige.Stand.LAEUFT, "Nahkampf muss am Bildschirm stehen: " + an);
                            check(h, an.orte().equals(adern.stream().map(net.minecraft.world.entity.Entity::getId).toList()), "Die Anzeige nennt die Adern: " + an);
                            for (int i = 0; i < nah.benoetigt; i++) {
                                WinterherzTeil ad = adern.get(i % adern.size());
                                p.teleportTo(l, ad.getX() + 0.8, ad.getY(), ad.getZ(), 0f, 0f);
                                ad.invulnerableTime = 0;
                                ad.hurt(ad.damageSources().playerAttack(p), 3f);
                            }
                            check(h, nah.beendet() && nah.erfuellt(), "Nahkampf an den Adern (" + nah.fortschritt + "/" + nah.benoetigt + ")");
                            check(h, adern.stream().allMatch(x -> x.isAlive() && x.getHealth() == x.getMaxHealth()), "Adern nehmen keinen Schaden");
                            h.runAfterDelay(2, () -> check(h, b.anzeigeProtokoll.stream().anyMatch(x -> x.nr() == an.nr() && x.stand() == AufgabeAnzeige.Stand.GESCHAFFT), "Die Anzeige meldet den Erfolg"));
                            p.teleportTo(l, o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, 0f, 0f);
                            heilen(p, q);
                            blocken(h, l, f, b, p, q, o, a);
                        });
                    });
                });
            });
        });
    }

    private static AufgabeAnzeige anzeige(WinterherzEntity b) {
        return b.anzeigeProtokoll.get(b.anzeigeProtokoll.size() - 1);
    }

    /** Fortsetzung: Frostlanze, Phase 2 mit Becken, Phase 3 mit Splittern, Sieg. */
    private static void blocken(GameTestHelper h, ServerLevel l, BossFight f, WinterherzEntity b, ServerPlayer p, ServerPlayer q, BlockPos o, WinterherzArena a) {
        AufgabeFenster lanze = b.starteEinzeln(Aufgabe.BLOCKEN);
        int dauer = Skalierung.fensterTicks(Aufgabe.BLOCKEN) + 14;
        h.runAfterDelay(dauer, () -> {
            check(h, lanze.beendet() && !lanze.erfuellt(), "Ungeblockte Frostlanze ist ein Misserfolg");
            ServerPlayer ziel = l.getPlayerByUUID(lanze.ziel) instanceof ServerPlayer sp ? sp : null;
            ServerPlayer andere = ziel == p ? q : p;
            check(h, ziel != null && ziel.getHealth() < ziel.getMaxHealth() && kaelte(ziel) >= 0.99f,
                    "Frostlanze trifft und kuehlt: " + (ziel == null ? "-" : ziel.getHealth() + " / " + kaelte(ziel)));
            check(h, andere.getHealth() < andere.getMaxHealth(), "Misserfolg: Splash-Schaden fuer Umstehende");
            heilen(p, q);

            // Phase 2: Saeulen zerspringen, Becken erloeschen reihum, nahe einem brennenden Becken warm
            b.setHealth(b.getMaxHealth() * 0.5f);
            BlockPos b0 = a.becken().get(0), b1 = a.becken().get(1);
            p.teleportTo(l, b1.getX() + 1.5, b1.getY(), b1.getZ() + 0.5, 0f, 0f);
            q.teleportTo(l, o.getX() + 6.5, o.getY() + 1, o.getZ() + 0.5, 0f, 0f);
            Debuffs.set(p, DebuffType.UNTERKUEHLUNG, 2f);
            h.runAfterDelay(3, () -> {
                check(h, b.phase() == 2, "Unter phase2Ab: Phase 2, ist " + b.phase());
                check(h, b.saeulenUebrig() == 0, "Phase 2: die Saeulen zerspringen");
            });
            // Die Becken erloeschen erst, wenn der Phasenwechsel vorbei ist
            h.runAfterDelay(KataklysmenConfig.PHASEN_PAUSE_SEKUNDEN.get() * 20 + 25, () -> {
                check(h, !WinterherzArena.brennt(l, b0) && WinterherzArena.brennt(l, b1), "Erstes Becken muss erloschen sein, das zweite brennen");
                check(h, kaelte(p) < 2f, "Am brennenden Becken baut die Unterkuehlung ab, ist " + kaelte(p));
                check(h, kaelte(q) > 0f, "Fern der Becken kuehlt man aus, ist " + kaelte(q));
                WinterherzArena.entzuenden(l, b0);
                check(h, WinterherzArena.brennt(l, b0), "Becken laesst sich wieder entzuenden");
                p.teleportTo(l, o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, 0f, 0f);
                q.teleportTo(l, o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, 0f, 0f);
                heilen(p, q);
                splitter(h, l, f, b, p, q, o);
            });
        });
    }

    private static void splitter(GameTestHelper h, ServerLevel l, BossFight f, WinterherzEntity b, ServerPlayer p, ServerPlayer q, BlockPos o) {
        b.setHealth(b.getMaxHealth() * 0.2f);
        h.runAfterDelay(3, () -> {
            check(h, b.phase() == 3, "Unter phase3Ab: Phase 3, ist " + b.phase());
            b.splitterRunde(l);
            int n = KataklysmenConfig.SPLITTER_ANZAHL.get();
            List<WinterherzTeil> sp = teile(l, b.splitter());
            check(h, sp.size() == n && b.splitterJagd(), n + " Splitter erwartet, sind " + sp.size());
            sp.sort(Comparator.comparingInt(WinterherzTeil::nummer));
            if (n > 1) {
                WinterherzTeil falsch = sp.get(1);
                falsch.hurt(falsch.damageSources().playerAttack(p), 5f);
                check(h, falsch.isAlive(), "Falsche Reihenfolge: der Splitter bleibt heil");
            }
            for (WinterherzTeil s : sp) s.hurt(s.damageSources().playerAttack(p), 1f);
            check(h, sp.stream().noneMatch(Entity::isAlive) && b.splitter().isEmpty(), "Splitter in der Reihenfolge zerstoeren");
            check(h, b.verwundbar() && !b.splitterJagd(), "Alle Splitter: der Kern ist verwundbar");

            // Zweite Runde: Zeit um, die Splitter heilen den Kern
            b.setHealth(b.getMaxHealth() * 0.2f);
            b.splitterRunde(l);
            List<WinterherzTeil> zwei = teile(l, b.splitter());
            b.splitterZeitUm();
            h.runAfterDelay(3, () -> {
                float soll = (float) (0.2 + KataklysmenConfig.SPLITTER_HEILUNG.get());
                check(h, Math.abs(b.getHealth() / b.getMaxHealth() - soll) < 0.01f, "Zeit um: Heilung auf " + soll + ", ist " + b.getHealth() / b.getMaxHealth());
                check(h, b.splitter().isEmpty() && zwei.stream().noneMatch(Entity::isAlive), "Zeit um: die Splitter verschwinden");
                b.kill();
                check(h, f.istBesiegt(), "Tod des Bosses = Sieg");
                f.beenden(l);
                Arena.testKampf = null;
                abbauen(l, o);
                heilen(p, q);
                h.succeed();
            });
        });
    }

    /** Koop-Angriffe: Folgen der Stufen 2-5, Herzstillstand bei Stufe 5. */
    @GameTest(template = "leer", batch = "winterherz_koop", timeoutTicks = 200)
    public static void winterherz_koop(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        WinterherzArena a = testArena(h, o);
        BossFight f = new BossFight(96, EventType.EWIGER_WINTER, o, a);
        Arena.testKampf = f;
        h.onEachTick(() -> f.tick(l));
        ServerPlayer p = mock(h), q = mock(h);
        heilen(p, q);
        f.betritt(p);
        f.betritt(q);
        f.gong(l);
        WinterherzEntity b = (WinterherzEntity) f.bossEntity(l);
        b.angriffeAus = true;
        b.ortsfest = true;
        b.abschnitteAus = true;
        h.runAfterDelay(40, () -> {
            check(h, b.herzschlaege() > 0, "Das Herz schlaegt");
            List<AufgabeFenster> fs = b.starteKoop(5);
            List<Aufgabe> folge = fs.stream().map(x -> x.aufgabe).toList();
            check(h, folge.equals(List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN, Aufgabe.DEBUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF)),
                    "Herzstillstand: alle fuenf, zuletzt der Kern, ist " + folge);
            long schlaege = b.herzschlaege();
            h.runAfterDelay(40, () -> {
                check(h, b.herzschlaege() == schlaege, "Herzstillstand: kein Herzschlag waehrend des Angriffs");
                f.beenden(l);
                Arena.testKampf = null;
                abbauen(l, o);
                heilen(p, q);
                h.succeed();
            });
        });
    }

    /** Schneedecke in allen Biomen: waechst im Ewigen Winter auch in der Wueste und taut danach wieder. */
    @GameTest(template = "leer", batch = "schneedecke", timeoutTicks = 100)
    public static void schneedecke(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        CataclysmData d = reset(s);
        ServerLevel ow = s.overworld();
        var biome = ow.registryAccess().registryOrThrow(Registries.BIOME);
        var wueste = biome.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.DESERT);
        var dschungel = biome.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.JUNGLE);
        for (int i = 0; i < 110; i++) de.fantasyserver.kataklysmen.weather.Schneedecke.takt(ow, false);
        check(h, hoehe(ow, wueste) == 0, "Ohne Event liegt in der Wueste kein Schnee, ist " + hoehe(ow, wueste));
        d.eventType = de.fantasyserver.kataklysmen.core.EventType.STURMFRONT;
        CataclysmManager.activate(s, d);
        for (int i = 0; i < 10; i++) CataclysmManager.step(s, true);
        check(h, hoehe(ow, wueste) == 0, "Andere Events bringen keinen Schnee");
        d = reset(s);
        d.eventType = EventType.EWIGER_WINTER;
        CataclysmManager.activate(s, d);
        for (int i = 0; i < 60; i++) CataclysmManager.step(s, true);
        check(h, hoehe(ow, wueste) == 100 && hoehe(ow, dschungel) == 100, "Volle Decke erwartet, Wueste " + hoehe(ow, wueste) + ", Dschungel " + hoehe(ow, dschungel));
        reset(s);
        for (int i = 0; i < 100; i++) de.fantasyserver.kataklysmen.weather.Schneedecke.takt(ow, false);
        check(h, hoehe(ow, wueste) == 0, "Nach dem Event muss die Wueste tauen, ist " + hoehe(ow, wueste));
        h.succeed();
    }

    private static int hoehe(ServerLevel l, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> b) {
        return de.fantasyserver.kataklysmen.weather.Schneedecke.hoehe(l, b);
    }
}
