package de.fantasyserver.kataklysmen.asche;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.compat.Origins;
import de.fantasyserver.kataklysmen.item.Talisman;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.core.component.DataComponents;

import java.util.List;

/**
 * Debuff Hitzschlag (Abschnitt 5 und 9, ersetzt Durst): steigt im Aschesommer in der Oberwelt ausser im
 * Kolonie-Gebiet (Framework). Ausnahmen (Entscheidung 2026-12-14): im Wasser und ohne Himmelslicht (Hoehlen) kein
 * Anstieg, er baut ab; ohne freien Himmel (Dach, Schatten) Anstieg x{@code hitzeSchattenFaktor}. Der Kuehlstein senkt
 * den Anstieg x{@code kuehlsteinFaktor}, ein Sonnenhut x{@code sonnenhutFaktor}. Schwere Ruestung heizt auf,
 * Feuerresistenz hilft nur teilweise (hoechstens x0,5). Mit Hitzeschutz ({@link #KUEHLT}, Trank der Fremde) steigt er
 * nicht. Kuehlende Getraenke senken eine Stufe, Alkohol verschlechtert. Wirkung: Hunger sinkt schneller, ab der
 * hoechsten Stufe Schaden bis debuffMinLeben.
 */
public final class Hitzschlag {
    public static final TagKey<Item> SCHWERE_RUESTUNG = TagKey.create(Registries.ITEM, Kataklysmen.id("schwere_ruestung"));
    public static final TagKey<Item> KUEHLEND = TagKey.create(Registries.ITEM, Kataklysmen.id("kuehlend"));
    public static final TagKey<Item> SONNENHUT = TagKey.create(Registries.ITEM, Kataklysmen.id("sonnenhut"));
    /** Effekte, solange die der Hitzschlag nicht steigt. */
    public static final TagKey<MobEffect> KUEHLT = TagKey.create(Registries.MOB_EFFECT, Kataklysmen.id("kuehlt"));
    public static final TagKey<Item> ALKOHOL = TagKey.create(Registries.ITEM, Kataklysmen.id("alkohol"));
    private static final ResourceLocation TEMPO = Kataklysmen.id("hitzschlag_tempo");

    private Hitzschlag() {}

    public static int stufe(ServerPlayer p) {
        return Debuffs.stage(p, DebuffType.HITZSCHLAG);
    }

    public static float wert(ServerPlayer p) {
        return Debuffs.get(p).get(DebuffType.HITZSCHLAG);
    }

    /** Teile schwerer Ruestung (0-4). */
    public static int schwereTeile(ServerPlayer p) {
        int n = 0;
        for (EquipmentSlot s : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET))
            if (p.getItemBySlot(s).is(SCHWERE_RUESTUNG)) n++;
        return n;
    }

    /** Bedingung des Anstiegs: nicht im Wasser, kein Hitzeschutz und Himmelslicht am Kopf (keine Hoehle). Sonst baut er ab. */
    public static boolean heiss(ServerPlayer p) {
        if (p.isInWater() || Debuffs.hatEffekt(p, KUEHLT)) return false;
        return p.level().getBrightness(LightLayer.SKY, BlockPos.containing(p.getEyePosition())) > 0;
    }

    /** Faktor auf den Anstieg: schwere Ruestung heizt auf, Feuerresistenz hoechstens x0,5, Schatten und Kuehlstein senken. */
    public static double anstiegFaktor(ServerPlayer p) {
        double f = 1.0 + KataklysmenConfig.SCHWERE_RUESTUNG_PRO_TEIL.get() * schwereTeile(p);
        if (p.hasEffect(MobEffects.FIRE_RESISTANCE)) f *= KataklysmenConfig.FEUERRESISTENZ_FAKTOR.get();
        if (!p.level().canSeeSky(BlockPos.containing(p.getEyePosition()))) f *= KataklysmenConfig.HITZE_SCHATTEN_FAKTOR.get();
        if (Talisman.traegt(p, ModRegistry.KUEHLSTEIN.get())) f *= KataklysmenConfig.KUEHLSTEIN_FAKTOR.get();
        if (p.getItemBySlot(EquipmentSlot.HEAD).is(SONNENHUT)) f *= KataklysmenConfig.SONNENHUT_FAKTOR.get();
        return f;
    }

    /** Kuehlt das Getraenk? Tag kuehlend, bei Traenken nur die Wasserflasche. */
    public static boolean kuehlend(ItemStack s) {
        if (!s.is(KUEHLEND)) return false;
        if (s.is(Items.POTION)) {
            PotionContents c = s.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            return c.is(Potions.WATER);
        }
        return true;
    }

    /** Ein Getraenk wurde ausgetrunken. */
    public static void getrunken(ServerPlayer p, ItemStack s, boolean aschesommer) {
        if (kuehlend(s)) {
            float v = wert(p);
            if (v > 0f) Debuffs.set(p, DebuffType.HITZSCHLAG, v - KataklysmenConfig.KUEHLEND_ABBAU.get().floatValue());
        } else if (s.is(ALKOHOL) && (aschesommer || wert(p) > 0f)) {
            Debuffs.add(p, DebuffType.HITZSCHLAG, KataklysmenConfig.ALKOHOL_ANSTIEG.get().floatValue());
        }
    }

    /** Einmal pro Sekunde: Hunger (oder Verlangsamung ohne Hunger), ab der hoechsten Stufe Schaden. */
    public static void anwenden(ServerPlayer p, long sekunde) {
        int st = stufe(p);
        boolean keinHunger = Origins.hat(p, KataklysmenConfig.KEIN_HUNGER_ORIGINS.get());
        double langsam = keinHunger ? KataklysmenConfig.HITZSCHLAG_LANGSAM.get() * st : 0.0;
        modifier(p.getAttribute(Attributes.MOVEMENT_SPEED), -Math.min(0.9, langsam));
        if (st <= 0 || p.isCreative() || p.isSpectator()) return;
        if (!keinHunger) {
            double hunger = KataklysmenConfig.HITZSCHLAG_HUNGER.get() * st;
            if (Origins.hat(p, KataklysmenConfig.STARKER_HUNGER_ORIGINS.get())) hunger *= KataklysmenConfig.HUNGER_DECKEL.get();
            p.causeFoodExhaustion((float) hunger);
        }
        if (st >= KataklysmenConfig.HITZSCHLAG_SCHADEN_AB.get() && sekunde % KataklysmenConfig.HITZSCHLAG_SCHADEN_SEK.get() == 0)
            Debuffs.hurt(p, p.damageSources().dryOut(), KataklysmenConfig.HITZSCHLAG_SCHADEN.get().floatValue());
    }

    private static void modifier(AttributeInstance a, double wert) {
        if (a == null) return;
        if (Math.abs(wert) < 1e-6) {
            a.removeModifier(TEMPO);
            return;
        }
        AttributeModifier alt = a.getModifier(TEMPO);
        if (alt == null || Math.abs(alt.amount() - wert) > 1e-6)
            a.addOrUpdateTransientModifier(new AttributeModifier(TEMPO, wert, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
