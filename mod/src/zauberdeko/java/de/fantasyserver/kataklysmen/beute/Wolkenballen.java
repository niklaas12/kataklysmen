package de.fantasyserver.kataklysmen.beute;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Weicher Baustein: Wer darauf faellt, nimmt keinen Schaden. */
public class Wolkenballen extends Block {
    public Wolkenballen(Properties p) {
        super(p);
    }

    @Override
    public void fallOn(Level l, BlockState s, BlockPos p, Entity e, float hoehe) {
        e.causeFallDamage(hoehe, 0f, l.damageSources().fall());
    }
}
