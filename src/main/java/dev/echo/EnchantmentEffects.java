package dev.echo;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** Server-side effects for one summon. Cooldowns, like SP, survive dismissal. */
public final class EnchantmentEffects {
    private static final UUID SOUL_SPEED_ID=UUID.fromString("b302f4ed-9ace-4829-95a1-ec92d2e66bbe");
    private final NbtList[] enchantments=new NbtList[Aspect.SLOTS.length];
    ArmorEnchants gear=ArmorEnchants.NONE;
    int diveDelay;
    private int guardDelay,quenchDelay,counterDelay,landDelay,counterTicks;
    private LivingEntity counterTarget;

    private static Echo active(ServerPlayerEntity p) {
        Echo e=Echo.sessions.get(p.getUuid());
        if(e==null || e.type==null || !e.valid(p)) return null;
        e.effects.refresh(p);
        return e;
    }

    void refresh(ServerPlayerEntity p) {
        // A repair changes durability, not the enchantment list. Keep a copy so
        // in-place enchanting and swapping two items of the same material work.
        boolean changed=false;
        for(int i=0;i<Aspect.SLOTS.length;i++) {
            var stack=p.getEquippedStack(Aspect.SLOTS[i]);
            NbtList list=stack.hasEnchantments()?stack.getEnchantments():null;
            if(!Objects.equals(enchantments[i],list)) {
                enchantments[i]=list==null?null:list.copy();
                changed=true;
            }
        }
        if(!changed) return;
        gear=ArmorEnchants.read(p);
        updateSpeed(p);
        if(gear.thorns()==0) counterTarget=null;
    }

    private void updateSpeed(ServerPlayerEntity p) {
        var speed=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if(speed==null) return;
        var old=speed.getModifier(SOUL_SPEED_ID);
        double value=gear.speedPercent()/100.0;
        if(old!=null && old.getValue()==value) return;
        if(old!=null) speed.removeModifier(SOUL_SPEED_ID);
        if(value>0) speed.addTemporaryModifier(new EntityAttributeModifier(SOUL_SPEED_ID,
            "Armor Echo soul speed",value,EntityAttributeModifier.Operation.MULTIPLY_BASE));
    }

    void reset(ServerPlayerEntity p) {
        Arrays.fill(enchantments,null);
        gear=ArmorEnchants.NONE;
        counterTarget=null;
        updateSpeed(p);
    }

    void tickTimers() {
        if(guardDelay>0) guardDelay--;
        if(quenchDelay>0) quenchDelay--;
        if(counterDelay>0) counterDelay--;
        if(landDelay>0) landDelay--;
        if(diveDelay>0) diveDelay--;
    }

    static boolean allowDamage(LivingEntity victim,DamageSource source,float amount) {
        if(!(victim instanceof ServerPlayerEntity p) || amount<=0 ||
            !(source.getAttacker() instanceof LivingEntity attacker) || source.getSource()!=attacker ||
            source.isOf(DamageTypes.THORNS) || source.isIn(DamageTypeTags.BYPASSES_SHIELD) ||
            p.timeUntilRegen>10 || p.blockedByShield(source)) return true;
        Echo e=active(p);
        if(e==null || e.effects.guardDelay>0 || e.effects.gear.protection()==0 ||
            !Combat.enemy(p,attacker,6) || p.getRandom().nextInt(100)>=e.effects.gear.blockPercent()) return true;
        e.effects.guardDelay=20;
        shield(p,e.type,attacker.getBoundingBox().getCenter());
        return false;
    }

    // Resolve a projectile once, at its actual contact with a player. No ambient
    // scans or repeated chances while an arrow travels through the guard radius.
    public static boolean intercept(ServerPlayerEntity p,ProjectileEntity projectile) {
        Entity owner=projectile.getOwner();
        if(!(owner instanceof Monster) || p.isTeammate(owner) || projectile.isRemoved()) return false;
        Echo e=active(p);
        if(e==null || e.effects.gear.projectile()==0 ||
                p.getRandom().nextInt(100)>=e.effects.gear.interceptPercent()) return false;
        projectile.discard();
        shield(p,e.type,projectile.getPos());
        return true;
    }

