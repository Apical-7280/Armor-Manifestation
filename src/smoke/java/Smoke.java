package dev.echo;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.world.*;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.gen.*;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.registry.*;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
public class Smoke implements ClientModInitializer {
    boolean started;
    int ticks;
    ZombieEntity zombie;
    void send(int key) {
        var b=PacketByteBufs.create();
        b.writeByte(key);
        ClientPlayNetworking.send(Echo.INPUT,b);
    }
    void equip(ServerPlayerEntity p,Aspect a) {
        for(var i:Registries.ITEM) if(i instanceof ArmorItem armor && armor.getMaterial()==a.material)
            p.equipStack(armor.getSlotType(),new ItemStack(i));
    }
    boolean ready(net.minecraft.client.MinecraftClient c) {
        if(!started && c.currentScreen instanceof TitleScreen && c.getOverlay()==null) {
            started=true;
            c.createIntegratedServerLoader().createAndStart("EchoTest"+System.currentTimeMillis(),
                new LevelInfo("Test",GameMode.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),DataConfiguration.SAFE_MODE),
                new GeneratorOptions(234,false,false), r->r.get(RegistryKeys.WORLD_PRESET).get(WorldPresets.FLAT).createDimensionsRegistryHolder());
        }
        return c.player!=null && c.getServer()!=null && c.currentScreen==null;
    }
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(!ready(c)) return;
            int n=++ticks;
            var s=c.getServer();
            if(n==5) {
                c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                c.player.setYaw(0); c.player.setPitch(0);
            }
            if(n==7) {
                c.options.hudHidden=true;
                s.execute(()->{
                    s.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false,s);
                    s.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false,s);
                    s.getGameRules().get(GameRules.DO_MOB_LOOT).set(false,s);
                    s.getOverworld().setTimeOfDay(11900);
                    for(var mob:s.getOverworld().iterateEntities()) if(mob instanceof net.minecraft.entity.mob.MobEntity) mob.discard();
                });
            }
            if(n<15) return;
            int i=(n-15)/201, t=(n-15)%201;
            if(i>=5) {System.out.println("FIVE DONE");c.scheduleStop();return;}
            Aspect a=new Aspect[]{Aspect.LEAF,Aspect.CHAIN,Aspect.GOLD,Aspect.GEM,Aspect.ASH}[i];
            if(t==0) {
                c.setCameraEntity(c.player);
                c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                c.player.setYaw(0);c.player.setPitch(0);
                s.execute(()->{
                    var p=s.getPlayerManager().getPlayerList().get(0);
                    if(Echo.session(p).type!=null) throw new AssertionError("still active");
                    for(var mob:mobs) mob.discard();
                    mobs.clear();
                    p.clearStatusEffects();
                    equip(p,a);
                    Mastery.get(p).train(p,a,30);
                    var e=Echo.session(p);e.sp=100;java.util.Arrays.fill(e.cd,0);
                });
            }
            if(t==9) send(0);
            if(t==30 && (EchoClient.views.get(c.player.getId())==null || EchoClient.views.get(c.player.getId()).a!=a))
                throw new AssertionError("no spirit "+a);
            if(t==35 || t==76 || t==142) s.execute(()->{
                var p=s.getPlayerManager().getPlayerList().get(0);
                for(var mob:mobs) mob.discard();
                mobs.clear();
                int count=(a==Aspect.GOLD || a==Aspect.LEAF) && t>35?0:t==35?1:3;
                for(int j=0;j<count;j++) {
                    var mob=new ZombieEntity(p.getWorld());
                    mob.setAiDisabled(true);
                    mob.setPosition(p.getX()+(j==0?0:j==1?-2.5:2.5),p.getY(),p.getZ()+4+j*.4);
                    mob.setYaw(180);
                    mob.equipStack(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
                    p.getWorld().spawnEntity(mob);mobs.add(mob);
                }
            });
            if(t==37) c.options.setPerspective(Perspective.FIRST_PERSON);
            if(t==41 || t==82 || t==116 || t==152) send(t==41?2:t==82?3:t==116?4:5);
            if(t==60) {
                c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                if(a!=Aspect.LEAF && a!=Aspect.GOLD) {
                    camera=new net.minecraft.entity.decoration.ArmorStandEntity(c.world,0,0,0);
                    camera.refreshPositionAndAngles(c.player.getX()+2.45,c.player.getY()+.92,c.player.getZ()+4.35,138,21);
                    camera.prevYaw=138; camera.prevPitch=21;
                    camera.setHeadYaw(138);
                    ((LivingEntity)camera).prevHeadYaw=138;
                    camera.prevX=camera.lastRenderX=camera.getX();
                    camera.prevY=camera.lastRenderY=camera.getY();
                    camera.prevZ=camera.lastRenderZ=camera.getZ();
                    c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                    c.setCameraEntity(camera);
                }
            }
            if(t==65) s.execute(()->{
                if(mobs.get(0).getHealth()>=20) throw new AssertionError("missed "+a);
            });
            if(t==90) {
                var cam=c.gameRenderer.getCamera();
                System.out.println("VIEW "+cam.getPos()+" "+cam.getYaw()+" "+cam.getPitch()+" player "+c.player.getPos());
            }
            if(t==103 && a!=Aspect.CHAIN) {
                s.execute(()->{
                    for(var mob:mobs) mob.discard();
                    if(a==Aspect.LEAF) {
                        var p=s.getPlayerManager().getPlayerList().get(0);
                        for(int j=0;j<2;j++) {
                            var mob=new ZombieEntity(p.getWorld());
                            mob.setAiDisabled(true);
                            mob.setPosition(p.getX()+3+j*2,p.getY(),p.getZ()-4);
                            mob.equipStack(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
                            p.getWorld().spawnEntity(mob);mobs.add(mob);
                        }
                    }
                });
                c.setCameraEntity(c.player);
                c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            }
            if(t==141 && a!=Aspect.LEAF && a!=Aspect.GOLD) {
                c.options.setPerspective(Perspective.THIRD_PERSON_BACK);c.setCameraEntity(camera);
            }
            if(t==192) s.execute(()->{
                var p=s.getPlayerManager().getPlayerList().get(0);
                var e=Echo.session(p);
                System.out.println("FIVE "+a+" XP "+e.xp);
                if(e.xp!=40) throw new AssertionError("skill failed "+a);
                p.equipStack(EquipmentSlot.HEAD,ItemStack.EMPTY);
            });
            if(t>=5 && t<=190) ScreenshotRecorder.saveScreenshot(c.runDirectory,"final-"+i+"-"+t+".png",c.getFramebuffer(),msg->{});
        });
    }
    final java.util.List<ZombieEntity> mobs=new java.util.ArrayList<>();
    Entity camera;
}
