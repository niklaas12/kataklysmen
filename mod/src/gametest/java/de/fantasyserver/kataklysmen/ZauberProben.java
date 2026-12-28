package de.fantasyserver.kataklysmen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;

/**
 * Zauber und Deko aller eigenen Mods, zusammen mit dem echten Iron's Spells: {@code werkzeuge/test.sh zauber}. Jeder Zauber
 * laeuft auf der kleinsten und der groessten Stufe durch den Ablauf von Iron's, einer nach dem anderen auf der {@link Buehne}.
 */
final class ZauberProben {
    static final Set<String> MODS = Set.of("kataklysmen", "fremde", "nachhall", "botanik", "brewmaster", "legenden", "fremde_zaratan");
    /** So viele sind es zusammen. Fehlt einer, hat sich eine Liste nicht angemeldet. */
    private static final int ZAUBER = 26;

    private ZauberProben() {}

    /** Was ein Zauber tun soll. los: vor dem Wirken, sonst false; danach jeden Tick, bis true kommt. */
    private interface Probe {
        boolean los(Buehne b, Mob ziel, int tick);
    }

    /** Fuer alle ohne eigene Probe: Das Ziel nimmt Schaden. */
    private static final Probe SCHADEN = (b, z, t) -> z.getHealth() < z.getMaxHealth();
    private static final Map<String, Probe> PROBEN = new HashMap<>();
    /** Wie weit vor dem Zauberer das Ziel steht, sonst 5. */
    private static final Map<String, Double> WEIT = Map.of("feuerwasser", 3.0, "versinken", 2.0, "dornenhecke", 4.0, "totengelaeut", 4.0, "herzschlag_des_winters", 3.0, "pusteblume", 2.0, "runde_aufs_haus", 9.0,
            "wilde_jagd", 9.0, "fassrolle", 9.0, "gungnirs_wurf", 20.0);

