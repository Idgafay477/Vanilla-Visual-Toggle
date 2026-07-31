package dev.vstoggle;

import dev.vstoggle.config.ModConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;

/** Runtime state and predicates used by the Crystal PvP rendering mixins. */
public final class VisualController {
    /** Read by terrain build workers; publish configuration changes atomically. */
    private volatile boolean lowFireActive;

    public void initializeFromConfig() {
        lowFireActive = configuredLowFire();
    }

    public void toggle(MinecraftClient client) {
        if (!client.isOnThread()) {
            client.execute(() -> toggle(client));
            return;
        }

        boolean lowFireBefore = lowFire();
        ModConfig config = VanillaSettingsToggleClient.config();
        config.crystalPvp.enabled = !config.crystalPvp.enabled;
        VanillaSettingsToggleClient.saveConfig();
        onConfigChanged(client, lowFireBefore);
    }

    public void onConfigChanged(MinecraftClient client, boolean lowFireBefore) {
        if (!client.isOnThread()) {
            client.execute(() -> onConfigChanged(client, lowFireBefore));
            return;
        }

        lowFireActive = configuredLowFire();
        VanillaSettingsToggleClient.fullbright().recompute(client);
        if (lowFireBefore != lowFireActive && client.world != null) {
            scheduleLowFireRebuild(client);
        }
    }

    /**
     * Marks the current render-distance storage for rebuilding without clearing
     * buffers or invoking Minecraft's resource/reload pipeline.
     */
    private void scheduleLowFireRebuild(MinecraftClient client) {
        BlockPos cameraPos = client.gameRenderer.getCamera().getBlockPos();
        int cameraSectionX = ChunkSectionPos.getSectionCoord(cameraPos.getX());
        int cameraSectionZ = ChunkSectionPos.getSectionCoord(cameraPos.getZ());
        int viewDistance = client.options.getClampedViewDistance();

        client.worldRenderer.scheduleChunkRenders(
            cameraSectionX - viewDistance,
            client.world.getBottomSectionCoord(),
            cameraSectionZ - viewDistance,
            cameraSectionX + viewDistance,
            client.world.getTopSectionCoord(),
            cameraSectionZ + viewDistance
        );

        // Match vanilla's near-section threshold. Prioritizing every visible
        // section can cause a large synchronous stall in some builder modes.
        for (ChunkBuilder.BuiltChunk chunk : client.worldRenderer.getBuiltChunks()) {
            BlockPos center = ChunkSectionPos.from(chunk.getSectionPos()).getCenterPos();
            if (center.getSquaredDistance(cameraPos) < 768.0D) {
                chunk.scheduleRebuild(true);
            }
        }
    }

    private ModConfig.CrystalPvp settings() {
        ModConfig config = VanillaSettingsToggleClient.config();
        return config == null ? null : config.crystalPvp;
    }

    private boolean flag(java.util.function.Predicate<ModConfig.CrystalPvp> predicate) {
        ModConfig.CrystalPvp settings = settings();
        return settings != null && settings.enabled && predicate.test(settings);
    }

    private boolean configuredLowFire() {
        ModConfig.CrystalPvp settings = settings();
        return settings != null && settings.enabled && settings.lowFire;
    }

    public boolean enabled() { return flag(settings -> true); }
    public boolean lowFire() { return lowFireActive; }
    public boolean lowShield() { return flag(settings -> settings.lowShield); }
    public boolean disableExplosionParticles() { return flag(settings -> settings.disableExplosionParticles); }
    public boolean disableExplosionFlash() { return flag(settings -> settings.disableExplosionFlash); }
    public boolean disableExplosionSmoke() { return flag(settings -> settings.disableExplosionSmoke); }
    public float explosionSoundVolumeMultiplier() {
        ModConfig.CrystalPvp settings = settings();
        return settings != null && settings.enabled ? (float)settings.explosionSoundVolume : 1.0F;
    }
    public boolean disableBlockBreakParticles() { return flag(settings -> settings.disableBlockBreakParticles); }
    public boolean smallTotemAnimation() { return flag(settings -> settings.smallTotemAnimation); }
    public boolean disableTotemAnimation() { return flag(settings -> settings.disableTotemAnimation); }
    public boolean removeFireOverlay() { return flag(settings -> settings.removeFireOverlay); }
    public boolean removeWaterOverlay() { return flag(settings -> settings.removeWaterOverlay); }
    public boolean removeLavaOverlay() { return flag(settings -> settings.removeLavaOverlay); }
    public boolean removePowderSnowOverlay() { return flag(settings -> settings.removePowderSnowOverlay); }
    public boolean removePumpkinOverlay() { return flag(settings -> settings.removePumpkinOverlay); }
    public boolean removePortalOverlay() { return flag(settings -> settings.removePortalOverlay); }
    public boolean removeNauseaOverlay() { return flag(settings -> settings.removeNauseaOverlay); }
    public boolean disableViewBobbing() { return flag(settings -> settings.disableViewBobbing); }
    public boolean disableDamageTilt() { return flag(settings -> settings.disableDamageTilt); }
    public boolean disableFovEffects() { return flag(settings -> settings.disableFovEffects); }

}
