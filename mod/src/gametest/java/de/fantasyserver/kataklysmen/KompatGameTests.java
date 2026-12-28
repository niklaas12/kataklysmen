package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.asche.Hitzschlag;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.compat.Weltstufe;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.winter.Unterkuehlung;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/**
 * Anbindungen mit den echten Mods des Packs: {@code werkzeuge/test.sh kompat} startet einen Testserver mit ihren Jars
 * (build.gradle). Im normalen Lauf ist der Namensraum abgeschaltet. NeoForge waehlt Tests nach dem Namensraum der Vorlage
 * aus, deshalb liegt {@code leer} auch unter data/kataklysmen_kompat/structure.
 */
@GameTestHolder(Kataklysmen.MODID + "_kompat")
@PrefixGameTestTemplate(false)
public final class KompatGameTests {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] FREMDE = {"_helm", "_brust", "_beine", "_stiefel"}, MEADOW = {"_helmet", "_chestplate", "_leggings", "_boots"};

    private KompatGameTests() {}

    private static ItemStack stapel(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException(id + " fehlt")));
    }

    private static Holder<MobEffect> effekt(String id) {
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException(id + " fehlt"));
    }

    private static void anziehen(ServerPlayer p, String satz, String[] teile) {
        for (int i = 0; i < 4; i++) p.setItemSlot(SLOTS[i], stapel(satz + teile[i]));
    }

    private static void ausziehen(ServerPlayer p) {
        for (EquipmentSlot s : SLOTS) p.setItemSlot(s, ItemStack.EMPTY);
    }

    private static void event(MinecraftServer s, EventType t) {
        CataclysmData d = reset(s);
        d.eventType = t;
        CataclysmManager.activate(s, d);
    }

    /** Trinken oder essen wie im Spiel: Dabei laeuft das Ereignis, an dem Kataklysmen haengt. */
    private static void trinken(ServerPlayer p, ItemStack was) {
        p.setItemInHand(InteractionHand.MAIN_HAND, was);
        p.startUsingItem(InteractionHand.MAIN_HAND);
        try {
            var m = LivingEntity.class.getDeclaredMethod("completeUsingItem");
            m.setAccessible(true);
            m.invoke(p);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /**
     * Weltstufe aus Apotheosis und der Massstab der Bosse: die Erstgeborenen aus Wesen der Fremde. Der Test erschafft sie
     * wie ihr Altar (Ring 4) und vergleicht Leben und Schaden auf allen fuenf Stufen mit unseren Bossen.
     */
    @GameTest(template = "leer", batch = "kompat_weltstufe", timeoutTicks = 100)
    public static void kompat_weltstufe(GameTestHelper h) throws ReflectiveOperationException {
        ServerPlayer p = mock(h);
        Class<?> tier = Class.forName("dev.shadowsoffire.apotheosis.tiers.WorldTier");
        Object[] stufen = tier.getEnumConstants();
        var setTier = tier.getMethod("setTier", Player.class, tier);
        for (int i = 0; i < 5; i++) {
            setTier.invoke(null, p, stufen[i]);
            check(h, Weltstufe.von(p) == i && Weltstufe.name(i).equalsIgnoreCase(((Enum<?>) stufen[i]).name()), "Weltstufe " + stufen[i] + ", gelesen " + Weltstufe.von(p));
        }
        check(h, ((RangedAttribute) Attributes.MAX_HEALTH.value()).getMaxValue() > 500000, "AttributeFix hebt die Grenze von max_health an, ist " + ((RangedAttribute) Attributes.MAX_HEALTH.value()).getMaxValue());

        String fremde = "fantasyserver.fremde.";
        Class<?> element = Class.forName(fremde + "drache.Drachenelement"), drachenstufe = Class.forName(fremde + "drache.Drachenstufe"), staerke = Class.forName(fremde + "spawn.Staerke");
        Object erst = drachenstufe.getField("ERSTGEBOREN").get(null);
        var bosse = List.of(java.util.Map.entry(ModRegistry.GLUTFUERST, KataklysmenConfig.GLUTFUERST_WERTE), java.util.Map.entry(ModRegistry.WINTERHERZ, KataklysmenConfig.WINTERHERZ_WERTE),
                java.util.Map.entry(ModRegistry.STURMAUGE, KataklysmenConfig.STURMAUGE_WERTE), java.util.Map.entry(ModRegistry.URWUCHS, KataklysmenConfig.URWUCHS_WERTE),
                java.util.Map.entry(ModRegistry.LICHTSCHLINGER, KataklysmenConfig.LICHTSCHLINGER_WERTE));
        for (int stufe = 0; stufe < 5; stufe++) {
            double dl = 0, ds = 0, dr = 0, bl = 0, bs = 0, br = 0;
            int d = 0;
            for (Object e : element.getEnumConstants()) {
                EntityType<?> typ = (EntityType<?>) Class.forName(fremde + "drache.Drachenhort").getMethod("typ", element).invoke(null, e);
                if (!(typ.create(h.getLevel()) instanceof net.minecraft.world.entity.Mob m)) throw new IllegalStateException("Kein Drache: " + e);
                m.getClass().getMethod("setzeStufe", drachenstufe).invoke(m, erst);
                staerke.getMethod("ringBonusAnwenden", net.minecraft.world.entity.Mob.class, int.class).invoke(null, m, 4);
                staerke.getMethod("fuerstProfil", net.minecraft.world.entity.Mob.class, int.class).invoke(null, m, stufe);
                dl += m.getMaxHealth();
                ds += m.getAttributeValue(Attributes.ATTACK_DAMAGE);
                dr += m.getAttributeValue(Attributes.ARMOR);
                d++;
            }
            for (var paar : bosse) {
                var b = (de.fantasyserver.kataklysmen.boss.AufgabenBoss) paar.getKey().get().create(h.getLevel());
                b.skaliere(1, stufe);
                Testhilfe.staerke(h, b, paar.getValue(), 1, stufe);
                check(h, b.lebenFaktor() == 1, "Mit AttributeFix zeigt die Lebensanzeige das ganze Leben, Faktor " + b.lebenFaktor());
                double durchschlag = b.getAttributeValue(BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse("apothic_attributes:armor_pierce")).orElseThrow());
                check(h, durchschlag >= Skalierung.stufeRuestungsdurchschlag(stufe), "Ruestungsdurchschlag auf Stufe " + stufe + ", ist " + durchschlag);
                bl += b.getMaxHealth();
                bs += b.getAttributeValue(Attributes.ATTACK_DAMAGE);
                br += b.getAttributeValue(Attributes.ARMOR);
            }
            int n = bosse.size();
            Kataklysmen.LOGGER.info("Massstab {}: Erstgeborene {} Leben, {} Schaden, {} Ruestung; unsere Bosse {} Leben, {} Schaden, {} Ruestung", Weltstufe.name(stufe),
                    Math.round(dl / d), Math.round(ds / d * 10) / 10.0, Math.round(dr / d * 10) / 10.0, Math.round(bl / n), Math.round(bs / n * 10) / 10.0, Math.round(br / n * 10) / 10.0);
            // Seit Fremde 0.3.0 richten sich die Erstgeborenen nach unseren Bossen, hier zaehlt nur noch die Groessenordnung
            check(h, bl / n / (dl / d) > 0.6 && bl / n / (dl / d) < 1.6, "Leben wie die Erstgeborenen auf " + Weltstufe.name(stufe) + ": " + bl / n + " gegen " + dl / d);
            // Die Haelfte unseres Schadens geht an der Ruestung vorbei, dafuer ist er etwas kleiner
            check(h, bs / n / (ds / d) > 0.75 && bs / n / (ds / d) < 1.05, "Schaden wie die Erstgeborenen auf " + Weltstufe.name(stufe) + ": " + bs / n + " gegen " + ds / d);
        }
        h.succeed();
    }

    /** Pelze in drei Stufen, waermende Traenke, kalte Bisse der Fremde und Kaeltezauber, Herd als Waermequelle. */
    @GameTest(template = "leer", batch = "kompat_kaelte", timeoutTicks = 100)
    public static void kompat_kaelte(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        event(s, EventType.EWIGER_WINTER);
        ServerPlayer p = mock(h);
        record Satz(String id, String[] teile, float soll) {}
        for (Satz k : List.of(new Satz("fremde:firnpelz", FREMDE, 1f), new Satz("fremde:baerenfell", FREMDE, 0.8f),
                new Satz("fremde:moosfell", FREMDE, 0.4f), new Satz("meadow:fur", MEADOW, 1f))) {
            anziehen(p, k.id, k.teile);
            check(h, Math.abs(Unterkuehlung.fellAnteil(p) - k.soll) < 1e-5, k.id + ": Schutz " + k.soll + ", ist " + Unterkuehlung.fellAnteil(p));
        }
        ausziehen(p);
        for (String id : List.of("fremde:kaelteschutz", "farmersdelight:comfort")) {
            check(h, !Unterkuehlung.warm(p), "Vor " + id + " ist dem Spieler kalt");
            p.addEffect(new MobEffectInstance(effekt(id), 200));
            check(h, Unterkuehlung.warm(p), id + " waermt");
            p.removeAllEffects();
        }
        ServerPlayer q = mock(h);
        for (var paar : List.of(java.util.Map.entry("fremde:unterkuehlung", p), java.util.Map.entry("irons_spellbooks:chilled", q))) {
            ServerPlayer wer = paar.getValue();
            Debuffs.set(wer, DebuffType.UNTERKUEHLUNG, 1f);
            wer.addEffect(new MobEffectInstance(effekt(paar.getKey()), 100));
            float ist = Debuffs.get(wer).get(DebuffType.UNTERKUEHLUNG), soll = 1f + KataklysmenConfig.FROSTBISS_ANSTIEG.get().floatValue();
            check(h, Math.abs(ist - soll) < 0.01f, paar.getKey() + " treibt die Unterkuehlung auf " + soll + ", ist " + ist);
            wer.removeAllEffects();
        }
        BlockPos herd = p.blockPosition().offset(2, 0, 0);
        BlockState an = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("farmersdelight:stove")).defaultBlockState().setValue(BlockStateProperties.LIT, true);
        h.getLevel().setBlock(herd, an, 3);
        check(h, Unterkuehlung.warm(p), "Brennender Herd waermt");
        h.getLevel().setBlock(herd, an.setValue(BlockStateProperties.LIT, false), 3);
        check(h, !Unterkuehlung.warm(p), "Kalter Herd waermt nicht");
        h.getLevel().setBlock(herd, Blocks.AIR.defaultBlockState(), 3);
        Debuffs.set(p, DebuffType.UNTERKUEHLUNG, 2f);
        trinken(p, stapel("farmersdelight:hot_cocoa"));
        check(h, Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG) < 1.9f, "Heisser Kakao waermt auf");
        reset(s);
        h.succeed();
    }

    /** Huete, schwere Ruestung und Hitzeschutz der Fremde, Alkohol aus dem Braumeister und den anderen Brauereien. */
    @GameTest(template = "leer", batch = "kompat_hitze", timeoutTicks = 100)
    public static void kompat_hitze(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        event(s, EventType.ASCHESOMMER);
        ServerPlayer p = mock(h);
        check(h, Hitzschlag.heiss(p) && Math.abs(Hitzschlag.anstiegFaktor(p) - 1) < 1e-6, "Ohne alles: heiss, Faktor 1, ist " + Hitzschlag.anstiegFaktor(p));
        double hut = KataklysmenConfig.SONNENHUT_FAKTOR.get();
        for (String id : List.of("vinery:straw_hat", "beachparty:beach_hat", "fremde:glutfell_helm")) {
            p.setItemSlot(EquipmentSlot.HEAD, stapel(id));
            check(h, Math.abs(Hitzschlag.anstiegFaktor(p) - hut) < 1e-6, id + ": Faktor " + hut + ", ist " + Hitzschlag.anstiegFaktor(p));
        }
        anziehen(p, "fremde:platten", FREMDE);
        check(h, Hitzschlag.anstiegFaktor(p) > 1.5, "Plattenruestung heizt auf, ist " + Hitzschlag.anstiegFaktor(p));
        ausziehen(p);
        p.addEffect(new MobEffectInstance(effekt("fremde:hitzeschutz"), 200));
        check(h, !Hitzschlag.heiss(p), "Hitzeschutz der Fremde wirkt");
        p.removeAllEffects();
        for (String id : List.of("brewmaster:bier", "brewmaster:flasche", "brewmaster:schnaps", "fremde:beer_glimmbraeu", "fremde:whiskey_glutbrand",
                "brewery:beer_wheat"))
            check(h, stapel(id).is(Hitzschlag.ALKOHOL), id + " ist Alkohol");
        check(h, !stapel("fremde:whiskey_frostkorn").is(Hitzschlag.ALKOHOL), "Frostkorn schuetzt vor Hitze und zaehlt nicht als Alkohol");
        Debuffs.set(p, DebuffType.HITZSCHLAG, 1f);
        trinken(p, stapel("brewmaster:bier"));
        float ist = Debuffs.get(p).get(DebuffType.HITZSCHLAG), soll = 1f + KataklysmenConfig.ALKOHOL_ANSTIEG.get().floatValue();
        check(h, Math.abs(ist - soll) < 0.01f, "Bier aus dem Braumeister: Hitzschlag " + soll + ", ist " + ist);
        trinken(p, stapel("vinery:apple_juice"));
        check(h, Debuffs.get(p).get(DebuffType.HITZSCHLAG) < ist - 0.1f, "Apfelsaft kuehlt, ist " + Debuffs.get(p).get(DebuffType.HITZSCHLAG));
        reset(s);
        h.succeed();
    }

    /** Carry On hebt keine Bosse, Teile oder den Bruch auf. */
    @GameTest(template = "leer", batch = "kompat_tragen", timeoutTicks = 100)
    public static void kompat_tragen(GameTestHelper h) {
        TagKey<EntityType<?>> sperre = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("carryon", "entity_blacklist"));
        try {
            // Gegenprobe mit einem Schwein, sonst sagt das Nein bei unseren Wesen nichts aus
            var heben = Class.forName("tschipp.carryon.common.carry.PickupHandler").getMethod("tryPickupEntity", ServerPlayer.class, Entity.class, java.util.function.Function.class);
            var verwaltung = Class.forName("tschipp.carryon.common.carry.CarryOnDataManager");
            for (EntityType<?> t : List.of(EntityType.PIG, ModRegistry.SETZLING.get(), ModRegistry.RISS_EINGANG.get())) {
                ServerPlayer p = mock(h);
                Object daten = verwaltung.getMethod("getCarryData", Player.class).invoke(null, p);
                daten.getClass().getMethod("setKeyPressed", boolean.class).invoke(daten, true);
                verwaltung.getMethod("setCarryData", Player.class, daten.getClass()).invoke(null, p, daten);
                p.tickCount = 40;
                Entity e = t.create(h.getLevel());
                e.moveTo(p.getX() + 1, p.getY(), p.getZ());
                boolean ja = (boolean) heben.invoke(null, p, e, null);
                check(h, ja == (t == EntityType.PIG), t.getDescriptionId() + (ja ? " wurde aufgehoben" : " liess sich nicht aufheben"));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        int n = 0;
        for (var e : BuiltInRegistries.ENTITY_TYPE.entrySet()) {
            if (!e.getKey().location().getNamespace().equals(Kataklysmen.MODID)) continue;
            n++;
            check(h, e.getValue().is(sperre), e.getKey().location() + " darf niemand herumtragen");
        }
        check(h, n >= 17, "Alle Wesen des Mods geprueft, waren " + n);
        h.succeed();
    }
}
