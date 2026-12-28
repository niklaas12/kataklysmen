package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.item.EventMaterial;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Regeln der Arena und Tod in der Arena (Abschnitt 6). */
public final class ArenaEvents {
    /** Spieler, deren Inventar in diesem Todesvorgang gesichert wurde (fuer den Fall, dass ein anderer Mod den Tod abbricht). */
    private static final Set<UUID> JUST_STASHED = new HashSet<>();

    private ArenaEvents() {}

    @SubscribeEvent
    public static void onAboutToStart(ServerAboutToStartEvent e) {
        Arena.deleteDimensionFolder(e.getServer());
    }

    /** Beim Beenden bleibt von den Arenen nichts zurueck. Was andere Mods dann noch offen halten, geht beim naechsten Start. */
    @SubscribeEvent
    public static void onStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e) {
        Arena.deleteDimensionFolder(e.getServer());
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        Arena.fightTick(e.getServer());
        JUST_STASHED.clear();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Arena.onLogin(p);
        if (p.isAlive()) restore(p);
        EventMaterial.beuteAuszahlen(p);
    }

    // ------------------------------------------------------------------ Bauen und Abbauen

    public static TagKey<Block> whitelist(String boss) {
        return TagKey.create(Registries.BLOCK, Kataklysmen.id("arena_whitelist/" + boss));
    }

    private static boolean allowed(LevelAccessor level, BlockState state) {
        BossFight f = Arena.kampf();
        return f != null && state.is(whitelist(f.type.boss));
    }

    private static boolean inArena(LevelAccessor level) {
        return level instanceof Level l && l.dimension() == Arena.DIMENSION;
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!inArena(e.getLevel()) || e.getPlayer().isCreative()) return;
        if (!allowed(e.getLevel(), e.getState())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!inArena(e.getLevel())) return;
        Entity who = e.getEntity();
        if (who instanceof ServerPlayer p && p.isCreative()) return;
        // Betten, Waystones und alles andere: nur die Whitelist des Bosses
        if (!allowed(e.getLevel(), e.getPlacedBlock())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBucket(PlayerInteractEvent.RightClickItem e) {
        if (!inArena(e.getLevel()) || e.getEntity().isCreative()) return;
        ItemStack s = e.getItemStack();
        if (!(s.getItem() instanceof BucketItem b) || b.content == Fluids.EMPTY) return;
        if (!allowed(e.getLevel(), b.content.defaultFluidState().createLegacyBlock())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate e) {
        if (inArena(e.getLevel())) e.getAffectedBlocks().clear();
    }

    /** Lava zuendet in der Arena nichts an, sonst brennt die Kulisse ab (Holz, Laub). Obsidian und Bruchstein entstehen weiter. */
    @SubscribeEvent
    public static void onLavafeuer(BlockEvent.FluidPlaceBlockEvent e) {
        if (inArena(e.getLevel()) && e.getNewState().is(Blocks.FIRE)) e.setNewState(e.getOriginalState());
    }

    /** Ebenen sollen einladen: Stuerze tun in der Arena nur halb so weh, nach einem Aufwind gar nicht. */
    @SubscribeEvent
    public static void onSturz(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !inArena(p.level())) return;
        BossFight f = Arena.kampf();
        e.setDamageMultiplier(f != null && f.layout instanceof PlanArena a && a.getragen(p) ? 0f : e.getDamageMultiplier() * 0.5f);
    }

    /** Gong (Platzhalter: Glocke): Der Boss erwacht sofort. */
    @SubscribeEvent
    public static void onBell(PlayerInteractEvent.RightClickBlock e) {
        if (!inArena(e.getLevel()) || e.getLevel().isClientSide()) return;
        if (!(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof BellBlock)) return;
        BossFight f = Arena.kampf();
        if (f != null && e.getLevel() instanceof ServerLevel sl) f.gong(sl);
    }

    // ------------------------------------------------------------------ Tod in der Arena

    /**
     * Gegenstaende fallen nicht in der Arena: Inventar und Curios werden gesichert (in CataclysmData, uebersteht
     * einen Absturz) und beim Respawn zurueckgegeben. Laeuft frueh, damit Corpse und Co. nichts mehr finden.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().dimension() != Arena.DIMENSION) return;
        if (p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        CataclysmData d = CataclysmData.get(p.server);
        if (d.deathStash.containsKey(p.getUUID())) return;
        HolderLookup.Provider reg = p.registryAccess();
        CompoundTag tag = new CompoundTag();
        ListTag inv = new ListTag();
        Inventory in = p.getInventory();
        for (int i = 0; i < in.getContainerSize(); i++) {
            ItemStack s = in.getItem(i);
            if (s.isEmpty()) continue;
            CompoundTag c = new CompoundTag();
            c.putInt("slot", i);
            c.put("item", s.save(reg));
            inv.add(c);
        }
        in.clearContent();
        tag.put("inv", inv);
        ListTag cur = new ListTag();
        CuriosApi.getCuriosInventory(p).ifPresent(h -> h.getCurios().forEach((id, handler) -> {
            take(cur, id, false, handler.getStacks(), reg);
            take(cur, id, true, handler.getCosmeticStacks(), reg);
        }));
        tag.put("curios", cur);
        d.deathStash.put(p.getUUID(), tag);
        d.setDirty();
        JUST_STASHED.add(p.getUUID());
    }

    /** Hat ein anderer Mod den Tod abgebrochen (Totem o. ae.), sofort zurueckgeben. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onDeathCanceled(LivingDeathEvent e) {
        if (e.isCanceled() && e.getEntity() instanceof ServerPlayer p && JUST_STASHED.remove(p.getUUID())) restore(p);
    }

    private static void take(ListTag out, String id, boolean cosmetic, IItemHandlerModifiable h, HolderLookup.Provider reg) {
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.isEmpty()) continue;
            CompoundTag c = new CompoundTag();
            c.putString("id", id);
            c.putBoolean("cos", cosmetic);
            c.putInt("slot", i);
            c.put("item", s.save(reg));
            out.add(c);
            h.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        restore(p);
        EventMaterial.beuteAuszahlen(p);
    }

    /** Gibt gesicherte Gegenstaende zurueck: an denselben Platz, sonst ins Inventar, sonst vor die Fuesse. */
    public static void restore(ServerPlayer p) {
        CataclysmData d = CataclysmData.get(p.server);
        CompoundTag tag = d.deathStash.remove(p.getUUID());
        if (tag == null) return;
        d.setDirty();
        HolderLookup.Provider reg = p.registryAccess();
        Inventory in = p.getInventory();
        for (Tag t : tag.getList("inv", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ItemStack s = wear(ItemStack.parseOptional(reg, c.getCompound("item")));
            int slot = c.getInt("slot");
            if (slot >= 0 && slot < in.getContainerSize() && in.getItem(slot).isEmpty()) in.setItem(slot, s);
            else give(p, s);
        }
        ListTag cur = tag.getList("curios", Tag.TAG_COMPOUND);
        CuriosApi.getCuriosInventory(p).ifPresentOrElse(h -> {
            for (Tag t : cur) {
                CompoundTag c = (CompoundTag) t;
                ItemStack s = wear(ItemStack.parseOptional(reg, c.getCompound("item")));
                var handler = h.getCurios().get(c.getString("id"));
                IItemHandlerModifiable stacks = handler == null ? null : (c.getBoolean("cos") ? handler.getCosmeticStacks() : handler.getStacks());
                int slot = c.getInt("slot");
                if (stacks != null && slot < stacks.getSlots() && stacks.getStackInSlot(slot).isEmpty()) stacks.setStackInSlot(slot, s);
                else give(p, s);
            }
        }, () -> {
            for (Tag t : cur) give(p, wear(ItemStack.parseOptional(reg, ((CompoundTag) t).getCompound("item"))));
        });
        p.inventoryMenu.broadcastChanges();
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (s.isEmpty()) return;
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    /** Haltbarkeitsabzug als Config-Option, Standard aus. */
    private static ItemStack wear(ItemStack s) {
        if (!KataklysmenConfig.TOD_HALTBARKEITSABZUG.get() || !s.isDamageableItem()) return s;
        int loss = (int) Math.ceil(s.getMaxDamage() * KataklysmenConfig.TOD_HALTBARKEITSABZUG_ANTEIL.get());
        s.setDamageValue(Math.min(s.getMaxDamage() - 1, s.getDamageValue() + loss));
        return s;
    }
}
