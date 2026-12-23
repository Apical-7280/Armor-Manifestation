package dev.echo;

import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.*;
import net.minecraft.server.network.ServerPlayerEntity;

public class CombatSmoke extends Smoke {
    final List<String> failures=new ArrayList<>();
    ServerPlayerEntity p;
    Echo e;

    void check(boolean ok,String label) {
        System.out.println("COMBAT "+(ok?"PASS ":"FAIL ")+label);
        if(!ok) failures.add(label);
    }
    ZombieEntity spawn(double x,double z) {
        var mob=new ZombieEntity(p.getWorld());
        mob.setAiDisabled(true);
        mob.setPosition(p.getX()+x,p.getY(),p.getZ()+z);
        p.getWorld().spawnEntity(mob);
        mobs.add(mob);
        return mob;
    }
    void reset(Aspect a) {
        for(var mob:mobs) mob.discard();
        mobs.clear();
        p.clearStatusEffects();
        p.setYaw(0);p.setPitch(0);
        equip(p,a);
        e=new Echo();
        Echo.sessions.put(p.getUuid(),e);
        e.input(p,0);
    }
    void skills() {
        reset(Aspect.ASH);
        e.input(p,3);
        check(e.sp==100 && e.cd[1]==0,"no target refunds SP and cooldown");
        var resistant=spawn(0,3);
        resistant.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE,100));
        e.input(p,3);
        check(resistant.hasStatusEffect(StatusEffects.SLOWNESS),"fire resistance fallback");
        reset(Aspect.CHAIN);
        e.input(p,4);
        check(p.hasStatusEffect(StatusEffects.RESISTANCE) && e.cd[2]>0,"chain C without targets");
        reset(Aspect.ASH);
        var close=spawn(0,.3);
        var rear=spawn(0,-2);
        e.input(p,3);
        check(close.isOnFire() && !rear.isOnFire(),"ash X point blank");
        reset(Aspect.ASH);
        var front=spawn(0,4);
        p.setPitch(80);
        e.input(p,3);
        check(front.isOnFire(),"ash X aiming down");
        for(var a:List.of(Aspect.CHAIN,Aspect.ASH)) {
            reset(a);
            var m=spawn(0,3);
            m.damage(p.getDamageSources().playerAttack(p),9);
            e.input(p,2);
            check(a==Aspect.CHAIN?m.getVelocity().z<0:m.isOnFire(),a+" Z after melee");
            if(a==Aspect.ASH) for(int key:new int[]{3,5}) {
                reset(a);
                m=spawn(0,3);
                m.damage(p.getDamageSources().playerAttack(p),10);
                float hp=m.getHealth();
                e.input(p,key);
                check(m.isOnFire() && m.getHealth()==hp,"ash follow-up "+key+" preserves damage immunity");
            }
            for(int slot=0;slot<4;slot++) {
                reset(a);
                m=spawn(0,4);
                e.input(p,slot+2);
                boolean effect=a==Aspect.CHAIN ? switch(slot) {
                    case 0 -> m.getVelocity().z<0;
                    case 1 -> m.hasStatusEffect(StatusEffects.SLOWNESS);
                    case 2 -> m.getVelocity().z>0 && m.hasStatusEffect(StatusEffects.WEAKNESS);
                    default -> m.getHealth()<20 && m.hasStatusEffect(StatusEffects.SLOWNESS);
                } : slot==2 ? p.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)
                    : m.getHealth()<20 && m.isOnFire();
                check(effect && e.sp==100-Aspect.COST[slot] && e.cd[slot]>0,a+" "+"ZXCV".charAt(slot));
            }
        }
    }
    void energy() {
        reset(Aspect.IRON);
        e.sp=50;
        for(int i=0;i<2;i++) spawn(0,3).damage(p.getDamageSources().playerAttack(p),100);
        check(e.sp==62,"kill SP with one second cooldown");
        p.setSneaking(true);
        for(int i=0;i<19;i++) e.focus(p);
        check(e.sp==62,"no instant sneak bonus");
        for(int i=0;i<20;i++) e.focus(p);
        check(e.sp==67,"stationary sneak bonus");
        p.setSneaking(false);
        e.focus(p);
        check(e.focusTicks==0,"sneak reset");
        e.restore(99);
        check(e.sp==100,"SP cap");
        reset(Aspect.GEM);
        var single=spawn(0,3);
        Combat.cast(p,e,0,true);
        check(single.hasStatusEffect(StatusEffects.SLOWNESS),"gem single target");
        e.dismiss(p);
        e.sp=40;
        single.damage(p.getDamageSources().playerAttack(p),100);
        check(e.sp==40,"no kill bonus while dismissed");
    }
    int step,priorXp,priorSP;
    volatile Throwable failure;
    void attacks(Aspect a,int phase) {
        if(phase==0 || phase==12) {
            reset(a);
            var target=spawn(0,2);
            spawn(2,3);
            e.sp=40;
            priorXp=e.xp;
            if(phase==0) p.attack(target);
            else e.input(p,1);
        }
        if(phase==2) {
            priorSP=e.sp;
            p.attack(mobs.get(1));
        }
        if(phase==3)
            check(e.sp<=priorSP+1 && e.basicDelay==14,a+" rapid attack cooldown");
        if(phase==23) p.equipStack(net.minecraft.entity.EquipmentSlot.HEAD,net.minecraft.item.ItemStack.EMPTY);
        if(phase==24) check(e.type==null && !e.auto,a+" unequip");
        if(phase!=1 && phase!=18) return;
        boolean auto=phase==18;
        var m=mobs.get(0);
        boolean effect=switch(a) {
            case LEAF -> m.hasStatusEffect(StatusEffects.GLOWING) && p.hasStatusEffect(StatusEffects.SPEED);
            case CHAIN -> m.hasStatusEffect(StatusEffects.SLOWNESS);
            case IRON -> m.getVelocity().y>0 || m.getY()>p.getY();
            case GOLD -> m.hasStatusEffect(StatusEffects.WEAKNESS);
            case GEM -> mobs.get(1).getHealth()<20;
            case ASH -> m.isOnFire();
        };
        int base=40+(auto?3:5)+(a==Aspect.GOLD?2:0);
        check(effect && m.getHealth()<20 && e.xp==priorXp && e.sp>=base && e.sp<=base+(auto?2:1)
            && (auto?e.nextAuto>0:e.basicDelay>0),a+(auto?" automatic":" melee")+" SP="+e.sp);
    }
    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(failure!=null) throw new AssertionError("Combat regression",failure);
            if(!ready(c) || ++ticks!=20) return;
            c.options.hudHidden=false;
            EchoClient.detail=true;
            c.getServer().execute(()->step=1);
        });
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(step==0) return;
            try {
                if(step==1) {
                    p=server.getPlayerManager().getPlayerList().get(0);
                    p.getServerWorld().setTimeOfDay(14000);
                    server.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_SPAWNING).set(false,server);
                    for(var mob:p.getServerWorld().iterateEntities()) if(mob instanceof MobEntity) mob.discard();
                    skills();
                    energy();
                }
                int n=step++-1;
                if(n<Aspect.values().length*26) {
                    attacks(Aspect.values()[n/26],n%26);
                    return;
                }
                if(!failures.isEmpty()) throw new AssertionError(failures);
                System.out.println("COMBAT ALL PASSED");
            } catch(Throwable ex) {
                step=0;
                failure=ex;
                return;
            }
            step=0;
            var c=net.minecraft.client.MinecraftClient.getInstance();
            c.execute(c::scheduleStop);
        });
    }
}
