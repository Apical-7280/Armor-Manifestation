package dev.echo.mixin;

import dev.echo.EnchantmentEffects;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
abstract class LandingMixin {
    @Inject(method="handleFallDamage",at=@At("RETURN"))
    private void armorEcho$landing(float distance,float multiplier,DamageSource source,CallbackInfoReturnable<Boolean> cir) {
        if((Object)this instanceof ServerPlayerEntity p) EnchantmentEffects.landed(p,distance);
    }
}
