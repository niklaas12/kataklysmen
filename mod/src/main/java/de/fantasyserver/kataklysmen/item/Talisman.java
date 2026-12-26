package de.fantasyserver.kataklysmen.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;

/**
 * Einfacher Talisman ohne eigene Logik: Die Wirkung steht beim Debuff, der nur fragt, ob er getragen wird. Waermestein
 * (Ewiger Winter), Kuehlstein (Aschesommer) und Schattenfaenger (Ewige Nacht, Id {@code traumfaenger}). Rezepte aus den
 * Event-Materialien (siehe {@link EventMaterial}). Tooltip aus {@code <descId>.info1}.
 * <p>
 * Es gibt nur einen Talisman-Slot (Curios {@code charm}), und die Stuecke der Fremde und des Nachhalls wollen ihn auch.
 * Deshalb wirkt ein Talisman auch in der Nebenhand (wie in der Fremde) und in der Schnellleiste.
 */
public class Talisman extends Item {
    public Talisman(Properties p) {
        super(p);
    }

    public static boolean traegt(LivingEntity e, Item item) {
        if (e.getOffhandItem().is(item)) return true;
        if (e instanceof Player p) {
            for (int i = 0; i < Inventory.getSelectionSize(); i++) if (p.getInventory().getItem(i).is(item)) return true;
        }
        return CuriosApi.getCuriosInventory(e).map(h -> h.isEquipped(item)).orElse(false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".info1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("kataklysmen.talisman.wo").withStyle(ChatFormatting.DARK_GRAY));
    }
}
