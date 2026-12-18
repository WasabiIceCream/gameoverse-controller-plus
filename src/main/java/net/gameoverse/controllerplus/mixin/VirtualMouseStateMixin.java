package net.gameoverse.controllerplus.mixin;

import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.screenop.VirtualMouseState;
import net.gameoverse.controllerplus.client.StickScroll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whole-notch right-stick scrolling for screens that ignore fractional wheel amounts (see {@link StickScroll}).
 * Controlify's cursor scroll behaviour adds the stick's deflection to {@code scrollY} and {@code updateScroll} sends a
 * fraction of it as a wheel event every frame; for the listed screens that is skipped and whole notches are sent.
 */
@Mixin(value = VirtualMouseState.class, remap = false)
public abstract class VirtualMouseStateMixin {
    @Shadow
    private double scrollY;
    @Shadow
    private double scrollX;

    @Inject(method = "updateScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void gcp$stickScroll(float delta, CallbackInfo ci) {
        Controller controller = ControlifyApi.get().getCurrentController().orElse(null);
        if (controller == null) return;
        Action up = ControlifyActions.VMOUSE_SCROLL_UP.onOrNull(controller);
        Action down = ControlifyActions.VMOUSE_SCROLL_DOWN.onOrNull(controller);
        if (up == null || down == null) return;
        if (StickScroll.handle(up.continuous().getContinuous() - down.continuous().getContinuous())) {
            scrollY = 0;
            scrollX = 0;
            ci.cancel();
        }
    }
}
