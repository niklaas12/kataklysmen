package de.fantasyserver.kataklysmen.mixin;

import de.fantasyserver.kataklysmen.arena.Arena;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Die Arenen leben nur im Speicher: Bloecke, Entities und POI der Riss-Dimension kommen nie auf die Platte. Jeder Kampf baut seine
 * Arena neu, und solange einer laeuft, haelt {@link Arena} sie ganz geladen.
 */
@Mixin(RegionFileStorage.class)
public abstract class ArenaSpeicherMixin {
    @Shadow @Final private RegionStorageInfo info;

    @Inject(method = "write", at = @At("HEAD"), cancellable = true)
    private void kataklysmen$nichtSchreiben(ChunkPos pos, CompoundTag tag, CallbackInfo ci) {
        if (info.dimension() == Arena.DIMENSION) ci.cancel();
    }

    @Inject(method = "read", at = @At("HEAD"), cancellable = true)
    private void kataklysmen$nichtsDa(ChunkPos pos, CallbackInfoReturnable<CompoundTag> ci) {
        if (info.dimension() == Arena.DIMENSION) ci.setReturnValue(null);
    }
}
