package net.gameoverse.controllerplus.client;

import net.fabricmc.loader.api.FabricLoader;
import net.gameoverse.controllerplus.mixin.CreativeModeInventoryScreenAccessor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;

/** Which screens get our JEI keys. */
final class Screens {
    private static final boolean JEI = FabricLoader.getInstance().isModLoaded("jei");
    private static final String JEI_RECIPES = "mezz.jei.gui.recipes.RecipesGui";

    private Screens() {
    }

    /**
     * An inventory/container screen or JEI's recipe screen, with no text field focused (anvil name, creative or JEI
     * search, sign...), so typing and Controlify's own navigation are untouched.
     */
    static boolean jeiKeys(Screen screen) {
        if (!JEI || screen == null) return false;
        if (!(screen instanceof AbstractContainerScreen<?>) && !isJeiRecipes(screen)) return false;
        return !textFocused(screen);
    }

    static boolean isJeiRecipes(Screen screen) {
        for (Class<?> c = screen.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
            if (c.getName().equals(JEI_RECIPES)) return true;
        }
        return false;
    }

    private static boolean textFocused(Screen screen) {
        GuiEventListener focused = screen.getFocused();
        if (focused instanceof EditBox box && box.isFocused()) return true;
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox box && box.isFocused()) return true;
        }
        if (screen instanceof CreativeModeInventoryScreen) {
            EditBox search = ((CreativeModeInventoryScreenAccessor) screen).gcp$getSearchBox();
            return search != null && search.isFocused() && search.isVisible();
        }
        return false;
    }
}
