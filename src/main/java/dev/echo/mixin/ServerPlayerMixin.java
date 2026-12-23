package dev.echo.mixin;

import dev.echo.EnchantmentEffects;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerEntity.class)
abstract class ServerPlayerMixin {
    // The orb announces its pickup before Mending spends any XP on repairs.
    @Inject(method="sendPickup",at=@At("TAIL"))
    private void armorEcho$pickup(Entity item,int count,CallbackInfo ci) {
        if(item instanceof ExperienceOrbEntity orb && count>0 && orb.getExperienceAmount()>0)
            EnchantmentEffects.pickedUpExperience((ServerPlayerEntity)(Object)this);
    }

    @Inject(method="damage",at=@At("RETURN"))
    private void armorEcho$counter(DamageSource source,float amount,CallbackInfoReturnable<Boolean> cir) {
        if(cir.getReturnValueZ() && amount>0)
            EnchantmentEffects.damaged((ServerPlayerEntity)(Object)this,source);
    }
}
