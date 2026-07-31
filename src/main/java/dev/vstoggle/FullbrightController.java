package dev.vstoggle;

import dev.vstoggle.config.ModConfig;
import net.minecraft.client.MinecraftClient;

/** Smoothly drives a lightmap-only Fullbright amount without persisting gamma changes. */
public final class FullbrightController {
    private double startValue;
    private double targetValue;
    private long transitionStartedNanos = System.nanoTime();
    private long transitionDurationNanos = 1L;
    private boolean finalFramePending;

    public void recompute(MinecraftClient client) {
        ModConfig config = VanillaSettingsToggleClient.config();
        if (config == null || client.options == null) return;

        boolean cleanRequest = config.runtime.cleanActive
            && config.runtime.cleanSnapshot != null
            && config.runtime.cleanSnapshot.fullbrightApplied;
        boolean crystalRequest = config.crystalPvp.enabled && config.crystalPvp.fullbright;
        boolean shouldBeRequested = cleanRequest || crystalRequest;

        double destination = shouldBeRequested ? config.fullbright.strength : 0.0D;
        transitionTo(destination, config.fullbright.transitionSeconds);
    }

    private void transitionTo(double destination, double seconds) {
        destination = Math.max(0.0D, Math.min(1.0D, destination));
        double current = sample(System.nanoTime());
        if (Math.abs(destination - targetValue) < 1.0E-6D) return;

        startValue = current;
        targetValue = destination;
        transitionStartedNanos = System.nanoTime();
        transitionDurationNanos = Math.max(1L, (long)(Math.max(0.1D, Math.min(5.0D, seconds)) * 1_000_000_000.0D));
        finalFramePending = true;
    }

    public float getRenderStrength() {
        return (float)sample(System.nanoTime());
    }

    public boolean isTransitioning() {
        if (System.nanoTime() - transitionStartedNanos < transitionDurationNanos) return true;
        if (!finalFramePending) return false;
        finalFramePending = false;
        return true;
    }

    private double sample(long now) {
        double progress = Math.max(0.0D, Math.min(1.0D, (double)(now - transitionStartedNanos) / transitionDurationNanos));
        double eased = progress < 0.5D
            ? 4.0D * progress * progress * progress
            : 1.0D - Math.pow(-2.0D * progress + 2.0D, 3.0D) / 2.0D;
        return startValue + (targetValue - startValue) * eased;
    }
}
