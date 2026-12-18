package net.gameoverse.controllerplus.client;

import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.api.action.ActionBinding;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.api.input.LogicalInput;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.gui.font.ComponentFontHelper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.gameoverse.controllerplus.compat.SpellSlots;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Controller glyphs on Spell Engine's spell hotbar. Spell Engine labels each slot with its keyboard key
 * ({@code HudRenderHelper.SpellHotBarWidget.KeyBindingViewModel.from}: a texture for mouse buttons, else the
 * key's name as text). With a controller in use, a slot's label becomes the buttons that cast it:
 * <ul>
 *   <li>the slot on the use key (an item's own use, e.g. a shield, or a spell on use): Controlify's use binding;</li>
 *   <li>spell slot n: our {@code spell_slot_n} bind (LB/RB + a face button by default);</li>
 *   <li>any other key: the Controlify binding that emulates it, if bound.</li>
 * </ul>
 * The label is a marker string; {@link #draw} renders the glyph component in Spell Engine's
 * {@code drawKeybinding}, which only knows plain text.
 */
public final class SpellHudGlyphs {
    private static final Logger LOG = LoggerFactory.getLogger("gameoverse_controller_plus");
    public static final boolean SPELL_ENGINE = FabricLoader.getInstance().isModLoaded("spell_engine");
    private static final String MARK = "gcp:";
    private static final int SPELL_SLOTS = 8;
    private static final Map<String, Entry> ENTRIES = new HashMap<>();
    private static boolean failed;
    /** Centre x of the first slot of the layer group being drawn (slots are drawn left to right). */
    private static int groupStartX;

    /**
     * One slot's label. A spell slot on a layer bind shows only its face button; the layer's modifier
     * (LB/RB) is drawn once above its group of consecutive slots, by the group's last slot.
     */
    private record Entry(Component glyph, Component header, boolean groupStart, boolean groupEnd) {
        static Entry single(Component glyph) {
            return new Entry(glyph, null, false, false);
        }
    }

    private SpellHudGlyphs() {
    }

    /** A marker label for this key's controller glyph, or null to keep Spell Engine's own label. */
    public static String label(KeyMapping key) {
        if (failed || key == null || !SPELL_ENGINE) return null;
        try {
            ControlifyApi api = ControlifyApi.get();
            if (!api.currentInputMode().isController()) return null;
            Controller controller = api.getCurrentController().orElse(null);
            if (controller == null) return null;
            Entry entry = entry(key, controller);
            if (entry == null) return null;
            String label = MARK + key.getName();
            ENTRIES.put(label, entry);
            return label;
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOG.error("Controller glyphs on Spell Engine's spell hotbar failed; it shows keyboard keys", e);
            return null;
        }
    }

    private static Entry entry(KeyMapping key, Controller controller) {
        if (key == Minecraft.getInstance().options.keyUse) return single(actionGlyph(USE, controller));
        int count = Math.min(SpellSlots.count(), SPELL_SLOTS);
        for (int n = 1; n <= count; n++) {
            if (SpellSlots.resolve(n) != key) continue;
            LogicalInput input = slotInput(n, controller);
            if (input == null) return null;
            if (!(input instanceof LogicalInput.ModifiedChord chord)) return single(glyph(input, controller));
            // A chord's modifiers are drawn once above its group of consecutive slots sharing them.
            LogicalInput prev = n > 1 ? slotInput(n - 1, controller) : null;
            LogicalInput next = n < count ? slotInput(n + 1, controller) : null;
            return new Entry(glyph(new LogicalInput.Single(chord.trigger()), controller), modifiersGlyph(chord, controller),
                    !sameModifiers(prev, chord), !sameModifiers(next, chord));
        }
        return single(actionGlyph(Identifier.fromNamespaceAndPath("controlify_modded",
                key.getName().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_")), controller));
    }

    private static final Identifier USE = Identifier.fromNamespaceAndPath("controlify", "use");

    private static Entry single(Component glyph) {
        return glyph == null ? null : Entry.single(glyph);
    }

    /** The first binding of spell slot {@code n}'s action, or null if unbound. */
    private static LogicalInput slotInput(int n, Controller controller) {
        Action action = ControllerPlusControlify.SPELL_SLOTS[n - 1] == null ? null
                : ControllerPlusControlify.SPELL_SLOTS[n - 1].onOrNull(controller);
        if (action == null) return null;
        List<ActionBinding> bindings = action.bindings();
        return bindings.isEmpty() ? null : bindings.getFirst().input();
    }

    private static boolean sameModifiers(LogicalInput other, LogicalInput.ModifiedChord chord) {
        return other instanceof LogicalInput.ModifiedChord o && o.modifiers().equals(chord.modifiers());
    }

    private static Component glyph(LogicalInput input, Controller controller) {
        return Controlify.instance().inputFontMapper().getComponentFromInput(controller.typeId(), input);
    }

    private static Component modifiersGlyph(LogicalInput.ModifiedChord chord, Controller controller) {
        var out = Component.empty();
        boolean first = true;
        for (Identifier modifier : chord.modifiers()) {
            if (!first) out.append("+");
            first = false;
            out.append(glyph(new LogicalInput.Single(modifier), controller));
        }
        return out;
    }

    /** The glyph of an action's current binding, or null if the action is missing or unbound. */
    private static Component actionGlyph(Identifier id, Controller controller) {
        Action action = controller.input().getAction(id);
        if (action == null || action.bindings().isEmpty()) return null;
        return Controlify.instance().inputFontMapper().getComponentFromAction(controller.typeId(), action);
    }

    /**
     * Draws a marker label's glyph where Spell Engine would draw that label: {@code x} is the left edge
     * (LEADING), right edge (TRAILING) or centre; {@code vTrailing} puts the bottom at {@code y}. A layer
     * group's last slot also draws the modifier centred above the group. False if the label isn't ours.
     */
    public static boolean draw(GuiGraphicsExtractor context, Font font, String label, int x, int y,
                               boolean hLeading, boolean hTrailing, boolean vTrailing) {
        if (label == null || !label.startsWith(MARK)) return false;
        Entry entry = ENTRIES.get(label);
        if (entry == null) return true;
        int width = font.width(entry.glyph());
        int height = ComponentFontHelper.getComponentHeight(font, entry.glyph());
        int left = hLeading ? x : hTrailing ? x - width : x - width / 2;
        int top = vTrailing ? y - height : y - height / 2;
        context.text(font, entry.glyph(), left, top, -1, false);
        int centre = left + width / 2;
        if (entry.groupStart()) groupStartX = centre;
        if (entry.groupEnd() && entry.header() != null) {
            int headerWidth = font.width(entry.header());
            int headerHeight = ComponentFontHelper.getComponentHeight(font, entry.header());
            int middle = (groupStartX + centre) / 2;
            context.text(font, entry.header(), middle - headerWidth / 2, top - headerHeight - 1, -1, false);
        }
        return true;
    }
}
