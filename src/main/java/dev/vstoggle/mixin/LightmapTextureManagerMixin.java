package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds a smooth virtual night-vision contribution to the client lightmap. */
@Mixin(LightmapTextureManager.class)
abstract class LightmapTextureManagerMixin {
    @Shadow
    private boolean dirty;

    @Inject(method = "update", at = @At("HEAD"))
    private void vanillaSettingsToggle$refreshDuringTransition(float tickProgress, CallbackInfo ci) {
        if (VanillaSettingsToggleClient.fullbright().isTransitioning()) dirty = true;
    }

    @ModifyArg(
        method = "update",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
            ordinal = 3
        ),
        index = 0
    )
    private float vanillaSettingsToggle$applyFullbright(float vanillaNightVision) {
        return Math.max(vanillaNightVision, VanillaSettingsToggleClient.fullbright().getRenderStrength());
    }

    @ModifyArg(
        method = "update",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
            ordinal = 4
        ),
        index = 0
    )
    private float vanillaSettingsToggle$fadeDarknessEffect(float darkness) {
        return darkness * (1.0F - VanillaSettingsToggleClient.fullbright().getRenderStrength());
    }

    @ModifyArg(
        method = "update",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
            ordinal = 5
        ),
        index = 0
    )
    private float vanillaSettingsToggle$fadeWorldDarkening(float darkening) {
        return darkening * (1.0F - VanillaSettingsToggleClient.fullbright().getRenderStrength());
    }
}
