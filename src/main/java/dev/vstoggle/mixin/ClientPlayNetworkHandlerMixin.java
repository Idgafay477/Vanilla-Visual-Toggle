package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.util.collection.WeightedPool;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Skips only the two visual calls in an explosion packet; sound and knockback still execute. */
@Mixin(ClientPlayNetworkHandler.class)
abstract class ClientPlayNetworkHandlerMixin {
    @ModifyArg(
        method = "onExplosion",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;playSoundClient(DDDLnet/minecraft/sound/SoundEvent;Lnet/minecraft/sound/SoundCategory;FFZ)V"
        ),
        index = 5
    )
    private float vanillaSettingsToggle$quieterExplosion(float volume) {
        return volume * VanillaSettingsToggleClient.visuals().explosionSoundVolumeMultiplier();
    }

    @Redirect(
        method = "onExplosion",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"
        )
    )
    private void vanillaSettingsToggle$explosionCore(
        ClientWorld world,
        ParticleEffect particle,
        double x,
        double y,
        double z,
        double velocityX,
        double velocityY,
        double velocityZ
    ) {
        if (!VanillaSettingsToggleClient.visuals().disableExplosionParticles()
            && !VanillaSettingsToggleClient.visuals().disableExplosionFlash()) {
            world.addParticleClient(particle, x, y, z, velocityX, velocityY, velocityZ);
        }
    }

    @Redirect(
        method = "onExplosion",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;addBlockParticleEffects(Lnet/minecraft/util/math/Vec3d;FILnet/minecraft/util/collection/WeightedPool;)V"
        )
    )
    private void vanillaSettingsToggle$explosionSmoke(
        ClientWorld world,
        Vec3d center,
        float radius,
        int blockCount,
        WeightedPool<BlockParticleEffect> particles
    ) {
        if (!VanillaSettingsToggleClient.visuals().disableExplosionParticles()
            && !VanillaSettingsToggleClient.visuals().disableExplosionSmoke()) {
            world.addBlockParticleEffects(center, radius, blockCount, particles);
        }
    }
}
