package dev.echo;

import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;

/** Check the live slot again on impact, even between two equipment snapshots. */
final class SpecialGuard {
    private static Echo ready(ServerPlayerEntity p,Aspect type,int slot) {
        Echo e=Echo.sessions.get(p.getUuid());
        if(e==null || e.type!=type || e.powers.time[slot]<=0 || e.powers.world!=p.getWorld() ||
                !p.isAlive() || p.isSpectator() || !type.equipped(p)) return null;
        if(type==Aspect.WALL && p.getItemCooldownManager().isCoolingDown(Items.SHIELD)) return null;
        return e;
    }
    static boolean allowDamage(LivingEntity victim,DamageSource source,float amount) {
        if(!(victim instanceof ServerPlayerEntity p) || amount<=0 || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return true;
        if(source.isIn(DamageTypeTags.IS_FALL) && ready(p,Aspect.SKY,1)!=null) return false;
        if(!(source.getAttacker() instanceof LivingEntity attacker) || source.getSource()!=attacker ||
            source.isOf(DamageTypes.THORNS) || source.isIn(DamageTypeTags.BYPASSES_SHIELD) || p.timeUntilRegen>10)
            return true;
        Echo e=ready(p,Aspect.WALL,1);
        if(e==null || !Combat.enemy(p,attacker,6)) return true;
        // Consume the stance before retaliating, including against a mob with Thorns.
        e.powers.time[1]=0;
        EnchantmentEffects.shield(p,e,attacker.getBoundingBox().getCenter());
        if(Combat.hit(p,attacker,e,7+Aspect.tier(e.xp))) Combat.push(p,attacker,.94,.35);
        if(e.type==Aspect.WALL) e.sync(p,Echo.BASIC,attacker.getId());
        return false;
    }
    static boolean intercept(ServerPlayerEntity victim,ProjectileEntity projectile) {
        for(var owner:victim.getServerWorld().getPlayers()) {
            if(owner.squaredDistanceTo(victim)>36 || !SpecialPowers.friendly(owner,victim)) continue;
            Echo e=ready(owner,Aspect.WALL,3);
            if(e==null || owner.isTeammate(projectile.getOwner())) continue;
            projectile.discard();
            EnchantmentEffects.shield(victim,e,projectile.getPos());
            return true;
        }
        return false;
    }
    static boolean allowDeath(LivingEntity entity,DamageSource source,float amount) {
        // ALLOW_DEATH precedes vanilla's totem check. Never preempt the victim's
        // own totem or transfer the cost to an unrelated player outside the team.
        if(!(entity instanceof ServerPlayerEntity victim) || victim.isSpectator() || victim.getHealth()>0 ||
            source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) || victim.getScoreboardTeam()==null ||
            Aspect.FATE.equipped(victim)) return true;
        var world=victim.getServerWorld();
        ServerPlayerEntity caster=null;
        Echo rescue=null;
        double nearest=64;
        for(var owner:world.getPlayers()) {
            double distance=victim.squaredDistanceTo(owner);
            if(owner==victim || distance>nearest || !victim.isTeammate(owner)) continue;
            Echo e=ready(owner,Aspect.FATE,3);
            if(e==null) continue;
            nearest=distance;
            caster=owner;
            rescue=e;
        }
        if(caster==null) return true;
        var totem=caster.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING)?caster.getMainHandStack():caster.getOffHandStack();
        rescue.powers.time[3]=0;
        totem.decrement(1);
        victim.setHealth(Math.min(4,victim.getMaxHealth()));
        victim.removeStatusEffect(StatusEffects.WITHER);
        victim.removeStatusEffect(StatusEffects.POISON);
        Combat.buff(victim,StatusEffects.REGENERATION,160,1);
        Combat.buff(victim,StatusEffects.RESISTANCE,60,2);
        Combat.buff(victim,StatusEffects.FIRE_RESISTANCE,200,0);
        world.sendEntityStatus(victim,EntityStatuses.USE_TOTEM_OF_UNDYING);
        Combat.beam(world,caster.getEyePos(),victim.getBoundingBox().getCenter(),Aspect.FATE.light);
        Echo.say(victim,caster.getName().getString()+" 的命运守卫救了你");
        Echo.say(caster,"代偿救下 "+victim.getName().getString()+" · 已消耗 1 个不死图腾");
        rescue.updateEquipment(caster);
        if(rescue.type==Aspect.FATE) rescue.sync(caster,-1,0);
        return false;
    }
}
