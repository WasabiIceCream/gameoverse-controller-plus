package net.gameoverse.controllerplus.mixin.astronomy;

import net.gameoverse.controllerplus.client.Scoping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Spyglass Astronomy resets its star mode to normal every tick unless a spyglass is in the main hand or offhand
 * ({@code isntHoldingSpyglass}). Spyglass Improvements (our D-up toggle) scopes with a spyglass from the inventory or
 * belt slot, so the mode never stuck: Y seemed to do nothing and the draw/select ring never showed. While the player
 * is scoping, count the spyglass as held.
 */
@Pseudo
@Mixin(targets = "com.nettakrim.spyglass_astronomy.SpyglassAstronomyClient", remap = false)
abstract class SpyglassAstronomyClientMixin {
    @Inject(method = "isntHoldingSpyglass", at = @At("HEAD"), cancellable = true, require = 0)
    private static void gcp$scopingCountsAsHolding(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && Scoping.isScoped(mc)) cir.setReturnValue(false);
    }
}
