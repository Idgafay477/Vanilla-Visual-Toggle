package dev.vstoggle.integration;

import dev.vstoggle.config.ModConfig;

import java.io.IOException;

/**
 * Direct, reflection-free integration with AppleSkin 3.x's public live config.
 *
 * <p>This class is only instantiated after Fabric Loader confirms that the
 * {@code appleskin} mod is present, keeping AppleSkin a truly optional
 * dependency.</p>
 */
public final class AppleSkinCompat {
    public boolean capture(ModConfig.ProfileSnapshot snapshot) {
        squeek.appleskin.ModConfig appleSkin = squeek.appleskin.ModConfig.INSTANCE;
        if (appleSkin == null) return false;
        OverlayState state = new OverlayState(
            appleSkin.showSaturationHudOverlay,
            appleSkin.showFoodValuesHudOverlay
        );

        snapshot.appleSkinApplied = true;
        snapshot.appleSkinSaturationOverlay = state.saturationOverlay();
        snapshot.appleSkinFoodValuesOverlay = state.foodValuesOverlay();
        return true;
    }

    public void enable() throws IOException {
        setOverlaysEnabled(true);
    }

    public void restore(ModConfig.ProfileSnapshot snapshot) throws IOException {
        setState(new OverlayState(
            snapshot.appleSkinSaturationOverlay,
            snapshot.appleSkinFoodValuesOverlay
        ));
    }

    /** Returns the two live AppleSkin switches managed by this integration. */
    public OverlayState currentState() {
        squeek.appleskin.ModConfig appleSkin = requireConfig();
        return new OverlayState(
            appleSkin.showSaturationHudOverlay,
            appleSkin.showFoodValuesHudOverlay
        );
    }

    /** Applies immediately; AppleSkin reads these public fields every HUD frame. */
    public void setOverlaysEnabled(boolean enabled) throws IOException {
        setState(new OverlayState(enabled, enabled));
    }

    public void setState(OverlayState state) throws IOException {
        squeek.appleskin.ModConfig appleSkin = requireConfig();
        appleSkin.showSaturationHudOverlay = state.saturationOverlay();
        appleSkin.showFoodValuesHudOverlay = state.foodValuesOverlay();
        appleSkin.save();
    }

    private squeek.appleskin.ModConfig requireConfig() {
        squeek.appleskin.ModConfig config = squeek.appleskin.ModConfig.INSTANCE;
        if (config == null) throw new IllegalStateException("AppleSkin configuration is not initialized yet");
        return config;
    }

    public record OverlayState(boolean saturationOverlay, boolean foodValuesOverlay) {
    }
}
