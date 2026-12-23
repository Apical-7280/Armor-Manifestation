package dev.echo;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.entity.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.*;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.math.*;
import static dev.echo.Combat.*;

/** State is discarded on dismissal. No persistent summons or world blocks are needed. */
final class LinkedPowers {
    static final int LOCK=30,FLASH=10;
    final ServerWorld world;
    final int[] time=new int[4];
    private final CreateArm arm;
    private int modules,charges,petal,lock;
    private int[] volley=Echo.NO_MARKS;
    Vec3d aid,center,reach;
    String failure;

    LinkedPowers(ServerPlayerEntity p,ArmorSet set) {
        world=p.getServerWorld();
        arm=set.aspect()==Aspect.MACHINE?new CreateArm():null;
        refresh(p,set);
    }
    void refresh(ServerPlayerEntity p,ArmorSet set) {
        modules=LinkedResources.modules(p,set);
        if(!set.allows(1)) {
            time[1]=time[2]=charges=0;
            aid=reach=null;
        }
        if(!set.allows(3)) {
            time[3]=lock=0;
            center=null;
            volley=Echo.NO_MARKS;
        }
    }
    private static void point(PacketByteBuf b,Vec3d pos) {
        b.writeBoolean(pos!=null);
        if(pos!=null) b.writeDouble(pos.x).writeDouble(pos.y).writeDouble(pos.z);
    }
    void write(PacketByteBuf b) {
        for(int duration:time) b.writeShort(duration);
        point(b,center);
        point(b,aid);
        point(b,reach);
        b.writeByte(modules).writeByte(charges).writeInt(petal);
        b.writeIntArray(volley);
    }
    static SoundEvent sound(Aspect a) {
        return switch(a) {
            case MACHINE -> SoundEvents.BLOCK_GRINDSTONE_USE;
            case GARDEN -> SoundEvents.BLOCK_AZALEA_LEAVES_PLACE;
            case ENGINE -> SoundEvents.BLOCK_BEACON_POWER_SELECT;
            default -> throw new IllegalArgumentException();
        };
    }
    static void basic(ServerPlayerEntity p,Aspect a,LivingEntity m) {
        switch(a) {
            case MACHINE -> push(p,m,.38,.14);
            case GARDEN -> {
                buff(m,StatusEffects.SLOWNESS,35,0);
                buff(m,StatusEffects.GLOWING,55,0);
            }
            case ENGINE -> buff(m,StatusEffects.GLOWING,80,0);
        }
    }
    int fail(String reason) {failure=reason;return -1;}
    private boolean pay(ServerPlayerEntity p,Echo e,int slot) {
        failure=LinkedResources.spend(p,e.set,slot);
        if(failure.isEmpty()) return true;
        if(slot==LinkedResources.AUTO) {
            e.auto=false;
            Echo.say(p,"自主战斗已关闭 · "+failure);
            e.sync(p,-1,0);
        }
        return false;
    }
    private MobEntity aim(ServerPlayerEntity p,int radius,boolean auto) {
        var targets=world.getEntitiesByClass(MobEntity.class,p.getBoundingBox().expand(radius),
            m->(!auto || m.timeUntilRegen<=10) && enemy(p,m,radius) &&
                !m.isInvulnerableTo(p.getDamageSources().playerAttack(p)));
        if(auto) return targets.stream().min(Comparator.comparingDouble(p::squaredDistanceTo)).orElse(null);
        return targets.stream().filter(m->facing(p,m)>.82 || p.squaredDistanceTo(m)<4)
            .max(Comparator.comparingDouble(m->facing(p,m))).orElse(null);
    }
    private List<MobEntity> around(ServerPlayerEntity p,Vec3d origin,double radius,int max,Predicate<MobEntity> filter) {
        double reach=radius+p.getPos().distanceTo(origin);
        return world.getEntitiesByClass(MobEntity.class,new Box(origin,origin).expand(radius),
                m->m.squaredDistanceTo(origin)<=radius*radius && filter.test(m) && enemy(p,m,reach))
            .stream().sorted(Comparator.comparingDouble(m->m.squaredDistanceTo(origin))).limit(max).toList();
    }
    int cast(ServerPlayerEntity p,Echo e,int slot,boolean auto) {
        Aspect a=e.type;
        int rank=Aspect.tier(e.xp);
        if(a==Aspect.ENGINE) modules=LinkedResources.modules(p,e.set);
        if(auto) {
            var m=aim(p,a.range+((modules&LinkedResources.VISION)!=0?8:0),true);
            if(m==null || !pay(p,e,LinkedResources.AUTO)) return -1;
            if(!hit(p,m,e,(a.power+rank)*.55f) || e.type!=a) return -1;
            Combat.basic(p,e,m,true);
            return m.getId();
        }
        int target=switch(a) {
            case MACHINE -> machine(p,e,slot,rank);
            case GARDEN -> garden(p,e,slot,rank);
            case ENGINE -> engine(p,e,slot,rank);
            default -> throw new IllegalArgumentException();
        };
        if(target<0 || e.type!=a) return target;
        Echo.sound(p,a==Aspect.MACHINE && (slot==1 || slot==2)?SoundEvents.BLOCK_PISTON_EXTEND:sound(a),
            slot==3?.73f:1.17f);
        if(slot==3) Echo.sound(p,SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE,.81f);
        if(target==0) ring(p,e,slot==3?2:1);
        return target;
    }
    void tick(ServerPlayerEntity p,Echo e) {
        int rank=Aspect.tier(e.xp);
        switch(e.type) {
            case MACHINE -> {
                if(time[2]>0) arm.tick(p,this);
                if(time[3]>0 && time[3]%12==0) {
                    for(var m:around(p,p.getPos(),5,8,t->true)) {
                        if(deal(p,m,e,3+rank)) {
                            push(p,m,.22,.17);
                            var at=m.getBoundingBox().getCenter();
                            world.spawnParticles(ParticleTypes.CRIT,at.x,at.y,at.z,7,.27,.31,.27,.12);
                        }
                    }
                    Echo.sound(p,SoundEvents.BLOCK_PISTON_EXTEND,1.54f);
                }
            }
            case GARDEN -> bloom(p,e,rank);
            case ENGINE -> {
                if(p.age%20==0) modules=LinkedResources.modules(p,e.set);
                if(time[3]>0) orbital(p,e,rank);
            }
        }
        for(int i=0;i<4;i++) if(time[i]>0) time[i]--;
        if(time[0]==0) petal=0;
        if(time[1]==0) reach=null;
        if(time[2]==0) {aid=null;charges=0;}
        if(time[3]==0) {center=null;lock=0;volley=Echo.NO_MARKS;}
    }

