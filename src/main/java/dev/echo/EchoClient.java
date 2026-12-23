package dev.echo;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class EchoClient implements ClientModInitializer {
    static final Map<Integer,View> views=new HashMap<>();
    static final KeyBinding[] keys=new KeyBinding[8];
    static Aspect preferred;
    static boolean detail;
    static int clock;
    static class View {
        Aspect a;
        ArmorSet set=ArmorSet.EMPTY;
        Trims trims=Trims.NONE;
        int xp,sp,last,action=4,start,target;
        boolean auto,basic;
        Vec3d impact;
        int impactStart;
        boolean ultimate;
        int[] cd;
        int[] duration;
        Vec3d anchor,aid,reach;
        int modules,charges,petal;
        int[] volley=Echo.NO_MARKS;
        int remaining(int slot) {return duration==null?0:Math.max(0,duration[slot]-(clock-last));}
        int[] marks=new int[0];
        ArmorEnchants gear=ArmorEnchants.NONE;
        int soul,diveDelay;
        final Vec3d[] trail=new Vec3d[6];

        void remember(Vec3d pos) {
            if(trail[0]!=null && trail[0].squaredDistanceTo(pos)>16) Arrays.fill(trail,null);
            System.arraycopy(trail,0,trail,1,trail.length-1);
            trail[0]=pos;
        }
    }
    private static Vec3d point(PacketByteBuf b) {
        return b.readBoolean()?new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()):null;
    }
    @Override public void onInitializeClient() {
        int[] codes={GLFW.GLFW_KEY_R,GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,
                     GLFW.GLFW_KEY_C,GLFW.GLFW_KEY_V,GLFW.GLFW_KEY_K,GLFW.GLFW_KEY_B};
        for(int i=0;i<codes.length;i++) keys[i]=KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.armor_echo."+i,InputUtil.Type.KEYSYM,codes[i],"category.armor_echo"));
        ClientPlayNetworking.registerGlobalReceiver(Echo.STATE,(client,handler,b,response)->{
            int id=b.readInt(),type=b.readByte();
            boolean auto=b.readBoolean();
            int xp=b.readByte(),sp=b.readByte(),action=b.readByte(),target=b.readInt();
            int[] cd={b.readShort(),b.readShort(),b.readShort(),b.readShort()};
            Vec3d origin=action>=5?new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()):null;
            int[] marks=b.readIntArray(8);
            int equipment=b.readUnsignedByte();
            Trims trims=new Trims(b.readInt());
            int soul=b.readUnsignedByte();
            Aspect a=type>=0 && type<Aspect.ALL.length?Aspect.ALL[type]:null;
            ArmorSet set=new ArmorSet(a,equipment&15,equipment>>>4);
            boolean linked=set.linked();
            boolean timed=linked || set.special();
            int[] duration=timed?new int[]{b.readShort(),b.readShort(),b.readShort(),b.readShort()}:null;
            Vec3d anchor=timed?point(b):null;
            Vec3d aid=linked?point(b):null,reach=linked?point(b):null;
            int modules=linked?b.readUnsignedByte():0,charges=linked?b.readUnsignedByte():0;
            int petal=linked?b.readInt():0;
            int[] volley=linked?b.readIntArray(8):Echo.NO_MARKS;
            boolean owner=b.isReadable();
            int selected=owner?b.readByte():-1;
            ArmorEnchants gear=owner?ArmorEnchants.read(b):ArmorEnchants.NONE;
            int diveDelay=owner?b.readUnsignedByte():0;
            client.execute(()->{
                if(owner) preferred=selected>=0 && selected<Aspect.ALL.length?Aspect.ALL[selected]:null;
                if(a==null || !set.allows(0)) {views.remove(id);return;}
                if(views.containsKey(id) && views.get(id).a!=a) views.remove(id);
                View v=views.computeIfAbsent(id,k->new View());
                v.a=a; v.auto=auto; v.xp=xp; v.sp=sp; v.cd=cd; v.last=clock;
                v.duration=duration; v.anchor=anchor;
                v.set=set; v.trims=trims;
                v.aid=aid;v.reach=reach;v.modules=modules;v.charges=charges;
                v.petal=petal;v.volley=volley;
                if(v.soul!=soul) Arrays.fill(v.trail,null);
                v.soul=soul; v.gear=gear; v.diveDelay=diveDelay;
                if(action==Echo.CANCEL) {
                    v.action=-1; v.start=clock-60; v.basic=false; v.target=0; v.impact=null; v.marks=Echo.NO_MARKS;
                } else if(action==Echo.BASIC) {
                    // A short assist must not interrupt a longer skill animation.
                    if(v.action>=1 && v.action<=3 && clock-v.start<(v.action==3?32:v.action==2?25:19)) return;
                    if(v.action==0 && !v.basic && clock-v.start<14) return;
                    v.basic=true;
                    v.action=0; v.start=clock; v.target=target; v.marks=marks;
                } else if(origin!=null) {
                    v.basic=false;
                    v.impact=origin; v.impactStart=clock; v.ultimate=action==6;
                    v.action=v.ultimate?3:1;
                    v.start=clock-(v.ultimate?Echo.FALL:Echo.SLAM);
                } else if(action>=0) {v.basic=false; v.action=action; v.start=clock; v.target=target; v.marks=marks;}
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{views.clear(); detail=false; preferred=null;});
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(c.isPaused()) return;
            clock++;
            views.values().removeIf(v->clock-v.last>35);
            if(c.world!=null) for(var p:c.world.getPlayers()) {
                View v=views.get(p.getId());
                if(v!=null && v.soul>0) v.remember(p.getPos());
            }
            for(int i=0;i<keys.length;i++) while(keys[i].wasPressed()) {
                if(c.player==null || c.currentScreen!=null) continue;
                if(i==6) {detail=!detail;continue;}
                if(!ClientPlayNetworking.canSend(Echo.INPUT)) {
                    c.player.sendMessage(Text.literal("请确认服务器和客户端安装了相同版本的甲胄回响"),true);
                    continue;
                }
                var buf=PacketByteBufs.create();
                buf.writeByte(i==7?6:i);
                ClientPlayNetworking.send(Echo.INPUT,buf);
            }
        });
        HudRenderCallback.EVENT.register((d,t)->EchoHud.draw(d));
        WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
            var client=MinecraftClient.getInstance();
            for(var p:ctx.world().getPlayers()) {
                View v=views.get(p.getId());
                if(v==null || p.isSpectator()) continue;
                boolean hidden=p.isInvisibleTo(client.player);
                if(hidden && v.a!=Aspect.MASK) continue;
                Vec3d pos=p.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos());
                if(pos.lengthSquared()>64*64) continue;
                boolean first=p==client.getCameraEntity() && client.options.getPerspective().isFirstPerson();
                float t=clock+ctx.tickDelta();
                if(v.a.linked()) new LinkedSpirit(ctx).draw(p,pos,v,t,first);
                else if(v.a.special()) new SpecialSpirit(ctx).draw(p,pos,v,t,first,hidden);
                else if(v.a==Aspect.IRON) new IronSpirit(ctx).render(p,pos,v,t,first);
                else new Manifest(ctx).draw(p,pos,v,t,first);
            }
        });
    }
    static String key(int i) {return keys[i].getBoundKeyLocalizedText().getString();}
}
