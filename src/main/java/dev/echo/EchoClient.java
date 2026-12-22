package dev.echo;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class EchoClient implements ClientModInitializer {
    static final Map<Integer,View> views=new HashMap<>();
    static final KeyBinding[] keys=new KeyBinding[7];
    static boolean detail;
    static int clock;
    static class View {
        Aspect a;
        int xp,sp,last,action=4,start,target;
        boolean auto;
        Vec3d impact;
        int impactStart;
        boolean ultimate;
        int[] cd;
    }
    @Override public void onInitializeClient() {
        int[] codes={GLFW.GLFW_KEY_R,GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,
                     GLFW.GLFW_KEY_C,GLFW.GLFW_KEY_V,GLFW.GLFW_KEY_K};
        for(int i=0;i<codes.length;i++) keys[i]=KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.armor_echo."+i,InputUtil.Type.KEYSYM,codes[i],"category.armor_echo"));
        ClientPlayNetworking.registerGlobalReceiver(Echo.STATE,(client,handler,b,response)->{
            int id=b.readInt(),type=b.readByte();
            boolean auto=b.readBoolean();
            int xp=b.readByte(),sp=b.readByte(),action=b.readByte(),target=b.readInt();
            int[] cd={b.readShort(),b.readShort(),b.readShort(),b.readShort()};
            Vec3d origin=action>=5?new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()):null;
            client.execute(()->{
                if(type<0) {views.remove(id);return;}
                View v=views.computeIfAbsent(id,k->new View());
                v.a=Aspect.values()[type]; v.auto=auto; v.xp=xp; v.sp=sp; v.cd=cd; v.last=clock;
                if(origin!=null) {
                    v.impact=origin; v.impactStart=clock; v.ultimate=action==6;
                    v.action=v.ultimate?3:1;
                    v.start=clock-(v.ultimate?Echo.FALL:Echo.SLAM);
                } else if(action>=0) {v.action=action; v.start=clock; v.target=target;}
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->views.clear());
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(c.isPaused()) return;
            clock++;
            views.values().removeIf(v->clock-v.last>35);
            for(int i=0;i<keys.length;i++) while(keys[i].wasPressed()) {
                if(c.player==null || c.currentScreen!=null) continue;
                if(i==6) {detail=!detail;continue;}
                if(!ClientPlayNetworking.canSend(Echo.INPUT)) {
                    c.player.sendMessage(Text.literal("服务器未安装甲胄回响"),true);
                    continue;
                }
                var buf=PacketByteBufs.create();
                buf.writeByte(i);
                ClientPlayNetworking.send(Echo.INPUT,buf);
            }
        });
        HudRenderCallback.EVENT.register((d,t)->hud(d));
        WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
            var client=MinecraftClient.getInstance();
            for(var p:ctx.world().getPlayers()) {
                View v=views.get(p.getId());
                if(v==null || p.isInvisibleTo(client.player) || p.isSpectator()) continue;
                Vec3d pos=p.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos());
                if(pos.lengthSquared()>64*64) continue;
                if(v.a==Aspect.IRON) {
                    new IronSpirit(ctx).render(p,pos,v,clock+ctx.tickDelta(),
                        p==client.player && client.options.getPerspective().isFirstPerson());
                    continue;
                }
                Spirit.pulse(ctx,pos,v,clock+ctx.tickDelta()-v.start);
                if(p==client.player && client.options.getPerspective().isFirstPerson()) {
                    Spirit.fists(ctx,v,clock+ctx.tickDelta()-v.start);
                    continue;
                }
                Spirit.draw(ctx,p,pos,v,clock+ctx.tickDelta());
            }
        });
    }
    static String key(int i) {return keys[i].getBoundKeyLocalizedText().getString();}
    static void hud(DrawContext d) {
        var c=MinecraftClient.getInstance();
        if(c.player==null || c.options.hudHidden || c.options.debugEnabled) return;
        View v=views.get(c.player.getId());
        if(v==null) return;
        int color=0xff000000|v.a.light;
        int y=9,w=detail?211:170;
        var font=c.textRenderer;
        d.fill(7,y-3,7+w,y+(detail?99:43),0xb5090e1e);
        d.fill(7,y-3,9,y+(detail?99:43),color);
        d.drawTextWithShadow(font,v.a.name+"  "+Aspect.progress(v.xp),14,y,color);
        d.drawTextWithShadow(font,key(1)+" "+(v.auto?"自主":"手动"),w-35,y,0xffeeeeff);
        d.fill(14,y+14,w-39,y+18,0xff344052);
        d.fill(14,y+14,14+(w-53)*v.sp/100,y+18,color);
        d.drawTextWithShadow(font,"SP "+v.sp,w-34,y+12,0xffcbd7e8);
        for(int i=0;i<4;i++) {
            int t=Math.max(0,v.cd[i]-(clock-v.last));
            String s=key(i+2)+" "+(t>0?(t+19)/20+"s":detail?v.a.skills[i]+"  −"+Aspect.COST[i]:v.a.skills[i].split(" ")[0]);
            if(detail && t>0) s+="  "+v.a.skills[i]+"  −"+Aspect.COST[i];
            d.drawTextWithShadow(font,s,14+(detail?0:i*40),y+27+(detail?i*14:0),
                t>0?0xff929db0:v.sp<Aspect.COST[i]?0xffdf977e:0xfff3f7ff);
        }
        if(detail) d.drawTextWithShadow(font,key(0)+" 收回   "+key(6)+" 折叠   射程 "+v.a.range+" 格",14,y+85,color);
    }
}
