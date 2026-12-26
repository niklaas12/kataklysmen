package de.fantasyserver.kataklysmen.wucherung;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Raeucherduft (Abschnitt 9, Wucherung): nach dem Abbrennen von Raeucherwerk steigen die Pollen nicht und bauen ab. */
public class RaeucherduftEffect extends MobEffect {
    public RaeucherduftEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xC8B89A);
    }
}
