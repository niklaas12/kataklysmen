package de.fantasyserver.kataklysmen.core;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.compat.Colonies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Event-Mobs: zusaetzliche Monster im laufenden Event, zum Beispiel Eis- und Schneemobs im Ewigen Winter.
 * <ul>
 * <li>Welche Mobs, steht im Entity-Tag {@code kataklysmen:event_mobs/<event>} (z. B. {@code event_mobs/ewiger_winter}).
 * Andere Mods haengen sich ein, indem sie ihre Wesen in diesen Tag eintragen. Ein leerer Tag = keine Event-Mobs.</li>
 * <li>Gewichte aus {@code eventMobs.gewichte} ("id=gewicht"), sonst {@code standardGewicht}.</li>
 * <li>Wie normale Monster: nur im Dunkeln ({@link Monster#isDarkEnoughToSpawn}), nur wo die Spawnregeln des Mobs es
 * erlauben, auf dem Boden an der Oberflaeche, nie im Kolonie-Gebiet, nur in der Oberwelt und nur in Phase ACTIVE.</li>
 * <li>Die Mobs tragen den Tag {@link #MOB_TAG} und zaehlen fuer die Event-Materialien (Spawn-Art EVENT).</li>
 * </ul>
 */
public final class EventMobs {
    public static final String MOB_TAG = "kataklysmen_eventmob";
    private static final RandomSource RANDOM = RandomSource.create();

    /** Die Grossen kommen halb so oft wie die Kleinen (Standardgewicht 2), wenn die Config nichts anderes sagt. */
    private static final Map<String, Integer> SELTEN = Map.of("kataklysmen:eiskoloss", 1, "kataklysmen:donnerwidder", 1, "kataklysmen:finsterling", 1);

    private EventMobs() {}

    /** Einer der drei grossen eigenen Mobs (Eiskoloss, Donnerwidder, Finsterling)? */
    public static boolean gross(EntityType<?> art) {
        return SELTEN.containsKey(BuiltInRegistries.ENTITY_TYPE.getKey(art).toString());
    }

    public static TagKey<EntityType<?>> tag(EventType type) {
        return TagKey.create(Registries.ENTITY_TYPE, Kataklysmen.id("event_mobs/" + type.id()));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 7) return;
        if (!(p.level() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || p.isSpectator() || p.isCreative()) return;
        CataclysmData d = CataclysmManager.data(l.getServer());
        if (d.phase != Phase.ACTIVE || d.eventType == null) return;
        if (RANDOM.nextDouble() < KataklysmenConfig.EVENTMOBS_PRO_MINUTE.get() / 60.0) spawnen(l, p, d.eventType);
    }

    /** Gewichtete Auswahl aus dem Tag des Events. Leer = keine Event-Mobs. */
    public static List<Map.Entry<EntityType<?>, Integer>> auswahl(EventType type) {
        Map<String, Integer> gewichte = new HashMap<>(SELTEN);
        for (String s : KataklysmenConfig.EVENTMOBS_GEWICHTE.get()) {
            int i = s.lastIndexOf('=');
            if (i <= 0) continue;
            try {
                gewichte.put(s.substring(0, i).trim(), Math.max(0, Integer.parseInt(s.substring(i + 1).trim())));
            } catch (NumberFormatException ignored) {
                // ungueltiger Eintrag: ueberspringen
            }
        }
        int standard = KataklysmenConfig.EVENTMOBS_STANDARD_GEWICHT.get();
        List<Map.Entry<EntityType<?>, Integer>> out = new ArrayList<>();
        for (Holder<EntityType<?>> h : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(tag(type))) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(h.value());
            int g = gewichte.getOrDefault(id.toString(), standard);
            if (g > 0) out.add(Map.entry(h.value(), g));
        }
        return out;
    }

    @Nullable
    static EntityType<?> wuerfeln(List<Map.Entry<EntityType<?>, Integer>> liste) {
        int summe = 0;
        for (Map.Entry<EntityType<?>, Integer> e : liste) summe += e.getValue();
        if (summe <= 0) return null;
        int r = RANDOM.nextInt(summe);
        for (Map.Entry<EntityType<?>, Integer> e : liste) {
            r -= e.getValue();
            if (r < 0) return e.getKey();
        }
        return null;
    }

    /** Ein Event-Mob in Spielernaehe, oder null (kein Platz, zu hell, Hoechstzahl erreicht, leerer Tag). */
    @Nullable
    public static Mob spawnen(ServerLevel l, ServerPlayer p, EventType type) {
        int max = KataklysmenConfig.EVENTMOBS_MAX_NAHE.get();
        if (max <= 0 || naheMobs(l, p) >= max) return null;
        List<Map.Entry<EntityType<?>, Integer>> liste = auswahl(type);
        if (liste.isEmpty()) return null;
        int min = KataklysmenConfig.EVENTMOBS_ABSTAND_MIN.get(), weit = Math.max(min + 1, KataklysmenConfig.EVENTMOBS_ABSTAND_MAX.get());
        for (int versuch = 0; versuch < 6; versuch++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, dist = min + RANDOM.nextDouble() * (weit - min);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * dist), z = (int) Math.floor(p.getZ() + Math.sin(a) * dist);
            if (!l.isLoaded(new BlockPos(x, p.getBlockY(), z))) continue;
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - p.getBlockY()) > 16) continue;
            BlockPos pos = new BlockPos(x, y, z);
            if (Colonies.isProtected(l, pos)) continue;
            Mob m = erzeuge(l, pos, wuerfeln(liste), true);
            if (m != null) return m;
        }
        return null;
    }

    public static int naheMobs(ServerLevel l, ServerPlayer p) {
        return l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), m -> m.isAlive() && m.getTags().contains(MOB_TAG)).size();
    }

    /** Erzeugt den Mob an der Stelle, wenn Spawnregeln, Platz und (mit {@code dunkel}) die Monster-Lichtregel passen. */
    @Nullable
    public static Mob erzeuge(ServerLevel l, BlockPos pos, @Nullable EntityType<?> type, boolean dunkel) {
        if (type == null) return null;
        if (!SpawnPlacements.isSpawnPositionOk(type, l, pos)) return null;
        if (!SpawnPlacements.checkSpawnRules(type, l, MobSpawnType.EVENT, pos, RANDOM)) return null;
        if (dunkel && !Monster.isDarkEnoughToSpawn(l, pos, RANDOM)) return null;
        if (!l.noCollision(type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) return null;
        if (!(type.create(l) instanceof Mob m)) return null;
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, RANDOM.nextFloat() * 360f, 0f);
        EventHooks.finalizeMobSpawn(m, l, l.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        m.addTag(MOB_TAG);
        l.addFreshEntityWithPassengers(m);
        return m;
    }
}
