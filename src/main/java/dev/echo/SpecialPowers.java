package dev.echo;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.math.*;
import static dev.echo.Combat.*;

/** One instance per player. A timed field belongs to the summon and its dimension. */
final class SpecialPowers {
    ServerWorld world;
    final int[] time=new int[4];
    private Vec3d anchor;
    String failure;

    void reset() {
        Arrays.fill(time,0);
        anchor=null;
        world=null;
    }
    void write(PacketByteBuf buf) {
        for(int duration:time) buf.writeShort(duration);
        buf.writeBoolean(anchor!=null);
        if(anchor!=null) buf.writeDouble(anchor.x).writeDouble(anchor.y).writeDouble(anchor.z);
    }
    static SoundEvent sound(Aspect a) {
        return switch(a) {
            case SKY -> SoundEvents.ENTITY_PHANTOM_FLAP;
            case TIDE -> SoundEvents.ITEM_TRIDENT_RIPTIDE_1;
            case MASK -> SoundEvents.ENTITY_EVOKER_CAST_SPELL;
            case RIFT -> SoundEvents.ENTITY_ENDER_DRAGON_SHOOT;
            case BONE -> SoundEvents.ENTITY_SKELETON_SHOOT;
            case BLIGHT -> SoundEvents.ENTITY_WITHER_SHOOT;
            case FATE -> SoundEvents.BLOCK_BEACON_POWER_SELECT;
            case WALL -> SoundEvents.ITEM_SHIELD_BLOCK;
            default -> throw new IllegalArgumentException();
        };
    }
    static void basic(ServerPlayerEntity p,Aspect a,LivingEntity m) {
        switch(a) {
            case SKY -> push(p,m,.36,.14);
            case TIDE -> {
                buff(m,StatusEffects.SLOWNESS,40,0);
                p.setAir(Math.min(p.getMaxAir(),p.getAir()+60));
            }
            case MASK -> buff(m,StatusEffects.WEAKNESS,50,0);
            case RIFT -> buff(m,StatusEffects.SLOWNESS,25,1);
            case BONE -> buff(m,StatusEffects.GLOWING,60,0);
            case BLIGHT -> buff(m,StatusEffects.WITHER,50,0);
            case FATE -> p.heal(1);
            case WALL -> {
                push(p,m,.28,.1);
                buff(m,StatusEffects.WEAKNESS,40,0);
            }
            default -> throw new IllegalArgumentException();
        }
    }
    static boolean friendly(ServerPlayerEntity p,ServerPlayerEntity ally) {
        return !ally.isSpectator() && ally.isAlive() &&
            (p==ally || p.getScoreboardTeam()==null || p.isTeammate(ally));
    }
    private List<ServerPlayerEntity> group(ServerPlayerEntity p,int radius) {
        return world.getPlayers(t->friendly(p,t) && p.squaredDistanceTo(t)<=radius*radius);
    }
    private static List<MobEntity> nearby(ServerPlayerEntity p,int radius,Predicate<MobEntity> filter) {
        return p.getServerWorld().getEntitiesByClass(MobEntity.class,p.getBoundingBox().expand(radius),
            m->filter.test(m) && enemy(p,m,radius)).stream()
            .sorted(Comparator.comparingDouble(m->p.squaredDistanceTo(m))).limit(8).toList();
    }
    private static MobEntity aim(ServerPlayerEntity p,int radius) {
        return p.getServerWorld().getEntitiesByClass(MobEntity.class,p.getBoundingBox().expand(radius),
            m->(facing(p,m)>(radius>30?.98:.82) || p.squaredDistanceTo(m)<4) && enemy(p,m,radius))
            .stream().max(Comparator.comparingDouble(m->facing(p,m))).orElse(null);
    }
    private static void mark(Echo e,List<MobEntity> foes) {
        e.marks=foes.stream().mapToInt(Entity::getId).toArray();
    }
    private int fail(String reason) {failure=reason;return -1;}

