package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import dev.vstoggle.render.LowFireModels;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Vanilla-renderer geometry fallback; the Renderer API path also crops fire UVs. */
@Mixin(BlockModelRenderer.class)
abstract class BlockModelRendererMixin {
    @Unique
    private static final ThreadLocal<Boolean> VANILLA_SETTINGS_TOGGLE_LOW_FIRE = ThreadLocal.withInitial(() -> false);

    @Inject(method = "render", at = @At("HEAD"))
    private void vanillaSettingsToggle$beginLowFire(
        BlockRenderView world,
        List<BlockModelPart> parts,
        BlockState state,
        BlockPos pos,
        MatrixStack matrices,
        VertexConsumer vertexConsumer,
        boolean cull,
        int overlay,
        CallbackInfo ci
    ) {
        boolean low = VanillaSettingsToggleClient.visuals().lowFire()
            && (state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE));
        VANILLA_SETTINGS_TOGGLE_LOW_FIRE.set(low);
        if (low) {
            matrices.push();
            matrices.scale(1.0F, LowFireModels.FALLBACK_HEIGHT_SCALE, 1.0F);
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void vanillaSettingsToggle$endLowFire(
        BlockRenderView world,
        List<BlockModelPart> parts,
        BlockState state,
        BlockPos pos,
        MatrixStack matrices,
        VertexConsumer vertexConsumer,
        boolean cull,
        int overlay,
        CallbackInfo ci
    ) {
        if (VANILLA_SETTINGS_TOGGLE_LOW_FIRE.get()) {
            matrices.pop();
            VANILLA_SETTINGS_TOGGLE_LOW_FIRE.set(false);
        }
    }
}
