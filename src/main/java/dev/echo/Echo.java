package dev.echo;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.*;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class Echo implements ModInitializer {
    static final Identifier INPUT=new Identifier("armor_echo","input"), STATE=new Identifier("armor_echo","state");
    static final Map<UUID,Echo> sessions=new HashMap<>();
    Aspect type;
    boolean auto;
    int xp, sp=100, nextAuto, lastInput=-1, comboTicks, summonDelay;
    final int[] cd=new int[4];
    LivingEntity combo;

    @Override public void onInitialize() {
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
        ServerPlayConnectionEvents.DISCONNECT.register((handler,s)->sessions.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s->sessions.clear());
    }

    static Echo session(ServerPlayerEntity p) {return sessions.computeIfAbsent(p.getUuid(),id->new Echo());}
    static void say(ServerPlayerEntity p,String text) {p.sendMessage(Text.literal(text),true);}
    static void sound(ServerPlayerEntity p,SoundEvent s,float pitch) {
        p.getServerWorld().playSound(null,p.getX(),p.getY(),p.getZ(),s,SoundCategory.PLAYERS,.65f,pitch);
    }
    void dismiss(ServerPlayerEntity p) {
        type=null;
        auto=false;
        combo=null;
        sync(p,-1,0);
    }
    boolean valid(ServerPlayerEntity p) {
        return p.isAlive() && !p.isSpectator() && Aspect.worn(p)==type;
    }
    void input(ServerPlayerEntity p,int key) {
        if(type!=null && !valid(p)) dismiss(p);
        if(!p.isAlive() || p.isSpectator()) return;
        if(key==0) {
            if(type!=null) {
                dismiss(p);
                sound(p,SoundEvents.BLOCK_BEACON_DEACTIVATE,1.4f);
                return;
            }
            if(summonDelay>0) return;
            type=Aspect.worn(p);
            if(type==null) {say(p,"请穿齐同材质的四件原版盔甲");return;}
            summonDelay=12;
            xp=Mastery.get(p).train(p,type,0);
            sound(p,SoundEvents.BLOCK_BEACON_ACTIVATE,1.7f);
            Combat.ring(p,type,1.1);
            sync(p,4,0);
            return;
        }
        if(type==null) {say(p,"请先召唤替身");return;}
        if(key==1) {
            auto=!auto;
            say(p,auto?"自主战斗开启 · 基础威力 55%":"手动战斗");
            sync(p,-1,0);
            return;
        }
        int slot=key-2;
        if(cd[slot]>0) {say(p,"冷却中 · "+((cd[slot]+19)/20)+" 秒"); return;}
        if(sp<Aspect.COST[slot]) {say(p,"精神力不足");return;}
        int target=Combat.cast(p,this,slot,false);
        if(target<0) {say(p,"射程内没有合适的敌人");return;}
        sp-=Aspect.COST[slot];
        cd[slot]=Aspect.DELAY[slot]*(100-Aspect.tier(xp)*8)/100;
        int old=Aspect.tier(xp);
        xp=Mastery.get(p).train(p,type,slot+1);
        if(Aspect.tier(xp)>old) {
            sound(p,SoundEvents.ENTITY_PLAYER_LEVELUP,1.1f);
            say(p,type.name+" 进化 · "+Aspect.progress(xp));
            Combat.ring(p,type,2);
        }
        sync(p,slot,target);
    }
    void tick(ServerPlayerEntity p) {
        for(int i=0;i<4;i++) if(cd[i]>0) cd[i]--;
        if(summonDelay>0) summonDelay--;
        if(nextAuto>0) nextAuto--;
        if(p.age%4==0 && sp<100) sp++;
        if(type==null) return;
        if(!valid(p)) {dismiss(p);return;}
        if(combo!=null && --comboTicks<=0) {
            if(combo.getWorld()==p.getWorld() && Combat.enemy(p,combo,6)) {
                Combat.hit(p,combo,type,4+Aspect.tier(xp));
                sound(p,SoundEvents.ENTITY_IRON_GOLEM_ATTACK,.85f);
            }
            combo=null;
        }
        if(auto && nextAuto==0 && p.age%5==0 && combo==null && cd[0]<18) {
            int id=Combat.cast(p,this,0,true);
            if(id>0) {
                nextAuto=48;
                sync(p,0,id);
                return;
            }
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
        ServerPlayNetworking.send(to,STATE,b);
    }
}
