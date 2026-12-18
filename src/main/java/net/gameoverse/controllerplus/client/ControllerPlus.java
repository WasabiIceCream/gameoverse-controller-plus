package net.gameoverse.controllerplus.client;

import static net.gameoverse.controllerplus.client.ControllerPlusControlify.ASTRONOMY_INFO;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.ASTRONOMY_MODE;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.CRAWL;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.DROP_ONE;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.JEI_RECIPE_BACK;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.JEI_SHOW_RECIPE;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.JEI_SHOW_USES;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.SPELL_SLOTS;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.SPYGLASS;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.ZOOM_IN;
import static net.gameoverse.controllerplus.client.ControllerPlusControlify.ZOOM_OUT;

import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.api.action.ActionAccessor;
import dev.isxander.controlify.api.controller.Controller;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.gameoverse.controllerplus.compat.JeiBridge;
import net.gameoverse.controllerplus.compat.ScreenKeys;
import net.gameoverse.controllerplus.compat.SpellSlots;
import net.gameoverse.controllerplus.compat.SpyglassAstronomy;
import net.gameoverse.controllerplus.compat.SpyglassImprovements;
import net.gameoverse.controllerplus.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads our actions once per client tick and does what they mean. Controlify 4 does the triggering (taps, long
 * presses, chords, repeats); what stays here is what a key mapping can't express: spell slots whose key changes with
 * the spell bar, toggles that refuse to change state when that would desync (no spyglass, no room to stand), one-item
 * drops, scoped zoom steps, Spyglass Astronomy and JEI's screen keys.
 */
public final class ControllerPlus {
    public static final String MOD_ID = "gameoverse_controller_plus";
    private static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    private static final ControllerPlus INSTANCE = new ControllerPlus();

    public static final String CRAWL_KEY = "key.crawl";
    public static final String SPYGLASS_KEY = "key.spyglass-improvements.use";
    /** Ticks a key is held for a one-off press (vanilla polls some keys only every few ticks). */
    private static final int PULSE_TICKS = 3;
    /** Ticks the spyglass toggle may stay on without the spyglass coming up before it is released. */
    private static final int SPYGLASS_GRACE_TICKS = 10;

    private final boolean spellEngine = FabricLoader.getInstance().isModLoaded("spell_engine");
    /** Spell slot (0-based) -> the key held for it. */
    private final Map<Integer, KeyMapping> spellKeys = new HashMap<>();
    /** Keys pressed briefly, with the ticks left. */
    private final Map<KeyMapping, Integer> pulses = new HashMap<>();
    private final Set<String> warned = new HashSet<>();
    private boolean crawlOn;
    private boolean spyglassOn;
    private int spyglassIdle;

    public static ControllerPlus get() {
        return INSTANCE;
    }

    /** Whether our spyglass toggle is holding the spyglass up. */
    public boolean spyglassToggled() {
        return spyglassOn;
    }

    public void onClientTick(Minecraft mc) {
        Controller controller = ControlifyApi.get().getCurrentController().orElse(null);
        boolean active = controller != null && ControlifyApi.get().currentInputMode().isController() && mc.player != null;
        if (!active) {
            releaseAll();
            return;
        }
        try {
            tick(mc, controller);
        } catch (RuntimeException | LinkageError e) {
            if (warned.add("tick")) LOG.error("Controller Plus tick failed; its actions are off until restart", e);
            releaseAll();
        }
    }

