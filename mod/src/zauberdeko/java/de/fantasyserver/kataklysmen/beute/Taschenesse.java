package de.fantasyserver.kataklysmen.beute;

import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Schmilzt unterwegs, was in der anderen Hand liegt: bis zu 16 Stueck auf einmal, je Stueck ein Punkt Haltbarkeit. */
public class Taschenesse extends Item {
    private static final int AUF_EINMAL = 16, PAUSE = 20;

    public Taschenesse(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand) {
        ItemStack esse = p.getItemInHand(hand);
        InteractionHand andere = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack roh = p.getItemInHand(andere);
        SingleRecipeInput rein = new SingleRecipeInput(roh);
        Optional<RecipeHolder<SmeltingRecipe>> r = roh.isEmpty() ? Optional.empty() : l.getRecipeManager().getRecipeFor(RecipeType.SMELTING, rein, l);
        // Was beim Schmelzen etwas uebrig laesst (nasser Schwamm, Eimer), gehoert in einen richtigen Ofen
        ItemStack fertig = r.isEmpty() || roh.hasCraftingRemainingItem() ? ItemStack.EMPTY : r.get().value().assemble(rein, l.registryAccess());
        if (fertig.isEmpty()) {
            if (l.isClientSide) p.displayClientMessage(Component.translatable("kataklysmen.beute.taschenesse_leer"), true);
            return InteractionResultHolder.fail(esse);
        }
        if (l instanceof ServerLevel sl && p instanceof ServerPlayer sp) {
            int n = Math.min(AUF_EINMAL, roh.getCount());
            if (!p.hasInfiniteMaterials()) n = Math.min(n, esse.getMaxDamage() - esse.getDamageValue());
            float ep = r.get().value().getExperience() * n;
            roh.consume(n, p);
            fertig.setCount(fertig.getCount() * n);
            p.getCooldowns().addCooldown(this, PAUSE);
            esse.hurtAndBreak(n, p, LivingEntity.getSlotForHand(hand));
            Bossbeute.einpacken(sp, fertig);
            int ganz = (int) ep + (sl.random.nextFloat() < ep - (int) ep ? 1 : 0);
            if (ganz > 0) p.giveExperiencePoints(ganz);
            sl.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.1, p.getZ(), 10, 0.3, 0.2, 0.3, 0.02);
            sl.playSound(null, p.blockPosition(), SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.PLAYERS, 1.2f, 1.1f);
        }
        return InteractionResultHolder.sidedSuccess(esse, l.isClientSide);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack mit) {
        return mit.is(Bossbeute.STOFF.get(EventType.ASCHESOMMER).get()) || super.isValidRepairItem(stack, mit);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".info1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".info2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
