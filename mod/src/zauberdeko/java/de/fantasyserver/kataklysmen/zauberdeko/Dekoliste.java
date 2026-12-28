package de.fantasyserver.kataklysmen.zauberdeko;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import static de.fantasyserver.kataklysmen.zauberdeko.Deko.bausatz;
import static de.fantasyserver.kataklysmen.zauberdeko.Deko.block;
import static de.fantasyserver.kataklysmen.zauberdeko.Deko.form;
import static de.fantasyserver.kataklysmen.zauberdeko.DekoBlock.Halt;
import static de.fantasyserver.kataklysmen.zauberdeko.DekoBlock.licht;

/** Deko der fuenf Kataklysmen. Die Rezepte brauchen die Materialien, die im jeweiligen Kataklysmus fallen. */
final class Dekoliste {
    private Dekoliste() {}

    static void laden() {}

    private static Properties stein(MapColor c, SoundType s) {
        return Properties.of().mapColor(c).requiresCorrectToolForDrops().strength(1.5f, 6f).sound(s);
    }

    private static Properties klein(MapColor c, SoundType s) {
        return Properties.of().mapColor(c).strength(0.8f).sound(s).noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    static {
        bausatz("raureifziegel", () -> stein(MapColor.ICE, SoundType.STONE), true);
        bausatz("schlackenziegel", () -> stein(MapColor.COLOR_BLACK, SoundType.DEEPSLATE_BRICKS), true);
        bausatz("gewitterziegel", () -> stein(MapColor.WARPED_STEM, SoundType.TUFF_BRICKS), true);
        bausatz("wurzelflechtwerk", () -> Properties.of().mapColor(MapColor.WOOD).strength(1.5f, 3f).sound(SoundType.MANGROVE_ROOTS), false);
        bausatz("nachtziegel", () -> stein(MapColor.COLOR_PURPLE, SoundType.DEEPSLATE_BRICKS), true);

        for (String n : new String[]{"eislaterne", "glutlaterne", "sturmlaterne", "bluetenlaterne", "schattenlaterne"})
            block(n, () -> new LanternBlock(Properties.of().mapColor(MapColor.METAL).forceSolidOn().strength(2f).sound(SoundType.LANTERN)
                    .lightLevel(s -> n.equals("schattenlaterne") ? 9 : 14).noOcclusion().pushReaction(PushReaction.DESTROY)));

        block("eiszapfen", () -> new DekoBlock(klein(MapColor.ICE, SoundType.GLASS), Halt.DECKE, form(1, 5, 1, 15, 16, 15)).durchgang()
                .leben((s, l, p, r) -> {
                    if (r.nextInt(24) == 0) l.addParticle(ParticleTypes.SNOWFLAKE, p.getX() + r.nextDouble(), p.getY() + 0.3, p.getZ() + r.nextDouble(), 0, -0.02, 0);
                }));
        block("glutschale", () -> new DekoBlock(klein(MapColor.COLOR_BLACK, SoundType.STONE).strength(1.5f).lightLevel(licht(13)), Halt.FREI,
                form(5, 0, 5, 11, 2, 11, 6.5, 2, 6.5, 9.5, 7, 9.5, 2, 7, 2, 14, 12, 14)).lampe().leben((s, l, p, r) -> {
                    double x = p.getX() + 0.25 + r.nextDouble() * 0.5, z = p.getZ() + 0.25 + r.nextDouble() * 0.5;
                    if (r.nextInt(3) == 0) l.addParticle(ParticleTypes.SMALL_FLAME, x, p.getY() + 0.75, z, 0, 0.015, 0);
                    if (r.nextInt(5) == 0) l.addParticle(ParticleTypes.WHITE_ASH, x, p.getY() + 1.1, z, 0, 0.02, 0);
                }));
        block("sturmglas_barometer", () -> new Barometer(klein(MapColor.WOOD, SoundType.GLASS), form(4, 0, 4, 12, 3, 12, 6, 3, 6, 10, 15, 10)));
        block("wucherampel", () -> new DekoBlock(klein(MapColor.PLANT, SoundType.AZALEA).lightLevel(s -> 9), Halt.DECKE, form(3, 3, 3, 13, 14, 13))
                .leben((s, l, p, r) -> {
                    if (r.nextInt(6) == 0) l.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, p.getX() + r.nextDouble(), p.getY() + 0.4, p.getZ() + r.nextDouble(), 0, 0, 0);
                }));
        block("schwarze_sonne", () -> new DekoBlock(klein(MapColor.COLOR_BLACK, SoundType.METAL).lightLevel(s -> 5), Halt.WAND, form(1, 1, 15, 15, 15, 16)).durchgang()
                .leben((s, l, p, r) -> {
                    if (r.nextInt(4) == 0) l.addParticle(ParticleTypes.REVERSE_PORTAL, p.getX() + r.nextDouble(), p.getY() + r.nextDouble(), p.getZ() + r.nextDouble(), 0, 0, 0);
                }));
        for (String n : TrophaeBlock.BOSSE)
            block("trophaee_" + n, () -> new TrophaeBlock(klein(MapColor.GOLD, SoundType.STONE).strength(2f).lightLevel(s -> 4), n));
        TrophaeBlock.ART.getId();
    }
}