    private void tick(Minecraft mc, Controller controller) {
        LocalPlayer player = mc.player;
        boolean scoped = Scoping.isScoped(mc);

        // Spell slots: held for as long as their action's latch is on, so charged and channelled spells work.
        // Never while scoped (LB/RB zoom then) or with a screen open.
        for (int i = 0; i < SPELL_SLOTS.length; i++) {
            boolean down = spellEngine && mc.screen == null && !scoped && latch(SPELL_SLOTS[i], controller);
            KeyMapping held = spellKeys.get(i);
            if (down) {
                KeyMapping key = held != null ? held : SpellSlots.resolve(i + 1);
                if (key != null) {
                    key.setDown(true);
                    spellKeys.put(i, key);
                }
            } else if (held != null) {
                spellKeys.remove(i);
                if (!spellKeys.containsValue(held) && !pulses.containsKey(held)) held.setDown(false);
            }
        }

        // Spyglass (Spyglass Improvements' key) as a toggle that only turns on with a spyglass to raise.
        if (pulse(SPYGLASS, controller)) {
            if (spyglassOn) {
                setSpyglass(false);
            } else if (!SpyglassImprovements.canScope(player)) {
                player.sendOverlayMessage(Component.translatable("gameoverse_controller_plus.no_spyglass"));
            } else {
                setSpyglass(true);
            }
        }
        if (spyglassOn) {
            if (scoped || player.isUsingItem()) {
                spyglassIdle = 0;
            } else if (++spyglassIdle > SPYGLASS_GRACE_TICKS) {
                setSpyglass(false); // the spyglass never came up, or was put away
            }
            hold(SPYGLASS_KEY, spyglassOn);
        }

        // Crawl's key only requests crawling while it is down; released under a low ceiling the game keeps the
        // player crawling, so turning the toggle off there is refused and the toggle always matches the pose.
        if (pulse(CRAWL, controller)) {
            if (crawlOn && !roomToStand(player)) {
                player.sendOverlayMessage(Component.translatable("gameoverse_controller_plus.no_room_to_stand"));
            } else {
                crawlOn = !crawlOn;
                if (!crawlOn) hold(CRAWL_KEY, false);
            }
        }
        if (crawlOn) hold(CRAWL_KEY, true);

        // One item per pulse (the action repeats while held), through vanilla's Drop key like a press of Q.
        while (pulse1(DROP_ONE, controller)) dropOne(mc);

        while (pulse1(ZOOM_IN, controller)) Scoping.scrollStep(1);
        while (pulse1(ZOOM_OUT, controller)) Scoping.scrollStep(-1);

        if (pulse(ASTRONOMY_MODE, controller) && SpyglassAstronomy.LOADED) {
            // Spyglass Astronomy cycles its mode when the pick key goes down while scoped; a short hold, never a click.
            KeyMapping pick = mc.options.keyPickItem;
            pick.setDown(true);
            pulses.put(pick, PULSE_TICKS);
        }
        if (pulse(ASTRONOMY_INFO, controller) && SpyglassAstronomy.LOADED && mc.getConnection() != null) {
            mc.getConnection().sendCommand("sga:info"); // a Fabric client command, run locally
        }

        // Recipes and uses through JEI's API (JeiBridge); back has no API, so it stays a key press.
        if (pulse(JEI_SHOW_RECIPE, controller)) JeiBridge.show(false);
        if (pulse(JEI_SHOW_USES, controller)) JeiBridge.show(true);
        List<String> screenKeys = new ArrayList<>(1);
        if (pulse(JEI_RECIPE_BACK, controller)) screenKeys.add("key.jei.recipeBack");
        for (String key : screenKeys) ScreenKeys.press(key);

        var it = pulses.entrySet().iterator();
        while (it.hasNext()) {
            var p = it.next();
            if (p.getValue() <= 1) {
                it.remove();
                if (!spellKeys.containsValue(p.getKey())) p.getKey().setDown(false);
            } else {
                p.setValue(p.getValue() - 1);
            }
        }
    }

    private void setSpyglass(boolean on) {
        spyglassOn = on;
        spyglassIdle = 0;
        if (!on) hold(SPYGLASS_KEY, false);
    }

    /** Releases every key we hold (controller gone, keyboard used, world left). */
    public void releaseAll() {
        for (KeyMapping key : spellKeys.values()) key.setDown(false);
        spellKeys.clear();
        for (KeyMapping key : pulses.keySet()) key.setDown(false);
        pulses.clear();
        if (crawlOn) hold(CRAWL_KEY, false);
        if (spyglassOn) hold(SPYGLASS_KEY, false);
        crawlOn = false;
        spyglassOn = false;
        spyglassIdle = 0;
    }

    private void hold(String name, boolean down) {
        KeyMapping key = KeyMapping.get(name);
        if (key != null) {
            key.setDown(down);
        } else if (warned.add(name)) {
            LOG.warn("Key {} isn't registered (mod missing?); its controller action does nothing", name);
        }
    }

    private static boolean latch(ActionAccessor accessor, Controller controller) {
        Action action = accessor == null ? null : accessor.onOrNull(controller);
        return action != null && action.latch().isLatchActive();
    }

    /** True once however many pulses arrived. */
    private static boolean pulse(ActionAccessor accessor, Controller controller) {
        Action action = accessor == null ? null : accessor.onOrNull(controller);
        return action != null && action.pulse().consumeAllPulses();
    }

    /** True once per pulse. */
    private static boolean pulse1(ActionAccessor accessor, Controller controller) {
        Action action = accessor == null ? null : accessor.onOrNull(controller);
        return action != null && action.pulse().consumePulse();
    }

    /** One click of vanilla's Drop key: Minecraft then drops one item from the held stack. */
    private static void dropOne(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        KeyMappingAccessor drop = (KeyMappingAccessor) mc.options.keyDrop;
        drop.gcp$setClickCount(drop.gcp$getClickCount() + 1);
    }

    /** Vanilla's own test for standing or crouching. */
    private static boolean roomToStand(LocalPlayer player) {
        for (Pose pose : new Pose[] {Pose.STANDING, Pose.CROUCHING}) {
            if (player.level().noCollision(player,
                    player.getDimensions(pose).makeBoundingBox(player.position()).deflate(1.0E-7))) {
                return true;
            }
        }
        return false;
    }
}
