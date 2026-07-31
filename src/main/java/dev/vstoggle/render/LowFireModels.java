package dev.vstoggle.render;

import dev.vstoggle.VanillaSettingsToggleClient;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadTransform;
import net.fabricmc.fabric.api.renderer.v1.sprite.FabricSpriteAtlasTexture;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.util.Atlases;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Wraps the two vanilla fire block-state models so Renderer API consumers can
 * select the bundled Lowfire+ animation without changing block state or files.
 */
public final class LowFireModels {
    /** Used only if the bundled sprite is unavailable or a renderer bypasses FRAPI. */
    public static final float FALLBACK_HEIGHT_SCALE = 0.50F;
    private static final float OUTER_HORIZONTAL_SCALE = 0.96F;
    private static final float OUTER_HEIGHT_SCALE = 0.94F;
    private static final float CENTER_HORIZONTAL_SCALE = 0.60F;
    private static final float CENTER_HEIGHT_SCALE = 0.58F;

    private static final Map<Identifier, Identifier> LOW_FIRE_SPRITES = Map.of(
        Identifier.ofVanilla("block/fire_0"), Identifier.of(VanillaSettingsToggleClient.MOD_ID, "block/low_fire_0"),
        Identifier.ofVanilla("block/fire_1"), Identifier.of(VanillaSettingsToggleClient.MOD_ID, "block/low_fire_1"),
        Identifier.ofVanilla("block/soul_fire_0"), Identifier.of(VanillaSettingsToggleClient.MOD_ID, "block/low_soul_fire_0"),
        Identifier.ofVanilla("block/soul_fire_1"), Identifier.of(VanillaSettingsToggleClient.MOD_ID, "block/low_soul_fire_1")
    );
    private static boolean spriteVerificationPending = true;

    private static final QuadTransform USE_LOW_FIRE_SPRITE = quad -> {
        // Vanilla fire combines perimeter planes with a crossed floor/up core.
        // The perimeter remains almost full size while the crossed center is
        // retained at a clearly smaller size instead of filling the block.
        boolean outerPerimeter = isOuterPerimeterQuad(quad);
        boolean bundledSprite = false;

        SpriteAtlasTexture atlas = blockAtlas();
        if (atlas != null) {
            try {
                Sprite source = ((FabricSpriteAtlasTexture)atlas).spriteFinder().find(quad);
                Sprite replacement = replacementSprite(atlas, source);
                if (replacement != null) {
                    remapUvs(quad, source, replacement);
                    bundledSprite = true;
                }
            } catch (IllegalStateException atlasReloading) {
                // A resource reload may briefly invalidate the old sprite finder.
                // The compatibility geometry below is safe until the next rebuild.
            }
        }

        float horizontalScale = outerPerimeter ? OUTER_HORIZONTAL_SCALE : CENTER_HORIZONTAL_SCALE;
        float heightScale = outerPerimeter
            ? (bundledSprite ? OUTER_HEIGHT_SCALE : FALLBACK_HEIGHT_SCALE)
            : (bundledSprite ? CENTER_HEIGHT_SCALE : FALLBACK_HEIGHT_SCALE * CENTER_HEIGHT_SCALE);
        scaleQuad(quad, horizontalScale, heightScale);
        return true;
    };

    private LowFireModels() {
    }

