package de.fantasyserver.kataklysmen;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.util.Collection;
import java.util.List;

/** Meldet die {@link ZauberProben} an. NeoForge laedt diese Klasse in jedem Lauf, deshalb nennt sie nichts von Iron's. */
@GameTestHolder(Kataklysmen.MODID + "_zauber")
@PrefixGameTestTemplate(false)
public final class ZauberGameTests {
    private ZauberGameTests() {}

    @GameTestGenerator
    public static Collection<TestFunction> zauber() {
        return ModList.get().isLoaded("irons_spellbooks") ? ZauberProben.zauber() : List.of();
    }

    @GameTest(template = "leer", batch = "zauber_texte")
    public static void zauber_texte(GameTestHelper h) throws IOException {
        ZauberProben.zauber_texte(h);
    }

    @GameTest(template = "leer", batch = "zauber_deko", timeoutTicks = 200)
    public static void deko(GameTestHelper h) throws IOException {
        ZauberProben.deko(h);
    }
}
