package dev.echo;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.trim.ArmorTrim;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** Server-side effects for one summon. Cooldowns, like SP, survive dismissal. */
public final class EnchantmentEffects {
    private static final UUID SOUL_SPEED_ID=UUID.fromString("b302f4ed-9ace-4829-95a1-ec92d2e66bbe");
    private static final UUID TRIM_RESISTANCE_ID=UUID.fromString("ceb1ddab-555e-4ca2-968a-6f36f84364c7");
    private final NbtList[] enchantments=new NbtList[Aspect.SLOTS.length];
    private final NbtCompound[] trimTags=new NbtCompound[Aspect.SLOTS.length];
    ArmorEnchants gear=ArmorEnchants.NONE;
    Trims trims=Trims.NONE;
    int diveDelay,arcDelay;
    private int guardDelay,quenchDelay,counterDelay,landDelay,counterTicks;
    private LivingEntity counterTarget;

    private static Echo active(ServerPlayerEntity p) {
        Echo e=Echo.sessions.get(p.getUuid());
        if(e==null || e.type==null) return null;
        e.updateEquipment(p);
        return e.type==null?null:e;
    }

    boolean refresh(ServerPlayerEntity p,ArmorSet set) {
        // A repair changes durability, not the enchantment list. Keep a copy so
        // in-place enchanting and swapping two items of the same material work.
        boolean changed=false,trimChanged=false;
        for(int i=0;i<Aspect.SLOTS.length;i++) {
            var stack=p.getEquippedStack(Aspect.SLOTS[i]);
            NbtList list=set.includes(i) && stack.hasEnchantments()?stack.getEnchantments():null;
            if(!Objects.equals(enchantments[i],list)) {
                enchantments[i]=list==null?null:list.copy();
                changed=true;
            }
            NbtCompound tag=set.includes(i)?stack.getSubNbt(ArmorTrim.NBT_KEY):null;
            if(!Objects.equals(trimTags[i],tag)) {
                trimTags[i]=tag==null?null:tag.copy();
                trimChanged=true;
            }
        }
        if(!changed && !trimChanged) return false;
        if(changed) gear=ArmorEnchants.read(p,set);
        if(trimChanged) trims=Trims.read(p,set);
        updateModifiers(p);
        if(gear.thorns()==0) counterTarget=null;
        return true;
    }

    private void updateModifiers(ServerPlayerEntity p) {
        modifier(p,EntityAttributes.GENERIC_MOVEMENT_SPEED,SOUL_SPEED_ID,gear.speedPercent()/100.0,
            EntityAttributeModifier.Operation.MULTIPLY_BASE);
        modifier(p,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,TRIM_RESISTANCE_ID,trims.resistancePercent()/100.0,
            EntityAttributeModifier.Operation.ADDITION);
    }

    private static void modifier(ServerPlayerEntity p,EntityAttribute attribute,UUID id,double value,
                                 EntityAttributeModifier.Operation operation) {
        var instance=p.getAttributeInstance(attribute);
        if(instance==null) return;
        var old=instance.getModifier(id);
        if(old!=null && old.getValue()==value) return;
        if(old!=null) instance.removeModifier(id);
        if(value>0) instance.addTemporaryModifier(new EntityAttributeModifier(id,"Armor Echo equipment",value,operation));
    }

    void reset(ServerPlayerEntity p) {
        Arrays.fill(enchantments,null);
        Arrays.fill(trimTags,null);
        gear=ArmorEnchants.NONE;
        trims=Trims.NONE;
        counterTarget=null;
        updateModifiers(p);
    }

    void tickTimers() {
        if(guardDelay>0) guardDelay--;
        if(quenchDelay>0) quenchDelay--;
        if(counterDelay>0) counterDelay--;
        if(landDelay>0) landDelay--;
        if(diveDelay>0) diveDelay--;
        if(arcDelay>0) arcDelay--;
    }

    static boolean allowDamage(LivingEntity victim,DamageSource source,float amount) {
        if(!(victim instanceof ServerPlayerEntity p) || amount<=0 ||
            !(source.getAttacker() instanceof LivingEntity attacker) || source.getSource()!=attacker ||
            source.isOf(DamageTypes.THORNS) || source.isIn(DamageTypeTags.BYPASSES_SHIELD) ||
            p.timeUntilRegen>10 || p.blockedByShield(source)) return true;
        Echo e=active(p);
        if(e==null || e.effects.guardDelay>0) return true;
        int chance=e.effects.gear.blockPercent()+e.effects.trims.blockPercent();
        if(chance==0 || !Combat.enemy(p,attacker,6) || p.getRandom().nextInt(100)>=chance) return true;
        e.effects.guardDelay=20;
        shield(p,e,attacker.getBoundingBox().getCenter());
        return false;
    }

    // Resolve a projectile once, at its actual contact with a player. No ambient
    // scans or repeated chances while an arrow travels through the guard radius.
    public static boolean intercept(ServerPlayerEntity p,ProjectileEntity projectile) {
        Entity owner=projectile.getOwner();
        if(!(owner instanceof Monster) || p.isTeammate(owner) || projectile.isRemoved()) return false;
        if(SpecialGuard.intercept(p,projectile)) return true;
        Echo e=active(p);
        if(e==null || e.effects.gear.projectile()==0 ||
                p.getRandom().nextInt(100)>=e.effects.gear.interceptPercent()) return false;
        projectile.discard();
        shield(p,e,projectile.getPos());
        return true;
    }

    static void shield(ServerPlayerEntity p,Echo e,Vec3d from) {
        Vec3d center=p.getBoundingBox().getCenter();
        Vec3d point=center.add(from.subtract(center).normalize().multiply(.72));
        var w=p.getServerWorld();
        w.spawnParticles(Combat.dust(e.color()),point.x,point.y,point.z,18,.18,.3,.18,.04);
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
