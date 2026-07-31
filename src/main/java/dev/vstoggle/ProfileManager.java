package dev.vstoggle;

import dev.vstoggle.config.ModConfig;
import dev.vstoggle.integration.AppleSkinCompat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.option.GameOptions;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Applies and restores Clean Profile as a crash-safe client-thread transaction. */
public final class ProfileManager {
    private CompletableFuture<Void> restoreReloadFuture;
    private boolean restoreReloadInFlight;
    private boolean restoreSawSplashOverlay;
    private long restoreAttemptSequence;
    private long watchedRestoreAttempt;

    public void toggle(MinecraftClient client) {
        runOnClient(client, () -> {
            ModConfig.RuntimeState runtime = VanillaSettingsToggleClient.config().runtime;
            if (restoreReloadInFlight || client.getOverlay() instanceof SplashOverlay) {
                NotificationHelper.warning(client, "A resource reload is already in progress; profile state was left unchanged");
            } else if (runtime.hasCleanRestorePoint()) {
                restoreNormal(client, true);
            } else {
                activateClean(client, true);
            }
        });
    }

    /**
     * Makes the Mod Menu AppleSkin switch a live control instead of merely a
     * preference for the next Clean Profile activation. An explicit change
     * while a restore point exists becomes the user's new normal value, so a
     * later profile restore cannot silently undo the button they just pressed.
     */
    public void setAppleSkinIntegration(MinecraftClient client, boolean enabled) {
        runOnClient(client, () -> applyAppleSkinIntegrationSetting(client, enabled));
    }