    int cast(ServerPlayerEntity p,Echo e,int slot) {
        int rank=Aspect.tier(e.xp);
        Aspect a=e.type;
        int result=switch(a) {
            case SKY -> sky(p,slot,rank);
            case TIDE -> tide(p,e,slot,rank);
            case MASK -> mask(p,e,slot,rank);
            case RIFT -> rift(p,e,slot,rank);
            case BONE -> bone(p,e,slot,rank);
            case BLIGHT -> blight(p,e,slot,rank);
            case FATE -> fate(p,slot,rank);
            case WALL -> wall(p,e,slot,rank);
            default -> throw new IllegalArgumentException();
        };
        if(result<0 || e.type==null) return result;
        if(result==0 && a!=Aspect.MASK) ring(p,e,slot==3?2.6:1.35);
        Echo.sound(p,a==Aspect.RIFT && slot==1?SoundEvents.ITEM_CHORUS_FRUIT_TELEPORT:sound(a),slot==3?.74f:1.1f);
        if(slot==3) Echo.sound(p,SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE,.72f);
        return result;
    }

    void tick(ServerPlayerEntity p,Echo e) {
        int rank=Aspect.tier(e.xp);
        switch(e.type) {
            case SKY -> fly(p,e,rank);
            case TIDE -> {
                if(time[3]>0 && time[3]%40==0) {
                    for(var ally:group(p,6)) {
                        ally.heal(1+rank*.25f);
                        ally.setAir(ally.getMaxAir());
                    }
                    for(var m:nearby(p,6,t->true)) {
                        push(p,m,.56,.14);
                        buff(m,StatusEffects.SLOWNESS,32,1);
                    }
                }
            }
            case MASK -> illusions(p);
            case RIFT -> star(p,e,rank);
            case BONE -> {
                if(time[2]>0 && time[2]%20==0 && e.basicDelay==0) {
                    int target=Combat.cast(p,e,0,true);
                    if(target>0) {
                        e.nextAuto=20;
                        e.sync(p,Echo.BASIC,target);
                    }
                }
            }
            case BLIGHT -> {
                if(time[3]>0 && time[3]%40==0) drain(p,e,nearby(p,6,t->true),2+rank,2);
            }
            case FATE -> {
                if(time[2]>0 && p.getHealth()<=p.getMaxHealth()*.4f) {
                    time[2]=0;
                    p.heal(5+rank);
                    buff(p,StatusEffects.ABSORPTION,80,0);
                    buff(p,StatusEffects.REGENERATION,80,1);
                    Echo.sound(p,SoundEvents.BLOCK_BEACON_ACTIVATE,1.6f);
                    Echo.say(p,"预兆触发 · 已紧急治疗");
                    e.sync(p,Echo.BASIC,p.getId());
                }
            }
            case WALL -> {
                if(time[3]>0 && time[3]%10==0)
                    for(var ally:group(p,6)) buff(ally,StatusEffects.RESISTANCE,15,0);
            }
        }
        for(int i=0;i<time.length;i++) if(time[i]>0) time[i]--;
        if(time[2]==0 && time[3]==0) anchor=null;
    }