    private static void shield(ServerPlayerEntity p,Aspect a,Vec3d from) {
        Vec3d center=p.getBoundingBox().getCenter();
        Vec3d point=center.add(from.subtract(center).normalize().multiply(.72));
        var w=p.getServerWorld();
        w.spawnParticles(Combat.dust(a),point.x,point.y,point.z,18,.18,.3,.18,.04);
        w.spawnParticles(ParticleTypes.ENCHANTED_HIT,point.x,point.y,point.z,7,.17,.25,.17,.1);
        Echo.sound(p,SoundEvents.ITEM_SHIELD_BLOCK,1.25f);
    }

    // Called only after vanilla has accepted the damage. A short delay keeps the
    // counter separate from vanilla Thorns and its invulnerability window.
    public static void damaged(ServerPlayerEntity p,DamageSource source) {
        if(!(source.getAttacker() instanceof LivingEntity attacker) || source.isOf(DamageTypes.THORNS)) return;
        Echo e=active(p);
        if(e==null || e.effects.gear.thorns()==0 || e.effects.counterDelay>0 ||
                !Combat.enemy(p,attacker,8)) return;
        e.effects.counterTarget=attacker;
        e.effects.counterTicks=12;
        e.effects.counterDelay=40;
    }

    void counter(ServerPlayerEntity p,Echo e) {
        if(counterTarget==null || --counterTicks>0) return;
        LivingEntity target=counterTarget;
        counterTarget=null;
        if(target.getWorld()!=p.getWorld() || !Combat.enemy(p,target,8)) return;
        Combat.hit(p,target,e,gear.counterDamage());
        Echo.sound(p,SoundEvents.ENCHANT_THORNS_HIT,1.12f);
        e.sync(p,Echo.BASIC,target.getId());
    }

    public static void pickedUpExperience(ServerPlayerEntity p) {
        Echo e=active(p);
        if(e==null || e.sp>=100 || e.effects.gear.mending()==0) return;
        e.restore(e.effects.gear.mending());
        p.getServerWorld().spawnParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),
            3,.28,.32,.28,.02);
    }

    static boolean airborne(ServerPlayerEntity p) {
        return !p.isOnGround() && !p.isTouchingWater() && !p.isInLava() && !p.isClimbing()
            && !p.hasVehicle() && !p.getAbilities().flying;
    }

    float airDamage(ServerPlayerEntity p,float base) {
        return gear.feather()>0 && airborne(p)?base*(1+gear.airPercent()/100f):base;
    }

    public static void landed(ServerPlayerEntity p,float distance) {
        if(distance<2 || p.isTouchingWater() || p.isInLava() || p.hasVehicle() || p.getAbilities().flying) return;
        Echo e=active(p);
        if(e==null || e.effects.gear.feather()==0 || e.effects.landDelay>0) return;
        e.effects.landDelay=20;
        Combat.wave(p,e,null);
    }

    void strike(ServerPlayerEntity p) {
        if(gear.fire()==0 || quenchDelay>0 || !p.isOnFire()) return;
        quenchDelay=gear.quenchTicks();
        p.extinguishWithSound();
        p.getServerWorld().spawnParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.9,p.getZ(),8,.28,.4,.28,.04);
    }

    void frost(ServerPlayerEntity p,LivingEntity target) {
        if(gear.frost()==0 || !target.isAlive() || !target.canFreeze()) return;
        int duration=20*gear.frost();
        // Outside powder snow vanilla thaws two frozen ticks per game tick.
        target.setFrozenTicks(Math.max(target.getFrozenTicks(),target.getMinFreezeDamageTicks()+2*duration));
        Combat.buff(target,StatusEffects.SLOWNESS,duration,1);
        var center=target.getBoundingBox().getCenter();
        p.getServerWorld().spawnParticles(ParticleTypes.SNOWFLAKE,center.x,center.y,center.z,14,.32,.45,.32,.04);
    }

    boolean dive(ServerPlayerEntity p,Echo e) {
        if(gear.depth()==0 || !p.isSneaking() || !p.isSubmergedInWater() || p.hasVehicle()) return false;
        if(diveDelay>0) {
            Echo.say(p,"水下突进冷却中 · "+((diveDelay+19)/20)+" 秒");
            return true;
        }
        diveDelay=60;
        e.focusTicks=0;
        p.setVelocity(p.getRotationVec(1).multiply(.65+.25*gear.depth()));
        p.velocityModified=true;
        p.getServerWorld().spawnParticles(ParticleTypes.BUBBLE,p.getX(),p.getEyeY(),p.getZ(),24,.32,.32,.32,.12);
        Echo.sound(p,SoundEvents.ITEM_TRIDENT_RIPTIDE_1,1.55f);
        e.sync(p,-1,0);
        return true;
    }
}
