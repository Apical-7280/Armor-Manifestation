package dev.echo;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.particle.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

final class Combat {
    static void impact(ServerPlayerEntity p,boolean ultimate) {
        var w=p.getServerWorld();
        Echo.sound(p,SoundEvents.BLOCK_ANVIL_LAND,ultimate?.55f:.78f);
        Echo.sound(p,ultimate?SoundEvents.ENTITY_GENERIC_EXPLODE:SoundEvents.ENTITY_IRON_GOLEM_ATTACK,.72f);
        int count=ultimate?32:18;
        for(int i=0;i<count;i++) {
            double angle=i*2*Math.PI/count;
            double r=.85+(i%4)*.44;
            double dx=Math.cos(angle),dz=Math.sin(angle);
            double x=p.getX()+r*dx,z=p.getZ()+r*dz;
            var block=net.minecraft.util.math.BlockPos.ofFloored(x,p.getY()-.15,z);
            var state=w.getBlockState(block);
            if(!state.isOpaque()) continue;
            var chip=new BlockStateParticleEffect(ParticleTypes.BLOCK,state);
            w.spawnParticles(chip,x,p.getY()+.12,z,ultimate?8:5,.15,.17,.15,.24);
            w.spawnParticles(ParticleTypes.CRIT,x,p.getY()+.18,z,0,dx,.6,dz,.38);
        }
    }
    static boolean enemy(ServerPlayerEntity p,LivingEntity m,double r) {
        if(!(m instanceof MobEntity mob) || !(mob instanceof Monster) || !m.isAlive()
            || p.isTeammate(m) || p.squaredDistanceTo(m)>r*r || !p.canSee(m)) return false;
        if(mob instanceof Angerable || mob instanceof PiglinEntity || mob instanceof SpiderEntity)
            return mob.getTarget() instanceof PlayerEntity;
        return true;
    }
    static DustParticleEffect dust(int rgb) {
        return new DustParticleEffect(new Vector3f((rgb>>16)/255f,(rgb>>8&255)/255f,(rgb&255)/255f),1.15f);
    }
    static void ring(ServerPlayerEntity p,Echo e,double radius) {
        var d=dust(e.color());
        for(int i=0;i<36;i++) {
            double t=i*Math.PI/18;
            p.getServerWorld().spawnParticles(d,p.getX()+radius*Math.cos(t),p.getY()+.22,p.getZ()+radius*Math.sin(t),1,0,.06,0,0);
        }
    }
    static void beam(ServerWorld w,Vec3d from,Vec3d to,int color) {
        int n=Math.min(32,(int)(from.distanceTo(to)*3)+1);
        var d=dust(color);
        for(int i=1;i<=n;i++) {
            Vec3d v=from.lerp(to,(double)i/n);
            w.spawnParticles(d,v.x,v.y,v.z,1,.025,.025,.025,0);
        }
    }
    static boolean deal(ServerPlayerEntity p,LivingEntity m,Echo e,float amount) {
        if(!m.damage(p.getDamageSources().playerAttack(p),amount)) return false;
        e.effects.strike(p);
        return true;
    }
    static boolean hit(ServerPlayerEntity p,LivingEntity m,Echo e,float damage) {
        Aspect a=e.type;
        var w=p.getServerWorld();
        Vec3d point=m.getBoundingBox().getCenter();
        if(a.range>6) beam(w,p.getPos().add(0,1.65,0).add(p.getRotationVec(1).rotateY(-1.57f).multiply(.65)),point,e.color());
        w.spawnParticles(dust(e.color()),point.x,point.y,point.z,10,.25,.28,.25,.05);
        return deal(p,m,e,e.effects.airDamage(p,damage));
    }

