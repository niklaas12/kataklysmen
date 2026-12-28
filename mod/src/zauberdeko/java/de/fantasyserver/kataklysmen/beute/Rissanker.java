package de.fantasyserver.kataklysmen.beute;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Aus den Kernen aller fuenf Bosse: Schleichen und Benutzen merkt sich den Ort, Halten bringt den Spieler dorthin zurueck.
 * Nur Oberwelt, Nether und Ende, damit niemand damit aus dem Riss oder aus den Welten anderer Mods flieht.
 */
public class Rissanker extends Item {
    private static final int HALTEN = 60, PAUSE = 10 * 60 * 20;
    private static final Set<ResourceKey<Level>> WELTEN = Set.of(Level.OVERWORLD, Level.NETHER, Level.END);

    public Rissanker(Properties p) {
        super(p);
    }

    @Nullable
    private static GlobalPos ort(ItemStack s) {
        LodestoneTracker t = s.get(DataComponents.LODESTONE_TRACKER);
        return t == null ? null : t.target().orElse(null);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (Bossbeute.ruht(p) || !WELTEN.contains(l.dimension())) return absage(l, p, s, "kataklysmen.beute.anker_hier_nicht");
        if (p.isShiftKeyDown()) {
            if (!l.isClientSide) {
                s.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(l.dimension(), p.blockPosition())), false));
                l.playSound(null, p.blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1f, 0.8f);
                p.displayClientMessage(Component.translatable("kataklysmen.beute.anker_gesetzt"), true);
            }
            return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
        }
        if (ort(s) == null) return absage(l, p, s, "kataklysmen.beute.anker_leer");
        p.startUsingItem(hand);
        l.playSound(p, p.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.7f, 0.7f);
        return InteractionResultHolder.consume(s);
    }

    private static InteractionResultHolder<ItemStack> absage(Level l, Player p, ItemStack s, String text) {
        if (l.isClientSide) p.displayClientMessage(Component.translatable(text), true);
        return InteractionResultHolder.fail(s);
    }

    @Override
    public int getUseDuration(ItemStack s, LivingEntity e) {
        return HALTEN;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack s) {
        return UseAnim.BOW;
    }

    @Override
    public void onUseTick(Level l, LivingEntity e, ItemStack s, int rest) {
        if (l instanceof ServerLevel sl && rest % 4 == 0) sl.sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 0.8, e.getZ(), 8, 0.4, 0.6, 0.4, 0.02);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level l, LivingEntity e) {
        GlobalPos g = ort(s);
        if (g == null || !(e instanceof ServerPlayer p) || Bossbeute.ruht(p)) return s;
        ServerLevel ziel = p.server.getLevel(g.dimension());
        BlockPos platz = ziel == null || !WELTEN.contains(g.dimension()) ? null : frei(ziel, p, g.pos());
        if (platz == null) {
            p.displayClientMessage(Component.translatable("kataklysmen.beute.anker_versperrt"), true);
            return s;
        }
        p.getCooldowns().addCooldown(this, PAUSE);
        l.playSound(null, p.blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1f, 0.8f);
        p.teleportTo(ziel, platz.getX() + 0.5, platz.getY(), platz.getZ() + 0.5, p.getYRot(), p.getXRot());
        p.resetFallDistance();
        ziel.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
        ziel.playSound(null, platz, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1f, 1f);
        return s;
    }

    /** Der gemerkte Ort oder, wenn dort inzwischen gebaut wurde, der erste freie Platz bis acht Bloecke darueber. */
    @Nullable
    private static BlockPos frei(ServerLevel l, ServerPlayer p, BlockPos o) {
        for (int i = 0; i <= 8; i++) {
            BlockPos q = o.above(i);
            var platz = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
            if (l.noCollision(null, platz) && !l.containsAnyLiquid(platz)) return q;
        }
        return null;
    }

    @Override
    public boolean isFoil(ItemStack s) {
        return ort(s) != null;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".info1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".info2").withStyle(ChatFormatting.GRAY));
        GlobalPos g = ort(s);
        if (g != null) lines.add(Component.translatable("kataklysmen.beute.anker_ort", g.pos().getX(), g.pos().getY(), g.pos().getZ(), g.dimension().location().getPath()).withStyle(ChatFormatting.DARK_AQUA));
    }
}