    private void applyAppleSkinIntegrationSetting(MinecraftClient client, boolean enabled) {
        ModConfig config = VanillaSettingsToggleClient.config();
        boolean previousPreference = config.cleanProfile.appleSkin;
        ModConfig.ProfileSnapshot snapshot = config.runtime.cleanSnapshot;
        boolean previousSnapshotApplied = snapshot != null && snapshot.appleSkinApplied;
        boolean appleSkinLoaded = FabricLoader.getInstance().isModLoaded("appleskin");

        config.cleanProfile.appleSkin = enabled;
        if (snapshot != null && appleSkinLoaded) snapshot.appleSkinApplied = false;

        // Commit the preference and snapshot decision before touching another
        // mod's live state, preserving crash-safe restoration semantics.
        if (!VanillaSettingsToggleClient.saveConfig()) {
            config.cleanProfile.appleSkin = previousPreference;
            if (snapshot != null) snapshot.appleSkinApplied = previousSnapshotApplied;
            NotificationHelper.warning(client, "AppleSkin setting could not be saved");
            return;
        }

        if (!appleSkinLoaded) {
            NotificationHelper.warning(client, "AppleSkin unavailable; preference saved for when it is installed");
            return;
        }

        AppleSkinCompat compat = new AppleSkinCompat();
        AppleSkinCompat.OverlayState previousState = null;
        try {
            previousState = compat.currentState();
            compat.setOverlaysEnabled(enabled);
            NotificationHelper.status(client, enabled
                ? "AppleSkin saturation and hunger overlays enabled"
                : "AppleSkin saturation and hunger overlays disabled");
        } catch (Exception | LinkageError exception) {
            VanillaSettingsToggleClient.LOGGER.warn("Could not update AppleSkin overlays", exception);

            config.cleanProfile.appleSkin = previousPreference;
            if (snapshot != null) snapshot.appleSkinApplied = previousSnapshotApplied;
            VanillaSettingsToggleClient.saveConfig();
            if (previousState != null) {
                try {
                    compat.setState(previousState);
                } catch (Exception | LinkageError rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
            }
            NotificationHelper.warning(client, "AppleSkin overlays could not be changed");
        }
    }

    public void handleStartup(MinecraftClient client) {
        runOnClient(client, () -> {
            ModConfig config = VanillaSettingsToggleClient.config();

            // A pending restore always wins over the startup preference. It
            // records that the user already requested Normal Profile and that
            // its durable snapshot must not be replaced by a new one.
            if (config.runtime.cleanRestorePending) {
                restoreNormal(client, true);
                return;
            }

            switch (config.cleanProfile.startupProfile) {
                case NORMAL -> {
                    if (config.runtime.cleanActive) restoreNormal(client, true);
                    else VanillaSettingsToggleClient.fullbright().recompute(client);
                }
                case CLEAN -> {
                    if (config.runtime.cleanActive) reapplyClean(client);
                    else if (config.runtime.cleanSnapshot != null) restoreNormal(client, true);
                    else activateClean(client, true);
                }
                case LAST_USED -> {
                    if (config.runtime.cleanActive) reapplyClean(client);
                    else if (config.runtime.cleanSnapshot != null) restoreNormal(client, true);
                    else VanillaSettingsToggleClient.fullbright().recompute(client);
                }
            }
        });
    }

    /**
     * Releases only the transient reload lock after Minecraft has left its
     * loading overlay without completing the returned future. Minecraft 1.21.11
     * uses that behavior for a failed resource reload, so the persistent restore
     * point remains available for another attempt.
     */
    public void tick(MinecraftClient client) {
        if (!restoreReloadInFlight) return;

        CompletableFuture<Void> future = restoreReloadFuture;
        if (future != null && future.isDone()) {
            // The completion callback commits (or reports failure) first.
            return;
        }

        if (client.getOverlay() instanceof SplashOverlay) {
            restoreSawSplashOverlay = true;
            return;
        }

        if (!restoreSawSplashOverlay) return;

        clearRestoreReloadWatch();
        if (VanillaSettingsToggleClient.config().runtime.cleanRestorePending) {
            NotificationHelper.warning(
                client,
                "Resource reload did not complete; the Normal Profile restore point was retained for retry"
            );
        }
    }

    private void activateClean(MinecraftClient client, boolean notify) {
        ModConfig config = VanillaSettingsToggleClient.config();
        if (config.runtime.hasCleanRestorePoint()) return;

        GameOptions options = client.options;
        ResourcePackManager packs = client.getResourcePackManager();
        ModConfig.ProfileSnapshot snapshot = new ModConfig.ProfileSnapshot();
        snapshot.snapshotVersion = ModConfig.ProfileSnapshot.CURRENT_VERSION;
        List<String> details = new ArrayList<>();

        if (config.cleanProfile.fullbright) {
            try {
                snapshot.gamma = options.getGamma().getValue();
                snapshot.fullbrightApplied = true;
            } catch (RuntimeException exception) {
                logFeatureFailure("capture Fullbright brightness", exception);
                details.add("Fullbright unavailable (capture failed)");
            }
        }
        if (config.cleanProfile.resourcePacks) {
            try {
                snapshot.enabledResourcePacks = packs.getEnabledProfiles()
                    .stream()
                    .map(ResourcePackProfile::getId)
                    .toList();
                snapshot.resourcePacksApplied = true;
            } catch (RuntimeException exception) {
                logFeatureFailure("capture resource packs", exception);
                details.add("Resource packs unavailable (capture failed)");
            }
        }
        if (config.cleanProfile.viewBobbing) {
            try {
                snapshot.viewBobbing = options.getBobView().getValue();
                snapshot.viewBobbingApplied = true;
            } catch (RuntimeException exception) {
                logFeatureFailure("capture View Bobbing", exception);
                details.add("View Bobbing unavailable (capture failed)");
            }
        }
        if (config.cleanProfile.damageTilt) {
            try {
                snapshot.damageTiltStrength = options.getDamageTiltStrength().getValue();
                snapshot.damageTiltApplied = true;
            } catch (RuntimeException exception) {
                logFeatureFailure("capture Damage Tilt", exception);
                details.add("Damage Tilt unavailable (capture failed)");
            }
        }
        if (config.cleanProfile.dynamicFov) {
            try {
                snapshot.fovEffectScale = options.getFovEffectScale().getValue();
                snapshot.dynamicFovApplied = true;
            } catch (RuntimeException exception) {
                logFeatureFailure("capture FOV Effects", exception);
                details.add("FOV Effects unavailable (capture failed)");
            }
        }

        AppleSkinCompat appleSkin = captureAppleSkin(config, snapshot, details);
        if (!snapshot.isValid()) {
            NotificationHelper.warning(client, "Clean Profile was not enabled because its restore point was invalid");
            return;
        }

        config.runtime.cleanSnapshot = snapshot;
        config.runtime.markCleanActive();

        // Do not mutate Minecraft or AppleSkin until the restoration snapshot is durable.
        if (!VanillaSettingsToggleClient.saveConfig()) {
            config.runtime.markCleanNormal();
            NotificationHelper.warning(client, "Clean Profile was not enabled because its restore point could not be saved");
            return;
        }

        applyClean(client, snapshot, appleSkin, details, notify);
    }

    private AppleSkinCompat captureAppleSkin(ModConfig config, ModConfig.ProfileSnapshot snapshot, List<String> details) {
        if (!config.cleanProfile.appleSkin) {
            details.add("AppleSkin skipped (disabled in config)");
            return null;
        }
        if (!FabricLoader.getInstance().isModLoaded("appleskin")) {
            details.add("AppleSkin unavailable (not installed)");
            return null;
        }

        try {
            AppleSkinCompat compat = new AppleSkinCompat();
            if (!compat.capture(snapshot)) {
                details.add("AppleSkin unavailable (not initialized)");
                return null;
            }
            return compat;
        } catch (LinkageError | RuntimeException exception) {
            VanillaSettingsToggleClient.LOGGER.warn("AppleSkin integration is unavailable", exception);
            details.add("AppleSkin unavailable (incompatible version)");
            return null;
        }
    }

    private void applyClean(
        MinecraftClient client,
        ModConfig.ProfileSnapshot snapshot,
        AppleSkinCompat capturedAppleSkin,
        List<String> details,
        boolean notify
    ) {
        GameOptions options = client.options;
        ResourcePackManager packs = client.getResourcePackManager();

        if (snapshot.viewBobbingApplied) {
            applyOption(details, "View Bobbing enabled", "View Bobbing enable failed", () -> options.getBobView().setValue(true));
        } else details.add("View Bobbing skipped");

        if (snapshot.damageTiltApplied) {
            applyOption(details, "Damage Tilt enabled", "Damage Tilt enable failed", () -> options.getDamageTiltStrength().setValue(1.0D));
        } else details.add("Damage Tilt skipped");

        if (snapshot.dynamicFovApplied) {
            applyOption(details, "FOV Effects enabled", "FOV Effects enable failed", () -> options.getFovEffectScale().setValue(1.0D));
        } else details.add("FOV Effects skipped");

        if (snapshot.fullbrightApplied) details.add("Fullbright fading in");
        else details.add("Fullbright skipped");

        if (snapshot.appleSkinApplied) {
            try {
                AppleSkinCompat compat = capturedAppleSkin == null ? new AppleSkinCompat() : capturedAppleSkin;
                compat.enable();
                details.add("AppleSkin overlays enabled");
            } catch (Exception | LinkageError exception) {
                VanillaSettingsToggleClient.LOGGER.warn("Could not enable AppleSkin overlays", exception);
                details.add("AppleSkin unavailable (enable failed; restore point retained)");
            }
        }

        try {
            VanillaSettingsToggleClient.fullbright().recompute(client);
        } catch (RuntimeException exception) {
            logFeatureFailure("enable Fullbright", exception);
            details.add("Fullbright unavailable (enable failed)");
        }

        PackSync packSync;
        if (snapshot.resourcePacksApplied) {
            try {
                int before = snapshot.enabledResourcePacks.size();
                packs.setEnabledProfiles(List.of());
                int after = packs.getEnabledProfiles().size();
                details.add(Math.max(0, before - after) + " optional resource pack(s) disabled");
                packSync = synchronizeResourcePackOptions(client, packs);
            } catch (RuntimeException exception) {
                VanillaSettingsToggleClient.LOGGER.error("Could not apply Clean Profile resource packs", exception);
                details.add("Resource packs unavailable (change failed; restore point retained)");
                writeOptions(options, details);
                packSync = PackSync.noReload();
            }
        } else {
            details.add("Resource packs skipped");
            writeOptions(options, details);
            packSync = PackSync.noReload();
        }

        if (!notify) return;
        afterReload(client, packSync.future(), () -> {
            ModConfig.RuntimeState runtime = VanillaSettingsToggleClient.config().runtime;
            if (runtime.cleanActive && runtime.cleanSnapshot == snapshot) {
                NotificationHelper.profile(
                    client,
                    Text.translatable("toast.vanilla_settings_toggle.clean_enabled"),
                    details
                );
            }
        }, throwable -> {
            if (VanillaSettingsToggleClient.config().runtime.cleanSnapshot != snapshot) return;
            VanillaSettingsToggleClient.LOGGER.error("Clean Profile resource reload failed", throwable);
            details.add("Resource reload failed; restore point retained");
            NotificationHelper.profile(client, Text.translatable("toast.vanilla_settings_toggle.warning"), details);
        });
    }

    private void reapplyClean(MinecraftClient client) {
        ModConfig config = VanillaSettingsToggleClient.config();
        ModConfig.ProfileSnapshot snapshot = config.runtime.cleanSnapshot;
        if (snapshot == null || !snapshot.isValid()) {
            if (!enterRestorePending(client, config, new ArrayList<>()).entered()) return;
            NotificationHelper.warning(client, "The saved Clean Profile restore point is invalid and was retained for recovery");
            return;
        }

        List<String> details = new ArrayList<>();
        applyClean(client, snapshot, null, details, false);
    }

    private void restoreNormal(MinecraftClient client, boolean notify) {
        ModConfig config = VanillaSettingsToggleClient.config();
        ModConfig.ProfileSnapshot snapshot = config.runtime.cleanSnapshot;
        List<String> details = new ArrayList<>();

        if (!config.runtime.hasCleanRestorePoint()) {
            if (notify) NotificationHelper.warning(client, "Normal Profile is already active");
            return;
        }
        PendingTransition pendingTransition = enterRestorePending(client, config, details);
        if (!pendingTransition.entered()) return;
        if (snapshot == null || !snapshot.isValid()) {
            NotificationHelper.warning(client, "The Clean Profile restore point is invalid and was retained for recovery");
            return;
        }

        GameOptions options = client.options;
        ResourcePackManager packs = client.getResourcePackManager();
        boolean synchronousSuccess = pendingTransition.fullbrightSucceeded();

        if (snapshot.viewBobbingApplied) {
            synchronousSuccess &= restoreOption(
                details,
                "View Bobbing restored",
                "View Bobbing restore failed",
                () -> options.getBobView().setValue(snapshot.viewBobbing)
            );
        } else details.add("View Bobbing unchanged");

        if (snapshot.damageTiltApplied) {
            synchronousSuccess &= restoreOption(
                details,
                "Damage Tilt restored",
                "Damage Tilt restore failed",
                () -> options.getDamageTiltStrength().setValue(snapshot.damageTiltStrength)
            );
        } else details.add("Damage Tilt unchanged");

        if (snapshot.dynamicFovApplied) {
            synchronousSuccess &= restoreOption(
                details,
                "FOV Effects restored",
                "FOV Effects restore failed",
                () -> options.getFovEffectScale().setValue(snapshot.fovEffectScale)
            );
        } else details.add("FOV Effects unchanged");

        if (snapshot.fullbrightApplied) {
            synchronousSuccess &= restoreOption(
                details,
                "Fullbright fading out",
                "Brightness restore failed",
                () -> options.getGamma().setValue(snapshot.gamma)
            );
        } else details.add("Fullbright unchanged");

        if (snapshot.appleSkinApplied) {
            if (!FabricLoader.getInstance().isModLoaded("appleskin")) {
                details.add("AppleSkin restore unavailable (mod missing; restore point retained)");
                synchronousSuccess = false;
            } else {
                try {
                    new AppleSkinCompat().restore(snapshot);
                    details.add("AppleSkin overlays restored");
                } catch (Exception | LinkageError exception) {
                    VanillaSettingsToggleClient.LOGGER.warn("Could not restore AppleSkin overlays", exception);
                    details.add("AppleSkin restore failed; restore point retained");
                    synchronousSuccess = false;
                }
            }
        } else details.add("AppleSkin unchanged");

        PackSync packSync = PackSync.noReload();
        if (snapshot.resourcePacksApplied) {
            try {
                // Discover packs added back since a previous failed attempt.
                packs.scanPacks();
                Set<String> available = new HashSet<>(packs.getIds());
                List<String> missing = snapshot.enabledResourcePacks.stream()
                    .filter(id -> !available.contains(id))
                    .toList();

                packs.setEnabledProfiles(snapshot.enabledResourcePacks);
                packSync = synchronizeResourcePackOptions(client, packs);
                if (missing.isEmpty()) {
                    details.add("Resource packs restored in original order");
                } else {
                    details.add("Resource packs incomplete; " + missing.size() + " missing pack(s), restore point retained");
                    synchronousSuccess = false;
                }
            } catch (RuntimeException exception) {
                VanillaSettingsToggleClient.LOGGER.error("Could not restore resource packs", exception);
                details.add("Resource pack restore failed; restore point retained");
                synchronousSuccess = false;
                synchronousSuccess &= writeOptions(options, details);
            }
        } else {
            details.add("Resource packs unchanged");
            synchronousSuccess &= writeOptions(options, details);
        }

        final boolean allSynchronousRestoresSucceeded = synchronousSuccess;
        if (packSync.reloadStarted()) {
            watchRestoreReload(
                client,
                snapshot,
                details,
                allSynchronousRestoresSucceeded,
                packSync.future(),
                notify
            );
        } else {
            finishRestore(client, snapshot, details, allSynchronousRestoresSucceeded, notify);
        }
    }

    private PendingTransition enterRestorePending(MinecraftClient client, ModConfig config, List<String> details) {
        if (config.runtime.cleanRestorePending) {
            // Pending means Fullbright must no longer be requested, even if a
            // previous restore attempt failed after changing other settings.
            return new PendingTransition(true, requestFullbrightFadeOut(client, details));
        }

        boolean wasActive = config.runtime.cleanActive;
        config.runtime.markCleanRestorePending();
        if (!VanillaSettingsToggleClient.saveConfig()) {
            if (wasActive) config.runtime.markCleanActive();
            NotificationHelper.warning(client, "Normal Profile restoration could not start because its pending state could not be saved");
            return new PendingTransition(false, false);
        }

        // cleanActive is already false, so the fade-out starts immediately and
        // independently of the resource reload transaction.
        return new PendingTransition(true, requestFullbrightFadeOut(client, details));
    }

    private boolean requestFullbrightFadeOut(MinecraftClient client, List<String> details) {
        try {
            VanillaSettingsToggleClient.fullbright().recompute(client);
            return true;
        } catch (RuntimeException exception) {
            logFeatureFailure("start Fullbright fade-out", exception);
            details.add("Fullbright fade-out failed; restore point retained");
            return false;
        }
    }

    private void watchRestoreReload(
        MinecraftClient client,
        ModConfig.ProfileSnapshot snapshot,
        List<String> details,
        boolean synchronousSuccess,
        CompletableFuture<Void> future,
        boolean notify
    ) {
        long attempt = ++restoreAttemptSequence;
        watchedRestoreAttempt = attempt;
        restoreReloadFuture = future;
        restoreReloadInFlight = true;
        restoreSawSplashOverlay = client.getOverlay() instanceof SplashOverlay;

        future.whenComplete((unused, throwable) -> runOnClient(client, () -> {
            if (!restoreReloadInFlight || watchedRestoreAttempt != attempt) return;
            clearRestoreReloadWatch();

            if (throwable != null) {
                VanillaSettingsToggleClient.LOGGER.error("Normal Profile resource reload failed", throwable);
                details.add("Resource reload failed; restore point retained");
                NotificationHelper.profile(client, Text.translatable("toast.vanilla_settings_toggle.warning"), details);
                return;
            }

            finishRestore(client, snapshot, details, synchronousSuccess, notify);
        }));
    }

    private void finishRestore(
        MinecraftClient client,
        ModConfig.ProfileSnapshot snapshot,
        List<String> details,
        boolean synchronousSuccess,
        boolean notify
    ) {
        ModConfig config = VanillaSettingsToggleClient.config();
        if (!config.runtime.cleanRestorePending || config.runtime.cleanSnapshot != snapshot) return;

        if (!synchronousSuccess) {
            if (notify) {
                NotificationHelper.profile(client, Text.translatable("toast.vanilla_settings_toggle.warning"), details);
            }
            return;
        }

        config.runtime.markCleanNormal();
        if (!VanillaSettingsToggleClient.saveConfig()) {
            config.runtime.cleanSnapshot = snapshot;
            config.runtime.markCleanRestorePending();
            details.add("Config commit failed; restore point retained for retry");
            NotificationHelper.profile(client, Text.translatable("toast.vanilla_settings_toggle.warning"), details);
            return;
        }

        if (notify) {
            NotificationHelper.profile(client, Text.translatable("toast.vanilla_settings_toggle.normal_restored"), details);
        }
    }

    /** Mirrors GameOptions.refreshResourcePacks while retaining its one reload future. */
    private PackSync synchronizeResourcePackOptions(MinecraftClient client, ResourcePackManager packs) {
        GameOptions options = client.options;
        List<String> before = List.copyOf(options.resourcePacks);
        options.resourcePacks.clear();
        options.incompatibleResourcePacks.clear();

        for (ResourcePackProfile profile : packs.getEnabledProfiles()) {
            if (!profile.isPinned()) {
                options.resourcePacks.add(profile.getId());
                if (!profile.getCompatibility().isCompatible()) {
                    options.incompatibleResourcePacks.add(profile.getId());
                }
            }
        }

        options.write();
        List<String> after = List.copyOf(options.resourcePacks);
        if (after.equals(before)) return PackSync.noReload();

        // Exactly one call after all option and pack mutations are complete.
        return new PackSync(client.reloadResources(), true);
    }

    private boolean applyOption(List<String> details, String success, String failure, Runnable action) {
        try {
            action.run();
            details.add(success);
            return true;
        } catch (RuntimeException exception) {
            logFeatureFailure(failure, exception);
            details.add(failure);
            return false;
        }
    }

    private boolean restoreOption(List<String> details, String success, String failure, Runnable action) {
        boolean restored = applyOption(details, success, failure + "; restore point retained", action);
        return restored;
    }

    private boolean writeOptions(GameOptions options, List<String> details) {
        try {
            options.write();
            return true;
        } catch (RuntimeException exception) {
            logFeatureFailure("write Minecraft options", exception);
            details.add("Minecraft options write failed; restore point retained");
            return false;
        }
    }

    private void afterReload(
        MinecraftClient client,
        CompletableFuture<Void> future,
        Runnable success,
        java.util.function.Consumer<Throwable> failure
    ) {
        future.whenComplete((unused, throwable) -> runOnClient(client, () -> {
            if (throwable == null) success.run();
            else failure.accept(throwable);
        }));
    }

    private void clearRestoreReloadWatch() {
        restoreReloadFuture = null;
        restoreReloadInFlight = false;
        restoreSawSplashOverlay = false;
        watchedRestoreAttempt = 0L;
    }

    private void logFeatureFailure(String action, Throwable exception) {
        VanillaSettingsToggleClient.LOGGER.warn("Could not {}", action, exception);
    }

    private void runOnClient(MinecraftClient client, Runnable action) {
        if (client.isOnThread()) action.run();
        else client.execute(action);
    }

    private record PackSync(CompletableFuture<Void> future, boolean reloadStarted) {
        private static PackSync noReload() {
            return new PackSync(CompletableFuture.completedFuture(null), false);
        }
    }

    private record PendingTransition(boolean entered, boolean fullbrightSucceeded) {
    }
}
