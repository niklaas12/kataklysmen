package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.RissEntity;
import de.fantasyserver.kataklysmen.item.SturmAmulett;
import de.fantasyserver.kataklysmen.winter.EingefrorenEffect;
import de.fantasyserver.kataklysmen.winter.WinterherzEntity;
import de.fantasyserver.kataklysmen.winter.WinterherzTeil;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArm;
import de.fantasyserver.kataklysmen.sturm.SturmaugeEntity;
import de.fantasyserver.kataklysmen.sturm.UeberladenEffect;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffData;
import de.fantasyserver.kataklysmen.item.OmenItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

public final class ModRegistry {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Kataklysmen.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Kataklysmen.MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Kataklysmen.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Kataklysmen.MODID);
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Kataklysmen.MODID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Kataklysmen.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Kataklysmen.MODID);
    public static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.loot.IGlobalLootModifier>> LOOT_MODIFIER =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Kataklysmen.MODID);

    static {
        LOOT_MODIFIER.register("omen_truhe", () -> de.fantasyserver.kataklysmen.item.OmenBeute.Truhe.CODEC);
    }

    /** Omen je Event (Abschnitt 3): winter_omen, sommer_omen, herbst_omen, fruehlings_omen, nacht_omen. Platzhalter-Texturen. */
    public static final Map<EventType, DeferredItem<OmenItem>> OMEN = new EnumMap<>(EventType.class);

    static {
        omen(EventType.EWIGER_WINTER, "winter_omen");
        omen(EventType.ASCHESOMMER, "sommer_omen");
        omen(EventType.STURMFRONT, "herbst_omen");
        omen(EventType.WUCHERUNG, "fruehlings_omen");
        omen(EventType.EWIGE_NACHT, "nacht_omen");
    }

    /** Material je Event (Abschnitt 5), Drop im laufenden Event und Zutat der Gegenmittel. Platzhalter-Texturen. */
    public static final Map<EventType, DeferredItem<de.fantasyserver.kataklysmen.item.EventMaterial.MaterialItem>> MATERIAL = new EnumMap<>(EventType.class);

    static {
        material(EventType.STURMFRONT, "sturmglas");
        material(EventType.EWIGER_WINTER, "frostkristall");
        material(EventType.ASCHESOMMER, "glutasche");
        material(EventType.WUCHERUNG, "wuchersporen");
        material(EventType.EWIGE_NACHT, "schattenstaub");
    }

    private static void material(EventType type, String name) {
        MATERIAL.put(type, ITEMS.register(name, () -> new de.fantasyserver.kataklysmen.item.EventMaterial.MaterialItem(new Item.Properties().rarity(Rarity.UNCOMMON))));
    }

    private static void omen(EventType type, String name) {
        OMEN.put(type, ITEMS.register(name, () -> new OmenItem(type, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC))));
    }

    /** Eingang in der Oberwelt. noSave(): wird nie gespeichert, die Position steht in CataclysmData. */
    public static final DeferredHolder<EntityType<?>, EntityType<RissEntity>> RISS_EINGANG = ENTITIES.register("riss_eingang",
            () -> EntityType.Builder.<RissEntity>of(RissEntity::new, MobCategory.MISC)
                    .sized(3.0f, 7.0f).clientTrackingRange(16).updateInterval(20).noSave().fireImmune()
                    .build("kataklysmen:riss_eingang"));

    // ---------------------------------------------------------------- Sturmfront (M2)

    /** Sturm-Amulett im Curios-Slot necklace (Tag curios:necklace). Platzhalter-Textur. */
    public static final DeferredItem<SturmAmulett> STURM_AMULETT = ITEMS.register("sturm_amulett",
            () -> new SturmAmulett(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /** Boss Das Sturmauge (GeckoLib). Nie gespeichert: Die Arena wird beim Start geloescht, der Kampf beginnt neu. */
    public static final DeferredHolder<EntityType<?>, EntityType<SturmaugeEntity>> STURMAUGE = ENTITIES.register("sturmauge",
            () -> EntityType.Builder.<SturmaugeEntity>of(SturmaugeEntity::new, MobCategory.MONSTER)
                    .sized(5.0f, 5.0f).clientTrackingRange(16).updateInterval(1).noSave().fireImmune()
                    .build("kataklysmen:sturmauge"));

    /** Wolkenarm des Sturmauges (Teil-Entity, endet mit dem Boss). */
    public static final DeferredHolder<EntityType<?>, EntityType<SturmaugeArm>> STURMAUGE_ARM = ENTITIES.register("sturmauge_arm",
            () -> EntityType.Builder.<SturmaugeArm>of(SturmaugeArm::new, MobCategory.MISC)
                    .sized(2.0f, 1.5f).clientTrackingRange(16).updateInterval(1).noSave().fireImmune()
                    .build("kataklysmen:sturmauge_arm"));

    /** Ueberladen: Zustand der Aufgabe Buffen beim Sturmauge, als MobEffect, damit cleanse und Milch ihn aufheben. */
    public static final DeferredHolder<MobEffect, UeberladenEffect> UEBERLADEN = EFFECTS.register("ueberladen", UeberladenEffect::new);

    /** Client-Partikel der Sturmfront: schraeger Regen und Nebelbaenke. Platzhalter-Texturen. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> REGEN = PARTICLES.register("regen", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> NEBEL = PARTICLES.register("nebel", () -> new SimpleParticleType(true));

    /** Platzhalter-Sounds (zeigen in sounds.json auf Vanilla-Dateien, bis die eigenen Sounds entstehen). */
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_STURM_WIND = sound("sturm.wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_DONNER_FERN = sound("sturm.donner_fern");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Kataklysmen.id(name)));
    }

    // ---------------------------------------------------------------- Ewiger Winter (M3)

    /** Talismane (Tag curios:charm): Waermestein (Ewiger Winter), Kuehlstein (Aschesommer), Schattenfaenger (Ewige Nacht). */
    public static final DeferredItem<de.fantasyserver.kataklysmen.item.Talisman> WAERMESTEIN = ITEMS.register("waermestein",
            () -> new de.fantasyserver.kataklysmen.item.Talisman(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<de.fantasyserver.kataklysmen.item.Talisman> KUEHLSTEIN = ITEMS.register("kuehlstein",
            () -> new de.fantasyserver.kataklysmen.item.Talisman(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<de.fantasyserver.kataklysmen.item.Talisman> TRAUMFAENGER = ITEMS.register("traumfaenger",
            () -> new de.fantasyserver.kataklysmen.item.Talisman(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /** Boss Das Winterherz (GeckoLib), nie gespeichert. */
    public static final DeferredHolder<EntityType<?>, EntityType<WinterherzEntity>> WINTERHERZ = ENTITIES.register("winterherz",
            () -> EntityType.Builder.<WinterherzEntity>of(WinterherzEntity::new, MobCategory.MONSTER)
                    .sized(3.5f, 6.5f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("kataklysmen:winterherz"));

    /** Teile des Winterherzens: Frostsaeule, Eisader, Kernsplitter (enden mit dem Boss). */
    public static final DeferredHolder<EntityType<?>, EntityType<WinterherzTeil>> WINTERHERZ_SAEULE = teil("winterherz_saeule", 1.6f, 5.0f);
    public static final DeferredHolder<EntityType<?>, EntityType<WinterherzTeil>> WINTERHERZ_ADER = teil("winterherz_ader", 1.0f, 2.5f);
    public static final DeferredHolder<EntityType<?>, EntityType<WinterherzTeil>> WINTERHERZ_SPLITTER = teil("winterherz_splitter", 1.0f, 1.0f);

    private static DeferredHolder<EntityType<?>, EntityType<WinterherzTeil>> teil(String name, float b, float h) {
        return ENTITIES.register(name, () -> EntityType.Builder.<WinterherzTeil>of(WinterherzTeil::new, MobCategory.MISC)
                .sized(b, h).clientTrackingRange(16).updateInterval(1).noSave()
                .build("kataklysmen:" + name));
    }

    /** Eingefroren: Zustand der Aufgabe Buffen beim Winterherz, als MobEffect (cleanse, Milch). */
    public static final DeferredHolder<MobEffect, EingefrorenEffect> EINGEFROREN = EFFECTS.register("eingefroren", EingefrorenEffect::new);

    /** Client-Partikel des Ewigen Winters: waagrechte Schneeflocken, Verwehungen, Atemwolken. Platzhalter-Texturen. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SCHNEE = PARTICLES.register("schnee", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ATEM = PARTICLES.register("atem", () -> new SimpleParticleType(false));

    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_WINTER_WIND = sound("winter.wind");

    // ---------------------------------------------------------------- Aschesommer (M4)

    /** Brackwasser aus offenem Wasser im Aschesommer, muss abgekocht werden (Ofen, Lagerfeuer). Platzhalter-Texturen. */
    public static final DeferredItem<Item> BRACKWASSER = ITEMS.register("brackwasser", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> BRACKWASSER_EIMER = ITEMS.register("brackwasser_eimer", () -> new Item(new Item.Properties().stacksTo(1)));

    /** Boss Der Glutfuerst (GeckoLib), nie gespeichert, feuerfest (Schule Feuer). */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.asche.GlutfuerstEntity>> GLUTFUERST = ENTITIES.register("glutfuerst",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.asche.GlutfuerstEntity>of(de.fantasyserver.kataklysmen.asche.GlutfuerstEntity::new, MobCategory.MONSTER)
                    .sized(2.4f, 5.5f).clientTrackingRange(16).updateInterval(1).noSave().fireImmune()
                    .build("kataklysmen:glutfuerst"));

    /** Sichtbare Teile der Boss-Angriffe (Geschosse, Stacheln, Truemmer), nur Bild. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.boss.EffektEntity>> EFFEKT = ENTITIES.register("effekt",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.boss.EffektEntity>of(de.fantasyserver.kataklysmen.boss.EffektEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).noSave().noSummon().fireImmune()
                    .build("kataklysmen:effekt"));

    /** Client-Partikel des Aschesommers: Ascheregen, Hitzeflimmern, Dampf ueber Wasser. Platzhalter-Texturen. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ASCHE = PARTICLES.register("asche", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLIMMERN = PARTICLES.register("flimmern", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DAMPF = PARTICLES.register("dampf", () -> new SimpleParticleType(false));

    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_ASCHE_WIND = sound("asche.wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_ZIKADEN = sound("asche.zikaden");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_FEUER = sound("asche.feuer");

    // ---------------------------------------------------------------- Wucherung (M5)

    /** Pollenmaske im Curios-Slot head (Tag curios:head) und Raeucherwerk. Platzhalter-Texturen. */
    public static final DeferredItem<de.fantasyserver.kataklysmen.item.Pollenmaske> POLLENMASKE = ITEMS.register("pollenmaske",
            () -> new de.fantasyserver.kataklysmen.item.Pollenmaske(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<de.fantasyserver.kataklysmen.item.Raeucherwerk> RAEUCHERWERK = ITEMS.register("raeucherwerk",
            () -> new de.fantasyserver.kataklysmen.item.Raeucherwerk(new Item.Properties().stacksTo(16)));

    /** Festgehalten (Ranken, Wurzelnetz) und Raeucherduft als MobEffects. */
    public static final DeferredHolder<MobEffect, de.fantasyserver.kataklysmen.wucherung.FestgehaltenEffect> FESTGEHALTEN =
            EFFECTS.register("festgehalten", de.fantasyserver.kataklysmen.wucherung.FestgehaltenEffect::new);
    public static final DeferredHolder<MobEffect, de.fantasyserver.kataklysmen.wucherung.RaeucherduftEffect> RAEUCHERDUFT =
            EFFECTS.register("raeucherduft", de.fantasyserver.kataklysmen.wucherung.RaeucherduftEffect::new);

    /** Ranken und Wurzeln: Ranke, Dornenranke (Event und Dornenzonen), Wurzel und Wurzelknoten (Urwuchs). Nie gespeichert. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.wucherung.RankeEntity>> RANKE = ranke("ranke", 0.8f, 2.0f);
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.wucherung.RankeEntity>> DORNEN = ranke("dornen", 1.0f, 1.0f);
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.wucherung.RankeEntity>> WURZEL = ranke("wurzel", 0.9f, 2.0f);
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.wucherung.RankeEntity>> WURZELKNOTEN = ranke("wurzelknoten", 1.4f, 1.4f);

    private static DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.wucherung.RankeEntity>> ranke(String name, float b, float h) {
        return ENTITIES.register(name, () -> EntityType.Builder.<de.fantasyserver.kataklysmen.wucherung.RankeEntity>of(de.fantasyserver.kataklysmen.wucherung.RankeEntity::new, MobCategory.MISC)
                .sized(b, h).clientTrackingRange(10).updateInterval(5).noSave()
                .build("kataklysmen:" + name));
    }

    /** Boss Der Urwuchs (GeckoLib), nie gespeichert. Waechst in Phase 2 ueber das Attribut scale. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.wucherung.UrwuchsEntity>> URWUCHS = ENTITIES.register("urwuchs",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.wucherung.UrwuchsEntity>of(de.fantasyserver.kataklysmen.wucherung.UrwuchsEntity::new, MobCategory.MONSTER)
                    .sized(3.0f, 6.5f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("kataklysmen:urwuchs"));

    /** Schlagranke des Urwuchses, nie gespeichert, endet mit dem Boss. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.wucherung.UrwuchsRanke>> URWUCHS_RANKE = ENTITIES.register("urwuchs_ranke",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.wucherung.UrwuchsRanke>of(de.fantasyserver.kataklysmen.wucherung.UrwuchsRanke::new, MobCategory.MISC)
                    .sized(1.3f, 5.6f).clientTrackingRange(16).updateInterval(2).noSave()
                    .build("kataklysmen:urwuchs_ranke"));

    /** Setzling des Urwuchses, nie gespeichert, endet mit dem Boss. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.wucherung.SetzlingEntity>> SETZLING = ENTITIES.register("setzling",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.wucherung.SetzlingEntity>of(de.fantasyserver.kataklysmen.wucherung.SetzlingEntity::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.0f).clientTrackingRange(10).noSave()
                    .build("kataklysmen:setzling"));

    /** Client-Partikel der Wucherung: leuchtende Sporen, Leuchtpartikel ueber Pflanzen, gelbe Pollen. Platzhalter-Texturen. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPOREN = PARTICLES.register("sporen", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LEUCHTEN = PARTICLES.register("leuchten", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> POLLEN = PARTICLES.register("pollen", () -> new SimpleParticleType(true));

    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_SUMMEN = sound("wucherung.summen");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_RASCHELN = sound("wucherung.rascheln");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_KNACKEN = sound("wucherung.knacken");

    // ---------------------------------------------------------------- Ewige Nacht (M6)

    /** Boss Der Lichtschlinger (GeckoLib), nie gespeichert. Waechst mit dem gefressenen Licht ueber das Attribut scale. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity>> LICHTSCHLINGER = ENTITIES.register("lichtschlinger",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity>of(de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity::new, MobCategory.MONSTER)
                    .sized(1.6f, 5.0f).clientTrackingRange(16).updateInterval(1).noSave()
                    .build("kataklysmen:lichtschlinger"));

    /** Altar der Halle (Teil-Entity): brennt oder ist erloschen, mit Licht neu zu entzuenden. Nie gespeichert. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.nacht.AltarEntity>> ALTAR = ENTITIES.register("altar",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.nacht.AltarEntity>of(de.fantasyserver.kataklysmen.nacht.AltarEntity::new, MobCategory.MISC)
                    .sized(1.2f, 1.4f).clientTrackingRange(16).updateInterval(5).noSave().fireImmune()
                    .build("kataklysmen:altar"));

    /** Schattenhand (Teil-Entity): haelt fest (Aufgabe Nahkampf, nur Nahkampf zerschlaegt sie) oder schnappt einmal zu. Nie gespeichert. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.nacht.SchattenhandEntity>> SCHATTENHAND = ENTITIES.register("schattenhand",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.nacht.SchattenhandEntity>of(de.fantasyserver.kataklysmen.nacht.SchattenhandEntity::new, MobCategory.MISC)
                    .sized(1.0f, 1.8f).clientTrackingRange(10).updateInterval(2).noSave().fireImmune()
                    .build("kataklysmen:schattenhand"));

    /** Strang zwischen Maul und Ziel (Zunge) oder zwischen Licht und Maul. Nur Bild, nie gespeichert. */
    public static final DeferredHolder<EntityType<?>, EntityType<de.fantasyserver.kataklysmen.nacht.SchattenstrangEntity>> SCHATTENSTRANG = ENTITIES.register("schattenstrang",
            () -> EntityType.Builder.<de.fantasyserver.kataklysmen.nacht.SchattenstrangEntity>of(de.fantasyserver.kataklysmen.nacht.SchattenstrangEntity::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f).clientTrackingRange(16).updateInterval(1).noSave().noSummon().fireImmune()
                    .build("kataklysmen:schattenstrang"));

    /** Client-Partikel der Ewigen Nacht: dunkle, bewegte Schatten am Boden. Platzhalter-Textur. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SCHATTEN = PARTICLES.register("schatten", () -> new SimpleParticleType(true));

    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_FLUESTERN = sound("nacht.fluestern");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_RUFE = sound("nacht.rufe");

    public static final Supplier<AttachmentType<DebuffData>> DEBUFFS = ATTACHMENTS.register("debuffs",
            () -> AttachmentType.builder(DebuffData::new).serialize(DebuffData.CODEC).build());

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.kataklysmen"))
            .icon(() -> new ItemStack(OMEN.get(EventType.EWIGE_NACHT).get()))
            .displayItems((params, out) -> {
                OMEN.values().forEach(i -> out.accept(i.get()));
                MATERIAL.values().forEach(i -> out.accept(i.get()));
                out.accept(STURM_AMULETT.get());
                out.accept(WAERMESTEIN.get());
                out.accept(KUEHLSTEIN.get());
                out.accept(TRAUMFAENGER.get());
                out.accept(BRACKWASSER.get());
                out.accept(BRACKWASSER_EIMER.get());
                out.accept(POLLENMASKE.get());
                out.accept(RAEUCHERWERK.get());
            })
            .build());

    private ModRegistry() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        TABS.register(modBus);
        EFFECTS.register(modBus);
        PARTICLES.register(modBus);
        SOUNDS.register(modBus);
        LOOT_MODIFIER.register(modBus);
        modBus.addListener(ModRegistry::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(STURMAUGE.get(), SturmaugeEntity.attribute().build());
        e.put(STURMAUGE_ARM.get(), SturmaugeArm.attribute().build());
        e.put(WINTERHERZ.get(), WinterherzEntity.attribute().build());
        e.put(WINTERHERZ_SAEULE.get(), WinterherzTeil.attribute().build());
        e.put(WINTERHERZ_ADER.get(), WinterherzTeil.attribute().build());
        e.put(WINTERHERZ_SPLITTER.get(), WinterherzTeil.attribute().build());
        e.put(GLUTFUERST.get(), de.fantasyserver.kataklysmen.asche.GlutfuerstEntity.attribute().build());
        for (var r : java.util.List.of(RANKE, DORNEN, WURZEL, WURZELKNOTEN)) e.put(r.get(), de.fantasyserver.kataklysmen.wucherung.RankeEntity.attribute().build());
        e.put(URWUCHS.get(), de.fantasyserver.kataklysmen.wucherung.UrwuchsEntity.attribute().build());
        e.put(URWUCHS_RANKE.get(), de.fantasyserver.kataklysmen.wucherung.UrwuchsRanke.attribute().build());
        e.put(SETZLING.get(), de.fantasyserver.kataklysmen.wucherung.SetzlingEntity.attribute().build());
        e.put(LICHTSCHLINGER.get(), de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity.attribute().build());
        e.put(ALTAR.get(), de.fantasyserver.kataklysmen.nacht.AltarEntity.attribute().build());
        e.put(SCHATTENHAND.get(), de.fantasyserver.kataklysmen.nacht.SchattenhandEntity.attribute().build());
    }
}
