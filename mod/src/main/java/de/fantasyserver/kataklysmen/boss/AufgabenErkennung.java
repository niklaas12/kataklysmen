package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Erkennung der fuenf Aufgaben (Abschnitt 16.3) mit Vanilla-Mitteln. Iron's Spellbooks zaehlt ueber dieselben
 * Events (Schaden mit seinen Schadensarten, Effekte, Heilung, entfernte Effekte bei {@code cleanse}).
 * Was genau zaehlt, legt jeder Boss ueber {@link KataklysmusBoss} fest.
 * <ul>
 * <li>Blocken: Schild-Block-Event gegen den Boss (Ausweichloesung laut Abschnitt 12: Schadenszustand).</li>
 * <li>Debuffen: Effekt auf dem Boss, dessen Quelle ein Spieler ist, oder ein passender Treffer.</li>
 * <li>Buffen: Heilung des Ziels, ein entfernter schaedlicher Effekt (cleanse, Milch) oder ein passender neuer Buff.</li>
 * <li>Fernkampf: Treffer aus mindestens fernkampfMinAbstand, fuer Pfeile und Zauber gleich.</li>
 * <li>Nahkampf: direkte Quelle ist der Spieler, kein Projektil, hoechstens nahkampfMaxAbstand.</li>
 * </ul>
 * Beschwoerungen und Tiere ersetzen keine Aufgabe: Gezaehlt wird nur, was von einem Spieler kommt.
 */
public final class AufgabenErkennung {
    private AufgabenErkennung() {}

    /** Effekt, der gerade entfernt wird (waehrend des Remove-Events), und an wem. */
    @Nullable private static LivingEntity entferntAn;
    @Nullable private static Holder<MobEffect> entfernterEffekt;

    /**
     * Wird der Effekt gerade an diesem Spieler entfernt (Milch, cleanse)? Dann darf ein Erfolg ihn nicht noch einmal
     * entfernen: Milch entfernt alle Effekte in einer Schleife, ein zweites removeEffect bricht sie ab.
     */
    public static boolean wirdEntfernt(LivingEntity e, Holder<MobEffect> effekt) {
        return entferntAn == e && entfernterEffekt != null && entfernterEffekt.value() == effekt.value();
    }

    @Nullable
    private static KataklysmusBoss boss(@Nullable BossFight f, Entity bezug) {
        if (f == null || !(bezug.level() instanceof ServerLevel l)) return null;
        return f.bossEntity(l) instanceof KataklysmusBoss kb ? kb : null;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onShieldBlock(LivingShieldBlockEvent e) {
        if (!e.getBlocked() || !(e.getEntity() instanceof ServerPlayer p)) return;
        BossFight f = Arena.kampf(p.level());
        if (f != null && f.istBoss(e.getDamageSource().getEntity())) f.beitrag(Aufgabe.BLOCKEN, p);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onEffect(MobEffectEvent.Added e) {
        LivingEntity target = e.getEntity();
        BossFight f = Arena.kampf(target.level());
        if (f == null) return;
        var effekt = e.getEffectInstance().getEffect();
        if (f.istBoss(target)) {
            if (effekt.value().getCategory() != MobEffectCategory.HARMFUL) return;
            KataklysmusBoss kb = boss(f, target);
            if (e.getEffectSource() instanceof ServerPlayer p && (kb == null || kb.zaehltDebuffEffekt(effekt))) f.beitrag(Aufgabe.DEBUFFEN, p);
        } else if (target instanceof ServerPlayer p && effekt.value().getCategory() == MobEffectCategory.BENEFICIAL) {
            KataklysmusBoss kb = boss(f, target);
            if (kb != null && kb.zaehltBuffEffekt(p, effekt)) f.beitrag(Aufgabe.BUFFEN, p);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onEffectRemoved(MobEffectEvent.Remove e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) return;
        BossFight f = Arena.kampf(p.level());
        if (f == null) return;
        KataklysmusBoss kb = boss(f, p);
        if (kb != null && !kb.zaehltEntfernterEffekt(p, e.getEffect())) return;
        LivingEntity vorAn = entferntAn;
        Holder<MobEffect> vorEffekt = entfernterEffekt;
        entferntAn = p;
        entfernterEffekt = e.getEffect();
        try {
            f.beitrag(Aufgabe.BUFFEN, p);
        } finally {
            entferntAn = vorAn;
            entfernterEffekt = vorEffekt;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBossHit(LivingIncomingDamageEvent e) {
        LivingEntity target = e.getEntity();
        BossFight f = Arena.kampf(target.level());
        if (f == null || !f.istBoss(target)) return;
        DamageSource s = e.getSource();
        if (!(s.getEntity() instanceof ServerPlayer p)) return;
        KataklysmusBoss kb = boss(f, target);
        double dist = Math.sqrt(target.getBoundingBox().distanceToSqr(p.position()));
        boolean direkt = s.getDirectEntity() == p && !s.is(DamageTypeTags.IS_PROJECTILE);
        if (direkt && dist <= KataklysmenConfig.NAHKAMPF_MAX_ABSTAND.get()) {
            if (kb == null || kb.zaehltTreffer(Aufgabe.NAHKAMPF, target, s)) f.beitrag(Aufgabe.NAHKAMPF, p);
        } else if (dist >= KataklysmenConfig.FERNKAMPF_MIN_ABSTAND.get()) {
            if (kb == null || kb.zaehltTreffer(Aufgabe.FERNKAMPF, target, s)) f.beitrag(Aufgabe.FERNKAMPF, p);
        }
        if (kb != null && kb.zaehltDebuffTreffer(s)) f.beitrag(Aufgabe.DEBUFFEN, p);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHeal(LivingHealEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0) return;
        BossFight f = Arena.kampf(p.level());
        if (f == null) return;
        KataklysmusBoss kb = boss(f, p);
        if (kb == null || kb.zaehltHeilung()) f.beitrag(Aufgabe.BUFFEN, p);
    }
}
