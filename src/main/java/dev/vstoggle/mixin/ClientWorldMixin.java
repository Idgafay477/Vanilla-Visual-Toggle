package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Suppresses only the two vanilla block-breaking particle entrypoints. */
@Mixin(ClientWorld.class)
abstract class ClientWorldMixin {
    @Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true)
    private void vanillaSettingsToggle$removeBreakBurst(BlockPos pos, BlockState state, CallbackInfo ci) {
        if (VanillaSettingsToggleClient.visuals().disableBlockBreakParticles()) ci.cancel();
    }

    @Inject(method = "spawnBlockBreakingParticle", at = @At("HEAD"), cancellable = true)
    private void vanillaSettingsToggle$removeMiningChip(BlockPos pos, Direction direction, CallbackInfo ci) {
        if (VanillaSettingsToggleClient.visuals().disableBlockBreakParticles()) ci.cancel();
    }
}