    private int sky(ServerPlayerEntity p,int slot,int rank) {
        if(slot==2) {
            for(var ally:group(p,8)) {
                buff(ally,StatusEffects.SLOW_FALLING,180+40*rank,0);
                buff(ally,StatusEffects.SPEED,180+40*rank,1);
            }
            return 0;
        }
        if(p.hasVehicle() || p.isTouchingWater() || p.isInLava() || p.getAbilities().flying)
            return fail("请先离开坐骑、水面或飞行模式");
        if(time[1]>0) return fail("俯冲中 · 落地后可再次起飞");
        if(slot==1) {
            if(!EnchantmentEffects.airborne(p)) return fail("破云需要在空中施放");
            if(p.isFallFlying()) p.stopFallFlying();
            time[1]=60;
            p.setVelocity(Vec3d.fromPolar(0,p.getYaw()).multiply(.45).add(0,-1.5,0));
        } else {
            if(slot==3) time[3]=240+40*rank;
            if(p.isFallFlying()) p.setVelocity(p.getRotationVec(1).multiply(1.65+.18*rank));
            else {
                p.setVelocity(Vec3d.fromPolar(0,p.getYaw()).multiply(.55).add(0,.86+.11*rank,0));
                Echo.say(p,"起飞 · 在空中按跳跃键展开鞘翅");
            }
        }
        p.velocityModified=true;
        p.fallDistance=0;
        return 0;
    }
    private void fly(ServerPlayerEntity p,Echo e,int rank) {
        if(time[1]>0) {
            if(p.isOnGround()) {
                time[1]=0;
                for(var m:nearby(p,5,t->true))
                    if(deal(p,m,e,7+rank)) push(p,m,.7,.5);
                ring(p,e,4);
                Echo.sound(p,SoundEvents.ENTITY_GENERIC_EXPLODE,1.5f);
                e.sync(p,-1,0);
            } else if(!EnchantmentEffects.airborne(p) || p.isFallFlying()) time[1]=0;
            else p.fallDistance=0;
        } else if(time[3]>0 && time[3]%4==0 && p.isFallFlying()) {
            Vec3d direction=p.getRotationVec(1).multiply(1.55+.15*rank);
            p.setVelocity(p.getVelocity().lerp(direction,.32));
            p.velocityModified=true;
        }
    }
    private int tide(ServerPlayerEntity p,Echo e,int slot,int rank) {
        switch(slot) {
            case 0 -> {
                var m=aim(p,e.type.range);
                if(m==null) return fail("请瞄准 15 格内的可见敌怪");
                if(hit(p,m,e,5+rank)) {
                    push(p,m,rank==2?1.25:.9,.25);
                    buff(m,StatusEffects.SLOWNESS,50+rank*10,1);
                }
                return m.getId();
            }
            case 1 -> {
                if(!p.isTouchingWater() || p.hasVehicle()) return fail("潜流需要入水并离开坐骑");
                p.setVelocity(p.getRotationVec(1).multiply(1.25+.25*rank));
                p.velocityModified=true;
                world.spawnParticles(ParticleTypes.BUBBLE,p.getX(),p.getY()+.5,p.getZ(),24,.4,.5,.4,.1);
            }
            case 2 -> {
                for(var ally:group(p,8)) {
                    ally.setAir(ally.getMaxAir());
                    buff(ally,StatusEffects.WATER_BREATHING,500+100*rank,0);
                    buff(ally,StatusEffects.NIGHT_VISION,500+100*rank,0);
                }
            }
            case 3 -> time[3]=200+40*rank;
        }
        return 0;
    }

    private static boolean canFrighten(MobEntity m) {
        var type=m.getType();
        return type!=EntityType.ENDER_DRAGON && type!=EntityType.WITHER &&
            type!=EntityType.WARDEN && type!=EntityType.ELDER_GUARDIAN && !m.isAiDisabled();
    }
    private static void walk(MobEntity mob,Vec3d point) {
        mob.getNavigation().startMovingTo(point.x,point.y,point.z,1.15);
    }
    private int mask(ServerPlayerEntity p,Echo e,int slot,int rank) {
        if(slot==2) {
            anchor=p.getPos();
            time[2]=120+20*rank;
            return 0;
        }
        boolean ultimate=slot==3;
        var mobs=nearby(p,ultimate?10:8,m->canFrighten(m) &&
            (ultimate || (slot==0?inFan(p,m):m.getTarget()==p)));
        if(slot==0 && mobs.isEmpty()) return fail("前方 8 格内没有可恐吓的敌怪");
        if(slot!=0) {
            int duration=ultimate?180+rank*30:70+rank*10;
            buff(p,StatusEffects.INVISIBILITY,duration,0);
            buff(p,StatusEffects.SPEED,duration,1);
            time[slot]=duration;
        }
        for(var m:mobs) {
            if(m.getTarget()==p) m.setTarget(null);
            if(slot==1) {
                m.getNavigation().stop();
                continue;
            }
            buff(m,StatusEffects.WEAKNESS,(ultimate?160:60)+rank*20,1);
            buff(m,StatusEffects.SLOWNESS,ultimate?80:35,0);
            push(p,m,ultimate?1.35:.82+.12*rank,.25);
            walk(m,m.getPos().add(m.getPos().subtract(p.getPos()).normalize().multiply(5)));
        }
        if(slot!=1) mark(e,mobs);
        world.spawnParticles(ParticleTypes.SMOKE,p.getX(),p.getY()+1,p.getZ(),24,.6,.75,.6,.04);
        return 0;
    }
    // The client draws these two masks at exactly the points used by navigation.
    // No fake players, persistent entities or changes to mob goals are necessary.
    static Vec3d decoy(Vec3d origin,int side) {return origin.add(2.25*side,0,0);}
    private void illusions(ServerPlayerEntity p) {
        boolean lure=time[2]>0 && anchor!=null;
        if((!lure && time[1]==0 && time[3]==0) || p.age%10!=0) return;
        if(lure && p.squaredDistanceTo(anchor)>16*16) {
            time[2]=0;
            anchor=null;
            lure=false;
        }
        var mobs=nearby(p,16,m->canFrighten(m) && (m.getTarget()==p ||
            time[2]>0 && m.getTarget()==null && m.squaredDistanceTo(anchor)<=64));
        for(var m:mobs) {
            boolean close=lure && m.squaredDistanceTo(anchor)<=64;
            if(!close && time[1]==0 && time[3]==0) continue;
            if(m.getTarget()==p) m.setTarget(null);
            if(close) walk(m,decoy(anchor,m.getX()<anchor.x?-1:1));
            else m.getNavigation().stop();
        }
    }

