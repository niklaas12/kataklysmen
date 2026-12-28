package de.fantasyserver.kataklysmen.item;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.KampfBericht;
import de.fantasyserver.kataklysmen.boss.KataklysmusBoss;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Event-Materialien (Abschnitt 5: "Jedes Event hat ein eigenes Material"). Sie sind die Zutat der Gegenmittel-Rezepte.
 * <ul>
 * <li>Mob-Drops: Ein Monster ({@link Enemy}), das ein Spieler im laufenden Event (ACTIVE) in der Oberwelt toetet, droppt
 * mit {@code material.mobChance} ein Material des Events. Monster aus Spawner-Bloecken nur mit
 * {@code material.spawnerMobs} (keine Mob-Farmen).</li>
 * <li>Boss: Nach dem Sieg bekommt jeder Teilnehmer {@code material.bossAnzahl} direkt ins Inventar, dazu
 * {@code bosse.erfahrung} und die Beute des Bosses ({@link de.fantasyserver.kataklysmen.beute.Bossbeute}). Niemand muss um Drops am Boden streiten, und wer fehlt, bekommt seinen Anteil spaeter.</li>
 * </ul>
 */
public final class EventMaterial {
    private EventMaterial() {}

    /** Das Material-Item: nur ein Tooltip, woher es kommt. */
    public static class MaterialItem extends Item {
        public MaterialItem(Properties p) {
            super(p);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".info1").withStyle(ChatFormatting.GRAY));
        }
    }

    public static ItemStack von(EventType type, int anzahl) {
        return new ItemStack(ModRegistry.MATERIAL.get(type).get(), anzahl);
    }

    /** Das Event, dessen Material gerade droppt, oder null (kein Event oder nicht im Ausbruch). */
    @Nullable
    public static EventType laufendes(MinecraftServer server) {
        CataclysmData d = CataclysmManager.data(server);
        return d.phase == Phase.ACTIVE ? d.eventType : null;
    }

    /** Droppt dieses Mob Material, wenn es von einem Spieler getoetet wird (ohne Zufall und Event)? */
    public static boolean zaehlt(LivingEntity e) {
        if (!(e instanceof Enemy) || e instanceof KataklysmusBoss || e.level().dimension() != Level.OVERWORLD) return false;
        return KataklysmenConfig.MATERIAL_SPAWNER_MOBS.get() || !(e instanceof Mob m) || m.getSpawnType() != MobSpawnType.SPAWNER;
    }

    /** Wesen, die zum Event gehoeren (Tag {@code gibt_material/<event>}, etwa die Getriebenen der Fremde): auch wenn sie keine Monster sind, und mit eigener Chance. */
    public static TagKey<EntityType<?>> tag(EventType t) {
        return TagKey.create(Registries.ENTITY_TYPE, Kataklysmen.id("gibt_material/" + t.id()));
    }

    private static boolean passt(LivingEntity e, EventType t) {
        return e.getType().is(tag(t)) && e.level().dimension() == Level.OVERWORLD && !e.isBaby() && !(e instanceof OwnableEntity o && o.getOwnerUUID() != null)
                && (KataklysmenConfig.MATERIAL_SPAWNER_MOBS.get() || !(e instanceof Mob m) || m.getSpawnType() != MobSpawnType.SPAWNER);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        LivingEntity tot = e.getEntity();
        if (tot.level().isClientSide() || tot.getServer() == null || !(e.getSource().getEntity() instanceof Player)) return;
        EventType t = laufendes(tot.getServer());
        if (t == null) return;
        double chance = passt(tot, t) ? KataklysmenConfig.MATERIAL_PASSENDE.get() : zaehlt(tot) ? KataklysmenConfig.MATERIAL_MOB_CHANCE.get() : 0;
        if (tot.getRandom().nextDouble() >= chance) return;
        e.getDrops().add(new ItemEntity(tot.level(), tot.getX(), tot.getY(), tot.getZ(), von(t, 1)));
    }

    /** Sieg: jedem Teilnehmer seinen Anteil gutschreiben und gleich auszahlen, soweit er da ist. */
    public static void bossBeute(MinecraftServer server, BossFight f) {
        CataclysmData d = CataclysmManager.data(server);
        Component sieg = Component.translatable("kataklysmen.arena.sieg", bossName(f.type),
                KampfBericht.zeit(f.bericht() == null ? 0 : f.bericht().dauer()), f.n()).withStyle(ChatFormatting.GOLD);
        for (UUID id : f.teilnehmer()) {
            d.offeneBeute.computeIfAbsent(id, k -> new EnumMap<>(EventType.class)).merge(f.type, 1, Integer::sum);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            p.sendSystemMessage(sieg);
            beuteAuszahlen(p);
        }
        d.setDirty();
    }

    /**
     * Zahlt offene Anteile aus. Wer tot auf den Respawn wartet, bekommt sie erst danach: Was man einem toten Spieler
     * ins Inventar legt, ist mit dem Respawn weg. Aufruf auch beim Einloggen und Respawn (ArenaEvents).
     */
    public static void beuteAuszahlen(ServerPlayer p) {
        if (!p.isAlive()) return;
        CataclysmData d = CataclysmManager.data(p.server);
        Map<EventType, Integer> siege = d.offeneBeute.remove(p.getUUID());
        if (siege == null) return;
        d.setDirty();
        siege.forEach((typ, mal) -> {
            int n = KataklysmenConfig.MATERIAL_BOSS_ANZAHL.get() * mal, ep = KataklysmenConfig.BOSS_ERFAHRUNG.get() * mal;
            Component was = von(typ, 1).getHoverName();
            for (int rest = n; rest > 0; ) {
                ItemStack s = von(typ, 1);
                s.setCount(Math.min(rest, s.getMaxStackSize()));
                rest -= s.getCount();
                if (!p.getInventory().add(s) && !s.isEmpty()) p.drop(s, false);
            }
            if (ep > 0) p.giveExperiencePoints(ep);
            p.sendSystemMessage(Component.translatable("kataklysmen.arena.beute", bossName(typ), n, was, ep).withStyle(ChatFormatting.GRAY));
            p.sendSystemMessage(Component.translatable("kataklysmen.arena.beute_boss", de.fantasyserver.kataklysmen.beute.Bossbeute.geben(p, typ, mal)).withStyle(ChatFormatting.GRAY));
        });
    }

    private static Component bossName(EventType typ) {
        return Component.translatable("entity.kataklysmen." + typ.boss);
    }
}
