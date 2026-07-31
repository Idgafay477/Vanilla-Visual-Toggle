package dev.vstoggle.mixin;

import dev.vstoggle.VanillaSettingsToggleClient;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Removes only ambient smoke from low fire; the vanilla crackle sound still plays. */
@Mixin(AbstractFireBlock.class)
abstract class AbstractFireBlockMixin {
    @Redirect(
        method = "randomDisplayTick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"
        )
    )
    private void vanillaSettingsToggle$hideFireSmoke(
        World world,
        ParticleEffect particle,
        double x,
        double y,
        double z,
        double velocityX,
        double velocityY,
        double velocityZ
    ) {
        if (!VanillaSettingsToggleClient.visuals().lowFire() || particle != ParticleTypes.LARGE_SMOKE) {
            world.addParticleClient(particle, x, y, z, velocityX, velocityY, velocityZ);
        }
    }
}