    private int rift(ServerPlayerEntity p,Echo e,int slot,int rank) {
        if(slot==1) return blink(p);
        if(slot==0) {
            var foes=nearby(p,12,t->facing(p,t)>.74 || p.squaredDistanceTo(t)<4);
            if(foes.isEmpty()) return fail("前方 12 格内没有可见敌怪");
            mark(e,foes);
            for(var m:foes) {
                Vec3d center=m.getBoundingBox().getCenter();
                world.spawnParticles(ParticleTypes.DRAGON_BREATH,center.x,center.y,center.z,15,.4,.5,.4,.035);
                if(deal(p,m,e,5+rank)) buff(m,StatusEffects.SLOWNESS,40+15*rank,rank==2?1:0);
            }
            return 0;
        }
        var focus=aim(p,16);
        if(focus==null) return fail("请瞄准 16 格内的可见敌怪");
        Vec3d center=focus.getBoundingBox().getCenter();
        if(slot==2) {
            var foes=nearby(p,22,m->m.squaredDistanceTo(center)<=36 && (m==focus || focus.canSee(m)));
            mark(e,foes);
            for(var m:foes) {
                pull(m,center,1.1);
                buff(m,StatusEffects.SLOWNESS,55+rank*15,2);
                deal(p,m,e,4+rank);
            }
        } else {
            anchor=center;
            time[3]=100;
        }
        return focus.getId();
    }
    private static void pull(MobEntity m,Vec3d center,double speed) {
        Vec3d diff=center.subtract(m.getBoundingBox().getCenter());
        if(diff.lengthSquared()>.16) {
            m.setVelocity(diff.normalize().multiply(Math.min(speed,diff.length()*.42)));
            m.velocityModified=true;
        }
    }
    private void star(ServerPlayerEntity p,Echo e,int rank) {
        if(time[3]<=0 || anchor==null) return;
        if(p.squaredDistanceTo(anchor)>24*24) {
            time[3]=0;
            anchor=null;
            return;
        }
        boolean burst=time[3]==1;
        if(!burst && time[3]%5!=0) return;
        for(var m:nearby(p,30,t->t.squaredDistanceTo(anchor)<=36)) {
            if(burst) {
                if(deal(p,m,e,11+rank*2)) push(anchor,m,.65,.38);
            } else {
                pull(m,anchor,.42);
                buff(m,StatusEffects.SLOWNESS,12,2);
            }
        }
        if(burst) {
            world.spawnParticles(ParticleTypes.DRAGON_BREATH,anchor.x,anchor.y,anchor.z,90,1.6,.8,1.6,.12);
            world.playSound(null,anchor.x,anchor.y,anchor.z,SoundEvents.ENTITY_GENERIC_EXPLODE,
                SoundCategory.PLAYERS,.8f,.6f);
        }
    }

