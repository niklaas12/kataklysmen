package de.fantasyserver.kataklysmen.mixin;

import de.fantasyserver.kataklysmen.client.ClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Im Ewigen Winter faellt auch in warmen Biomen Schnee statt Regen. Nur die Anzeige: Der Server rechnet unveraendert, es friert
 * kein Wasser zu und es bleiben keine Schneeschichten liegen. Fehlt die Methode in einer anderen Version, regnet es dort eben.
 */
@Pseudo
@Mixin(targets = "com.teamtea.eclipticseasons.common.core.biome.WeatherManager", remap = false)
public abstract class SchneefallMixin {
    @Inject(method = {"getPrecipitationAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/biome/Biome;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;",
            "getRainOrSnow(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/biome/Biome;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"},
            at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void kataklysmen$schnee(Level level, Biome biome, BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        if (cir.getReturnValue() != Biome.Precipitation.RAIN || !ClientState.winter()) return;
        if (level != null ? level.isClientSide : Minecraft.getInstance().isSameThread()) cir.setReturnValue(Biome.Precipitation.SNOW);
    }
}
