package de.fantasyserver.kataklysmen.sturm;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Ueberladen (Abschnitt 17.3, Aufgabe Buffen): Der Spieler traegt volle Ladung, die vor Fensterende abgebaut
 * werden muss. Als MobEffect, damit {@code cleanse} (Iron's) und Milch ihn aufheben (Abschnitt 5). Die Wirkung
 * selbst (Entladung bei Misserfolg) macht der Boss.
 */
public class UeberladenEffect extends MobEffect {
    public UeberladenEffect() {
        super(MobEffectCategory.HARMFUL, 0xB7A6FF);
    }
}
