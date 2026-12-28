package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;

/** Gemeinsame Hilfen der Boss-Tests. */
final class Testhilfe {
    private Testhilfe() {}

    /** Leben (auch ueber der Vanilla-Grenze), Schaden und Ruestung entsprechen der Config, N und der Weltstufe. */
    static void staerke(GameTestHelper h, AufgabenBoss b, KataklysmenConfig.BossWerte w, int n, int stufe) {
        String wo = b.getType().getDescriptionId() + " mit N = " + n + " auf Weltstufe " + stufe;
        nahe(h, b.getMaxHealth() * b.lebenFaktor(), w.leben().get() * Skalierung.lebenFaktor(n) * Skalierung.stufeLeben(stufe), "Leben: " + wo);
        nahe(h, b.getAttributeValue(Attributes.ATTACK_DAMAGE), w.schaden().get() * Skalierung.schadenFaktor(n) * Skalierung.stufeSchaden(stufe) * (1 + Skalierung.schaerfeSchaden(stufe) * w.schaerfe().get()), "Schaden: " + wo);
        nahe(h, b.getAttributeValue(Attributes.ARMOR), w.ruestung().get(), "Ruestung: " + wo);
        nahe(h, b.getAttributeValue(Attributes.ARMOR_TOUGHNESS), w.haerte().get(), "Ruestungshaerte: " + wo);
        durchschlag(h, b, "armor_shred", Skalierung.schaerfeRuestung(stufe) * w.schaerfe().get(), wo);
        durchschlag(h, b, "prot_shred", Skalierung.schaerfeSchutz(stufe) * w.schaerfe().get(), wo);
    }

    /** Nur mit Apothic Attributes (Lauf kompat) gibt es diese Werte. */
    private static void durchschlag(GameTestHelper h, AufgabenBoss b, String name, double soll, String wo) {
        net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.getHolder(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("apothic_attributes", name)).ifPresent(a -> nahe(h, b.getAttributeValue(a), soll, name + ": " + wo));
    }

    static void nahe(GameTestHelper h, double ist, double soll, String was) {
        check(h, Math.abs(ist - soll) <= Math.max(1e-3, Math.abs(soll) * 1e-4), was + ", soll " + soll + ", ist " + ist);
    }

    /** So viel Leben, dass ein Schlag eines Bosses nicht toetet (Tote zaehlen nicht mehr als Umstehende). */
    static void zaeh(ServerPlayer... spieler) {
        for (ServerPlayer p : spieler) {
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            p.setHealth(p.getMaxHealth());
        }
    }

    /** Ohne Ruestung lassen sich die Schadensfaktoren einzeln nachrechnen. */
    static void ohneRuestung(AufgabenBoss b) {
        b.getAttribute(Attributes.ARMOR).setBaseValue(0);
        b.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
    }
}
