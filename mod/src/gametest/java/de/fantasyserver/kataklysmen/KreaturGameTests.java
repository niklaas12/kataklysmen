package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.arena.RissEntity;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.kreatur.Kreatur;
import de.fantasyserver.kataklysmen.kreatur.Kreaturen;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;

/** Die zehn Kreaturen der Kataklysmen und der Riss. */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class KreaturGameTests {
    private KreaturGameTests() {}

    /** Je Kreatur ein Test: Sie bemerkt den Spieler, holt aus, trifft ihn und stirbt danach wie jedes andere Wesen. */
    @GameTestGenerator
    public static Collection<TestFunction> kreaturen() {
        List<TestFunction> f = new ArrayList<>();
        for (var k : Kreaturen.alle()) {
            String n = "kreatur_" + k.getId().getPath();
            f.add(new TestFunction(n, n, Kataklysmen.MODID + ":leer", 900, 0, true, h -> kampf(h, k.get())));
        }
        return f;
    }

    private static void kampf(GameTestHelper h, EntityType<? extends Kreatur> art) {
        Buehne b = new Buehne(h);
        String n = EntityType.getKey(art).getPath();
        Testhilfe.zaeh(b.p);
        Kreatur k = art.create(b.l);
        if (k.event() == EventType.EWIGE_NACHT) b.l.setDayTime(18000);
        // Der Dornenlauerer wartet als Strauch, bis jemand nahe kommt
        k.moveTo(b.ort(0, 0, art == Kreaturen.DORNENLAUERER.get() ? 4 : 6));
        k.setPersistenceRequired();
        b.l.addFreshEntity(k);
        // Sie gehoert zum Schwarm ihres Kataklysmus
        check(h, art.is(TagKey.create(Registries.ENTITY_TYPE, Kataklysmen.id("event_mobs/" + k.event().id()))), n + " fehlt in den Wesen von " + k.event().id());
        check(h, b.l.getServer().reloadableRegistries().getLootTable(art.getDefaultLootTable()) != LootTable.EMPTY, n + " laesst nichts fallen");
        Set<String> gesehen = new TreeSet<>();
        int[] uhr = {0}, tot = {0};
        h.onEachTick(() -> {
            int t = ++uhr[0];
            if (tot[0] > 0) {
                if (t < tot[0] + 30) return;
                check(h, k.isRemoved(), n + " verschwindet nach dem Tod nicht");
                Kataklysmen.LOGGER.info("Kreaturprobe {}: {} Ticks, Clips {}, Schaden {}", n, tot[0], gesehen, String.format("%.1f", b.p.getMaxHealth() - b.p.getHealth()));
                b.l.setDayTime(6000);
                b.ende();
                h.succeed();
                return;
            }
            if (!k.aktion().isEmpty()) gesehen.add(k.aktion());
            check(h, t < 700, n + " trifft den Spieler nicht, Clips " + gesehen + ", Ziel " + k.getTarget() + ", Abstand " + k.distanceTo(b.p));
            if (b.p.getHealth() >= b.p.getMaxHealth()) return;
            check(h, !gesehen.isEmpty(), n + " trifft ohne auszuholen");
            k.hurt(b.l.damageSources().playerAttack(b.p), 1e6f);
            check(h, k.isDeadOrDying(), n + " stirbt nicht");
            tot[0] = t;
        });
    }

    /** Der Riss zeigt das Event, das man ihm gibt; ohne Kataklysmus laesst er sich so auch ansehen. */
    @GameTest(template = "leer", batch = "riss_event")
    public static void riss_event(GameTestHelper h) {
        for (EventType t : EventType.values()) {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", Kataklysmen.MODID + ":riss_eingang");
            tag.putString("event", t.id());
            var e = EntityType.loadEntityRecursive(tag, h.getLevel(), x -> x);
            check(h, e instanceof RissEntity r && r.event() == t, "Riss zu " + t.id() + ": " + e);
            e.discard();
        }
        h.succeed();
    }
}
