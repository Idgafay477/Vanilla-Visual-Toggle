package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Overrides only the render-time intensity of hurt tilt and dynamic FOV effects. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void vanillaSettingsToggle$disableViewBobbing(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (VanillaSettingsToggleClient.visuals().disableViewBobbing()) ci.cancel();
    }

    @Redirect(
        method = "tiltViewWhenHurt",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;")
    )
    private Object vanillaSettingsToggle$damageTiltStrength(SimpleOption<?> option) {
        return VanillaSettingsToggleClient.visuals().disableDamageTilt() ? 0.0D : option.getValue();
    }

    @Redirect(
        method = "updateFovMultiplier",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;")
    )
    private Object vanillaSettingsToggle$fovEffectStrength(SimpleOption<?> option) {
        return VanillaSettingsToggleClient.visuals().disableFovEffects() ? 0.0D : option.getValue();
    }

    @Redirect(
        method = "getFov",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;",
            ordinal = 1
        )
    )
    private Object vanillaSettingsToggle$submersionFovEffectStrength(SimpleOption<?> option) {
        return VanillaSettingsToggleClient.visuals().disableFovEffects() ? 0.0D : option.getValue();
    }

    @Redirect(
        method = "renderWorld",
        at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F")
    )
    private float vanillaSettingsToggle$portalAndNauseaDistortion(float portal, float nausea) {
        if (VanillaSettingsToggleClient.visuals().removePortalOverlay()) portal = 0.0F;
        if (VanillaSettingsToggleClient.visuals().removeNauseaOverlay()) nausea = 0.0F;
        return Math.max(portal, nausea);
    }
}