    // A manual Z can continue through the first target, but never through blocks.
    // Secondary hits go directly to deal(), so they cannot spawn further chains.
    private static void pierce(ServerPlayerEntity p,Echo e,LivingEntity first,float damage) {
        int count=e.effects.trims.pierce();
        if(count==0) return;
        var world=p.getServerWorld();
        Vec3d start=first.getBoundingBox().getCenter();
        Vec3d direction=start.subtract(p.getEyePos()).normalize();
        Vec3d end=world.raycast(new RaycastContext(start,start.add(direction.multiply(6)),
            RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getPos();
        double max=e.effects.trims.reach(e.type.range)+6;
        var targets=world.getEntitiesByClass(MobEntity.class,new Box(start,end).expand(.4),m->
            m!=first && m.getBoundingBox().getCenter().subtract(start).dotProduct(direction)>0 &&
            m.getBoundingBox().expand(.35).raycast(start,end).isPresent() && enemy(p,m,max));
        targets.sort(Comparator.comparingDouble(m->m.squaredDistanceTo(start)));
        Vec3d previous=start;
        for(int i=0;i<Math.min(count,targets.size());i++) {
            var target=targets.get(i);
            var point=target.getBoundingBox().getCenter();
            beam(world,previous,point,Trims.Inlay.DIAMOND.light);
            deal(p,target,e,e.effects.airDamage(p,damage*.6f));
            previous=point;
        }
    }

    private static void conduct(ServerPlayerEntity p,Echo e,LivingEntity first) {
        int count=e.effects.trims.copper();
        if(count==0 || e.effects.arcDelay>0) return;
        var world=p.getServerWorld();
        var other=world.getEntitiesByClass(MobEntity.class,first.getBoundingBox().expand(4),
            m->m!=first && m.timeUntilRegen<=10 && m.squaredDistanceTo(first)<=16 &&
                enemy(p,m,e.effects.trims.reach(e.type.range)+4) && first.canSee(m))
            .stream().min(Comparator.comparingDouble(first::squaredDistanceTo)).orElse(null);
        if(other==null) return;
        float damage=1+.5f*count+(other.isWet()?1:0);
        if(!deal(p,other,e,damage)) return;
        e.effects.arcDelay=20;
        Vec3d start=first.getBoundingBox().getCenter(),end=other.getBoundingBox().getCenter();
        Vec3d side=end.subtract(start).crossProduct(new Vec3d(0,1,0)).normalize();
        Vec3d previous=start;
        for(int i=1;i<=5;i++) {
            Vec3d point=i==5?end:start.lerp(end,.2*i).add(side.multiply(i%2==0?.19:-.19))
                .add(0,i%2==0?.12:-.12,0);
            beam(world,previous,point,Trims.Inlay.COPPER.light);
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y,point.z,2,.04,.04,.04,.08);
            previous=point;
        }
        Echo.sound(p,SoundEvents.BLOCK_COPPER_HIT,1.8f);
    }
    static void buff(LivingEntity m,StatusEffect effect,int ticks,int level) {
        m.addStatusEffect(new StatusEffectInstance(effect,ticks,level,false,false,true));
    }
    private static void support(Echo e,LivingEntity ally,StatusEffect effect,int ticks,int level) {
        buff(ally,effect,e.effects.trims.support(ticks),level);
    }
    static void push(ServerPlayerEntity p,LivingEntity m,double force,double up) {
        push(p.getPos(),m,force,up);
    }
    static void push(Vec3d origin,LivingEntity m,double force,double up) {
        Vec3d dir=m.getPos().subtract(origin).normalize().multiply(force);
        m.addVelocity(dir.x,up,dir.z);
        m.velocityModified=true;
    }
    // A blast on the primary Z target only splashes its neighbors. A landing
    // starts at the player and uses the boots' level, independent of fall damage.
    static void wave(ServerPlayerEntity p,Echo e,LivingEntity primary) {
        var gear=e.effects.gear;
        boolean landing=primary==null;
        Vec3d center=landing?p.getPos():primary.getPos();
        double radius=e.effects.trims.reach(landing?2.5+.25*gear.feather():2.5);
        float power=gear.shockMultiplier();
        float amount=landing?(1+gear.feather())*power:e.effects.airDamage(p,1+.125f*gear.blast());
        var world=p.getServerWorld();
        var bounds=(landing?p:primary).getBoundingBox().expand(radius);
        var targets=world.getEntitiesByClass(MobEntity.class,bounds,m->m!=primary &&
            m.squaredDistanceTo(center)<=radius*radius && enemy(p,m,landing?radius:e.effects.trims.reach(e.type.range)+radius) &&
            (landing || primary.canSee(m)));
        targets.sort(Comparator.comparingDouble(m->m.squaredDistanceTo(center)));
        for(int i=0;i<Math.min(targets.size(),landing?8:3);i++) {
            var m=targets.get(i);
            if(deal(p,m,e,amount)) push(center,m,(landing?.34:.2)*power,landing?.26:.12);
        }
        var dust=dust(e.color());
        for(int i=0;i<24;i++) {
            double t=i*Math.PI/12;
            world.spawnParticles(dust,center.x+radius*Math.cos(t),center.y+.18,center.z+radius*Math.sin(t),
                1,.03,.065,.03,.02);
        }
        world.playSound(null,center.x,center.y,center.z,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
            net.minecraft.sound.SoundCategory.PLAYERS,.55f,landing?.65f:1.15f);
    }
    static double facing(ServerPlayerEntity p, LivingEntity m) {
        return p.getRotationVec(1).dotProduct(m.getBoundingBox().getCenter().subtract(p.getEyePos()).normalize());
    }
    static boolean inFan(ServerPlayerEntity p,LivingEntity m) {
        Vec3d delta=m.getPos().subtract(p.getPos()).multiply(1,0,1);
        return delta.horizontalLengthSquared()<.0001 ||
            Vec3d.fromPolar(0,p.getYaw()).dotProduct(delta.normalize())>=.45;
    }
    static void burn(LivingEntity m,int seconds) {
        if(m.isFireImmune() || m.hasStatusEffect(StatusEffects.FIRE_RESISTANCE) || m.isWet())
            buff(m,StatusEffects.SLOWNESS,seconds*10,1);
        else m.setOnFireFor(seconds);
    }
    // Keep vanilla damage immunity, but let a follow-up skill apply its control effect.
    static boolean skillHit(ServerPlayerEntity p,LivingEntity m,Echo e,float damage) {
        boolean recent=m.hurtTime>0 && m.timeUntilRegen>10 &&
            !m.isInvulnerableTo(p.getDamageSources().playerAttack(p));
        return hit(p,m,e,damage) || (recent && (e.type==Aspect.CHAIN || e.type==Aspect.ASH));
    }
    static void basic(ServerPlayerEntity p,Echo e,LivingEntity m,boolean auto) {
        var a=e.type;
        var w=p.getServerWorld();
        Vec3d point=m.getBoundingBox().getCenter();
        if(!auto) {
            w.spawnParticles(dust(e.color()),point.x,point.y,point.z,9,.22,.28,.22,.02);
            e.effects.strike(p);
        }
        switch(a) {
            case LEAF -> {
                buff(m,StatusEffects.GLOWING,60,0);
                support(e,p,StatusEffects.SPEED,30,0);
            }
            case CHAIN -> buff(m,StatusEffects.SLOWNESS,35,1);
            case IRON -> push(p,m,.14,.27);
            case GOLD -> buff(m,StatusEffects.WEAKNESS,45,0);
            case GEM -> {
                var bounce=w.getEntitiesByClass(MobEntity.class,m.getBoundingBox().expand(4),
                        t->t!=m && t.squaredDistanceTo(m)<=16 && enemy(p,t,e.effects.trims.reach(a.range)) && m.canSee(t))
                    .stream().min(Comparator.comparingDouble(t->m.squaredDistanceTo(t)));
                if(bounce.isPresent()) {
                    var other=bounce.get();
                    beam(w,point,other.getBoundingBox().getCenter(),e.color());
                    deal(p,other,e,e.effects.airDamage(p,2));
                } else buff(m,StatusEffects.SLOWNESS,25,0);
            }
            case ASH -> burn(m,2);
            case MACHINE,GARDEN,ENGINE -> LinkedPowers.basic(p,a,m);
            default -> SpecialPowers.basic(p,a,m);
        }
        e.effects.frost(p,m);
        conduct(p,e,m);
        Echo.sound(p,switch(a) {
            case LEAF -> SoundEvents.ENTITY_ARROW_SHOOT;
            case CHAIN -> SoundEvents.BLOCK_CHAIN_HIT;
            case IRON -> SoundEvents.ENTITY_IRON_GOLEM_ATTACK;
            case GOLD -> SoundEvents.BLOCK_BELL_USE;
            case GEM -> SoundEvents.BLOCK_AMETHYST_BLOCK_HIT;
            case ASH -> SoundEvents.ITEM_FIRECHARGE_USE;
            case MACHINE,GARDEN,ENGINE -> LinkedPowers.sound(a);
            default -> SpecialPowers.sound(a);
        },1.45f);
        e.restore((auto?3:5)+(a==Aspect.GOLD?2:0));
    }
    static int cast(ServerPlayerEntity p,Echo e,int slot,boolean auto) {
        Aspect a=e.type;
        if(a==null || !e.set.allows(slot)) return -1;
        if(a.linked()) return e.links.cast(p,e,slot,auto);
        if(a.special() && !auto) return e.powers.cast(p,e,slot);
        ServerWorld w=p.getServerWorld();
        int rank=Aspect.tier(e.xp);
        Trims trims=e.effects.trims;
        double r=trims.reach(slot==0?a.range:switch(a) {
            case GEM -> slot==1?16:12;
            case IRON -> slot==1?4:6;
            case LEAF -> 16;
            default -> 7;
        });
        List<LivingEntity> foes=w.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(r),m->enemy(p,m,r));
        foes.sort(Comparator.comparingDouble(m->p.squaredDistanceTo(m)));
        if(slot==0) {
            if(auto) foes.removeIf(t->t.timeUntilRegen>10);
            if(foes.isEmpty()) return -1;
            LivingEntity m=auto?foes.get(0):foes.stream()
                .filter(t->facing(p,t)>.82 || p.squaredDistanceTo(t)<4)
                .max(Comparator.comparingDouble(t->facing(p,t))).orElse(null);
            if(m==null) return -1;
            float damage=(a.power+rank)*(auto?.55f:1f);
            if(auto) {
                if(!hit(p,m,e,damage)) return -1;
                basic(p,e,m,true);
                return m.getId();
            }
            if(skillHit(p,m,e,damage)) {
                switch(a) {
                    case LEAF -> {
                        buff(m,StatusEffects.GLOWING,120,0);
                        if(rank==2) support(e,p,StatusEffects.SPEED,45,0);
                    }
                    case CHAIN -> {
                        push(p,m,-.95,.2);
                        if(rank==2) buff(m,StatusEffects.SLOWNESS,30,3);
                    }
                    case GOLD -> {
                        buff(m,StatusEffects.WEAKNESS,80,0);
                        if(rank==2) p.heal(trims.healing(1));
                    }
                    case IRON -> {
                        e.combo=m; e.comboTicks=12;
                        if(rank==2) support(e,p,StatusEffects.RESISTANCE,24,0);
                    }
                    case ASH -> {
                        burn(m,3);
                        if(rank==2) support(e,p,StatusEffects.FIRE_RESISTANCE,60,0);
                    }
                    case GEM -> {if(rank==2) buff(m,StatusEffects.SLOWNESS,50,1);}
                }
                e.effects.frost(p,m);
                pierce(p,e,m,damage);
                if(e.effects.gear.blast()>0) wave(p,e,m);
                conduct(p,e,m);
            }
            Echo.sound(p,a.range>6?SoundEvents.BLOCK_AMETHYST_BLOCK_HIT:SoundEvents.ENTITY_IRON_GOLEM_ATTACK,1f);
            return m.getId();
        }
        if(slot==1 && a==Aspect.ASH) foes.removeIf(m->!inFan(p,m));
        int limit=a==Aspect.GEM && slot==1?3:8;
        if(foes.size()>limit) foes=foes.subList(0,limit);
        e.marks=foes.stream().mapToInt(Entity::getId).toArray();
        int duration=100+rank*20;
        if(a==Aspect.GOLD || a==Aspect.LEAF && slot==3) {
            double radius=trims.reach(8);
            for(var ally:w.getPlayers(t->t.isAlive() && !t.isSpectator() && p.squaredDistanceTo(t)<=radius*radius &&
                    (p==t || p.getScoreboardTeam()==null || p.isTeammate(t)))) {
                if(a==Aspect.LEAF) {
                    support(e,ally,StatusEffects.REGENERATION,duration+60,0);
                    support(e,ally,StatusEffects.SPEED,duration+60,1);
                } else if(slot==1) {
                    support(e,ally,StatusEffects.HASTE,duration+60,1);
                    support(e,ally,StatusEffects.SPEED,duration+60,0);
                } else if(slot==2) support(e,ally,StatusEffects.ABSORPTION,duration+60,1);
                else {ally.heal(trims.healing(7+rank)); support(e,ally,StatusEffects.RESISTANCE,duration,0);}
            }
        } else if(a==Aspect.LEAF) {
            if(slot==1) {
                Vec3d v=p.getRotationVec(1).multiply(trims.reach(1.15));
                p.addVelocity(v.x,.35,v.z);
                p.velocityModified=true;
                support(e,p,StatusEffects.SLOW_FALLING,45,0);
            } else {
                support(e,p,StatusEffects.NIGHT_VISION,360+rank*60,0);
                for(var m:foes) buff(m,StatusEffects.GLOWING,160,0);
            }
        } else if(slot==2 && a!=Aspect.CHAIN) {
            if(a==Aspect.GEM) {
                for(var arrow:w.getEntitiesByClass(PersistentProjectileEntity.class,p.getBoundingBox().expand(trims.reach(6)),
                        t->t.getOwner() instanceof Monster && t.getVelocity().lengthSquared()>.01)) arrow.discard();
                support(e,p,StatusEffects.RESISTANCE,60+rank*15,1);
            } else {
                support(e,p,StatusEffects.RESISTANCE,duration,a==Aspect.IRON?1:0);
                if(a==Aspect.IRON) support(e,p,StatusEffects.ABSORPTION,duration,0);
                else support(e,p,StatusEffects.FIRE_RESISTANCE,duration+120,0);
            }
        } else {
            if(a==Aspect.CHAIN && slot==2) support(e,p,StatusEffects.RESISTANCE,60+rank*10,0);
            else if(foes.isEmpty()) return -1;
            boolean ult=slot==3;
            float shock=e.effects.gear.shockMultiplier();
            for(var m:foes) {
                switch(a) {
                    case CHAIN -> {
                        if(ult || slot==1) buff(m,StatusEffects.SLOWNESS,ult?100:55,5);
                        if(ult || slot==2) buff(m,StatusEffects.WEAKNESS,100,1);
                        if(slot==2) push(p,m,.8*shock,.16);
                        if(ult) hit(p,m,e,(6+rank)*shock);
                        beam(w,p.getPos().add(0,1,0),m.getBoundingBox().getCenter(),e.color());
                    }
                    case IRON -> {
                        if(hit(p,m,e,((ult?11:5)+rank)*shock)) push(p,m,(ult?.7:.4)*shock,ult?.63:.36);
                    }
                    case ASH -> {
                        if(skillHit(p,m,e,((ult?9:5)+rank)*shock)) burn(m,ult?5:3);
                    }
                    case GEM -> {
                        hit(p,m,e,(ult?10:5)+rank);
                        if(ult) beam(w,m.getPos().add(0,5,0),m.getPos(),e.color());
                    }
                    default -> throw new IllegalStateException();
                }
            }
        }
        if(a==Aspect.IRON && slot!=2) return 0;
        ring(p,e,trims.reach(slot==3?3:1.65));
        Echo.sound(p,switch(a) {
            case LEAF -> slot==3?SoundEvents.BLOCK_AZALEA_LEAVES_PLACE:SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP;
            case CHAIN -> SoundEvents.BLOCK_CHAIN_PLACE;
            case GOLD -> SoundEvents.BLOCK_BELL_USE;
            case GEM -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case ASH -> SoundEvents.ENTITY_BLAZE_SHOOT;
            case IRON -> SoundEvents.BLOCK_ANVIL_LAND;
            default -> throw new IllegalStateException();
        },slot==3?.72f:1.2f);
        if(slot==3) Echo.sound(p,SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE,.7f);
        return 0;
    }
}
