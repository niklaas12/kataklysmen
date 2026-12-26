package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Gemeinsame Schnittstelle der fuenf Bosse (Abschnitt 17). Ihre Grundwerte stehen in der Config.
 * {@link #skaliere} wird bei jedem neuen Teilnehmer aufgerufen. Die {@code zaehlt*}-Methoden legen je Boss fest,
 * welche Treffer, Effekte und Buffs eine Aufgabe erfuellen (Auspraegungen in Abschnitt 17).
 */
public interface KataklysmusBoss extends BossTeil {
    net.minecraft.resources.ResourceLocation SKALIERUNG = Kataklysmen.id("teilnehmer");

    /** Der Kampf, zu dem der Boss gehoert. */
    @Nullable
    BossFight kampf();

    /**
     * Leben, Schaden, Ruestung und Durchschlag fuer N Teilnehmer und eine Weltstufe (16.2). Der Anteil am Leben bleibt
     * gleich, der absolute Wert steigt.
     */
    void skaliere(int n, int stufe);

    /**
     * Wie viel Leben ein Punkt der Lebensanzeige bedeutet. 1, wenn das Attribut {@code max_health} gross genug werden
     * darf (AttributeFix hebt die Grenze an). Vanilla deckelt es bei 1024, dann teilt der Boss jeden Schaden dadurch.
     */
    double lebenFaktor();

    /** Effektives Leben (Leben x Lebensfaktor), z. B. fuer Anzeigen und Tests. */
    default double effektivesLeben() {
        return this instanceof LivingEntity self ? self.getHealth() * lebenFaktor() : 0;
    }

    /** Zaehlt ein Treffer auf {@code getroffen} (Boss oder Teil) fuer Fernkampf bzw. Nahkampf? Standard: ja. */
    default boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        return true;
    }

    /** Senkt dieser Effekt eines Spielers auf dem Boss den Schutzwert? Standard: jeder schaedliche Effekt. */
    default boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        return true;
    }

    /** Senkt dieser Treffer den Schutzwert (z. B. Eis-Treffer)? Standard: nein, nur Effekte. */
    default boolean zaehltDebuffTreffer(DamageSource s) {
        return false;
    }

    /** Zaehlt Heilung des Ziels fuer Buffen? Standard: ja. */
    default boolean zaehltHeilung() {
        return true;
    }

    /** Zaehlt dieser neue Buff auf dem Ziel fuer Buffen? Standard: nein. */
    default boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return false;
    }

    /** Zaehlt das Entfernen dieses Effekts (cleanse, Milch) fuer Buffen? Standard: jeder schaedliche Effekt. */
    default boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return true;
    }
}