    /** Registers once during client initialization, before block models are baked. */
    public static void register() {
        ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake().register(
            ModelModifier.WRAP_PHASE,
            (model, bakeContext) -> isFire(bakeContext.state()) ? new LowFireModel(model) : model
        ));
    }

    /** Called from client ticks until the first atlas stitch is complete. */
    public static void verifyBundledSpritesAfterReload() {
        if (!spriteVerificationPending) return;

        SpriteAtlasTexture atlas = blockAtlas();
        if (atlas == null) return;

        long missing;
        try {
            missing = LOW_FIRE_SPRITES.values().stream()
                .map(atlas::getSprite)
                .filter(sprite -> sprite == atlas.getMissingSprite())
                .count();
        } catch (IllegalStateException atlasNotReady) {
            return;
        }

        spriteVerificationPending = false;
        if (missing == 0L) {
            VanillaSettingsToggleClient.LOGGER.info("Loaded all four bundled Lowfire+ animations");
        } else {
            VanillaSettingsToggleClient.LOGGER.warn("{} bundled Lowfire+ animation(s) are missing; using fallbacks where needed", missing);
        }
    }

    private static boolean isFire(BlockState state) {
        return state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE);
    }

    /** Returns the exact bundled low-fire counterpart of a stitched fire sprite. */
    public static @Nullable Sprite replacementSprite(Sprite source) {
        SpriteAtlasTexture atlas = blockAtlas();
        return atlas == null ? null : replacementSprite(atlas, source);
    }

    private static @Nullable Sprite replacementSprite(SpriteAtlasTexture atlas, Sprite source) {
        Identifier replacementId = LOW_FIRE_SPRITES.get(source.getContents().getId());
        if (replacementId == null) return null;

        try {
            Sprite replacement = atlas.getSprite(replacementId);
            return replacement == atlas.getMissingSprite() ? null : replacement;
        } catch (IllegalStateException atlasNotReady) {
            return null;
        }
    }

    private static @Nullable SpriteAtlasTexture blockAtlas() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return null;

        try {
            return client.getAtlasManager().getAtlasTexture(Atlases.BLOCKS);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static void remapUvs(MutableQuadView quad, Sprite source, Sprite replacement) {
        float sourceWidth = source.getMaxU() - source.getMinU();
        float sourceHeight = source.getMaxV() - source.getMinV();
        if (sourceWidth <= 0.0F || sourceHeight <= 0.0F) return;

        float replacementWidth = replacement.getMaxU() - replacement.getMinU();
        float replacementHeight = replacement.getMaxV() - replacement.getMinV();
        for (int vertex = 0; vertex < 4; vertex++) {
            float normalizedU = (quad.u(vertex) - source.getMinU()) / sourceWidth;
            float normalizedV = (quad.v(vertex) - source.getMinV()) / sourceHeight;
            quad.uv(
                vertex,
                replacement.getMinU() + normalizedU * replacementWidth,
                replacement.getMinV() + normalizedV * replacementHeight
            );
        }
    }

    private static boolean isOuterPerimeterQuad(MutableQuadView quad) {
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        for (int vertex = 0; vertex < 4; vertex++) {
            minX = Math.min(minX, quad.x(vertex));
            maxX = Math.max(maxX, quad.x(vertex));
            minZ = Math.min(minZ, quad.z(vertex));
            maxZ = Math.max(maxZ, quad.z(vertex));
        }

        float planeTolerance = 0.03F;
        float edgeTolerance = 0.08F;
        boolean onXEdge = maxX - minX <= planeTolerance
            && (maxX <= edgeTolerance || minX >= 1.0F - edgeTolerance);
        boolean onZEdge = maxZ - minZ <= planeTolerance
            && (maxZ <= edgeTolerance || minZ >= 1.0F - edgeTolerance);
        return onXEdge || onZEdge;
    }

    private static void scaleQuad(MutableQuadView quad, float horizontalScale, float heightScale) {
        for (int vertex = 0; vertex < 4; vertex++) {
            float x = 0.5F + (quad.x(vertex) - 0.5F) * horizontalScale;
            float y = quad.y(vertex) * heightScale;
            float z = 0.5F + (quad.z(vertex) - 0.5F) * horizontalScale;
            quad.pos(vertex, x, y, z);
            transformExplicitNormal(quad, vertex, horizontalScale, heightScale);
        }
    }

    /** Applies the inverse-transpose of the position scale to explicit normals. */
    private static void transformExplicitNormal(
        MutableQuadView quad,
        int vertex,
        float horizontalScale,
        float heightScale
    ) {
        if (!quad.hasNormal(vertex)) return;

        float x = quad.normalX(vertex) / horizontalScale;
        float y = quad.normalY(vertex) / heightScale;
        float z = quad.normalZ(vertex) / horizontalScale;
        float lengthSquared = x * x + y * y + z * z;
        if (lengthSquared <= 1.0E-12F) return;

        float inverseLength = (float)(1.0D / Math.sqrt(lengthSquared));
        quad.normal(vertex, x * inverseLength, y * inverseLength, z * inverseLength);
    }

    private static final class LowFireModel extends WrapperBlockStateModel {
        private LowFireModel(BlockStateModel wrapped) {
            super(wrapped);
        }

        @Override
        public void emitQuads(
            QuadEmitter emitter,
            BlockRenderView blockView,
            BlockPos pos,
            BlockState state,
            Random random,
            Predicate<@Nullable Direction> cullTest
        ) {
            if (!VanillaSettingsToggleClient.visuals().lowFire()) {
                super.emitQuads(emitter, blockView, pos, state, random, cullTest);
                return;
            }

            emitter.pushTransform(USE_LOW_FIRE_SPRITE);
            try {
                super.emitQuads(emitter, blockView, pos, state, random, cullTest);
            } finally {
                emitter.popTransform();
            }
        }

        @Override
        public @Nullable Object createGeometryKey(BlockRenderView blockView, BlockPos pos, BlockState state, Random random) {
            Object wrappedKey = super.createGeometryKey(blockView, pos, state, random);
            return wrappedKey == null
                ? null
                : new GeometryKey(wrappedKey, VanillaSettingsToggleClient.visuals().lowFire());
        }
    }

    /** Keeps renderer geometry caches distinct across the two runtime modes. */
    private record GeometryKey(Object wrapped, boolean lowFire) {
    }
}
