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
 * Sturm-Amulett (Abschnitt 9, Sturmfront) im Curios-Slot {@code necklace}: schuetzt teilweise vor Ladung und blockt
 * den Regenschaden von Origins mit Wasserschwaeche. Rezept aus Sturmglas (Event-Material, siehe {@link EventMaterial}).
 */
public class SturmAmulett extends Item {
    public SturmAmulett(Properties p) {
        super(p);
    }

    public static boolean traegt(LivingEntity e) {
        return CuriosApi.getCuriosInventory(e).map(h -> h.isEquipped(ModRegistry.STURM_AMULETT.get())).orElse(false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.kataklysmen.sturm_amulett.info1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.kataklysmen.sturm_amulett.info2").withStyle(ChatFormatting.GRAY));
    }
}
