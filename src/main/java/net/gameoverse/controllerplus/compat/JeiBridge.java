package net.gameoverse.controllerplus.compat;

import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.gameoverse.controllerplus.mixin.AbstractContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * JEI plugin (Fabric entrypoint {@code jei_mod_plugin}) so RS can open recipes and uses through JEI's API: the
 * ingredient under the cursor in JEI's item list, bookmarks or recipe screen, else the hovered inventory slot's item.
 * A synthetic R/U key press stopped reaching JEI with Controlify 4.1 / JEI 29.54. Only loaded when JEI is.
 */
public final class JeiBridge implements IModPlugin {
    private static IJeiRuntime runtime;

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("gameoverse_controller_plus", "jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    /** Opens JEI on what's under the cursor: its recipes ({@code uses == false}) or its uses. False if nothing. */
    public static boolean show(boolean uses) {
        IJeiRuntime rt = runtime;
        if (rt == null) return false;
        Optional<ITypedIngredient<?>> ingredient = underMouse(rt);
        if (ingredient.isEmpty()) return false;
        RecipeIngredientRole role = uses ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT;
        rt.getRecipesGui().show(focus(rt, role, ingredient.get()));
        return true;
    }

    private static <T> mezz.jei.api.recipe.IFocus<T> focus(IJeiRuntime rt, RecipeIngredientRole role, ITypedIngredient<T> ingredient) {
        return rt.getJeiHelpers().getFocusFactory().createFocus(role, ingredient);
    }

    private static Optional<ITypedIngredient<?>> underMouse(IJeiRuntime rt) {
        Optional<ITypedIngredient<?>> found = rt.getIngredientListOverlay().getIngredientUnderMouse();
        if (found.isEmpty()) found = rt.getBookmarkOverlay().getIngredientUnderMouse();
        if (found.isEmpty()) {
            Optional<ItemStack> inRecipe = rt.getRecipesGui().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
            if (inRecipe.isPresent()) found = typed(rt, inRecipe.get());
        }
        if (found.isEmpty() && Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> screen) {
            Slot slot = ((AbstractContainerScreenAccessor) screen).gcp$getHoveredSlot();
            if (slot != null && slot.hasItem()) found = typed(rt, slot.getItem());
        }
        return found;
    }

    private static Optional<ITypedIngredient<?>> typed(IJeiRuntime rt, ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        return rt.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, stack, false).map(t -> t);
    }
}
