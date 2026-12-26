package de.fantasyserver.kataklysmen.winter;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.compat.Origins;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.item.Talisman;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Debuff Unterkuehlung (Abschnitt 9, Ewiger Winter): Kuehl, Kalt, Unterkuehlt, Erfrierung.
 * <ul>
 * <li>Wirkung je Stufe: Hunger, ab Stufe 2 Verlangsamung, ab {@code sprintGesperrtAb} kein Sprinten. Iron's
 * {@code cast_time_reduction} sinkt je Stufe (hoechstens 3 Stufen), ab Erfrierung kann ein Zauber verpuffen
 * (siehe {@link EwigerWinter}). Pfeile streuen mehr. Die beste Ruestung haelt nicht warm.</li>
 * <li>Origins ohne Hunger (Automaton): Hunger wird durch Verlangsamung ersetzt. Origins mit starkem Hunger: Hunger
 * gedeckelt.</li>
 * <li>Gegenmittel: Waermequellen in der Naehe, brennen, ein waermender Effekt ({@link #WAERMT}: Wohlbehagen nach einer
 * warmen Mahlzeit, Kaelteschutz der Fremde), kurz nach einem Feuer-Zauber (die Unterkuehlung baut dann ab).
 * Fellkleidung in drei Staerken wie in der Fremde und der Waermestein senken den Anstieg.</li>
 * <li>Kalte Bisse ({@link #FROSTBISS}, z. B. vom Frostwolf) treiben sie im Ewigen Winter zusaetzlich hoch.</li>
 * </ul>
 */
public final class Unterkuehlung {
    public static final TagKey<Block> WAERMEQUELLE = TagKey.create(Registries.BLOCK, Kataklysmen.id("waermequelle"));
    /** Warme Kleidung, Schutz je Teil 0,25 / 0,2 / 0,1 (Stufen der Fremde: Firnpelz, Baerenfell, Moosfell). */
    public static final TagKey<Item> FELLKLEIDUNG = TagKey.create(Registries.ITEM, Kataklysmen.id("fellkleidung"));
    public static final TagKey<Item> FELLKLEIDUNG_MITTEL = TagKey.create(Registries.ITEM, Kataklysmen.id("fellkleidung_mittel"));
    public static final TagKey<Item> FELLKLEIDUNG_LEICHT = TagKey.create(Registries.ITEM, Kataklysmen.id("fellkleidung_leicht"));
    /** Effekte, solange die einem warm ist. */
    public static final TagKey<MobEffect> WAERMT = TagKey.create(Registries.MOB_EFFECT, Kataklysmen.id("waermt"));
    /** Kaelte-Effekte aus Angriffen: Jeder neue Biss treibt die Unterkuehlung im Ewigen Winter hoch. */
    public static final TagKey<MobEffect> FROSTBISS = TagKey.create(Registries.MOB_EFFECT, Kataklysmen.id("frostbiss"));
    /** Mindestens so viele Ticks zwischen zwei gewerteten Bissen, damit ein Rudel nicht alles auf einmal bringt. */
    private static final int BISS_PAUSE = 60;
    public static final TagKey<Item> WARME_MAHLZEIT = TagKey.create(Registries.ITEM, Kataklysmen.id("warme_mahlzeit"));
    private static final ResourceLocation TEMPO = Kataklysmen.id("unterkuehlung_tempo");
    private static final ResourceLocation ZAUBER = Kataklysmen.id("unterkuehlung_zauber");

    private static final ResourceLocation CAST_TIME = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "cast_time_reduction");

    /** Warm bis (Spielzeit in Ticks), z. B. nach einem Feuer-Zauber. Nur im Arbeitsspeicher. */
    private static final Map<UUID, Long> WARM_BIS = new HashMap<>();
    private static final Map<UUID, Long> LETZTER_BISS = new HashMap<>();

    private Unterkuehlung() {}

    public static int stufe(ServerPlayer p) {
        return Debuffs.stage(p, DebuffType.UNTERKUEHLUNG);
    }

    // ------------------------------------------------------------------ Gegenmittel

    /** Ist dem Spieler gerade warm? Dann steigt die Unterkuehlung nicht, sie baut ab. */
    public static boolean warm(ServerPlayer p) {
        if (p.isOnFire() || p.isInLava()) return true;
        Long bis = WARM_BIS.get(p.getUUID());
        if (bis != null && p.level().getGameTime() < bis) return true;
        return Debuffs.hatEffekt(p, WAERMT) || waermequelle(p);
    }

    /** Waermequelle (Block-Tag waermequelle, brennend) im Umkreis. */
    public static boolean waermequelle(ServerPlayer p) {
        int r = KataklysmenConfig.WAERMEQUELLE_RADIUS.get();
        if (r <= 0) return false;
        BlockPos c = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            BlockState s = p.level().getBlockState(pos);
            if (!s.is(WAERMEQUELLE)) continue;
            if (s.hasProperty(BlockStateProperties.LIT) && !s.getValue(BlockStateProperties.LIT)) continue;
            return true;
        }
        return false;
    }

    /** Kurz warm, z. B. nach einem Feuer-Zauber. */
    public static void waermen(ServerPlayer p, int sekunden) {
        WARM_BIS.put(p.getUUID(), p.level().getGameTime() + sekunden * 20L);
    }

    /** Anteil der warmen Kleidung (0-1), das Teil zaehlt mit seiner staerksten Stufe. */
    public static float fellAnteil(ServerPlayer p) {
        float a = 0f;
        for (EquipmentSlot s : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            ItemStack t = p.getItemBySlot(s);
            a += t.is(FELLKLEIDUNG) ? 0.25f : t.is(FELLKLEIDUNG_MITTEL) ? 0.2f : t.is(FELLKLEIDUNG_LEICHT) ? 0.1f : 0f;
        }
        return a;
    }

    /** Kalter Biss: im Ewigen Winter steigt die Unterkuehlung sofort ein Stueck, gemindert durch Kleidung und Waermestein. */
    public static void gebissen(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || Debuffs.hatEffekt(p, WAERMT)) return;
        long jetzt = p.level().getGameTime();
        Long zuletzt = LETZTER_BISS.get(p.getUUID());
        if (zuletzt != null && jetzt - zuletzt < BISS_PAUSE) return;
        LETZTER_BISS.put(p.getUUID(), jetzt);
        Debuffs.add(p, DebuffType.UNTERKUEHLUNG, (float) (KataklysmenConfig.FROSTBISS_ANSTIEG.get() * anstiegFaktor(p)));
    }

    /** Faktor auf den Anstieg: Fellkleidung und Waermestein schuetzen teilweise. */
    public static double anstiegFaktor(ServerPlayer p) {
        double f = 1.0 - KataklysmenConfig.FELL_SCHUTZ.get() * fellAnteil(p);
        if (Talisman.traegt(p, ModRegistry.WAERMESTEIN.get())) f *= KataklysmenConfig.WAERMESTEIN_FAKTOR.get();
        return Math.max(0.0, f);
    }

    /** Eine warme Mahlzeit senkt die Unterkuehlung. */
    public static void mahlzeit(ServerPlayer p) {
        float v = Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG);
        if (v > 0f) Debuffs.set(p, DebuffType.UNTERKUEHLUNG, v - KataklysmenConfig.WARME_MAHLZEIT_ABBAU.get().floatValue());
    }

    // ------------------------------------------------------------------ Wirkung je Stufe

    /** Einmal pro Sekunde: Verlangsamung, Hunger, Zauber. Gilt auch nach dem Event, solange die Stufe abbaut. */
    public static void anwenden(ServerPlayer p) {
        int st = stufe(p);
        boolean keinHunger = hatOrigin(p, KataklysmenConfig.KEIN_HUNGER_ORIGINS.get());
        double langsam = KataklysmenConfig.UNTERKUEHLUNG_LANGSAM.get() * Math.max(0, st - 1);
        if (keinHunger) langsam += KataklysmenConfig.UNTERKUEHLUNG_LANGSAM.get() * 0.5 * st;
        modifier(p.getAttribute(Attributes.MOVEMENT_SPEED), TEMPO, -Math.min(0.9, langsam), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (st > 0 && !keinHunger && !p.isCreative()) {
            double hunger = KataklysmenConfig.UNTERKUEHLUNG_HUNGER.get() * st;
            if (hatOrigin(p, KataklysmenConfig.STARKER_HUNGER_ORIGINS.get())) hunger *= KataklysmenConfig.HUNGER_DECKEL.get();
            p.causeFoodExhaustion((float) hunger);
        }
        castTime().ifPresent(h -> modifier(p.getAttribute(h), ZAUBER, -KataklysmenConfig.ZAUBER_LANGSAMER_PRO_STUFE.get() * Math.min(3, st),
                AttributeModifier.Operation.ADD_VALUE));
    }

    public static boolean sprintGesperrt(int stufe) {
        return stufe >= KataklysmenConfig.SPRINT_GESPERRT_AB.get();
    }

    private static void modifier(AttributeInstance a, ResourceLocation id, double wert, AttributeModifier.Operation op) {
        if (a == null) return;
        if (Math.abs(wert) < 1e-6) {
            a.removeModifier(id);
            return;
        }
        AttributeModifier alt = a.getModifier(id);
        if (alt == null || Math.abs(alt.amount() - wert) > 1e-6) a.addOrUpdateTransientModifier(new AttributeModifier(id, wert, op));
    }

    private static boolean hatOrigin(ServerPlayer p, List<? extends String> ids) {
        if (ids.isEmpty()) return false;
        for (ResourceLocation id : Origins.originsOf(p)) if (ids.contains(id.toString())) return true;
        return false;
    }


    static Optional<Holder.Reference<Attribute>> castTime() {
        return BuiltInRegistries.ATTRIBUTE.getHolder(CAST_TIME);
    }

    static void vergessen(UUID id) {
        WARM_BIS.remove(id);
        LETZTER_BISS.remove(id);
    }
}