    private int machine(ServerPlayerEntity p,Echo e,int slot,int rank) {
        if(slot==1) return CreateArm.collect(p,this);
        if(slot==2) return arm.assist(p,this,rank);
        if(slot==3) {
            time[3]=96+24*rank;
            return 0;
        }
        var target=aim(p,e.type.range,false);
        if(target==null) return fail("请瞄准 14 格内的可见敌怪");
        Vec3d point=target.getBoundingBox().getCenter();
        var others=around(p,point,2.5,3,m->m!=target && target.canSee(m));
        e.marks=others.stream().mapToInt(Entity::getId).toArray();
        if(deal(p,target,e,6+rank)) push(p,target,.42,.17);
        for(var m:others) deal(p,m,e,3+rank);
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y,point.z,19,.51,.42,.51,.19);
        return target.getId();
    }

    private int garden(ServerPlayerEntity p,Echo e,int slot,int rank) {
        int metal=e.set.variant();
        if(slot==0) {
            var m=aim(p,e.type.range,false);
            if(m==null) return fail("请瞄准 18 格内的可见敌怪");
            if(!pay(p,e,slot)) return -1;
            // Keep the actual entity id while the petals are in flight. A new
            // basic animation cannot redirect them to a different enemy.
            petal=m.getId();
            time[0]=10;
            return petal;
        }
        if(slot==1) {
            int radius=7+metal;
            var targets=around(p,p.getPos(),radius,8,t->true);
            if(targets.isEmpty()) return fail(radius+" 格内没有可缠绕的敌怪");
            if(!pay(p,e,slot)) return -1;
            e.marks=targets.stream().mapToInt(Entity::getId).toArray();
            for(var m:targets) {
                buff(m,StatusEffects.SLOWNESS,55+rank*10+metal*10,6);
                buff(m,StatusEffects.WEAKNESS,80+metal*20,0);
                m.getNavigation().stop();
                deal(p,m,e,2+rank+metal);
            }
            return 0;
        }
        if(!pay(p,e,slot)) return -1;
        if(slot==2) {
            aid=p.getPos();
            time[2]=200+rank*40;
        } else {
            center=p.getPos();
            time[3]=180+rank*30;
        }
        return 0;
    }
    private void bloom(ServerPlayerEntity p,Echo e,int rank) {
        int metal=e.set.variant();
        if(time[0]==1 && world.getEntityById(petal) instanceof MobEntity m && enemy(p,m,22)) {
            var point=m.getBoundingBox().getCenter();
            if(deal(p,m,e,5+rank+metal)) {
                if(metal>=1) buff(m,StatusEffects.WEAKNESS,60,0);
                if(metal==2) p.heal(1);
            }
            world.spawnParticles(ParticleTypes.CHERRY_LEAVES,point.x,point.y,point.z,14,.36,.41,.36,.05);
        }
        if(e.links!=this) return;
        if(aid!=null) {
            if(p.squaredDistanceTo(aid)>16*16) time[2]=0;
            else if(time[2]%40==0) {
                heal(p,aid,6+metal,2+rank*.5f,false);
                world.spawnParticles(ParticleTypes.HAPPY_VILLAGER,aid.x,aid.y+1.4,aid.z,10,.5,.3,.5,.05);
            }
        }
        if(center==null) return;
        if(p.squaredDistanceTo(center)>20*20) {time[3]=0;return;}
        if(time[3]%30!=0) return;
        heal(p,center,8+metal,1.5f+rank*.5f,true);
        var targets=around(p,center,10+metal,3+metal,t->t.timeUntilRegen<=10);
        volley=targets.stream().mapToInt(Entity::getId).toArray();
        for(var m:targets) {
            if(deal(p,m,e,3+rank+metal)) buff(m,StatusEffects.SLOWNESS,35,0);
        }
        if(e.links==this) e.sync(p,-1,0);
    }
    private void heal(ServerPlayerEntity p,Vec3d at,int radius,float hp,boolean tree) {
        for(var ally:world.getPlayers(m->SpecialPowers.friendly(p,m) && m.squaredDistanceTo(at)<=radius*radius)) {
            if(tree) buff(ally,StatusEffects.RESISTANCE,40,0);
            if(ally.getHealth()>=ally.getMaxHealth()) continue;
            ally.heal(hp);
            world.spawnParticles(ParticleTypes.HEART,ally.getX(),ally.getY()+1.77,ally.getZ(),2,.36,.14,.36,.02);
        }
    }

    private int engine(ServerPlayerEntity p,Echo e,int slot,int rank) {
        if(slot==1) {
            if(p.hasVehicle() || p.isSleeping() || p.isInLava()) return fail("请先离开坐骑、床或熔岩");
            if(!pay(p,e,slot)) return -1;
            double force=1.36+rank*.17+((modules&LinkedResources.BOOST)!=0?.42:0);
            p.setVelocity(p.getRotationVec(1).multiply(force).add(0,p.isOnGround()?.24:0,0));
            p.velocityModified=true;
            p.fallDistance=0;
            time[1]=12;
            return 0;
        }
        if(slot==2) {
            if(!pay(p,e,slot)) return -1;
            charges=2+((modules&LinkedResources.DISSIPATION)!=0?1:0);
            time[2]=120+rank*20;
            return 0;
        }
        int range=(slot==3?24:30)+((modules&LinkedResources.VISION)!=0?8:0);
        var m=aim(p,range,false);
        if(m==null) return fail("请瞄准 "+range+" 格内的可见敌怪");
        if(!pay(p,e,slot)) return -1;
        if(slot==0) {
            if(hit(p,m,e,7+rank)) {
                buff(m,StatusEffects.GLOWING,100,0);
                if(rank==2) buff(m,StatusEffects.SLOWNESS,40,1);
            }
        } else {
            lock=m.getId();
            center=m.getPos();
            time[3]=LOCK+FLASH;
            buff(m,StatusEffects.GLOWING,LOCK,0);
        }
        return m.getId();
    }
    private void orbital(ServerPlayerEntity p,Echo e,int rank) {
        // Follow only a live, visible hostile. Losing the lock freezes the last
        // valid point. Impact still checks every victim for range and sight.
        if(time[3]>FLASH) {
            if(world.getEntityById(lock) instanceof MobEntity m && enemy(p,m,34)) center=m.getPos();
            if(time[3]==FLASH+1) {
                for(var target:around(p,center,4.5,8,t->p.squaredDistanceTo(t)<=38*38))
                    if(deal(p,target,e,14+rank*2)) push(center,target,.69,.42);
                var at=center.add(0,.4,0);
                world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,at.x,at.y,at.z,72,1.85,.66,1.85,.43);
                world.playSound(null,center.x,center.y,center.z,SoundEvents.ENTITY_GENERIC_EXPLODE,SoundCategory.PLAYERS,.86f,.74f);
            }
        }
    }
    static boolean allowDamage(LivingEntity victim,DamageSource source,float damage) {
        if(!(victim instanceof ServerPlayerEntity p) || damage<=0 || !(source.getAttacker() instanceof Monster attacker)
                || p.isTeammate((Entity)attacker) || p.timeUntilRegen>10 || p.blockedByShield(source)
                || source.isIn(DamageTypeTags.BYPASSES_SHIELD) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        Echo e=Echo.sessions.get(p.getUuid());
        if(e==null || e.type!=Aspect.ENGINE || e.links.charges==0) return true;
        e.updateEquipment(p);
        if(e.type!=Aspect.ENGINE || e.links.charges==0 || e.links.time[2]==0) return true;
        if(--e.links.charges==0) e.links.time[2]=0;
        EnchantmentEffects.shield(p,e,source.getSource()!=null?source.getSource().getPos():source.getAttacker().getPos());
        e.sync(p,-1,0);
        return false;
    }
}
