package net.gameoverse.controllerplus.mixin;

import net.fabricmc.loader.api.FabricLoader;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Confirms after transformation that each hook really landed in {@code pushState}. Both injectors
 * use {@code require = 0} so a Controlify change can't crash the game; this is what makes such a
 * change loud in the log instead of silent.
 */
public final class ControllerPlusMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("gameoverse_controller_plus");

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (mixinClassName.endsWith("VirtualMouseStateMixin")) {
            if (callsHandler(targetClass, "updateScroll", "gcp$stickScroll")) {
                LOG.info("Controlify hook applied: stick scrolling (VirtualMouseState.updateScroll)");
            } else {
                LOG.warn("Controlify hook NOT applied: stick scrolling; the Guide, Field Guide, Scholar books and other "
                        + "whole-notch screens scroll with Controlify's own (fractional) scrolling. "
                        + "Controlify's VirtualMouseState.updateScroll changed.");
            }
        } else if (mixinClassName.endsWith("SpyglassAstronomyClientMixin")) {
            if (callsHandler(targetClass, "isntHoldingSpyglass", "gcp$scopingCountsAsHolding")) {
                LOG.info("Spyglass Astronomy hook applied: star mode kept while scoping without a spyglass in hand");
            } else {
                LOG.warn("Spyglass Astronomy hook NOT applied: its star mode resets unless a spyglass is held in hand. "
                        + "SpyglassAstronomyClient.isntHoldingSpyglass changed.");
            }
        } else if (mixinClassName.endsWith("KeyBindingViewModelMixin") || mixinClassName.endsWith("SpellHotBarWidgetMixin")) {
            boolean label = mixinClassName.endsWith("KeyBindingViewModelMixin");
            String method = label ? "from" : "drawKeybinding";
            if (callsHandler(targetClass, method, label ? "gcp$controllerLabel" : "gcp$drawGlyph")) {
                LOG.info("Spell Engine hook applied: spell hotbar controller glyphs ({})", method);
            } else {
                LOG.warn("Spell Engine hook NOT applied: spell hotbar controller glyphs ({}); the spell hotbar shows "
                        + "keyboard keys. Spell Engine's HudRenderHelper changed.", method);
            }
        }
    }

    private static boolean callsHandler(ClassNode cls, String method, String handlerName) {
        for (MethodNode m : cls.methods) {
            if (!m.name.equals(method)) continue;
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof MethodInsnNode call && call.name.contains(handlerName)) return true;
            }
        }
        return false;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        // Spell Engine's hotbar glyphs only when Spell Engine is installed (its classes are compile-only).
        if (mixinClassName.contains(".mixin.astronomy.")) return FabricLoader.getInstance().isModLoaded("spyglass_astronomy");
        return !mixinClassName.contains(".mixin.spell.") || FabricLoader.getInstance().isModLoaded("spell_engine");
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
