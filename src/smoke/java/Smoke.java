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
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(!started && c.currentScreen instanceof TitleScreen && c.getOverlay()==null) {
                started=true;
                c.createIntegratedServerLoader().createAndStart("EchoTest"+System.currentTimeMillis(),
                    new LevelInfo("Test",GameMode.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),DataConfiguration.SAFE_MODE),
                    new GeneratorOptions(234,false,false), r->r.get(RegistryKeys.WORLD_PRESET).get(WorldPresets.FLAT).createDimensionsRegistryHolder());
            }
            if(c.player==null || c.getServer()==null || c.currentScreen!=null) return;
            int n=++ticks;
            var s=c.getServer();
            if(n==5) {
                c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                c.player.setYaw(0); c.player.setPitch(0);
            }
            if(n==7) s.execute(()->{
                var p=s.getPlayerManager().getPlayerList().get(0);
                equip(p,Aspect.IRON);
                s.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false,s);
                Mastery.get(p).train(p,Aspect.IRON,30);
            });
            if(n==12) c.options.hudHidden=true;
            if(n==16) send(0);
            if(n==42 || n==76 || n==115 || n==152) s.execute(()->{
                var p=s.getPlayerManager().getPlayerList().get(0);
                if(zombie!=null) zombie.discard();
                zombie=new ZombieEntity(p.getWorld());
                zombie.setAiDisabled(true);
                zombie.setPosition(p.getX(),p.getY(),p.getZ()+(n<100?2.7:-2));
                zombie.equipStack(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
                p.getWorld().spawnEntity(zombie);
                Echo.session(p).sp=100;
            });
            if(n==45) c.options.setPerspective(Perspective.FIRST_PERSON);
            if(n==49 || n==83) send(2);
            if(n==70) c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            if(n==104) c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            if(n==105) send(4);
            if(n==120) send(3);
            if(n==157) send(5);
            if(n==126 || n==171 || n==138 || n==187) s.execute(()->{
                System.out.println("IRON tick "+n+" HP "+zombie.getHealth());
                if((n==126 || n==171)!=(zombie.getHealth()==20)) throw new AssertionError("impact timing");
            });
            if(n>=13 && n<=197)
                ScreenshotRecorder.saveScreenshot(c.runDirectory,"steel-"+n+".png",c.getFramebuffer(),System.out::println);
            if(n==198) s.execute(()->{
                var p=s.getPlayerManager().getPlayerList().get(0);
                System.out.println("IRON XP "+Echo.session(p).xp);
                p.equipStack(EquipmentSlot.HEAD,ItemStack.EMPTY);
            });
            if(n==211) {
                if(EchoClient.views.containsKey(c.player.getId())) throw new AssertionError("Dismissal failed");
                System.out.println("IRON DONE");
                c.scheduleStop();
            }
        });
    }
}


