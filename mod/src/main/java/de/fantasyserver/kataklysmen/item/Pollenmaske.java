package de.fantasyserver.kataklysmen.item;

import de.fantasyserver.kataklysmen.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;

/**
 * Pollenmaske (Abschnitt 9, Wucherung): eigenes Item des Mods im Curios-Slot {@code head}, damit sie neben dem Helm
 * getragen werden kann. Senkt den Anstieg der Pollen (teilweiser Schutz, Abschnitt 5). Rezept aus Wuchersporen (Event-Material, siehe {@link EventMaterial}).
 */
public class Pollenmaske extends Item {
    public Pollenmaske(Properties p) {
        super(p);
    }

    public static boolean traegt(LivingEntity e) {
        return CuriosApi.getCuriosInventory(e).map(h -> h.isEquipped(ModRegistry.POLLENMASKE.get())).orElse(false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.kataklysmen.pollenmaske.info1").withStyle(ChatFormatting.GRAY));
    }
}