    static {
        PROBEN.put("tauschgriff", (b, z, t) -> {
            if (t == 0) return false;
            return z.position().distanceTo(b.ort(0, 0, 0)) < 0.6 && b.p.position().distanceTo(b.ort(0, 0, 5)) < 0.6 && z.getHealth() < z.getMaxHealth();
        });
        PROBEN.put("basiliskenblick", (b, z, t) -> z.getHealth() < z.getMaxHealth() && z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && z.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 9);
        PROBEN.put("blickbann", (b, z, t) -> z.getHealth() < z.getMaxHealth() && z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && z.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 9);
        PROBEN.put("mondlichtung", (b, z, t) -> {
            if (t == 0) {
                b.p.setHealth(4);
                z.moveTo(b.ort(0, 0, 3));
                z.setTarget(b.p);
            }
            return t > 0 && b.p.getHealth() > 4 && z.getTarget() == null;
        });
        PROBEN.put("versinken", (b, z, t) -> SCHADEN.los(b, z, t) && b.p.hasEffect(MobEffects.INVISIBILITY));
        PROBEN.put("blaetterbruecke", (b, z, t) -> {
            if (t == 0) for (BlockPos q : BlockPos.betweenClosed(Buehne.MITTE.offset(-4, -1, 2), Buehne.MITTE.offset(4, -1, 30))) b.l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            return t > 0 && ist(b, Buehne.MITTE.offset(0, -1, 12), "nachhall:blaetterbruecke");
        });
        PROBEN.put("gaertnersegen", (b, z, t) -> {
            BlockPos f = Buehne.MITTE;
            if (t == 0) for (int x = -2; x <= 2; x++) for (int q = -2; q <= 2; q++) {
                b.l.setBlock(f.offset(x, -1, q), Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7), 2);
                b.l.setBlock(f.offset(x, 0, q), Blocks.WHEAT.defaultBlockState(), 2);
            }
            int alter = 0;
            for (int x = -2; x <= 2; x++) for (int q = -2; q <= 2; q++) if (b.l.getBlockState(f.offset(x, 0, q)).is(Blocks.WHEAT)) alter += b.l.getBlockState(f.offset(x, 0, q)).getValue(CropBlock.AGE);
            // Die Jahreszeit bremst, und es bleibt Zufall: Irgendetwas waechst auf 25 Feldern aber immer
            return t > 0 && alter >= 1;
        });
        PROBEN.put("pusteblume", (b, z, t) -> t > 0 && b.p.hasEffect(MobEffects.SLOW_FALLING) && b.p.getDeltaMovement().y > 0.8 && z.getHealth() < z.getMaxHealth());
        PROBEN.put("dornenhecke", (b, z, t) -> {
            // Wer mitten in der Hecke steht, wird nicht eingemauert
            check(b.h(), !z.isInWall(), "Das Ziel steckt in der Hecke");
            return SCHADEN.los(b, z, t) && ist(b, Buehne.MITTE.offset(2, 1, 4), "botanik:dornenhecke");
        });
        PROBEN.put("feuerwasser", (b, z, t) -> SCHADEN.los(b, z, t) && z.isOnFire());
        PROBEN.put("runde_aufs_haus", (b, z, t) -> {
            if (t == 0) b.p.setHealth(4);
            return t > 0 && b.p.getHealth() > 4 && b.p.hasEffect(MobEffects.DAMAGE_BOOST);
        });
        PROBEN.put("avalons_scheide", (b, z, t) -> {
            // Erst ein Treffer ohne Scheide zum Vergleich, dann derselbe mit ihr
            if (t == 0) {
                b.p.setHealth(20);
                b.p.invulnerableTime = 0;
                b.p.hurt(b.l.damageSources().generic(), 8);
                check(b.h(), Math.abs(b.p.getHealth() - 12) < 0.01, "Vergleichstreffer: " + b.p.getHealth());
                b.p.setHealth(20);
            }
            if (t == 5) {
                b.p.invulnerableTime = 0;
                b.p.hurt(b.l.damageSources().generic(), 8);
                check(b.h(), Math.abs(b.p.getHealth() - 16) < 0.01, "Mit Scheide halber Schaden, Leben " + b.p.getHealth());
            }
            return t > 5 && b.p.getHealth() >= 17.9;
        });
        PROBEN.put("grasschnitt", (b, z, t) -> {
            BlockPos g = Buehne.MITTE.offset(1, 0, 3);
            if (t == 0) {
                b.l.setBlock(g.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                b.l.setBlock(g, Blocks.SHORT_GRASS.defaultBlockState(), 2);
            }
            return t > 0 && b.l.getBlockState(g).isAir() && SCHADEN.los(b, z, t);
        });
        PROBEN.put("panzerkuppel", (b, z, t) -> {
            // Der Pfeil prallt an der Kuppel ab und trifft den, der ihn geschossen hat
            if (t == 20) {
                Arrow a = new Arrow(EntityType.ARROW, b.l);
                a.setOwner(z);
                // Hinter dem Schuetzen kaeme er nicht an ihm vorbei
                a.setPos(b.ort(0, 1.2, 4.3));
                a.setDeltaMovement(0, 0.05, -1);
                b.l.addFreshEntity(a);
            }
            return t > 20 && b.p.hasEffect(MobEffects.DAMAGE_RESISTANCE) && SCHADEN.los(b, z, t);
        });
    }

    private static boolean ist(Buehne b, BlockPos p, String block) {
        return BuiltInRegistries.BLOCK.getKey(b.l.getBlockState(p).getBlock()).toString().equals(block);
    }

    private static List<AbstractSpell> eigene() {
        List<AbstractSpell> z = new ArrayList<>();
        for (AbstractSpell s : SpellRegistry.REGISTRY) if (MODS.contains(s.getSpellResource().getNamespace())) z.add(s);
        z.sort(java.util.Comparator.comparing(AbstractSpell::getSpellId));
        return z;
    }

