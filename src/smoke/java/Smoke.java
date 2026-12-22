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
            int t=(n-10)%100, index=(n-10)/100;
            if(n>=610) {System.out.println("SMOKE DONE");c.scheduleStop();return;}
            Aspect a=Aspect.values()[index];
            if(t==0) s.execute(()->{
                if(index>0 && Echo.session(s.getPlayerManager().getPlayerList().get(0)).type!=null)
                    throw new AssertionError("Failed to dismiss");
                var p=s.getPlayerManager().getPlayerList().get(0);
                equip(p,a);
                Mastery.get(p).train(p,a,index%2==0?29:119);
                if(zombie!=null) zombie.discard();
                zombie=new ZombieEntity(p.getWorld());
                zombie.setAiDisabled(true);
                zombie.setPosition(p.getX(),p.getY(),p.getZ()-3);
                zombie.equipStack(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
                p.getWorld().spawnEntity(zombie);
                var e=Echo.session(p); e.sp=100; java.util.Arrays.fill(e.cd,0);
            });
            if(t==9) send(0);
            if(t==29) {
                var v=EchoClient.views.get(c.player.getId());
                if(v==null || v.a!=a) throw new AssertionError("No stand "+a);
                ScreenshotRecorder.saveScreenshot(c.runDirectory,c.getFramebuffer(),System.out::println);
            }
            if(t==34) send(1);
            if(t==49) s.execute(()->{
                System.out.println("SMOKE "+a+" auto hp "+zombie.getHealth());
                if(zombie.getHealth()>=20) throw new AssertionError("Auto failed");
                var p=s.getPlayerManager().getPlayerList().get(0);
                zombie.setPosition(p.getX(),p.getY(),p.getZ()+3);
            });
            if(t==53) send(1);
            if(t==57 && a==Aspect.IRON) c.options.setPerspective(Perspective.FIRST_PERSON);
            if(t==59) send(2);
            if((t==64 || t==67 || t==95) && a==Aspect.IRON)
                ScreenshotRecorder.saveScreenshot(c.runDirectory,c.getFramebuffer(),System.out::println);
            if(t==71) c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            if(t==74) send(3);
            if(t==79) send(4);
            if(t==83) s.execute(()->Echo.session(s.getPlayerManager().getPlayerList().get(0)).sp=100);
            if(t==88) send(5);
            if(t==96) s.execute(()->{
                var p=s.getPlayerManager().getPlayerList().get(0);
                System.out.println("SMOKE xp "+Echo.session(p).xp);
                if(Aspect.tier(Echo.session(p).xp)!=(index%2==0?1:2)) throw new AssertionError("Evolution failed");
                p.equipStack(EquipmentSlot.HEAD,ItemStack.EMPTY);
            });
        });
    }
}
