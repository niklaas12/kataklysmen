package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.asche.Aschesommer;
import de.fantasyserver.kataklysmen.asche.GlutfuerstArena;
import de.fantasyserver.kataklysmen.asche.GlutfuerstEntity;
import de.fantasyserver.kataklysmen.asche.Hitzschlag;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Automatische Tests fuer M4 (Aschesommer, Der Glutfuerst). Wie M1-M3: eigener Batch je Test, Mock-Spieler ticken
 * nicht selbst. Die Kampf-Tests nutzen eine kleine Arena (r = 6), damit sie in den Chunks der Testwelt bleibt.
 */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class AscheGameTests {
    private AscheGameTests() {}

    private static float hitze(ServerPlayer p) {
        return Debuffs.get(p).get(DebuffType.HITZSCHLAG);
    }

    private static final float VOLL = 200f;

    private static void heilen(ServerPlayer... ps) {
        for (ServerPlayer p : ps) {
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            p.clearFire();
            p.removeAllEffects();
            Debuffs.set(p, DebuffType.HITZSCHLAG, 0f);
        }
    }

    private static CataclysmData sommer(MinecraftServer s) {
        CataclysmData d = reset(s);
        d.eventType = EventType.ASCHESOMMER;
        CataclysmManager.activate(s, d);
        return d;
    }

    private static ItemStack wasserflasche() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    /** Hitzschlag: Anstieg, schwere Ruestung, Feuerresistenz (hoechstens x0,5), Wasserflasche, andere Traenke, Alkohol. */
    @GameTest(template = "leer", batch = "asche_hitzschlag", timeoutTicks = 40)
    public static void asche_hitzschlag(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        sommer(s);
        ServerPlayer p = mock(h), q = mock(h);
        heilen(p, q);
        float anstieg = KataklysmenConfig.DEBUFF_ANSTIEG.get().floatValue();
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(p);
        check(h, Math.abs(hitze(p) - anstieg) < 0.02f, "Nach einer Minute: debuffAnstieg, ist " + hitze(p));

        q.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        q.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        q.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        double soll = 1 + 2 * KataklysmenConfig.SCHWERE_RUESTUNG_PRO_TEIL.get();
        check(h, Hitzschlag.schwereTeile(q) == 2 && Math.abs(Hitzschlag.anstiegFaktor(q) - soll) < 1e-6, "Zwei schwere Teile: Faktor " + soll + ", ist " + Hitzschlag.anstiegFaktor(q));
        q.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        double fr = soll * KataklysmenConfig.FEUERRESISTENZ_FAKTOR.get();
        check(h, Math.abs(Hitzschlag.anstiegFaktor(q) - fr) < 1e-6 && fr > 0, "Feuerresistenz hilft nur teilweise, Faktor " + Hitzschlag.anstiegFaktor(q));
        for (int i = 0; i < 60; i++) Debuffs.tickPlayer(q);
        check(h, Math.abs(hitze(q) - anstieg * fr) < 0.02f, "Anstieg mit Ruestung und Feuerresistenz, ist " + hitze(q));

        // Getraenke
        Debuffs.set(p, DebuffType.HITZSCHLAG, 2.5f);
        check(h, Hitzschlag.kuehlend(wasserflasche()), "Wasserflasche kuehlt");
        check(h, !Hitzschlag.kuehlend(PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS)), "Andere Traenke kuehlen nicht");
        Hitzschlag.getrunken(p, wasserflasche(), true);
        float nach = 2.5f - KataklysmenConfig.KUEHLEND_ABBAU.get().floatValue();
        check(h, Math.abs(hitze(p) - nach) < 0.01f, "Wasserflasche senkt um eine Stufe, ist " + hitze(p));
        Hitzschlag.getrunken(p, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS), true);
        check(h, Math.abs(hitze(p) - nach) < 0.01f, "Trank der Schnelligkeit aendert nichts");

        // Wirkung: Hunger, Schaden auf der hoechsten Stufe (nie toedlich)
        Debuffs.set(p, DebuffType.HITZSCHLAG, 4.2f);
        float hunger = p.getFoodData().getExhaustionLevel();
        p.setHealth(KataklysmenConfig.DEBUFF_MIN_LEBEN.get().floatValue() + 0.5f);
        Hitzschlag.anwenden(p, 0);
        check(h, p.getFoodData().getExhaustionLevel() > hunger, "Hitzschlag: Hunger sinkt schneller");
        check(h, p.isAlive() && Math.abs(p.getHealth() - KataklysmenConfig.DEBUFF_MIN_LEBEN.get()) < 0.01f, "Hitzschlag-Schaden stoppt bei debuffMinLeben, ist " + p.getHealth());
        heilen(p, q);
        reset(s);
        h.succeed();
    }

    /** Hitzschlag-Ausnahmen (2026-12-14): Kuehlstein, Wasser, Dach/Schatten, Hoehle (kein Himmelslicht). */
    @GameTest(template = "leer", batch = "asche_ausnahmen", timeoutTicks = 100 + 2 * KataklysmenGameTests.WARTEN)
    public static void asche_ausnahmen(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        sommer(s);
        ServerPlayer p = mock(h), w = mock(h), k = mock(h);
        heilen(p, w, k);
        check(h, Hitzschlag.heiss(p) && Math.abs(Hitzschlag.anstiegFaktor(p) - 1.0) < 1e-6, "Unter freiem Himmel: heiss, Faktor 1");

        var inv = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(k).orElse(null);
        check(h, inv != null && inv.getStacksHandler("charm").isPresent(), "Curios-Slot charm fehlt am Spieler");
        inv.setEquippedCurio("charm", 0, new ItemStack(ModRegistry.KUEHLSTEIN.get()));
        double stein = KataklysmenConfig.KUEHLSTEIN_FAKTOR.get();
        check(h, Math.abs(Hitzschlag.anstiegFaktor(k) - stein) < 1e-6, "Kuehlstein: Faktor " + stein + ", ist " + Hitzschlag.anstiegFaktor(k));
        ServerPlayer k2 = mock(h);
        top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(k2).ifPresent(i -> i.setEquippedCurio("charm", 0, new ItemStack(ModRegistry.WAERMESTEIN.get())));
        check(h, Math.abs(Hitzschlag.anstiegFaktor(k2) - 1.0) < 1e-6, "Waermestein hilft nicht gegen Hitze");

        // Wasser: kein Anstieg, Abbau
        BlockPos nass = h.absolutePos(new BlockPos(0, 1, 0));
        l.setBlockAndUpdate(nass, Blocks.WATER.defaultBlockState());
        w.moveTo(nass.getX() + 0.5, nass.getY(), nass.getZ() + 0.5);
        w.baseTick();
        check(h, w.isInWater() && !Hitzschlag.heiss(w), "Im Wasser steigt der Hitzschlag nicht");
        Debuffs.set(w, DebuffType.HITZSCHLAG, 2f);
        Debuffs.tickPlayer(w);
        check(h, hitze(w) < 2f, "Im Wasser baut er ab, ist " + hitze(w));

        // Dach: halber Anstieg, aber noch heiss (canSeeSky haengt am Himmelslicht, daher nach dem Lichtupdate pruefen)
        BlockPos fuss = p.blockPosition();
        l.setBlockAndUpdate(fuss.above(2), Blocks.STONE.defaultBlockState());
        double schatten = KataklysmenConfig.HITZE_SCHATTEN_FAKTOR.get();
        KataklysmenGameTests.sobald(h, () -> !l.canSeeSky(BlockPos.containing(p.getEyePosition())), () -> {
            check(h, Hitzschlag.heiss(p) && Math.abs(Hitzschlag.anstiegFaktor(p) - schatten) < 1e-6,
                    "Unter Dach: Faktor " + schatten + ", ist " + Hitzschlag.anstiegFaktor(p));
            // Hoehle: rundum zu, kein Himmelslicht mehr
            for (int y = 0; y <= 1; y++)
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL)
                    l.setBlockAndUpdate(fuss.above(y).relative(d), Blocks.STONE.defaultBlockState());
            l.setBlockAndUpdate(fuss.below(), Blocks.STONE.defaultBlockState());
            KataklysmenGameTests.sobald(h, () -> !Hitzschlag.heiss(p), () -> {
                check(h, !Hitzschlag.heiss(p), "Ohne Himmelslicht (Hoehle) steigt der Hitzschlag nicht, Himmelslicht "
                        + l.getBrightness(net.minecraft.world.level.LightLayer.SKY, BlockPos.containing(p.getEyePosition())));
                Debuffs.set(p, DebuffType.HITZSCHLAG, 2f);
                Debuffs.tickPlayer(p);
                check(h, hitze(p) < 2f, "In der Hoehle baut er ab, ist " + hitze(p));
                heilen(p, w, k);
                reset(s);
                h.succeed();
            });
        });
    }

    /** Brackwasser: Flasche und Eimer aus offenem Wasser im Aschesommer, Abkochen ergibt Wasser; ohne Event normal. */
    @GameTest(template = "leer", batch = "asche_brackwasser", timeoutTicks = 40)
    public static void asche_brackwasser(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ServerLevel l = h.getLevel();
        reset(s);
        BlockPos w1 = h.absolutePos(new BlockPos(2, 1, 4)), w2 = h.absolutePos(new BlockPos(2, 1, 5));
        l.setBlock(w1, Blocks.WATER.defaultBlockState(), 3);
        l.setBlock(w2, Blocks.WATER.defaultBlockState(), 3);
        ServerPlayer p = mock(h);
        heilen(p);
        // Blick schraeg nach unten auf das Wasser
        Vec3 auge = p.getEyePosition();
        Vec3 ziel = Vec3.atCenterOf(w1);
        Vec3 d = ziel.subtract(auge);
        float yaw = (float) (Math.atan2(d.z, d.x) * 180 / Math.PI) - 90f;
        float pitch = (float) -(Math.atan2(d.y, Math.hypot(d.x, d.z)) * 180 / Math.PI);
        p.teleportTo(l, p.getX(), p.getY(), p.getZ(), yaw, pitch);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        check(h, !Aschesommer.fuellen(p, InteractionHand.MAIN_HAND), "Ohne Aschesommer bleibt Wasser Wasser");
        sommer(s);
        check(h, Aschesommer.fuellen(p, InteractionHand.MAIN_HAND), "Im Aschesommer gibt die Flasche Brackwasser");
        check(h, p.getMainHandItem().is(ModRegistry.BRACKWASSER.get()), "Brackwasser in der Hand, ist " + p.getMainHandItem());
        check(h, l.getFluidState(w1).is(FluidTags.WATER), "Die Flasche aendert das Wasser nicht");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        check(h, Aschesommer.fuellen(p, InteractionHand.MAIN_HAND) && p.getMainHandItem().is(ModRegistry.BRACKWASSER_EIMER.get()),
                "Eimer: Brackwasser-Eimer, ist " + p.getMainHandItem());
        // Abkochen
        var r1 = l.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(ModRegistry.BRACKWASSER.get())), l);
        check(h, r1.isPresent(), "Ofen-Rezept fuer Brackwasser fehlt");
        ItemStack e1 = r1.get().value().getResultItem(l.registryAccess());
        check(h, e1.is(Items.POTION) && e1.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER), "Abgekocht: Wasserflasche, ist " + e1);
        var r2 = l.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(new ItemStack(ModRegistry.BRACKWASSER_EIMER.get())), l);
        check(h, r2.isPresent() && r2.get().value().getResultItem(l.registryAccess()).is(Items.WATER_BUCKET), "Lagerfeuer: Eimer wird Wassereimer");
        l.setBlock(w1, Blocks.AIR.defaultBlockState(), 3);
        l.setBlock(w2, Blocks.AIR.defaultBlockState(), 3);
        reset(s);
        h.succeed();
    }

    /** Arena: Platten, Lavaschub (Obsidian bleibt), Rueckkehr zum alten Boden, der Turm bleibt trocken. */
    @GameTest(template = "leer", batch = "glutfuerst_arena", timeoutTicks = 40)
    public static void glutfuerst_arena(GameTestHelper h) {
        reset(h.getLevel().getServer());
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        GlutfuerstArena a = GlutfuerstArena.klein(6);
        a.planen(o);
        int zellen = 0;
        for (int i = 0; i < a.platten(); i++) {
            check(h, !a.platte(i).isEmpty(), "Platte " + i + " ist leer");
            zellen += a.platte(i).size();
        }
        check(h, a.alles().size() == zellen && zellen == 13 * 13, "Alle Platten zusammen sind der ganze Boden, " + zellen);
        bauen(l, a, o);
        List<BlockPos> z = a.platte(0);
        l.setBlock(z.get(0), Blocks.OBSIDIAN.defaultBlockState(), 3);
        l.setBlock(z.get(2), Blocks.GILDED_BLACKSTONE.defaultBlockState(), 3);
        int n = a.zuLava(l, z);
        check(h, n == z.size() - 1 && l.getFluidState(z.get(1)).is(FluidTags.LAVA), "Lavaschub: Basalt wird Lava, " + n);
        check(h, l.getBlockState(z.get(0)).is(Blocks.OBSIDIAN), "Obsidian der Spieler bleibt");
        check(h, l.getBlockState(BlockPos.containing(a.ort("turm")).below()).is(Blocks.POLISHED_DEEPSLATE), "Der Turm bleibt stehen");
        a.zurueck(l, z);
        check(h, l.getBlockState(z.get(1)).is(GlutfuerstArena.BODEN.getBlock()), "Lava weicht zurueck");
        check(h, l.getBlockState(z.get(2)).is(Blocks.GILDED_BLACKSTONE), "Verzierter Boden sieht danach aus wie vorher");
        abbauen(l, a, o);
        h.succeed();
    }

    private static final int R = 6;

    /** Testboden der kleinen Arena: Basalt darunter, Platten aus glattem Basalt, ein Rand gegen auslaufende Lava, ein Turm. */
    private static void bauen(ServerLevel l, GlutfuerstArena a, BlockPos o) {
        // Mock-Spieler ticken nicht und laden darum keine Entity-Ticking-Chunks: Boss-Chunks erzwingen
        for (int cx = (o.getX() - R - 3) >> 4; cx <= (o.getX() + R + 3) >> 4; cx++)
            for (int cz = (o.getZ() - R - 3) >> 4; cz <= (o.getZ() + R + 3) >> 4; cz++) l.setChunkForced(cx, cz, true);
        for (int x = -R - 2; x <= R + 2; x++) for (int z = -R - 2; z <= R + 2; z++) {
            BlockPos p = o.offset(x, 0, z);
            l.setBlock(p.below(), Blocks.BASALT.defaultBlockState(), 3);
            l.setBlock(p, Math.max(Math.abs(x), Math.abs(z)) > R ? Blocks.OBSIDIAN.defaultBlockState() : GlutfuerstArena.BODEN, 3);
        }
        BlockPos t = BlockPos.containing(a.ort("turm")).below();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setBlock(t.offset(x, 0, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
    }

    private static void abbauen(ServerLevel l, GlutfuerstArena a, BlockPos o) {
        int r = R + 2;
        for (int cx = (o.getX() - r - 1) >> 4; cx <= (o.getX() + r + 1) >> 4; cx++)
            for (int cz = (o.getZ() - r - 1) >> 4; cz <= (o.getZ() + r + 1) >> 4; cz++) l.setChunkForced(cx, cz, false);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) for (int y = -1; y < 6; y++) l.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
    }

    /** Der Glutfuerst: Skalierung, Schulen, magischer Anteil, Aufgaben, Lavaschub, Hitzezone, Spruenge, Sieg. */
    @GameTest(template = "leer", batch = "glutfuerst_kampf", timeoutTicks = 1050 + KataklysmenGameTests.WARTEN)
    public static void glutfuerst_kampf(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        GlutfuerstArena a = GlutfuerstArena.klein(R);
        a.planen(o);
        bauen(l, a, o);
        BossFight f = new BossFight(95, EventType.ASCHESOMMER, o, a);
        Arena.testKampf = f;
        h.onEachTick(() -> f.tick(l));
        KataklysmenGameTests.sobaldTickend(h, l, o, R + 2, () -> {
        ServerPlayer p = mock(h), q = mock(h);
        for (ServerPlayer m : List.of(p, q)) {
            m.teleportTo(l, o.getX() + 3.5, o.getY() + 1, o.getZ() + 0.5, 0f, 0f);
            // genug Leben, damit ein ungeblockter Treffer nicht toetet (Tote zaehlen nicht als Umstehende)
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VOLL);
        }
        heilen(p, q);
        f.betritt(p);
        f.gong(l);
        check(h, f.bossEntity(l) instanceof GlutfuerstEntity, "Gong: der Glutfuerst muss erscheinen");
        GlutfuerstEntity b = (GlutfuerstEntity) f.bossEntity(l);
        b.angriffeAus = true;
        b.ortsfest = true;
        b.abschnitteAus = true;
        check(h, b.fireImmune(), "Der Glutfuerst ist feuerfest");
        Testhilfe.staerke(h, b, KataklysmenConfig.GLUTFUERST_WERTE, 1, 0);
        f.betritt(q);
        Testhilfe.staerke(h, b, KataklysmenConfig.GLUTFUERST_WERTE, 2, 0);
        Testhilfe.ohneRuestung(b);
        // Schwach gegen Eis
        float vor = b.getHealth();
        b.invulnerableTime = 0;
        b.hurt(b.damageSources().freeze(), 8f);
        float soll = (float) (8f * KataklysmenConfig.SCHULE_SCHWAECHE.get() / b.lebenFaktor());
        check(h, Math.abs(vor - b.getHealth() - soll) < 0.05f, "Eis-Schwaeche: " + soll + ", war " + (vor - b.getHealth()));
        // Magischer Anteil: trifft auch mit Feuerresistenz
        q.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600));
        b.treffe(q, 8f);
        check(h, q.getHealth() < VOLL, "Boss-Schaden trifft auch mit Feuerresistenz, Leben " + q.getHealth());
        heilen(p, q);

        // Debuffen: Schlackenpanzer bricht durch Kaelte (Verlangsamung, Schneeball)
        AufgabeFenster panzer = b.starteEinzeln(Aufgabe.DEBUFFEN);
        h.runAfterDelay(12, () -> {
            check(h, b.hat(AufgabenBoss.PANZER), "Schlackenpanzer muss stehen (flags " + b.flags() + ", entfernt " + b.isRemoved() + ", leben " + b.getHealth() + ", fenster " + panzer.start + "-" + panzer.ende + " beendet " + panzer.beendet() + ", jetzt " + f.now() + ", pos " + b.blockPosition() + ", entityTicking " + l.isPositionEntityTicking(b.blockPosition()) + ")");
            b.invulnerableTime = 0;
            b.hurt(b.damageSources().playerAttack(p), 1f);
            check(h, panzer.fortschritt == 0, "Normale Treffer zaehlen nicht fuer den Panzer");
            b.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100), p);
            check(h, panzer.fortschritt == 1, "Wurftrank der Verlangsamung zaehlt (" + panzer.fortschritt + ")");
            for (int i = 1; i < panzer.benoetigt; i++) {
                Snowball sb = new Snowball(EntityType.SNOWBALL, l);
                sb.setOwner(p);
                sb.setPos(b.getX(), b.getY() + 2, b.getZ());
                NeoForge.EVENT_BUS.post(new ProjectileImpactEvent(sb, new EntityHitResult(b)));
            }
            check(h, panzer.beendet() && panzer.erfuellt(), "Schneebaelle brechen den Panzer (" + panzer.fortschritt + "/" + panzer.benoetigt + ")");
        });
        h.runAfterDelay(14, () -> {
            check(h, !b.hat(AufgabenBoss.PANZER) && b.verwundbar(), "Nach dem Panzer: verwundbar");
            heilen(p, q);

            // Buffen: Hitzewelle, Feuerresistenz schuetzt
            AufgabeFenster buff = b.starteEinzeln(Aufgabe.BUFFEN);
            h.runAfterDelay(12, () -> {
                ServerPlayer t = (ServerPlayer) l.getPlayerByUUID(buff.ziel);
                check(h, t != null, "Buffen braucht ein Ziel");
                t.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600));
                check(h, buff.beendet() && buff.erfuellt(), "Feuerresistenz erfuellt die Hitzewelle");
                heilen(p, q);
                AufgabeFenster buff2 = b.starteEinzeln(Aufgabe.BUFFEN);
                int dauer = Skalierung.fensterTicks(Aufgabe.BUFFEN) + 14;
                h.runAfterDelay(dauer, () -> {
                    ServerPlayer t2 = (ServerPlayer) l.getPlayerByUUID(buff2.ziel);
                    check(h, buff2.beendet() && !buff2.erfuellt(), "Ohne Schutz: Misserfolg");
                    check(h, t2.isOnFire() && t2.getHealth() < VOLL && hitze(t2) >= 0.99f, "Hitzewelle ohne Schutz: Ziel brennt, Schaden, Hitzschlag");
                    heilen(p, q);
                    fernNah(h, l, f, b, p, q, o, a);
                });
            });
        });
        });
    }

    private static void fernNah(GameTestHelper h, ServerLevel l, BossFight f, GlutfuerstEntity b, ServerPlayer p, ServerPlayer q, BlockPos o, GlutfuerstArena a) {
        AufgabeFenster fern = b.starteEinzeln(Aufgabe.FERNKAMPF);
        h.runAfterDelay(12, () -> {
            check(h, b.hat(AufgabenBoss.LEUCHTET), "Sichtschlitz muss offen sein");
            Vec3 alt = b.position();
            b.teleportTo(p.getX(), p.getY() + KataklysmenConfig.FERNKAMPF_MIN_ABSTAND.get() + 4, p.getZ());
            for (int i = 0; i < fern.benoetigt; i++) {
                b.invulnerableTime = 0;
                b.hurt(b.damageSources().playerAttack(p), 1f);
            }
            check(h, fern.beendet() && fern.erfuellt(), "Treffer aus der Ferne erfuellen den Sichtschlitz");
            b.teleportTo(alt.x, alt.y, alt.z);
            AufgabeFenster nah = b.starteEinzeln(Aufgabe.NAHKAMPF);
            h.runAfterDelay(12, () -> {
                check(h, b.hat(GlutfuerstEntity.FUESSE), "Fussplatten muessen offen sein");
                p.teleportTo(l, b.getX() + 1.8, b.getY(), b.getZ(), 0f, 0f);
                for (int i = 0; i < nah.benoetigt; i++) {
                    b.invulnerableTime = 0;
                    b.hurt(b.damageSources().playerAttack(p), 1f);
                }
                check(h, nah.beendet() && nah.erfuellt(), "Nahkampf an den Fussplatten (" + nah.fortschritt + "/" + nah.benoetigt + ")");
                check(h, !b.hat(GlutfuerstEntity.FUESSE), "Danach schliessen die Fussplatten");
                for (ServerPlayer m : List.of(p, q)) m.teleportTo(l, o.getX() + 3.5, o.getY() + 1, o.getZ() + 0.5, 0f, 0f);
                heilen(p, q);
                AufgabeFenster hieb = b.starteEinzeln(Aufgabe.BLOCKEN);
                h.runAfterDelay(Skalierung.fensterTicks(Aufgabe.BLOCKEN) + 14, () -> {
                    check(h, hieb.beendet() && !hieb.erfuellt(), "Ungeblockter Schlackenhieb ist ein Misserfolg");
                    ServerPlayer ziel = (ServerPlayer) l.getPlayerByUUID(hieb.ziel);
                    ServerPlayer andere = ziel == p ? q : p;
                    check(h, ziel.getHealth() < VOLL && ziel.isOnFire(), "Schlackenhieb trifft und setzt in Brand");
                    check(h, andere.getHealth() < VOLL, "Misserfolg: Splash-Schaden fuer Umstehende (Leben " + andere.getHealth() + ", Abstand " + andere.distanceTo(ziel) + ", unverwundbar " + andere.invulnerableTime + ", lebende " + b.lebende(l).size() + ", Effekte " + andere.getActiveEffects() + ", ziel " + ziel.getName().getString() + " " + ziel.getHealth() + ")");
                    heilen(p, q);
                    lava(h, l, f, b, p, q, o, a);
                });
            });
        });
    }

    /** Panzer verfehlt: kein Schaden, dafuer laesst er nur 10 % durch, bis er zerschlagen ist. */
    private static void lava(GameTestHelper h, ServerLevel l, BossFight f, GlutfuerstEntity b, ServerPlayer p, ServerPlayer q, BlockPos o, GlutfuerstArena a) {
        heilen(p, q);
        float hp = p.getHealth(), hq = q.getHealth(), ha = hitze(p);
        AufgabeFenster panzer = b.starteEinzeln(Aufgabe.DEBUFFEN);
        int ende = Skalierung.fensterTicks(Aufgabe.DEBUFFEN) + 14;
        h.runAfterDelay(ende, () -> {
            check(h, panzer.beendet() && !panzer.erfuellt() && b.panzerIstHart() && b.hat(AufgabenBoss.PANZER), "Verfehlt: Der Panzer haertet aus");
            check(h, p.getHealth() >= hp && q.getHealth() >= hq && hitze(p) <= ha + 1e-4f, "Verfehlter Panzer darf nicht weh tun, " + p.getHealth() + " / " + q.getHealth() + " / " + hitze(p));
            check(h, Math.abs(schlag(b, p) - 0.1f) < 0.01f, "Harter Panzer laesst 10 % durch");
        });
        h.runAfterDelay(ende + 100, () -> {
            check(h, b.panzerIstHart() && b.hat(AufgabenBoss.PANZER), "Er bleibt, bis er zerschlagen ist");
            double haelt = b.getMaxHealth() * b.lebenFaktor() * KataklysmenConfig.PANZER_HART_LEBEN.get();
            int n = 0;
            for (; n < 20 && b.panzerIstHart(); n++) {
                b.invulnerableTime = 0;
                b.hurt(b.damageSources().playerAttack(p), (float) (haelt / 5));
            }
            check(h, n >= 5 && n <= 6, "Fuenf Schlaege von je einem Fuenftel zerbrechen ihn, waren " + n);
            check(h, !b.panzerIstHart() && !b.hat(AufgabenBoss.PANZER), "Danach ist der Panzer weg");
            check(h, Math.abs(schlag(b, p) - 1f) < 0.05f, "Danach wieder voller Schaden");
            heilen(p, q);
            lavaschub(h, l, f, b, p, q, o, a);
        });
    }

    /** Anteil eines Schlags, der beim Boss ankommt (ohne Ruestung). */
    private static float schlag(GlutfuerstEntity b, ServerPlayer p) {
        var r = b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        double vorher = r.getBaseValue();
        r.setBaseValue(0);
        b.invulnerableTime = 0;
        float leben = b.getHealth();
        b.hurt(b.damageSources().playerAttack(p), 10f);
        r.setBaseValue(vorher);
        return (float) ((leben - b.getHealth()) * b.lebenFaktor() / 10);
    }

    private static void lavaschub(GameTestHelper h, ServerLevel l, BossFight f, GlutfuerstEntity b, ServerPlayer p, ServerPlayer q, BlockPos o, GlutfuerstArena a) {
        // Lavaschub ueber eine Platte: erst Warnung, dann Lava, dann zurueck
        List<BlockPos> z = new ArrayList<>(a.platte(2));
        b.lavaSchub(z, 10, 20);
        h.runAfterDelay(5, () -> check(h, l.getBlockState(z.get(0)).is(GlutfuerstArena.BODEN.getBlock()), "Waehrend der Warnung noch Basalt"));
        h.runAfterDelay(15, () -> check(h, l.getFluidState(z.get(0)).is(FluidTags.LAVA), "Nach der Warnung: Lava"));
        h.runAfterDelay(35, () -> {
            check(h, l.getBlockState(z.get(0)).is(GlutfuerstArena.BODEN.getBlock()) && b.schuebe() == 0, "Nach der Dauer: wieder Basalt");
            // Lava kuehlt auch feuerimmune Spieler nicht ab: Hitzschlag in Lava (Sekundentakt des Bosses)
            b.setHealth(b.getMaxHealth() * 0.5f);
            p.teleportTo(l, b.getX() + 1.5, o.getY() + 1, b.getZ() + 0.5, 0f, 0f);
            q.teleportTo(l, b.getX() + 2.5, o.getY() + 1, b.getZ() + 0.5, 0f, 0f);
            q.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600));
            // Eine Sekunde lang ist nur der Ring der Hitzezone zu sehen, dann brennt sie
            h.runAfterDelay(20, () -> check(h, p.getHealth() == VOLL, "Die Hitzezone kuendigt sich erst an, Leben " + p.getHealth()));
            h.runAfterDelay(50 + KataklysmenConfig.PHASEN_PAUSE_SEKUNDEN.get() * 20, () -> {
                check(h, b.phase() == 2, "Unter phase2Ab: Phase 2, ist " + b.phase());
                check(h, hitze(p) > 0f && p.getHealth() < VOLL, "Hitzezone ohne Schutz: Hitzschlag und Schaden, " + hitze(p) + " / " + p.getHealth());
                check(h, hitze(q) > 0f && hitze(q) < hitze(p) + 1e-4f && q.getHealth() == VOLL, "Hitzezone mit Feuerresistenz: weniger Hitzschlag, kein Schaden, " + hitze(q) + " / " + q.getHealth());
                for (ServerPlayer m : List.of(p, q)) m.teleportTo(l, o.getX() + 0.5, o.getY() + 1, o.getZ() - 5.5, 0f, 0f);
                heilen(p, q);
                // Phase 3: Sprung auf eine andere Ebene
                b.setHealth(b.getMaxHealth() * 0.2f);
                h.runAfterDelay(3, () -> {
                    check(h, b.phase() == 3, "Unter phase3Ab: Phase 3, ist " + b.phase());
                    Vec3 oben = a.ort("turm");
                    b.springeZu(l, oben, o.getCenter());
                    h.runAfterDelay(60, () -> {
                        check(h, !b.unterwegs() && b.position().distanceTo(oben) < 0.3, "Gelandet auf dem Turm " + oben + ", steht bei " + b.position());
                        b.kill();
                        check(h, f.istBesiegt(), "Tod des Bosses = Sieg");
                        f.beenden(l);
                        Arena.testKampf = null;
                        heilen(p, q);
                        abbauen(l, a, o);
                        h.succeed();
                    });
                });
            });
        });
    }

    /** Koop-Angriffe: Folgen, Eruption und Feuersbrunst loesen Lavaschuebe aus. */
    @GameTest(template = "leer", batch = "glutfuerst_koop", timeoutTicks = 400 + KataklysmenGameTests.WARTEN)
    public static void glutfuerst_koop(GameTestHelper h) {
        MinecraftServer srv = h.getLevel().getServer();
        reset(srv);
        KataklysmenGameTests.alteMocksWeg(srv);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(8, 1, 8));
        GlutfuerstArena a = GlutfuerstArena.klein(R);
        a.planen(o);
        bauen(l, a, o);
        BossFight f = new BossFight(94, EventType.ASCHESOMMER, o, a);
        Arena.testKampf = f;
        h.onEachTick(() -> f.tick(l));
        KataklysmenGameTests.sobaldTickend(h, l, o, R + 2, () -> {
        ServerPlayer p = mock(h), q = mock(h);
        for (ServerPlayer m : List.of(p, q)) m.teleportTo(l, o.getX() + 0.5, o.getY() + 1, o.getZ() - 5.5, 0f, 0f);
        heilen(p, q);
        f.betritt(p);
        f.betritt(q);
        f.gong(l);
        GlutfuerstEntity b = (GlutfuerstEntity) f.bossEntity(l);
        b.angriffeAus = true;
        b.ortsfest = true;
        b.abschnitteAus = true;
        // Der Auftritt aus der Lava zaehlt nicht als Angriff
        int auftritt = b.schuebe();
        List<Aufgabe> k2 = b.starteKoop(2).stream().map(x -> x.aufgabe).toList();
        check(h, k2.equals(List.of(Aufgabe.BLOCKEN, Aufgabe.NAHKAMPF)), "Schlackenhieb: Blocken + Nahkampf, ist " + k2);
        check(h, b.schuebe() == auftritt, "Stufe 2 ohne Lavaschub");
        h.runAfterDelay(60, () -> {
            List<Aufgabe> k5 = b.starteKoop(5).stream().map(x -> x.aufgabe).toList();
            check(h, k5.equals(List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF)),
                    "Feuersbrunst: alle fuenf, zuletzt der Sichtschlitz, ist " + k5);
            check(h, b.schuebe() == 1, "Feuersbrunst loest einen Lavaschub aus");
            h.runAfterDelay(KataklysmenConfig.LAVA_WARNUNG_TICKS.get() + 5, () -> {
                BlockPos mitte = o;
                check(h, l.getFluidState(mitte).is(FluidTags.LAVA), "Feuersbrunst: auch die Mitte wird Lava (Block " + l.getBlockState(mitte) + ", nebenan " + l.getBlockState(mitte.east(2)) + ", schuebe " + b.schuebe() + ", entfernt " + b.isRemoved() + ", bosspos " + b.blockPosition() + ", o " + o + ")");
                check(h, l.getBlockState(BlockPos.containing(a.ort("turm")).below()).is(Blocks.POLISHED_DEEPSLATE), "Der Turm bleibt trocken");
                f.beenden(l);
                Arena.testKampf = null;
                heilen(p, q);
                abbauen(l, a, o);
                h.succeed();
            });
        });
        });
    }
}
