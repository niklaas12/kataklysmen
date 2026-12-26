package de.fantasyserver.kataklysmen.item;

import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Omen (Abschnitt 3). Beim Benutzen sofort verbraucht. Passende Jahreszeit (oder Nacht-Omen): Das Event wird scharf.
 * Andere Jahreszeit: vorgemerkt. Bereits vorgemerkt oder aktiv: Text, das Omen bleibt.
 * Platzhalter-Item: Textur und Sound entstehen separat.
 */
public class OmenItem extends Item {
    public final EventType type;

    public OmenItem(EventType type, Properties props) {
        super(props);
        this.type = type;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        CataclysmManager.OmenResult r = CataclysmManager.useOmen(sp.server, type);
        if (r == CataclysmManager.OmenResult.BELEGT) {
            sp.displayClientMessage(Component.translatable("kataklysmen.omen.belegt").withStyle(ChatFormatting.DARK_PURPLE), true);
            return InteractionResultHolder.fail(stack);
        }
        stack.consume(1, sp);
        level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.5f);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(type.translationKey()).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
