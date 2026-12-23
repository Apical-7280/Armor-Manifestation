package dev.echo;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.Monster;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public final class Echo implements ModInitializer {
    static final Identifier INPUT=new Identifier("armor_echo","input_v2"), STATE=new Identifier("armor_echo","state_v2");
    static final Map<UUID,Echo> sessions=new HashMap<>();
    ArmorSet set=ArmorSet.EMPTY;
    Aspect type;
    boolean auto;
    int xp, sp=100, nextAuto, lastInput=-1, comboTicks, summonDelay;
    int observedAttack, basicDelay, killDelay, focusTicks;
    Vec3d focusPos;
    final int[] cd=new int[4];
    final EnchantmentEffects effects=new EnchantmentEffects();
    LivingEntity combo;
    static final int[] NO_MARKS=new int[0];
    int[] marks=NO_MARKS;
    static final int CANCEL=-3, BASIC=-2, SLAM=10, FALL=22;
    int windup, recovery;
    boolean falling;
    net.minecraft.server.world.ServerWorld castWorld;

    @Override public void onInitialize() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(EnchantmentEffects::allowDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register((victim,source)->{
            if(victim instanceof ServerPlayerEntity player) {
                Echo dead=sessions.get(player.getUuid());
                if(dead!=null) {
                    if(dead.type!=null) dead.dismiss(player);
                    dead.changeSet(player,ArmorSet.EMPTY);
                }
                return;
            }
            if(!(victim instanceof Monster) || !(source.getAttacker() instanceof ServerPlayerEntity p)
                    || p.isTeammate(victim)) return;
            Echo e=sessions.get(p.getUuid());
            if(e!=null && e.type!=null && e.killDelay==0) {
                e.updateEquipment(p);
                if(e.type==null) return;
                e.restore(12+e.effects.trims.killBonus());
                e.killDelay=20;
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(INPUT,(server,p,handler,b,reply)->{
            if(b.readableBytes()!=1) return;
            int key=b.readUnsignedByte();
            if(key>5) return;
            server.execute(()->{
                if(p.isDisconnected() || server.getPlayerManager().getPlayer(p.getUuid())!=p) return;
                Echo e=session(p);
                if(e.lastInput==server.getTicks()) return;
                e.lastInput=server.getTicks();
                e.input(p,key);
            });
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{
            for(ServerPlayerEntity p:server.getPlayerManager().getPlayerList()) session(p).tick(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,s)->{
            Echo e=sessions.remove(handler.player.getUuid());
            if(e!=null) {
                e.effects.reset(handler.player);
                e.changeSet(handler.player,ArmorSet.EMPTY);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s->sessions.clear());
    }

    static Echo session(ServerPlayerEntity p) {return sessions.computeIfAbsent(p.getUuid(),id->new Echo());}
    static void say(ServerPlayerEntity p,String text) {p.sendMessage(Text.literal(text),true);}
    static void sound(ServerPlayerEntity p,SoundEvent s,float pitch) {
        p.getServerWorld().playSound(null,p.getX(),p.getY(),p.getZ(),s,SoundCategory.PLAYERS,.65f,pitch);
    }
    int color() {return effects.trims.color(type.light);}

    private void changeSet(ServerPlayerEntity p,ArmorSet next) {
        if(set.aspect()!=next.aspect()) {
            if(set.aspect()!=null) set.passive().apply(p,false);
            if(next.aspect()!=null) next.passive().apply(p,true);
        }
        set=next;
    }

    // Also run on input and incoming damage: equipment can change in between
    // end-of-tick snapshots, including when an armor piece breaks.
    void updateEquipment(ServerPlayerEntity p) {
        ArmorSet next=ArmorSet.worn(p);
        boolean changed=!next.equals(set);
        if(changed) changeSet(p,next);
        if(type==null) return;
        if(set.aspect()!=type || !set.allows(0)) {dismiss(p);return;}
        boolean updated=effects.refresh(p,set);
        if(windup>0 && !set.allows(falling?3:1)) {
            windup=0;
            castWorld=null;
            say(p,"共鸣不足 · 蓄力已中断");
            sync(p,CANCEL,0);
        } else if(changed || updated) sync(p,-1,0);
    }
    void dismiss(ServerPlayerEntity p) {
        effects.reset(p);
        type=null;
        auto=false;
        combo=null;
        focusPos=null;
        focusTicks=0;
        windup=recovery=0;
        castWorld=null;
        sync(p,-1,0);
    }
    void input(ServerPlayerEntity p,int key) {
        updateEquipment(p);
        if(!p.isAlive() || p.isSpectator()) return;
        if(key==0) {
            if(type!=null) {
                dismiss(p);
                sound(p,SoundEvents.BLOCK_BEACON_DEACTIVATE,1.4f);
                return;
            }
            if(summonDelay>0) return;
            if(!set.allows(0)) {
                say(p,set.aspect()==null?"请穿戴至少两件同材质盔甲":
                    set.aspect().name+" · "+set.passive().label+"，再穿一件同材质盔甲即可召唤");
                return;
            }
            type=set.aspect();
            summonDelay=12;
            effects.refresh(p,set);
            observedAttack=p.getLastAttackTime();
            xp=Mastery.get(p).train(p,type,0);
            sound(p,SoundEvents.BLOCK_BEACON_ACTIVATE,1.7f);
            Combat.ring(p,this,1.1);
            sync(p,4,0);
            return;
        }
        if(type==null) {say(p,"请先召唤替身");return;}
        if(key==1) {
            auto=!auto;
            say(p,auto?"自主战斗开启 · "+type.basic:"手动战斗 · 近战命中触发普攻");
            sync(p,-1,0);
            return;
        }
        int slot=key-2;
        if(!set.allows(slot)) {
            say(p,type.skills[slot]+" · 需要 "+ArmorSet.required(slot)+" 件同材质盔甲");
            return;
        }
        if(windup>0 || recovery>0) {say(p,"钢铁意志 · 招式进行中");return;}
        if(slot==1 && effects.dive(p,this)) return;
        if(cd[slot]>0) {say(p,"冷却中 · "+((cd[slot]+19)/20)+" 秒"); return;}
        int cost=effects.gear.cost(slot);
        if(sp<cost) {say(p,"精神力不足");return;}
        boolean heavy=type==Aspect.IRON && (slot==1 || slot==3);
        // Deduct first so a kill during the cast can restore SP even at full charge.
        sp-=cost;
        int target=heavy?0:Combat.cast(p,this,slot,false);
        if(target<0) {
            restore(cost);
            String reach=effects.trims.rangeText(slot==0?type.range:7);
            say(p,slot==0?"请瞄准 "+reach+" 格内可见的敌怪":
                type==Aspect.ASH && slot==1?"正前方 "+reach+" 格内没有可见敌怪":
                type==Aspect.CHAIN || type==Aspect.ASH?"周围 "+reach+" 格内没有可见敌怪":"射程内没有合适的敌人");
            return;
        }
        focusTicks=0;
        cd[slot]=effects.trims.cooldown(slot,Aspect.tier(xp));
        if(heavy) {
            falling=slot==3;
            windup=falling?FALL:SLAM;
            castWorld=p.getServerWorld();
            sound(p,falling?SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE:SoundEvents.ITEM_ARMOR_EQUIP_IRON,.65f);
            sync(p,slot,0);
            return;
        }
        if(type==Aspect.IRON) recovery=slot==0?13:9;
        train(p,slot);
        sync(p,slot,target);
    }
    void train(ServerPlayerEntity p,int slot) {
        int old=Aspect.tier(xp);
        xp=Mastery.get(p).train(p,type,slot+1);
        if(Aspect.tier(xp)>old) {
            sound(p,SoundEvents.ENTITY_PLAYER_LEVELUP,1.1f);
            say(p,type.name+" 进化 · "+Aspect.progress(xp));
            Combat.ring(p,this,2);
        }
    }
    void restore(int amount) {sp=Math.min(100,sp+amount);}
    void focus(ServerPlayerEntity p) {
        if(!p.isSneaking() || !p.isOnGround() || p.hurtTime>0 || windup>0) {
            focusTicks=0;
            focusPos=null;
            return;
        }
        if(focusPos==null || focusPos.squaredDistanceTo(p.getPos())>.01) {
            focusPos=p.getPos();
            focusTicks=0;
        }
        if(++focusTicks>=20 && focusTicks%4==0) restore(1);
    }
    void tick(ServerPlayerEntity p) {
        effects.tickTimers();
        for(int i=0;i<4;i++) if(cd[i]>0) cd[i]--;
        if(summonDelay>0) summonDelay--;
        if(nextAuto>0) nextAuto--;
        if(basicDelay>0) basicDelay--;
        if(killDelay>0) killDelay--;
        if(p.age%4==0 && sp<100) sp++;
        updateEquipment(p);
        if(type==null) return;
        if(p.age%20==0) restore(effects.trims.regeneration());
        effects.counter(p,this);
        // Vanilla updates this only after a successful attack. Our own damage calls
        // never invoke PlayerEntity.attack, so they cannot trigger another assist.
        if(observedAttack!=p.getLastAttackTime()) {
            observedAttack=p.getLastAttackTime();
            LivingEntity target=p.getAttacking();
            focusTicks=0;
            if(target!=null && target.getWorld()==p.getWorld() && basicDelay==0 &&
                    windup==0 && recovery==0 && Combat.enemy(p,target,5)) {
                basicDelay=effects.trims.basicDelay(false);
                Combat.basic(p,this,target,false);
                sync(p,BASIC,target.getId());
            }
        } else focus(p);
        if(recovery>0) recovery--;
        if(windup>0) {
            if(p.getServerWorld()!=castWorld) {dismiss(p);return;}
            if(falling && windup==7) sound(p,SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH,.65f);
            if(--windup==0) {
                int slot=falling?3:1;
                if(Combat.cast(p,this,slot,false)>=0) train(p,slot);
                Combat.impact(p,falling);
                recovery=falling?9:6;
                castWorld=null;
                sync(p,falling?6:5,0);
                return;
            }
        }
        if(combo!=null && (comboTicks==9 || comboTicks==6 || comboTicks==3))
            sound(p,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.55f);
        if(combo!=null && --comboTicks<=0) {
            if(combo.getWorld()==p.getWorld() && Combat.enemy(p,combo,effects.trims.reach(6))) {
                Combat.hit(p,combo,this,4+Aspect.tier(xp));
                sound(p,SoundEvents.ENTITY_IRON_GOLEM_ATTACK,.85f);
            }
            combo=null;
        }
        if(auto && windup==0 && recovery==0 && nextAuto==0 && combo==null && cd[0]<18) {
            int id=Combat.cast(p,this,0,true);
            if(id>0) {
                nextAuto=effects.trims.basicDelay(true);
                sync(p,BASIC,id);
                return;
            }
            nextAuto=5;
        }
        if(p.age%5==0) sync(p,-1,0);
    }

    // Periodic snapshots also initialize observers arriving mid-fight.
    void sync(ServerPlayerEntity p,int animation,int target) {
        for(ServerPlayerEntity other:PlayerLookup.tracking(p)) send(p,other,animation,target);
        send(p,p,animation,target);
    }
    void send(ServerPlayerEntity p,ServerPlayerEntity to,int animation,int target) {
        if(!ServerPlayNetworking.canSend(to,STATE)) return;
        PacketByteBuf b=PacketByteBufs.create();
        b.writeInt(p.getId()).writeByte(type==null?-1:type.ordinal()).writeBoolean(auto)
          .writeByte(xp).writeByte(sp).writeByte(animation).writeInt(target);
        for(int delay:cd) b.writeShort(delay);
        if(animation>=5) b.writeDouble(p.getX()).writeDouble(p.getY()).writeDouble(p.getZ());
        b.writeIntArray(animation>=1 && animation<=3 && type!=Aspect.IRON?marks:NO_MARKS);
        // All observers need the visible pieces, their trims and the soul trail.
        b.writeByte(set.mask()).writeInt(effects.trims.code()).writeByte(effects.gear.soul());
        if(to==p) {
            effects.gear.write(b);
            b.writeByte(effects.diveDelay);
        }
        ServerPlayNetworking.send(to,STATE,b);
    }
}
