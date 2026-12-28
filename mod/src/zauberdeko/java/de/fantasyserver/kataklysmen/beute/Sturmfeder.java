package de.fantasyserver.kataklysmen.beute;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Eine Boee traegt den Spieler hoch und in Blickrichtung. Fallschaden zaehlt danach nur unterhalb der Absprunghoehe (Regel der Windkugel). */
public class Sturmfeder extends Item {
    private static final int PAUSE = 80;

    public Sturmfeder(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (Bossbeute.ruht(p) || p.isPassenger() || p.isFallFlying()) return InteractionResultHolder.fail(s);
        Vec3 b = p.getLookAngle();
        p.setDeltaMovement(b.x * 0.9, 0.95 + Math.max(0, b.y) * 0.25, b.z * 0.9);
        p.hasImpulse = true;
        p.resetFallDistance();
        p.currentImpulseImpactPos = p.position();
        p.setIgnoreFallDamageFromCurrentImpulse(true);
        p.getCooldowns().addCooldown(this, PAUSE);
        if (l instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.GUST, p.getX(), p.getY() + 0.2, p.getZ(), 1, 0, 0, 0, 0);
            sl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 14, 0.3, 0.05, 0.3, 0.06);
            sl.playSound(null, p.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.7f, 1.2f);
        }
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".info1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("kataklysmen.beute.ruht").withStyle(ChatFormatting.DARK_GRAY));
    }
}
