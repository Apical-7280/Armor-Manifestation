package dev.echo.mixin;

import dev.echo.EnchantmentEffects;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ProjectileEntity.class)
abstract class ArrowMixin {
    // Arrows and tridents have a separate collision loop for piercing.
    @Inject(method="onCollision",at=@At("HEAD"),cancellable=true)
    private void armorEcho$interceptArrow(HitResult hit,CallbackInfo ci) {
        if((Object)this instanceof PersistentProjectileEntity arrow && hit instanceof EntityHitResult contact
                && contact.getEntity() instanceof ServerPlayerEntity p && EnchantmentEffects.intercept(p,arrow))
            ci.cancel();
    }
}