    private int blink(ServerPlayerEntity p) {
        if(p.hasVehicle() || p.hasPassengers() || p.isSleeping()) return fail("请先离开坐骑或床铺");
        // Sweep the entire standing volume. Stop at the first obstruction and
        // remember the last clear landing, even when crossing a gap.
        Vec3d step=Vec3d.fromPolar(0,p.getYaw()).multiply(.25);
        Vec3d start=p.getPos(),end=null;
        for(int i=1;i<=32;i++) {
            Vec3d pos=start.add(step.multiply(i));
            Box box=p.getDimensions(EntityPose.STANDING).getBoxAt(pos);
            if(!loaded(box) || !world.isSpaceEmpty(p,box) || world.containsFluid(box)) break;
            BlockPos feet=BlockPos.ofFloored(pos);
            var floor=world.getBlockState(feet.down());
            if(i>=4 && floor.isSideSolidFullSquare(world,feet.down(),Direction.UP) &&
                !floor.isOf(Blocks.MAGMA_BLOCK) && !floor.isIn(BlockTags.CAMPFIRES) &&
                world.getStatesInBox(box).noneMatch(s->s.isIn(BlockTags.FIRE) || s.isOf(Blocks.POWDER_SNOW)
                    || s.isOf(Blocks.SWEET_BERRY_BUSH) || s.isOf(Blocks.WITHER_ROSE)
                    || s.isOf(Blocks.END_PORTAL) || s.isOf(Blocks.NETHER_PORTAL))) end=pos;
        }
        if(end==null) return fail("前方 8 格内没有可抵达的安全落脚点");
        p.requestTeleport(end.x,end.y,end.z);
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified=true;
        p.fallDistance=0;
        beam(world,start.add(0,1,0),end.add(0,1,0),Aspect.RIFT.light);
        world.spawnParticles(ParticleTypes.PORTAL,start.x,start.y+1,start.z,36,.3,.7,.3,.25);
        return 0;
    }
    private boolean loaded(Box box) {
        var border=world.getWorldBorder();
        if(!border.contains(box.minX,box.minZ) || !border.contains(box.maxX,box.maxZ)) return false;
        for(int x=ChunkSectionPos.getSectionCoord(box.minX);x<=ChunkSectionPos.getSectionCoord(box.maxX);x++)
            for(int z=ChunkSectionPos.getSectionCoord(box.minZ);z<=ChunkSectionPos.getSectionCoord(box.maxZ);z++)
                if(!world.getChunkManager().isChunkLoaded(x,z)) return false;
        return true;
    }

