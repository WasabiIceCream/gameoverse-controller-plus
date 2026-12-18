package net.gameoverse.controllerplus.client;

import dev.isxander.controlify.api.contextual.ContextualStateSink;
import net.gameoverse.controllerplus.compat.SpyglassAstronomy;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Facts our guide rules test: {@code scoped}, {@code spyglass_toggled} (our D-up toggle holds the spyglass up) and
 * {@code star_mode_0..2} (Spyglass Astronomy's edit mode while scoped).
 */
final class GuideFacts {
    static final Identifier SCOPED = ControllerPlusControlify.id("scoped");
    static final Identifier SPYGLASS_TOGGLED = ControllerPlusControlify.id("spyglass_toggled");
    private static final Identifier[] STAR_MODE = {
        ControllerPlusControlify.id("star_mode_0"), ControllerPlusControlify.id("star_mode_1"), ControllerPlusControlify.id("star_mode_2")
    };

    private GuideFacts() {
    }

    static void inGame(ContextualStateSink sink) {
        Minecraft mc = Minecraft.getInstance();
        boolean scoped = mc.screen == null && Scoping.isScoped(mc);
        sink.contributeFact(SCOPED, scoped);
        sink.contributeFact(SPYGLASS_TOGGLED, ControllerPlus.get().spyglassToggled());
        int mode = scoped ? SpyglassAstronomy.editMode() : -1;
        for (int i = 0; i < STAR_MODE.length; i++) sink.contributeFact(STAR_MODE[i], mode == i);
    }
}
