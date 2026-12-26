package de.fantasyserver.kataklysmen.item;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Raeucherwerk (Abschnitt 9, Wucherung): eigenes Item des Mods. Wird kurz abgebrannt (Benutzen wie Essen) und gibt den
 * Effekt Raeucherduft: Solange er wirkt, steigen die Pollen nicht und bauen ab. Rezept aus Wuchersporen (Event-Material, siehe {@link EventMaterial}).
 */
public class Raeucherwerk extends Item {
    public Raeucherwerk(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity e) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity e, ItemStack stack, int rest) {
        if (level instanceof ServerLevel l && rest % 4 == 0)
            l.sendParticles(ParticleTypes.SMOKE, e.getX(), e.getY() + 1.2, e.getZ(), 3, 0.3, 0.2, 0.3, 0.01);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
        if (!level.isClientSide) {
            anzuenden(e);
            if (!(e instanceof Player p && p.getAbilities().instabuild)) stack.shrink(1);
        }
        return stack;
    }

    /** Raeucherduft geben (auch fuer GameTests). */
    public static void anzuenden(LivingEntity e) {
        e.addEffect(new MobEffectInstance(ModRegistry.RAEUCHERDUFT, KataklysmenConfig.RAEUCHERWERK_SEK.get() * 20, 0));
        if (e.level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 6, 0.4, 0.3, 0.4, 0.01);
            l.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.PLAYERS, 0.8f, 1.2f);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.kataklysmen.raeucherwerk.info1").withStyle(ChatFormatting.GRAY));
    }
}
