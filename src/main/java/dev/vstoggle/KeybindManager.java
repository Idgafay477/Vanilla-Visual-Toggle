package dev.vstoggle;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;

/** Registers the two profile binds and resolves the Shift+Ö chord without double toggles. */
public final class KeybindManager {
    private static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(
        Identifier.of(VanillaSettingsToggleClient.MOD_ID, "general")
    );

    private KeyBinding rightShift;
    private KeyBinding layoutKey;
    private boolean registered;
    private boolean primaryCycleActive;
    private boolean layoutCycleActive;
    private boolean primaryCycleConsumed;
    private boolean layoutCycleConsumed;
    private boolean cleanGestureRequested;
    private boolean chordLatched;

    public void register() {
        if (registered) return;
        registered = true;

        rightShift = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.vanilla_settings_toggle.toggle_right_shift",
            InputUtil.Type.KEYSYM,
            InputUtil.GLFW_KEY_RIGHT_SHIFT,
            CATEGORY
        ));
        // GLFW names physical keys using the US layout. This is Ö on German
        // layouts and naturally falls back to ';' on layouts without Ö.
        layoutKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.vanilla_settings_toggle.toggle_layout",
            InputUtil.Type.KEYSYM,
            InputUtil.GLFW_KEY_SEMICOLON,
            CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        if (VanillaSettingsToggleClient.config() == null || !VanillaSettingsToggleClient.config().cleanProfile.enableKeybinds) {
            drain(rightShift);
            drain(layoutKey);
            resetState();
            return;
        }

        boolean primaryPressed = drain(rightShift);
        boolean layoutPressed = drain(layoutKey);
        boolean primaryDown = rightShift.isPressed();
        boolean layoutDown = layoutKey.isPressed();

        if (primaryPressed || (!primaryCycleActive && primaryDown)) {
            primaryCycleActive = true;
            primaryCycleConsumed = false;
        }
        if (layoutPressed || (!layoutCycleActive && layoutDown)) {
            layoutCycleActive = true;
            layoutCycleConsumed = false;
        }

        boolean shiftHeld = InputUtil.isKeyPressed(client.getWindow(), InputUtil.GLFW_KEY_LEFT_SHIFT)
            || InputUtil.isKeyPressed(client.getWindow(), InputUtil.GLFW_KEY_RIGHT_SHIFT);
        boolean primaryIsShift = isShiftBinding(rightShift);
        boolean layoutIsShift = isShiftBinding(layoutKey);

        // A chord begins on overlap, whichever key was pressed first. Treat a
        // same-tick press of a shift-bound primary as held too, so very quick
        // Right Shift + layout-key taps are not misclassified as Clean.
        boolean chordOverlap = !layoutIsShift
            && (layoutDown || layoutPressed)
            && (shiftHeld || (primaryPressed && primaryIsShift));
        if (chordOverlap && primaryCycleActive && primaryIsShift) {
            primaryCycleConsumed = true;
        }
        if (chordOverlap && !chordLatched) {
            chordLatched = true;
            layoutCycleConsumed = true;
            cleanGestureRequested = false;
            VanillaSettingsToggleClient.visuals().toggle(client);
        }
        if (!layoutDown || !shiftHeld) chordLatched = false;

        if (primaryCycleActive && !primaryDown) {
            if (!primaryCycleConsumed) cleanGestureRequested = true;
            primaryCycleActive = false;
            primaryCycleConsumed = false;
        }
        if (layoutCycleActive && !layoutDown) {
            if (!layoutCycleConsumed) cleanGestureRequested = true;
            layoutCycleActive = false;
            layoutCycleConsumed = false;
        }

        // Coalesce two Clean bindings pressed in the same gesture into one
        // action, while still allowing repeated layout-key taps with Shift held
        // to form repeated Crystal chords.
        if (!primaryCycleActive && !layoutCycleActive && !primaryDown && !layoutDown && cleanGestureRequested) {
            cleanGestureRequested = false;
            VanillaSettingsToggleClient.profiles().toggle(client);
        }
    }

    private void resetState() {
        primaryCycleActive = false;
        layoutCycleActive = false;
        primaryCycleConsumed = false;
        layoutCycleConsumed = false;
        cleanGestureRequested = false;
        chordLatched = false;
    }

    private static boolean isShiftBinding(KeyBinding binding) {
        String key = binding.getBoundKeyTranslationKey();
        return "key.keyboard.left.shift".equals(key) || "key.keyboard.right.shift".equals(key);
    }

    private static boolean drain(KeyBinding binding) {
        boolean pressed = false;
        while (binding.wasPressed()) pressed = true;
        return pressed;
    }
}
