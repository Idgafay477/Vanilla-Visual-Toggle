package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Removes selected full-screen HUD textures while preserving their gameplay state. */
@Mixin(InGameHud.class)
abstract class InGameHudMixin {
    @Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true)
    private void vanillaSettingsToggle$removeEquipmentAndFreezeOverlays(
        DrawContext context,
        Identifier texture,
        float opacity,
        CallbackInfo ci
    ) {
        String path = texture.getPath();
        if (VanillaSettingsToggleClient.visuals().removePowderSnowOverlay() && path.endsWith("powder_snow_outline.png")) ci.cancel();
        if (VanillaSettingsToggleClient.visuals().removePumpkinOverlay()
            && texture.equals(Identifier.ofVanilla("textures/misc/pumpkinblur.png"))) ci.cancel();
    }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
    private void vanillaSettingsToggle$removePortalOverlay(DrawContext context, float strength, CallbackInfo ci) {
        if (VanillaSettingsToggleClient.visuals().removePortalOverlay()) ci.cancel();
    }

    @Inject(method = "renderNauseaOverlay", at = @At("HEAD"), cancellable = true)
    private void vanillaSettingsToggle$removeNauseaOverlay(DrawContext context, float strength, CallbackInfo ci) {
        if (VanillaSettingsToggleClient.visuals().removeNauseaOverlay()) ci.cancel();
    }
}
