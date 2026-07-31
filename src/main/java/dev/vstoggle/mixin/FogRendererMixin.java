package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Maps lava to atmospheric fog because 1.21.11 has no separate lava overlay quad. */
@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    @Inject(method = "getCameraSubmersionType", at = @At("RETURN"), cancellable = true)
    private void vanillaSettingsToggle$removeLavaFog(Camera camera, CallbackInfoReturnable<CameraSubmersionType> cir) {
        if (VanillaSettingsToggleClient.visuals().removeLavaOverlay() && cir.getReturnValue() == CameraSubmersionType.LAVA) {
            cir.setReturnValue(CameraSubmersionType.ATMOSPHERIC);
        }
    }
}
