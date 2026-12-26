package de.fantasyserver.kataklysmen.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Beschaffung der Omen (Abschnitt 3): selten in hoeherwertigen Loottruhen und selten von Bossmonstern.
 * <ul>
 * <li>Truhen: Global Loot Modifier {@code kataklysmen:omen_truhe} auf die Loottabellen aus {@code omen.truhen}.
 * Er greift ueber den NeoForge-Hook in {@code LootTable.getRandomItems}, also auch fuer Lootr (fuellt pro Spieler aus
 * derselben Tabelle) und die YUNG-Strukturen (eigene Tabellen, stehen in der Liste).</li>
 * <li>Bosse: Entity-Tag {@code kataklysmen:omen_bosse} (Iron's Spellbooks: Dead King, Tyros) und Apotheosis-Bosse
 * (Persistent Data {@code apoth.boss}, dieselbe Pruefung wie Apotheosis' eigenes Advancement-Praedikat). Nur wenn ein
 * Spieler toetet. Ueber das Drop-Event statt ueber den Loot Modifier, weil Iron's Bosse zusaetzlich Tabellen pro Spieler
 * wuerfeln und das Omen sonst mehrfach gewuerfelt wuerde.</li>
 * </ul>
 * Welches Omen: gleich verteilt unter den fuenf (das Konzept legt keine Gewichte fest).
 */
public final class OmenBeute {
    private OmenBeute() {}

    public static final TagKey<EntityType<?>> BOSSE = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Kataklysmen.MODID, "omen_bosse"));

    /** Persistent-Data-Schluessel, mit dem Apotheosis seine Bosse markiert. */
    public static final String APOTHEOSIS_BOSS = "apoth.boss";

    /** Ein zufaelliges Omen, gleich verteilt. */
    public static ItemStack zufall(RandomSource r) {
        List<OmenItem> alle = new ArrayList<>();
        ModRegistry.OMEN.values().forEach(i -> alle.add(i.get()));
        return new ItemStack(alle.get(r.nextInt(alle.size())));
    }

    /** Steht die Loottabelle in der Truhenliste? */
    public static boolean istOmenTruhe(@Nullable ResourceLocation tabelle) {
        return tabelle != null && KataklysmenConfig.OMEN_TRUHEN.get().contains(tabelle.toString());
    }

    /** Zaehlt dieses Mob als Bossmonster fuer den Omen-Drop? */
    public static boolean istOmenBoss(LivingEntity e) {
        if (e.getType().is(BOSSE)) return true;
        return KataklysmenConfig.OMEN_APOTHEOSIS_BOSSE.get() && e.getPersistentData().contains(APOTHEOSIS_BOSS);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        LivingEntity tot = e.getEntity();
        if (tot.level().isClientSide() || !(e.getSource().getEntity() instanceof Player) || !istOmenBoss(tot)) return;
        if (tot.getRandom().nextDouble() >= KataklysmenConfig.OMEN_BOSS_CHANCE.get()) return;
        e.getDrops().add(new ItemEntity(tot.level(), tot.getX(), tot.getY(), tot.getZ(), zufall(tot.getRandom())));
    }

    /** Global Loot Modifier fuer die Truhen. */
    public static final class Truhe extends LootModifier {
        public static final MapCodec<Truhe> CODEC = RecordCodecBuilder.mapCodec(inst -> codecStart(inst).apply(inst, Truhe::new));

        public Truhe(LootItemCondition[] bedingungen) {
            super(bedingungen);
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> beute, LootContext ctx) {
            if (istOmenTruhe(ctx.getQueriedLootTableId()) && ctx.getRandom().nextDouble() < KataklysmenConfig.OMEN_TRUHEN_CHANCE.get())
                beute.add(zufall(ctx.getRandom()));
            return beute;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }
}
