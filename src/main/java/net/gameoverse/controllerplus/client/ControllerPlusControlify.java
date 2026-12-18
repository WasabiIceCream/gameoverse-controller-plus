package net.gameoverse.controllerplus.client;

import dev.isxander.controlify.api.ControlifyEntrypoint;
import dev.isxander.controlify.api.ControlifyEvents;
import dev.isxander.controlify.api.contextual.BuiltinContextualDomains;
import dev.isxander.controlify.api.action.ActionAccessor;
import dev.isxander.controlify.api.action.ActionEvents;
import dev.isxander.controlify.api.action.ActionLayerMode;
import dev.isxander.controlify.api.action.ActionSpec;
import dev.isxander.controlify.api.action.BuiltinActionLayers;
import dev.isxander.controlify.api.controllermanager.ControllerEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Controlify 4 entrypoint: our layers and actions. How each action is triggered (tap, long press, hold, repeat) is in
 * {@code assets/controlify/controller/activators.json}, its default buttons in {@code .../default_bind/default.json};
 * both are resource data, and players rebind everything in Controlify's own controls screen. The same files give
 * Controlify's automatic actions for other mods' key mappings (Skill Forest, Guide, World Tier, map, hotbar row,
 * boots toggle) their gestures and buttons, so those need no code here.
 */
public final class ControllerPlusControlify implements ControlifyEntrypoint {
    /** Looking through a spyglass (or zooming): LB/RB zoom, Y and X drive Spyglass Astronomy. */
    public static final Identifier SCOPED = id("scoped");
    /** Inventory/container screens and JEI's recipe screen, no text field focused: RS shows recipes or uses. */
    public static final Identifier JEI_KEYS = id("jei_keys");
    /** JEI's recipe screen: Y goes back to the previous recipes. */
    public static final Identifier JEI_RECIPES = id("jei_recipes");

    public static final ActionAccessor[] SPELL_SLOTS = new ActionAccessor[8];
    public static ActionAccessor SPYGLASS;
    public static ActionAccessor CRAWL;
    public static ActionAccessor DROP_ONE;
    public static ActionAccessor ZOOM_IN;
    public static ActionAccessor ZOOM_OUT;
    public static ActionAccessor ASTRONOMY_MODE;
    public static ActionAccessor ASTRONOMY_INFO;
    public static ActionAccessor JEI_SHOW_RECIPE;
    public static ActionAccessor JEI_SHOW_USES;
    public static ActionAccessor JEI_RECIPE_BACK;

    private static final Component CATEGORY = Component.translatable("gameoverse_controller_plus.title");

    @Override
    public void onControlifyInitialize() {
        ActionEvents.REGISTER_LAYERS.subscribeForever(layers -> {
            layers.layer(SCOPED)
                    .mode(ActionLayerMode.OVERLAY)
                    .activeWhen(mc -> mc.screen == null && Scoping.isScoped(mc))
                    .requires(BuiltinActionLayers.IN_GAME)
                    .above(BuiltinActionLayers.IN_GAME)
                    .below(BuiltinActionLayers.ANY_SCREEN)
                    .register();
            layers.layer(JEI_KEYS)
                    .mode(ActionLayerMode.OVERLAY)
                    .activeWhen(mc -> Screens.jeiKeys(mc.screen))
                    .requires(BuiltinActionLayers.ANY_SCREEN)
                    .above(BuiltinActionLayers.V_MOUSE_CURSOR)
                    .below(BuiltinActionLayers.RADIAL_MENU)
                    .register();
            layers.layer(JEI_RECIPES)
                    .mode(ActionLayerMode.OVERLAY)
                    .activeWhen(mc -> Screens.jeiKeys(mc.screen) && Screens.isJeiRecipes(mc.screen))
                    .requires(JEI_KEYS)
                    .above(JEI_KEYS)
                    .below(BuiltinActionLayers.RADIAL_MENU)
                    .register();
        });
        ActionEvents.REGISTER_ACTIONS.subscribeForever(actions -> {
            for (int i = 0; i < SPELL_SLOTS.length; i++) {
                SPELL_SLOTS[i] = actions.register(spec("spell_slot_" + (i + 1), BuiltinActionLayers.IN_GAME));
            }
            SPYGLASS = actions.register(spec("spyglass", BuiltinActionLayers.IN_GAME));
            CRAWL = actions.register(spec("crawl", BuiltinActionLayers.IN_GAME));
            DROP_ONE = actions.register(spec("drop_one", BuiltinActionLayers.IN_GAME));
            ZOOM_IN = actions.register(spec("zoom_in", SCOPED));
            ZOOM_OUT = actions.register(spec("zoom_out", SCOPED));
            ASTRONOMY_MODE = actions.register(spec("astronomy_mode", SCOPED));
            ASTRONOMY_INFO = actions.register(spec("astronomy_info", SCOPED));
            JEI_SHOW_RECIPE = actions.register(spec("jei_show_recipe", JEI_KEYS));
            JEI_SHOW_USES = actions.register(spec("jei_show_uses", JEI_KEYS));
            JEI_RECIPE_BACK = actions.register(spec("jei_recipe_back", JEI_RECIPES));
        });
        // Our crawl and spyglass toggles hold these keys themselves; Controlify's automatic actions for them would
        // write the same keys every frame and release them under us.
        ActionEvents.REGISTER_PROXIES.subscribeForever(proxies -> {
            for (String name : new String[] {ControllerPlus.CRAWL_KEY, ControllerPlus.SPYGLASS_KEY}) {
                KeyMapping key = KeyMapping.get(name);
                if (key != null) proxies.dontAutoProxyKeyMapping(key);
            }
        });
        // Facts for our button guide rules (assets/controlify/controller/contextual/guide/*.json). A rule only shows
        // while its action is reachable, so the scoped and JEI lines already follow our layers.
        try {
            BuiltinContextualDomains.IN_GAME.registerContributor((context, sink) -> GuideFacts.inGame(sink));
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger(ControllerPlus.MOD_ID).warn("Could not add Controller Plus guide facts; scoped hints are off", e);
        }
        ControllerEvents.CONTROLLER_DISCONNECTED.subscribeForever(e -> ControllerPlus.get().releaseAll());
        ControlifyEvents.INPUT_MODE_CHANGED.subscribeForever(e -> {
            if (!e.mode().isController()) ControllerPlus.get().releaseAll();
        });
    }

    private static ActionSpec spec(String path, Identifier layer) {
        return ActionSpec.builder().id(id(path)).category(CATEGORY).layer(layer).build();
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ControllerPlus.MOD_ID, path);
    }

}
