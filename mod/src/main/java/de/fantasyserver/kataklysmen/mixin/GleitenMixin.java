package de.fantasyserver.kataklysmen.mixin;

import de.fantasyserver.kataklysmen.arena.Flugverbot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hier beginnt jedes Gleiten, auch das von anderen Mods: In den Arenen kommt es nicht in Gang ({@link Flugverbot}). */
@Mixin(Player.class)
public abstract class GleitenMixin {
    @Inject(method = "startFallFlying", at = @At("HEAD"), cancellable = true)
    private void kataklysmen$nichtInDerArena(CallbackInfo ci) {
        if (Flugverbot.gilt((Player) (Object) this)) ci.cancel();
    }
}
