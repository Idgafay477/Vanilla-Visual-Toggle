package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import dev.vstoggle.render.LowFireModels;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.ModifyArgs;

/** First-person fire/water overlays and the floating totem item. */
@Mixin(InGameOverlayRenderer.class)
abstract class InGameOverlayRendererMixin {
    @Shadow
    private ItemStack floatingItem;

    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void vanillaSettingsToggle$renderFireOverlay(
        MatrixStack matrices,
        VertexConsumerProvider vertexConsumers,
        Sprite sprite,
        CallbackInfo ci
    ) {
        if (VanillaSettingsToggleClient.visuals().removeFireOverlay()) {
            ci.cancel();
            return;
        }
        if (VanillaSettingsToggleClient.visuals().lowFire()) {
            vanillaSettingsToggle$drawCroppedFireOverlay(matrices, vertexConsumers, sprite);
            ci.cancel();
        }
    }

    /** Draws the bundled low-fire animation, or a compressed safe fallback. */
    @Unique
    private static void vanillaSettingsToggle$drawCroppedFireOverlay(
        MatrixStack matrices,
        VertexConsumerProvider vertexConsumers,
        Sprite sprite
    ) {
        Sprite replacement = LowFireModels.replacementSprite(sprite);
        Sprite renderedSprite = replacement == null ? sprite : replacement;
        VertexConsumer vertices = vertexConsumers.getBuffer(RenderLayers.fireScreenEffect(renderedSprite.getAtlasId()));
        float minU = renderedSprite.getMinU();
        float maxU = renderedSprite.getMaxU();
        float minV = renderedSprite.getMinV();
        float maxV = renderedSprite.getMaxV();
        float halfWidth = replacement == null ? 0.5F : 0.48F;
        float topY = replacement == null ? -0.5F + LowFireModels.FALLBACK_HEIGHT_SCALE : 0.46F;
        float translateY = replacement == null ? -0.42F : -0.31F;

        for (int side = 0; side < 2; side++) {
            matrices.push();
            matrices.translate(-(side * 2 - 1) * 0.24F, translateY, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((side * 2 - 1) * 10.0F));
            Matrix4f matrix = matrices.peek().getPositionMatrix();
            vertices.vertex(matrix, -halfWidth, -0.5F, -0.5F).texture(maxU, maxV).color(1.0F, 1.0F, 1.0F, 0.9F);
            vertices.vertex(matrix, halfWidth, -0.5F, -0.5F).texture(minU, maxV).color(1.0F, 1.0F, 1.0F, 0.9F);
            vertices.vertex(matrix, halfWidth, topY, -0.5F).texture(minU, minV).color(1.0F, 1.0F, 1.0F, 0.9F);
            vertices.vertex(matrix, -halfWidth, topY, -0.5F).texture(maxU, minV).color(1.0F, 1.0F, 1.0F, 0.9F);
            matrices.pop();
        }
    }

    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void vanillaSettingsToggle$removeWaterOverlay(
        MinecraftClient client,
        MatrixStack matrices,
        VertexConsumerProvider vertexConsumers,
        CallbackInfo ci
    ) {
        if (VanillaSettingsToggleClient.visuals().removeWaterOverlay()) ci.cancel();
    }

    @Inject(method = "setFloatingItem", at = @At("HEAD"), cancellable = true)
    private void vanillaSettingsToggle$removeTotemAnimation(ItemStack stack, Random random, CallbackInfo ci) {
        if (VanillaSettingsToggleClient.visuals().disableTotemAnimation() && stack.isOf(Items.TOTEM_OF_UNDYING)) ci.cancel();
    }

    @ModifyArgs(
        method = "renderFloatingItem(Lnet/minecraft/client/util/math/MatrixStack;FLnet/minecraft/client/render/command/OrderedRenderCommandQueue;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V"),
        require = 1
    )
    private void vanillaSettingsToggle$smallTotemPop(Args args) {
        if (floatingItem == null
            || !floatingItem.isOf(Items.TOTEM_OF_UNDYING)
            || !VanillaSettingsToggleClient.visuals().smallTotemAnimation()) {
            return;
        }

        float factor = 0.45F;
        args.setAll(
            (float)args.get(0) * factor,
            (float)args.get(1) * factor,
            (float)args.get(2) * factor
        );
    }
}
