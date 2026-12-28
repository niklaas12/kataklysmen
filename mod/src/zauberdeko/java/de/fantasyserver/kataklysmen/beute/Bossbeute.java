package de.fantasyserver.kataklysmen.beute;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.item.EventMaterial.MaterialItem;
import de.fantasyserver.kataklysmen.zauberdeko.Deko;
import de.fantasyserver.kataklysmen.zauberdeko.ZauberDeko;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Beute, die es nur von den Bossen gibt, und was man daraus baut. Je Boss ein Kern (einer je Sieg) und ein Stoff
 * ({@code material.bossStoffAnzahl}), dazu die Trophaee und mit {@code material.bossRolleChance} die Schriftrolle seines Zaubers.
 * Nach der Entscheidung in PLAN.md hilft alles beim Bauen und Erkunden, nichts davon ist eine Waffe.
 */
public final class Bossbeute {
    public static final Map<EventType, DeferredItem<Item>> KERN = new EnumMap<>(EventType.class);
    public static final Map<EventType, DeferredItem<Item>> STOFF = new EnumMap<>(EventType.class);

    static {
        beute(EventType.EWIGER_WINTER, "wintersplitter", "ewiger_firn");
        beute(EventType.ASCHESOMMER, "schmiedeglut", "schlackenstahl");
        beute(EventType.STURMFRONT, "sturmpupille", "wolkenseide");
        beute(EventType.WUCHERUNG, "urkeim", "urwurzel");
        beute(EventType.EWIGE_NACHT, "schlingerauge", "verschlungenes_licht");
    }

    public static final DeferredItem<Item> FIRNSIEGEL = neu("firnsiegel", Fundstueck::new, eins());
    public static final DeferredItem<Item> SCHLACKENHERZ = neu("schlackenherz", Fundstueck::new, eins().fireResistant());
    public static final DeferredItem<Item> KEIMHERZ = neu("keimherz", Fundstueck::new, eins());
    public static final DeferredItem<Item> NACHTAUGE = neu("nachtauge", Fundstueck::new, eins());
    public static final DeferredItem<Item> STURMFEDER = neu("sturmfeder", Sturmfeder::new, eins());
    public static final DeferredItem<Item> TASCHENESSE = neu("taschenesse", Taschenesse::new, new Item.Properties().durability(512).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> RISSANKER = neu("rissanker", Rissanker::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    private Bossbeute() {}

    /** Nur damit die Felder oben rechtzeitig entstehen. */
    public static void laden() {}

    private static Item.Properties eins() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.RARE);
    }

    private static void beute(EventType t, String kern, String stoff) {
        KERN.put(t, neu(kern, MaterialItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()));
        STOFF.put(t, neu(stoff, MaterialItem::new, new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    }

    private static DeferredItem<Item> neu(String name, Function<Item.Properties, Item> art, Item.Properties p) {
        DeferredItem<Item> i = Deko.GEGENSTAENDE.register(name, () -> art.apply(p));
        Deko.REIHE.add(i);
        return i;
    }

    /** Im Riss und im Bosskampf ruhen alle Fundstuecke, sonst haetten die Aufgaben der Bosse keinen Sinn mehr. */
    public static boolean ruht(Player p) {
        return p.level().dimension() == Arena.DIMENSION || !p.level().isClientSide() && Arena.kampf(p.level()) != null;
    }

    /** Gibt einem Spieler die Boss-Beute fuer {@code mal} Siege und liefert den Text dazu (leer, wenn alles abgestellt ist). */
    public static Component geben(ServerPlayer p, EventType t, int mal) {
        List<ItemStack> alles = new ArrayList<>();
        alles.add(new ItemStack(KERN.get(t).get(), mal));
        alles.add(new ItemStack(STOFF.get(t).get(), KataklysmenConfig.MATERIAL_BOSS_STOFF.get() * mal));
        if (KataklysmenConfig.MATERIAL_BOSS_TROPHAEE.get()) alles.add(new ItemStack(BuiltInRegistries.ITEM.get(ZauberDeko.id("trophaee_" + t.boss)), mal));
        for (int i = 0; i < mal; i++)
            if (p.getRandom().nextDouble() < KataklysmenConfig.MATERIAL_BOSS_ROLLE.get()) alles.add(ZauberDeko.rolle(t, p.getRandom()));
        var text = Component.empty();
        boolean erster = true;
        for (ItemStack s : alles) {
            if (s.isEmpty()) continue;
            if (!erster) text.append(", ");
            erster = false;
            text.append(s.getCount() + " × ").append(s.getHoverName());
            einpacken(p, s);
        }
        return text;
    }

    /** Ins Inventar, was nicht passt faellt vor die Fuesse. */
    public static void einpacken(ServerPlayer p, ItemStack s) {
        while (!s.isEmpty()) {
            ItemStack teil = s.split(s.getOrDefault(DataComponents.MAX_STACK_SIZE, 64));
            if (!p.getInventory().add(teil) && !teil.isEmpty()) p.drop(teil, false);
        }
    }
}
