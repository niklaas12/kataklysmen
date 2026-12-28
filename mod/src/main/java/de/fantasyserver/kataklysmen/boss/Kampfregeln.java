package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.arena.Arena;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Schadensregeln aller Bosskaempfe, die nach allen anderen Mods greifen muessen:
 * <ul>
 * <li>Ein Treffer nimmt dem Boss hoechstens {@code trefferHoechstAnteil} seines Lebens und nie mehr als bis zur naechsten
 * Phase. So ueberspringt auch starke Ausruestung keine Phase.</li>
 * <li>Nach dem Sieg nehmen Spieler in der Arena keinen Schaden mehr.</li>
 * </ul>
 * Dazu schreibt die Klasse Schaden und Tode in den {@link KampfBericht}.
 */
public final class Kampfregeln {
    private Kampfregeln() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBossSchaden(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof AufgabenBoss b) || b.level().isClientSide()) return;
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        // Punkte der Lebensanzeige: Darf max_health nicht so gross werden, wie der Boss Leben hat, zaehlt ein Punkt mehrfach
        double je = b.lebenFaktor();
        float roh = (float) (e.getNewDamage() / je), menge = b.begrenze(roh);
        e.setNewDamage(menge);
        if (b.kampf() != null && b.kampf().bericht() != null)
            b.kampf().bericht().schaden(e.getSource().getEntity() instanceof ServerPlayer p ? p : null, menge * je, menge < roh);
    }

    /** Der Sieg steht fest: Lava, Restfeuer, Dornen und Stuerze tun nichts mehr. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onSpielerSchaden(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        BossFight f = Arena.kampf(p.level());
        if (f == null) return;
        if (f.istBesiegt()) e.setCanceled(true);
        // Was seit dem letzten Tick an Schutzherzen nachwuchs, darf diesen Treffer nicht mehr abfangen
        else if (f.bossEntity(p.serverLevel()) instanceof AufgabenBoss b) b.schutzHalten(p);
    }

    @SubscribeEvent
    public static void onSpielerGetroffen(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BossFight f = Arena.kampf(p.level());
        if (f != null && f.bericht() != null) f.bericht().erlitten(p, e.getNewDamage(), e.getSource().getEntity() instanceof AufgabenBoss b ? b.ursache()
                : e.getSource().getEntity() instanceof ServerPlayer ? "spieler" : Diener.ist(e.getSource().getEntity()) ? "diener" : e.getSource().getEntity() != null ? "helfer" : "umgebung_" + e.getSource().getMsgId());
        // Auch ein Treffer, den die Schutzherzen ganz schlucken, reisst eine Wunde
        if (e.getNewDamage() + e.getReduction(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ABSORPTION) > 0 && f != null && !f.istBesiegt()
                && f.bossEntity(p.serverLevel()) instanceof AufgabenBoss b && (e.getSource().getEntity() == b || Diener.ist(e.getSource().getEntity()))) b.verwundet(p, e.getSource().getEntity() != b);
    }

    /** Wunde ({@code stufeWundeHeilung}): Wer gerade getroffen wurde, heilt nur langsam. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSpielerHeilt(net.neoforged.neoforge.event.entity.living.LivingHealEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BossFight f = Arena.kampf(p.level());
        if (f != null && f.bossEntity(p.serverLevel()) instanceof AufgabenBoss b) e.setAmount(b.heilt(p, e.getAmount()));
    }

    /** Sehr spaet: Ein Totem oder ein anderer Mod kann den Tod vorher abbrechen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSpielerTod(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BossFight f = Arena.kampf(p.level());
        if (f != null && f.bericht() != null) f.bericht().tod(p);
    }
}
