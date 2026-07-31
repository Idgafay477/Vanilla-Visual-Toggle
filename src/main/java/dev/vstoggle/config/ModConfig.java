package dev.vstoggle.config;

import java.util.HashSet;
import java.util.List;

/**
 * Persistent user configuration and crash-safe runtime state.
 *
 * <p>The runtime section intentionally lives in the same JSON file as the user
 * settings. If Minecraft exits while Clean Profile is active, the values
 * required for an exact restoration survive the restart.</p>
 */
public final class ModConfig {
    public int schemaVersion = 5;
    public CleanProfile cleanProfile = new CleanProfile();
    public Fullbright fullbright = new Fullbright();
    public CrystalPvp crystalPvp = new CrystalPvp();
    public RuntimeState runtime = new RuntimeState();

    public void normalize() {
        if (cleanProfile == null) cleanProfile = new CleanProfile();
        if (fullbright == null) fullbright = new Fullbright();
        if (crystalPvp == null) crystalPvp = new CrystalPvp();
        if (runtime == null) runtime = new RuntimeState();
        if (cleanProfile.startupProfile == null) cleanProfile.startupProfile = StartupProfile.NORMAL;

        // RESTORE_PENDING is the safer state if a damaged config claims both
        // states, or if a snapshot survived without its state marker. Never
        // manufacture an empty pack list: null means the restore point is
        // invalid and ProfileManager must retain it for manual recovery.
        if (runtime.cleanRestorePending || (!runtime.cleanActive && runtime.cleanSnapshot != null)) {
            runtime.markCleanRestorePending();
        } else if (runtime.cleanActive && runtime.cleanSnapshot == null) {
            runtime.markCleanRestorePending();
        }

        fullbright.transitionSeconds = clamp(fullbright.transitionSeconds, 0.1D, 5.0D);
        fullbright.strength = clamp(fullbright.strength, 0.0D, 1.0D);
        crystalPvp.explosionSoundVolume = clamp(crystalPvp.explosionSoundVolume, 0.0D, 1.0D);
        schemaVersion = 5;
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    public enum StartupProfile {
        NORMAL,
        CLEAN,
        LAST_USED;

        public StartupProfile next() {
            StartupProfile[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    public static final class CleanProfile {
        public boolean appleSkin = true;
        public boolean fullbright = true;
        public boolean resourcePacks = true;
        public boolean viewBobbing = true;
        public boolean damageTilt = true;
        public boolean dynamicFov = true;
        public boolean enableKeybinds = true;
        public StartupProfile startupProfile = StartupProfile.NORMAL;
    }

    public static final class Fullbright {
        /** 0.1 to 5.0 seconds. */
        public double transitionSeconds = 1.25D;
        /** 0.0 to 1.0, mixed with the vanilla/night-vision lightmap. */
        public double strength = 1.0D;
    }

    public static final class CrystalPvp {
        public boolean enabled = false;
        public boolean fullbright = true;
        public boolean lowFire = true;
        public boolean lowShield = true;
        public boolean disableExplosionParticles = true;
        public boolean disableExplosionFlash = true;
        public boolean disableExplosionSmoke = true;
        /** Multiplier applied to the vanilla explosion volume while this mode is active. */
        public double explosionSoundVolume = 0.25D;
        public boolean disableBlockBreakParticles = false;
        public boolean smallTotemAnimation = true;
        public boolean disableTotemAnimation = false;
        public boolean removeFireOverlay = false;
        public boolean removeWaterOverlay = false;
        public boolean removeLavaOverlay = false;
        public boolean removePowderSnowOverlay = false;
        public boolean removePumpkinOverlay = false;
        public boolean removePortalOverlay = false;
        public boolean removeNauseaOverlay = false;
        public boolean disableViewBobbing = true;
        public boolean disableDamageTilt = true;
        public boolean disableFovEffects = true;
    }

    public static final class RuntimeState {
        public boolean cleanActive = false;
        public boolean cleanRestorePending = false;
        public ProfileSnapshot cleanSnapshot;

        public boolean hasCleanRestorePoint() {
            return cleanActive || cleanRestorePending || cleanSnapshot != null;
        }

        public void markCleanActive() {
            cleanActive = true;
            cleanRestorePending = false;
        }

        public void markCleanRestorePending() {
            cleanActive = false;
            cleanRestorePending = true;
        }

        public void markCleanNormal() {
            cleanActive = false;
            cleanRestorePending = false;
            cleanSnapshot = null;
        }
    }

    public static final class ProfileSnapshot {
        public static final int CURRENT_VERSION = 1;

        /** Explicitly assigned at capture time so a missing JSON field stays invalid. */
        public int snapshotVersion;
        public boolean fullbrightApplied;
        public double gamma;

        public boolean resourcePacksApplied;
        public List<String> enabledResourcePacks = List.of();

        public boolean viewBobbingApplied;
        public boolean viewBobbing;

        public boolean damageTiltApplied;
        public double damageTiltStrength;

        public boolean dynamicFovApplied;
        public double fovEffectScale;

        public boolean appleSkinApplied;
        public boolean appleSkinSaturationOverlay;
        public boolean appleSkinFoodValuesOverlay;

        /** Returns false for incomplete or semantically damaged restore data. */
        public boolean isValid() {
            if (snapshotVersion != CURRENT_VERSION) return false;
            if (enabledResourcePacks == null) return false;
            if (enabledResourcePacks.stream().anyMatch(id -> id == null || id.isBlank())) return false;
            if (new HashSet<>(enabledResourcePacks).size() != enabledResourcePacks.size()) return false;
            if (fullbrightApplied && !isVanillaUnitValue(gamma)) return false;
            if (damageTiltApplied && !isVanillaUnitValue(damageTiltStrength)) return false;
            return !dynamicFovApplied || isVanillaUnitValue(fovEffectScale);
        }

        private static boolean isVanillaUnitValue(double value) {
            return Double.isFinite(value) && value >= 0.0D && value <= 1.0D;
        }
    }
}