    static Collection<TestFunction> zauber() {
        List<TestFunction> f = new ArrayList<>();
        // Die hoechste Stufe steht erst fest, wenn die Config geladen ist: im Test nachschlagen
        for (AbstractSpell s : eigene()) for (boolean hoechste : new boolean[]{false, true}) {
            String n = "zauber_" + s.getSpellResource().getPath() + (hoechste ? "_max" : "_1");
            f.add(new TestFunction(n, n, Kataklysmen.MODID + "_zauber:leer", 1100, 0, true, h -> wirke(h, s, hoechste ? s.getMaxLevel() : 1)));
        }
        return f;
    }

    private static void wirke(GameTestHelper h, AbstractSpell s, int stufe) {
        String n = s.getSpellResource().getPath();
        Buehne b = new Buehne(h);
        Mob z = b.ziel(WEIT.getOrDefault(n, 5.0), 0);
        Probe probe = PROBEN.getOrDefault(n, SCHADEN);
        MagicData d = MagicData.getPlayerMagicData(b.p);
        d.setMana(10000);
        // Eldritch-Zauber muss man erst lernen
        d.getSyncedData().learnSpell(s, false);
        // seit = Tick, an dem der Zauber gewirkt hat (bei CONTINUOUS der erste)
        int[] uhr = {0}, seit = {-1};
        boolean[] wirkte = {false};
        h.onEachTick(() -> {
            int t = ++uhr[0];
            if (t == 10) {
                probe.los(b, z, 0);
                b.schaueAuf(z);
                check(h, s.attemptInitiateCast(ItemStack.EMPTY, stufe, b.l, b.p, CastSource.COMMAND, true, "mainhand"), n + " laesst sich nicht wirken");
                check(h, !s.getUniqueInfo(stufe, b.p).isEmpty(), n + " ohne Zeilen in der Beschreibung");
            }
            if (t <= 10) return;
            // Mock-Spieler ticken nicht: Der Blick bleibt, wo er ist
            if (seit[0] < 0 && (s.getCastType() == io.redspace.ironsspellbooks.api.spells.CastType.CONTINUOUS || !d.isCasting())) seit[0] = t - 1;
            if (seit[0] < 0) return;
            int nach = t - seit[0];
            if (!wirkte[0]) wirkte[0] = probe.los(b, z, nach);
            boolean still = !d.isCasting() && b.l.getEntitiesOfClass(Entity.class, b.raum(), e -> EntityType.getKey(e.getType()).getPath().equals("zauberfeld")).isEmpty();
            check(h, wirkte[0] || nach < 600, n + " Stufe " + stufe + " zeigt nicht die erwartete Wirkung, Ziel " + z.getHealth() + " " + z.position() + ", Spieler " + b.p.getHealth());
            if (!wirkte[0] || !still || nach < 5) return;
            // Zurueck bleibt nichts: keine Zauberbloecke
            List<String> rest = new ArrayList<>();
            for (BlockPos q : BlockPos.betweenClosed(Buehne.MITTE.offset(-13, -3, -13), Buehne.MITTE.offset(13, 8, 34)))
                for (String x : new String[]{"nachhall:blaetterbruecke", "botanik:dornenhecke"}) if (ist(b, q, x)) rest.add(x + " " + q.toShortString());
            if (!rest.isEmpty() && nach < 1000) return;
            check(h, rest.isEmpty(), n + " laesst Bloecke zurueck: " + rest);
            Kataklysmen.LOGGER.info("Zauberprobe {} {}: {} Schaden, {} Ticks", s.getSpellId(), stufe, String.format("%.1f", z.getMaxHealth() - z.getHealth()), nach);
            b.ende();
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ Texte und Bilder

    private static Path datei(String mod, String... pfad) {
        return ModList.get().getModFileById(mod).getFile().findResource(pfad);
    }

    private static JsonObject texte(String mod, String sprache) throws IOException {
        return JsonParser.parseString(Files.readString(datei(mod, "assets", mod + "_zd", "lang", sprache + ".json"))).getAsJsonObject();
    }

    /** Alle da, mit Bild, Namen, Beschreibung und allen Zeilen in beiden Sprachen. */
    static void zauber_texte(GameTestHelper h) throws IOException {
        List<AbstractSpell> alle = eigene();
        check(h, alle.size() == ZAUBER, ZAUBER + " Zauber erwartet, da sind " + alle);
        Set<String> fehlt = new TreeSet<>();
        for (String sprache : new String[]{"de_de", "en_us"}) for (AbstractSpell s : alle) {
            String mod = s.getSpellResource().getNamespace(), n = s.getSpellResource().getPath();
            JsonObject t = texte(mod, sprache);
            for (String k : new String[]{"spell." + mod + "." + n, "spell." + mod + "." + n + ".guide"}) if (!t.has(k)) fehlt.add(k);
            for (MutableComponent c : s.getUniqueInfo(1, null)) if (!(c.getContents() instanceof TranslatableContents x) || !t.has(x.getKey())) fehlt.add(sprache + ": " + c);
            if (!Files.exists(datei(mod, "assets", mod, "textures", "gui", "spell_icons", n + ".png"))) fehlt.add("Bild " + n);
        }
        check(h, fehlt.isEmpty(), "Fehlt: " + fehlt);
        h.succeed();
    }

    // ------------------------------------------------------------------ Deko

    /** Jeder Dekoblock: Bilder, Beute, Rezept, Stellen in vier Richtungen; Lampen schalten; Halter geben die Waffe zurueck. */
    static void deko(GameTestHelper h) throws IOException {
        Buehne b = new Buehne(h);
        var l = b.l;
        List<String> fehler = new ArrayList<>();
        int zahl = 0;
        for (String mod : MODS) for (String k : texte(mod, "de_de").keySet()) {
            if (!k.startsWith("block." + mod + ".")) continue;
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(mod, k.substring(("block." + mod + ".").length()));
            Block block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            if (block == null) {
                fehler.add(id + " nicht angemeldet");
                continue;
            }
            if (!Files.exists(datei(mod, "assets", mod, "blockstates", id.getPath() + ".json"))) fehler.add(id + " ohne Blockstate");
            if (block.asItem() == Items.AIR) continue; // Zauberbloecke
            zahl++;
            if (!Files.exists(datei(mod, "assets", mod, "models", "item", id.getPath() + ".json"))) fehler.add(id + " ohne Bild im Inventar");
            var rezepte = l.getRecipeManager().getRecipes().stream().filter(r -> r.value().getResultItem(l.registryAccess()).is(block.asItem())).toList();
            if (rezepte.isEmpty()) fehler.add(id + " ohne Rezept");
            for (var r : rezepte) for (Ingredient i : r.value().getIngredients()) if (!i.isEmpty() && i.getItems().length == 0 || i.hasNoItems() && i != Ingredient.EMPTY) fehler.add(r.id() + " mit leerer Zutat");
            ItemStack spitzhacke = new ItemStack(Items.NETHERITE_PICKAXE);
            BlockPos o = Buehne.MITTE.offset(0, 1, 5);
            List<ItemStack> beute = Block.getDrops(block.defaultBlockState(), l, o, null, b.p, spitzhacke);
            if (beute.size() != 1 || !beute.getFirst().is(block.asItem())) fehler.add(id + " laesst fallen: " + beute);
            // Rundum Stein, damit Decke, Boden und Wand halten
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-1, -1, -1), o.offset(1, 1, 1))) l.setBlock(q, Blocks.STONE.defaultBlockState(), 2);
            for (Direction r : block.defaultBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? Direction.Plane.HORIZONTAL.stream().toList() : List.of(Direction.NORTH)) {
                BlockState s = block.defaultBlockState();
                if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) s = s.setValue(BlockStateProperties.HORIZONTAL_FACING, r);
                if (!s.canSurvive(l, o)) fehler.add(id + " haelt nicht nach " + r);
                l.setBlock(o, s, 3);
                if (!l.getBlockState(o).is(block)) fehler.add(id + " faellt ab nach " + r);
                if (block.getClass().getSimpleName().equals("DekoBlock") || block.getClass().getSuperclass().getSimpleName().equals("DekoBlock")) {
                    if (s.getShape(l, o).isEmpty()) fehler.add(id + " ohne Form");
                    int hell = l.getBlockState(o).getLightEmission(l, o);
                    BlockHitResult klick = new BlockHitResult(o.getCenter(), Direction.UP, o, false);
                    l.getBlockState(o).useWithoutItem(l, b.p, klick);
                    // Aus heisst dunkel, und ein zweiter Klick macht wieder an
                    if (l.getBlockState(o).getValue(BlockStateProperties.LIT) != s.getValue(BlockStateProperties.LIT)) {
                        if (l.getBlockState(o).getLightEmission(l, o) != 0 || hell == 0) fehler.add(id + " leuchtet falsch");
                        l.getBlockState(o).useWithoutItem(l, b.p, klick);
                        if (l.getBlockState(o).getLightEmission(l, o) != hell) fehler.add(id + " geht nicht wieder an");
                    }
                }
                l.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        check(h, fehler.isEmpty(), fehler.size() + " Fehler: " + fehler);
        check(h, zahl >= 110, "Nur " + zahl + " Dekobloecke");
        Kataklysmen.LOGGER.info("Dekoprobe: {} Bloecke", zahl);
        // Fallen gelassene Waffen sind erst zu sehen, wenn der frisch geladene Platz Wesen annimmt
        h.runAfterDelay(20, () -> {
            halter(h, b);
            b.ende();
            h.succeed();
        });
    }

    /** Hinein, hinaus und beim Abbauen: Keine Waffe geht verloren, keine verdoppelt sich. */
    private static void halter(GameTestHelper h, Buehne b) {
        BlockPos o = Buehne.MITTE.offset(0, 0, 3);
        for (String n : new String[]{"schwertstein", "vitrine", "waffenstaender"}) {
            b.l.setBlock(o, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("legenden", n)).defaultBlockState(), 3);
            BlockHitResult klick = new BlockHitResult(o.getCenter(), Direction.UP, o, false);
            ItemStack w = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("legenden", "excalibur")));
            w.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Probe"));
            ItemStack probe = w.copy();
            b.p.setItemInHand(InteractionHand.MAIN_HAND, w);
            b.l.getBlockState(o).useItemOn(w, b.l, b.p, InteractionHand.MAIN_HAND, klick);
            check(h, b.p.getMainHandItem().isEmpty(), n + " nimmt die Waffe nicht");
            // Speichern und laden
            var be = b.l.getBlockEntity(o);
            var tag = be.saveWithFullMetadata(b.l.registryAccess());
            be.loadWithComponents(tag, b.l.registryAccess());
            b.l.getBlockState(o).useWithoutItem(b.l, b.p, klick);
            check(h, ItemStack.matches(b.p.getMainHandItem(), probe), n + " gibt zurueck: " + b.p.getMainHandItem());
            b.l.getBlockState(o).useItemOn(b.p.getMainHandItem(), b.l, b.p, InteractionHand.MAIN_HAND, klick);
            b.l.destroyBlock(o, true);
            var liegt = b.l.getEntitiesOfClass(ItemEntity.class, b.raum()).stream().filter(e -> ItemStack.matches(e.getItem(), probe)).count();
            check(h, liegt == 1 && b.p.getMainHandItem().isEmpty(), n + " laesst beim Abbauen " + liegt + " Waffen fallen");
            b.l.getEntitiesOfClass(ItemEntity.class, b.raum()).forEach(Entity::discard);
        }
        // Erde gehoert nicht hinein
        b.l.setBlock(o, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("legenden", "vitrine")).defaultBlockState(), 3);
        ItemStack erde = new ItemStack(Items.DIRT);
        b.p.setItemInHand(InteractionHand.MAIN_HAND, erde);
        b.l.getBlockState(o).useItemOn(erde, b.l, b.p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false));
        check(h, erde.getCount() == 1, "Die Vitrine nimmt Erde");
    }
}