    private int bone(ServerPlayerEntity p,Echo e,int slot,int rank) {
        if(slot==2) {
            time[2]=160+40*rank;
            return 0;
        }
        if(slot==3) {
            var foes=nearby(p,24,m->true);
            if(foes.isEmpty()) return fail("24 格内没有可见敌怪");
            mark(e,foes);
            for(var m:foes) {
                if(deal(p,m,e,9+rank)) {
                    buff(m,StatusEffects.SLOWNESS,80,1);
                    buff(m,StatusEffects.GLOWING,100,0);
                }
            }
            return 0;
        }
        int range=slot==1?48:e.type.range;
        var m=aim(p,range);
        if(m==null) return fail("请瞄准 "+range+" 格内的可见敌怪");
        float damage=slot==1?7+rank+Math.min(8,p.distanceTo(m)/5):5+rank;
        if(hit(p,m,e,damage)) {
            buff(m,StatusEffects.GLOWING,140,0);
            if(rank==2 || slot==1) buff(m,StatusEffects.SLOWNESS,40,1);
        }
        return m.getId();
    }
    private int blight(ServerPlayerEntity p,Echo e,int slot,int rank) {
        switch(slot) {
            case 0 -> {
                var m=aim(p,e.type.range);
                if(m==null) return fail("请瞄准 10 格内的可见敌怪");
                if(hit(p,m,e,5+rank)) {
                    buff(m,StatusEffects.WITHER,90+20*rank,0);
                    if(rank==2) p.heal(1);
                }
                return m.getId();
            }
            case 1 -> {
                var foes=nearby(p,6,t->true);
                if(foes.isEmpty()) return fail("6 格内没有可汲取的敌怪");
                mark(e,foes);
                drain(p,e,foes,4+rank,4+rank);
            }
            case 2 -> {
                p.removeStatusEffect(StatusEffects.POISON);
                p.removeStatusEffect(StatusEffects.WITHER);
                buff(p,StatusEffects.RESISTANCE,120+20*rank,0);
                buff(p,StatusEffects.ABSORPTION,120+20*rank,0);
            }
            case 3 -> time[3]=160+40*rank;
        }
        return 0;
    }
    private static void drain(ServerPlayerEntity p,Echo e,List<MobEntity> foes,int damage,int cap) {
        float healing=0;
        for(var m:foes) {
            float before=m.getHealth();
            if(deal(p,m,e,damage)) {
                healing+=Math.max(0,before-m.getHealth())*.35f;
                buff(m,StatusEffects.WITHER,65,0);
                var pos=m.getBoundingBox().getCenter();
                p.getServerWorld().spawnParticles(Combat.dust(Aspect.BLIGHT.light),pos.x,pos.y,pos.z,7,.25,.4,.25,.04);
            }
        }
        if(healing>0 && p.isAlive()) p.heal(Math.min(cap,healing));
    }
    private int fate(ServerPlayerEntity p,int slot,int rank) {
        switch(slot) {
            case 0 -> {
                var ally=group(p,8).stream().filter(t->t.getHealth()<t.getMaxHealth())
                    .min(Comparator.comparingDouble(t->t.getHealth()/t.getMaxHealth())).orElse(null);
                if(ally==null) return fail("8 格内没有需要治疗的友方");
                ally.heal(4+rank);
                if(rank==2) buff(ally,StatusEffects.REGENERATION,60,0);
                if(ally!=p) beam(world,p.getEyePos(),ally.getBoundingBox().getCenter(),Aspect.FATE.light);
                return ally.getId();
            }
            case 1 -> {
                boolean changed=false;
                for(var ally:group(p,8)) {
                    if(ally.isOnFire()) {ally.extinguishWithSound();changed=true;}
                    for(var effect:List.of(StatusEffects.POISON,StatusEffects.WITHER,StatusEffects.WEAKNESS,
                        StatusEffects.SLOWNESS,StatusEffects.BLINDNESS,StatusEffects.NAUSEA,
                        StatusEffects.MINING_FATIGUE,StatusEffects.HUNGER)) changed|=ally.removeStatusEffect(effect);
                }
                if(!changed) return fail("8 格内没有需要净化的友方");
            }
            case 2 -> time[2]=240+40*rank;
            case 3 -> {
                for(var ally:group(p,8)) {
                    ally.heal(6+rank);
                    buff(ally,StatusEffects.REGENERATION,100,0);
                }
                if(p.getScoreboardTeam()!=null) {
                    time[3]=240+40*rank;
                    Echo.say(p,"代偿生效 · 8 格内队友遇险时将消耗手中 1 个图腾");
                } else Echo.say(p,"群体治疗完成 · 加入同一队伍后可代偿");
            }
        }
        return 0;
    }
    private int wall(ServerPlayerEntity p,Echo e,int slot,int rank) {
        if(p.getItemCooldownManager().isCoolingDown(Aspect.WALL.item))
            return fail("盾牌暂时失效");
        switch(slot) {
            case 0 -> {
                var m=aim(p,e.type.range);
                if(m==null) return fail("请瞄准 6 格内的可见敌怪");
                if(hit(p,m,e,5+rank)) {
                    push(p,m,1.2,.28);
                    buff(m,StatusEffects.SLOWNESS,40+rank*10,rank==2?3:1);
                }
                return m.getId();
            }
            case 1 -> time[1]=60+10*rank;
            case 2 -> {
                for(var ally:group(p,8)) buff(ally,StatusEffects.ABSORPTION,180+40*rank,1);
            }
            case 3 -> time[3]=200+40*rank;
        }
        return 0;
    }
}
