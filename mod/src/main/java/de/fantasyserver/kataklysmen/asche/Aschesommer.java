package de.fantasyserver.kataklysmen.asche;

import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.compat.Colonies;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.Snowball;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Aschesommer (Abschnitt 9): Hitzschlag, Getraenke, Brackwasser. Kein Wetter (M1), keine Feuerbloecke: Das Event
 * setzt nirgends Feuer, auch die Feuerzonen des Glutfuersten sind nur Partikel und Schaden.
 */
public final class Aschesommer {
    private Aschesommer() {}

    public static void init() {
        Debuffs.setCondition(DebuffType.HITZSCHLAG, Hitzschlag::heiss);
        Debuffs.setRiseFactor(DebuffType.HITZSCHLAG, Hitzschlag::anstiegFaktor);
    }

    public static boolean aktiv(MinecraftServer server) {
        CataclysmData d = CataclysmData.get(server);
        return d.phase == Phase.ACTIVE && d.eventType == EventType.ASCHESOMMER;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 13) return;
        Hitzschlag.anwenden(p, p.tickCount / 20);
    }

    @SubscribeEvent
    public static void onDrink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Hitzschlag.getrunken(p, e.getItem(), aktiv(p.server));
    }

    // ------------------------------------------------------------------ Brackwasser

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (fuellen(p, e.getHand())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /**
     * Eimer und Flaschen aus offenem Wasser ausserhalb von Kolonien (Gebiet plus Puffer) geben im Aschesommer
     * Brackwasser statt Wasser. Am Wasser selbst aendert sich nichts (ausser dem Aufnehmen durch den Eimer wie in Vanilla).
     */
    public static boolean fuellen(ServerPlayer p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        boolean flasche = s.is(Items.GLASS_BOTTLE), eimer = s.is(Items.BUCKET);
        if (!flasche && !eimer) return false;
        if (!(p.level() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || !aktiv(l.getServer())) return false;
        Vec3 auge = p.getEyePosition();
        Vec3 ende = auge.add(p.getViewVector(1f).scale(p.blockInteractionRange()));
        BlockHitResult hit = l.clip(new ClipContext(auge, ende, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, p));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos pos = hit.getBlockPos();
        if (!l.getFluidState(pos).is(FluidTags.WATER) || !l.getFluidState(pos).isSource()) return false;
        if (!l.mayInteract(p, pos) || Colonies.isProtected(l, pos)) return false;
        ItemStack voll;
        if (flasche) {
            voll = new ItemStack(ModRegistry.BRACKWASSER.get());
            l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1f, 1f);
            l.gameEvent(p, GameEvent.FLUID_PICKUP, pos);
        } else {
            BlockState st = l.getBlockState(pos);
            if (!(st.getBlock() instanceof BucketPickup bp) || bp.pickupBlock(p, l, pos, st).isEmpty()) return false;
            voll = new ItemStack(ModRegistry.BRACKWASSER_EIMER.get());
            l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BUCKET_FILL, SoundSource.NEUTRAL, 1f, 1f);
            l.gameEvent(p, GameEvent.FLUID_PICKUP, pos);
        }
        p.setItemInHand(hand, ItemUtils.createFilledResult(s, p, voll));
        p.inventoryMenu.broadcastChanges();
        return true;
    }

    // ------------------------------------------------------------------ Glutfuerst: Schneebaelle brechen den Panzer

    /** Schneebaelle machen dem Glutfuerst keinen Schaden (Vanilla: nur Lohen), zaehlen aber als Kaelte-Treffer. */
    @SubscribeEvent
    public static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball sb) || !(sb.getOwner() instanceof ServerPlayer p)) return;
        if (!(e.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof GlutfuerstEntity g)) return;
        BossFight f = Arena.kampf(g.level());
        if (f != null && f.istBoss(g)) {
            f.beitrag(Aufgabe.DEBUFFEN, p);
            g.zischen();
        }
    }
}
