package dev.echo.mixin;

import java.util.function.Predicate;
import dev.echo.EnchantmentEffects;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectileUtil.class)
abstract class ProjectileCollisionMixin {
    // Stop thrown and explosive projectiles before their subclass can apply
    // splash effects. Ignore the other overload used for aiming raycasts.
    @Inject(method="getCollision(Lnet/minecraft/entity/Entity;Ljava/util/function/Predicate;)Lnet/minecraft/util/hit/HitResult;",
            at=@At("RETURN"),cancellable=true)
    private static void armorEcho$intercept(Entity entity,Predicate<Entity> filter,CallbackInfoReturnable<HitResult> cir) {
        if(cir.getReturnValue() instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayerEntity p
                && entity instanceof ProjectileEntity projectile && !(entity instanceof PersistentProjectileEntity)
                && EnchantmentEffects.intercept(p,projectile))
            cir.setReturnValue(BlockHitResult.createMissed(hit.getPos(),Direction.UP,BlockPos.ofFloored(hit.getPos())));
    }
}
