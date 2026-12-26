package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Festgehalten (Abschnitt 5 und 17.4): Ranken oder das Wurzelnetz halten einen Spieler fest, kein Laufen, kein
 * Springen. Als MobEffect, damit {@code cleanse} und Milch ihn aufheben. Beim Urwuchs (Aufgabe Buffen) befreit auch
 * das Kappen der Wurzel.
 */
public class FestgehaltenEffect extends MobEffect {
    public FestgehaltenEffect() {
        super(MobEffectCategory.HARMFUL, 0x4E7A2A);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, Kataklysmen.id("festgehalten_tempo"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.JUMP_STRENGTH, Kataklysmen.id("festgehalten_sprung"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
