package de.fantasyserver.kataklysmen.kreatur;

import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Registrierung der zehn Kreaturen samt Werten, Spawnregeln und Spawn-Eiern. Leben und Schaden sind Startwerte. */
public final class Kreaturen {
    private static final DeferredRegister<EntityType<?>> WESEN = DeferredRegister.create(Registries.ENTITY_TYPE, Kataklysmen.MODID);
    private static final DeferredRegister.Items EIER = DeferredRegister.createItems(Kataklysmen.MODID);
    private static final Map<DeferredHolder<EntityType<?>, ? extends EntityType<? extends Kreatur>>, Supplier<AttributeSupplier.Builder>> WERTE = new LinkedHashMap<>();
    private static final List<DeferredItem<Item>> EI = new ArrayList<>();

    public static final DeferredHolder<EntityType<?>, EntityType<Winterkreaturen.Frostling>> FROSTLING =
            art("frostling", Winterkreaturen.Frostling::new, 0.6f, 1.1f, 0xDCEBF2, 0x2FB3CF, false, () -> Kreatur.werte(14, 3, 0.29, 0));
    public static final DeferredHolder<EntityType<?>, EntityType<Winterkreaturen.Eiskoloss>> EISKOLOSS =
            art("eiskoloss", Winterkreaturen.Eiskoloss::new, 1.7f, 2.5f, 0x7FB9D6, 0xFFFFFF, false, () -> Kreatur.werte(60, 9, 0.2, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.STEP_HEIGHT, 1));
    public static final DeferredHolder<EntityType<?>, EntityType<Aschekreaturen.Schlackenkrabbler>> SCHLACKENKRABBLER =
            art("schlackenkrabbler", Aschekreaturen.Schlackenkrabbler::new, 1.1f, 0.8f, 0x3D3438, 0xFF8F2A, true, () -> Kreatur.werte(22, 4, 0.27, 16).add(Attributes.KNOCKBACK_RESISTANCE, 0.4));
    public static final DeferredHolder<EntityType<?>, EntityType<Aschekreaturen.Aschengeist>> ASCHENGEIST =
            art("aschengeist", Aschekreaturen.Aschengeist::new, 0.7f, 2.0f, 0x6B6467, 0xFFC04A, true, () -> Kreatur.werte(24, 6, 0.26, 0));
    public static final DeferredHolder<EntityType<?>, EntityType<Sturmkreaturen.Boeenwicht>> BOEENWICHT =
            art("boeenwicht", Sturmkreaturen.Boeenwicht::new, 0.8f, 1.3f, 0xC9D6DE, 0x2F7BF0, false, () -> Kreatur.werte(18, 3, 0.31, 0));
    public static final DeferredHolder<EntityType<?>, EntityType<Sturmkreaturen.Donnerwidder>> DONNERWIDDER =
            art("donnerwidder", Sturmkreaturen.Donnerwidder::new, 1.3f, 1.5f, 0x59707F, 0x5F9D90, false, () -> Kreatur.werte(44, 7, 0.24, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.STEP_HEIGHT, 1.1));
    public static final DeferredHolder<EntityType<?>, EntityType<Wucherkreaturen.Dornenlauerer>> DORNENLAUERER =
            art("dornenlauerer", Wucherkreaturen.Dornenlauerer::new, 0.85f, 1.0f, 0x5F8F3A, 0xEE6F9D, false, () -> Kreatur.werte(20, 5, 0.3, 0));
    public static final DeferredHolder<EntityType<?>, EntityType<Wucherkreaturen.Sporenspeier>> SPORENSPEIER =
            art("sporenspeier", Wucherkreaturen.Sporenspeier::new, 0.95f, 1.8f, 0xA9B84A, 0xEE6F9D, false, () -> Kreatur.werte(26, 3, 0.2, 2));
    public static final DeferredHolder<EntityType<?>, EntityType<Nachtkreaturen.Lichtfresser>> LICHTFRESSER =
            art("lichtfresser", Nachtkreaturen.Lichtfresser::new, 0.9f, 0.7f, 0x4A3870, 0xFFE9A8, false, () -> Kreatur.werte(12, 3, 0.25, 0).add(Attributes.FLYING_SPEED, 0.6));
    public static final DeferredHolder<EntityType<?>, EntityType<Nachtkreaturen.Finsterling>> FINSTERLING =
            art("finsterling", Nachtkreaturen.Finsterling::new, 0.75f, 2.85f, 0x171126, 0xC99BFF, false, () -> Kreatur.werte(36, 7, Nachtkreaturen.Finsterling.TEMPO, 2).add(Attributes.STEP_HEIGHT, 1));

    public static final DeferredHolder<EntityType<?>, EntityType<Wurfgeschoss>> WURF = WESEN.register("wurfgeschoss",
            () -> EntityType.Builder.<Wurfgeschoss>of(Wurfgeschoss::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(4).updateInterval(10).noSummon()
                    .build(Kataklysmen.MODID + ":wurfgeschoss"));

    private Kreaturen() {}

    private static <T extends Kreatur> DeferredHolder<EntityType<?>, EntityType<T>> art(String name, EntityType.EntityFactory<T> neu, float breit, float hoch, int farbe, int flecken,
                                                                                       boolean feuerfest, Supplier<AttributeSupplier.Builder> werte) {
        DeferredHolder<EntityType<?>, EntityType<T>> h = WESEN.register(name, () -> {
            EntityType.Builder<T> b = EntityType.Builder.of(neu, MobCategory.MONSTER).sized(breit, hoch).eyeHeight(hoch * 0.8f).clientTrackingRange(8);
            return (feuerfest ? b.fireImmune() : b).build(Kataklysmen.MODID + ":" + name);
        });
        WERTE.put(h, werte);
        EI.add(EIER.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(h, farbe, flecken, new Item.Properties())));
        return h;
    }

    /** Alle Arten, zum Anmelden der Renderer und fuer die Tests. */
    public static Iterable<DeferredHolder<EntityType<?>, ? extends EntityType<? extends Kreatur>>> alle() {
        return WERTE.keySet();
    }

    public static void register(IEventBus bus) {
        WESEN.register(bus);
        EIER.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> WERTE.forEach((t, w) -> e.put(t.get(), w.get().build())));
        bus.addListener((RegisterSpawnPlacementsEvent e) -> WERTE.keySet().forEach(t -> platz(e, t.get())));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS || e.getTabKey().location().equals(Kataklysmen.id("main"))) EI.forEach(i -> e.accept(i.get()));
        });
    }

    /** Wie dunkel es sein muss, entscheidet EventMobs. */
    private static <T extends Kreatur> void platz(RegisterSpawnPlacementsEvent e, EntityType<T> t) {
        e.register(t, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
