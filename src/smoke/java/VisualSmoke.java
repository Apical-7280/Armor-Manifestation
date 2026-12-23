package dev.echo;

import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.*;
import net.minecraft.world.GameRules;

// Local render fixture. Fix the animation clock and camera for comparable captures
// without changing the live network protocol or invoking a skill on every frame.
public class VisualSmoke extends Smoke {
    static final String[] SHOTS={"front","back","summon","first","strike","special","guard","ultimate","end",
        "assist","guard-fp","ult-fp","hero","dash-fp","follow","guard-tp","ult-tp"};
    static final int[] ACTION={4,4,4,0,0,1,2,3,3,0,2,3,4,1,0,2,3};
    static final int[] AGE={42,42,8,5,6,8,11,13,22,3,9,13,42,7,6,10,14};
    static final int WAIT=8;
    final String prefix=System.getenv().getOrDefault("ECHO_CAPTURE","visual");
    volatile int[] targets={};
    int frames;
    boolean measuring;
    long startedAt;

    void camera(MinecraftClient c,double x,double y,double z,float yaw,float pitch) {
        var eye=new ArmorStandEntity(c.world,0,0,0);
        boolean third=z>4;
        var offset=net.minecraft.util.math.Vec3d.fromPolar(pitch,yaw).multiply(third?4:0);
        eye.refreshPositionAndAngles(c.player.getX()+x+offset.x,c.player.getY()+y-eye.getStandingEyeHeight()+offset.y,
            c.player.getZ()+z+offset.z,yaw,pitch);
        eye.prevX=eye.lastRenderX=eye.getX();
        eye.prevY=eye.lastRenderY=eye.getY();
        eye.prevZ=eye.lastRenderZ=eye.getZ();
        eye.prevHeadYaw=eye.prevYaw=yaw;
        eye.setHeadYaw(yaw);
        eye.prevPitch=pitch;
        c.options.setPerspective(third?Perspective.THIRD_PERSON_BACK:Perspective.FIRST_PERSON);
        c.setCameraEntity(eye);
    }
    void frame(MinecraftClient c,Aspect a,int shot) {
        var v=new EchoClient.View();
        EchoClient.clock=80;
        v.a=a; v.xp=45; v.sp=85; v.last=80; v.cd=new int[4];
        v.action=ACTION[shot]; v.basic=shot==9;
        int age=AGE[shot];
        if(a==Aspect.IRON && (shot==5 || shot==8)) {
            v.ultimate=shot==8;
            age=(v.ultimate?Echo.FALL:Echo.SLAM)+4;
            v.impact=c.player.getPos(); v.impactStart=76;
        }
        v.start=80-age;
        v.marks=targets;
        if(v.action==0 && targets.length>0) v.target=targets[0];
        EchoClient.views.put(c.player.getId(),v);
    }
    @Override public void onInitializeClient() {
        WorldRenderEvents.END.register(ctx->{if(measuring) frames++;});
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(!ready(c)) return;
            int n=++ticks;
            var server=c.getServer();
            if(n==5) {
                c.options.hudHidden=true;
                c.player.setYaw(0); c.player.setPitch(0);
                server.execute(()->{
                    server.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false,server);
                    server.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false,server);
                    server.getOverworld().setTimeOfDay(10500);
                    for(var entity:server.getOverworld().iterateEntities()) if(entity instanceof MobEntity) entity.discard();
                });
            }
            if(n<25) return;
            int i=(n-25)/(WAIT*SHOTS.length),shot=(n-25)/WAIT%SHOTS.length,step=(n-25)%WAIT;
            if(i>=Aspect.values().length) {
                // Sample an eight-target cage, without screenshot I/O in the frame loop.
                int t=n-25-Aspect.values().length*WAIT*SHOTS.length;
                if(t==0) {camera(c,6,4.8,8,137,20); spawn(c,8);}
                if(t>=6) frame(c,Aspect.CHAIN,7);
                if(t==15) {startedAt=System.nanoTime();measuring=true;}
                if(t==95) {
                    measuring=false;
                    System.out.printf(Locale.ROOT,"VISUAL eight-target FPS %.1f%n",frames*1e9/(System.nanoTime()-startedAt));
                    System.out.println("VISUAL DONE");
                    c.setCameraEntity(c.player);c.scheduleStop();
                }
                return;
            }
            var a=Aspect.values()[i];
            if(step==0) {
                c.player.setYaw(0); c.player.setPitch(0);
                if(shot==0) {
                    server.execute(()->equip(server.getPlayerManager().getPlayerList().get(0),a));
                    spawn(c,0);
                }
                if(shot==3) spawn(c,1);
                if(shot==5) spawn(c,a==Aspect.GOLD || a==Aspect.LEAF || a==Aspect.IRON?0:3);
                if(shot==9) spawn(c,1);
                if(shot==10) spawn(c,0);
                if(shot==13) spawn(c,3);
                if(shot==15) spawn(c,0);
                boolean ranged=a==Aspect.ASH || a==Aspect.GEM || a==Aspect.CHAIN;
                if(shot==16 && ranged) spawn(c,3);
                switch(shot) {
                    case 0 -> camera(c,-1.4,1.97,2.7,176,5);
                    case 1 -> camera(c,-3.2,2.15,-3.8,-25,8);
                    case 3,10,11,13 -> {c.setCameraEntity(c.player);c.options.setPerspective(Perspective.FIRST_PERSON);}
                    case 12 -> {c.setCameraEntity(c.player);c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);}
                    case 14 -> {
                        c.player.setPitch(18);
                        c.setCameraEntity(c.player);c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                    }
                    case 15,16 -> {
                        boolean back=shot==16 && ranged;
                        c.player.setPitch(back?23:-22);
                        c.setCameraEntity(c.player);
                        c.options.setPerspective(back?Perspective.THIRD_PERSON_BACK:Perspective.THIRD_PERSON_FRONT);
                    }
                    case 4,9 -> camera(c,4.8,2.45,4.35,117,10);
                    case 2,6 -> camera(c,-.85,2.3,4.8,180,10);
                    default -> camera(c,5.3,4.2,7.3,136,18);
                }
            }
            frame(c,a,shot);
            if(step==WAIT-1) {
                String file=prefix+"-"+a.name().toLowerCase(Locale.ROOT)+"-"+SHOTS[shot]+".png";
                ScreenshotRecorder.saveScreenshot(c.runDirectory,file,c.getFramebuffer(),msg->{});
                System.out.println("VISUAL "+file);
            }
        });
    }
    void spawn(MinecraftClient c,int count) {
        var server=c.getServer();
        server.execute(()->{
            for(var mob:mobs) mob.discard();
            mobs.clear();
            var p=server.getPlayerManager().getPlayerList().get(0);
            for(int j=0;j<count;j++) {
                var mob=new ZombieEntity(p.getWorld());
                mob.setAiDisabled(true);
                double x=count==8?3.6*Math.sin(j*Math.PI/4):j==0?0:j==1?-2.4:2.4;
                double z=count==8?3.6*Math.cos(j*Math.PI/4):j==0?3.8:2.45;
                mob.refreshPositionAndAngles(p.getX()+x,p.getY(),p.getZ()+z,180,0);
                mob.equipStack(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
                p.getWorld().spawnEntity(mob);mobs.add(mob);
            }
            targets=mobs.stream().mapToInt(ZombieEntity::getId).toArray();
        });
    }
}
