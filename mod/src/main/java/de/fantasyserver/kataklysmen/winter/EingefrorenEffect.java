package de.fantasyserver.kataklysmen.winter;

import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Eingefroren (Abschnitt 17.1, Aufgabe Buffen beim Winterherz): Der Spieler kann sich nicht bewegen und braucht
 * Waerme (warme Mahlzeit, Feuerresistenz-Trank, {@code cleanse}). Als MobEffect, damit {@code cleanse} und Milch ihn
 * aufheben (Abschnitt 5). Das Frost-Overlay kommt ueber die Vanilla-Frostzeit, knapp unter "voll gefroren", damit
 * kein Vanilla-Frostschaden entsteht.
 */
public class EingefrorenEffect extends MobEffect {
    public EingefrorenEffect() {
        super(MobEffectCategory.HARMFUL, 0xA8E4FF);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, Kataklysmen.id("eingefroren_tempo"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.JUMP_STRENGTH, Kataklysmen.id("eingefroren_sprung"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity e, int amplifier) {
        e.setTicksFrozen(Math.max(e.getTicksFrozen(), e.getTicksRequiredToFreeze() - 1));
        return true;
    }
}
