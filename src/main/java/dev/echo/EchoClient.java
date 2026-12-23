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
        boolean auto,basic;
        Vec3d impact;
        int impactStart;
        boolean ultimate;
        int[] cd;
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
            int[] marks=b.isReadable()?b.readIntArray(8):new int[0];
            int soul=b.isReadable()?b.readUnsignedByte():0;
            ArmorEnchants gear=b.isReadable()?ArmorEnchants.read(b):ArmorEnchants.NONE;
            int diveDelay=b.isReadable()?b.readUnsignedByte():0;
            client.execute(()->{
                if(type<0) {views.remove(id);return;}
                View v=views.computeIfAbsent(id,k->new View());
                v.a=Aspect.values()[type]; v.auto=auto; v.xp=xp; v.sp=sp; v.cd=cd; v.last=clock;
                if(v.soul!=soul) Arrays.fill(v.trail,null);
                v.soul=soul; v.gear=gear; v.diveDelay=diveDelay;
                if(action==Echo.BASIC) {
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
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->views.clear());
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
                        p==client.getCameraEntity() && client.options.getPerspective().isFirstPerson());
                    continue;
                }
                new Manifest(ctx).draw(p,pos,v,clock+ctx.tickDelta(),
                    p==client.getCameraEntity() && client.options.getPerspective().isFirstPerson());
            }
        });
    }
    static String key(int i) {return keys[i].getBoundKeyLocalizedText().getString();}
    static List<String> bonuses(View v) {
        var g=v.gear;
        List<String> lines=new ArrayList<>();
        if(g.protection()>0) lines.add("保护 "+g.protection()+"  近战格挡 "+g.blockPercent()+"% · 间隔 1 秒");
        if(g.fire()>0) lines.add("火焰保护 "+g.fire()+"  命中为自己灭火 · 间隔 "+g.quenchTicks()/20f+" 秒");
        if(g.blast()>0) lines.add("爆炸保护 "+g.blast()+"  冲击波 +"+g.shockPercent()+"% · "+key(2)+" 溅射");
        if(g.projectile()>0) lines.add("弹射物保护 "+g.projectile()+"  拦截敌怪投射物 "+g.interceptPercent()+"%");
        if(g.thorns()>0) lines.add("荆棘 "+g.thorns()+"  受击反击 "+g.counterDamage()+" 伤害 · 间隔 2 秒");
        if(g.unbreaking()>0) lines.add("耐久 "+g.unbreaking()+"  SP 消耗 −"+g.discountPercent()+"% · 向下取整");
        if(g.mending()>0) lines.add("经验修补 "+g.mending()+"  每拾取一颗经验球 +"+g.mending()+" SP");
        if(g.feather()>0) lines.add("摔落缓冲 "+g.feather()+"  空中伤害 +"+g.airPercent()+"% · 下落 2 格震地");
        if(g.depth()>0) {
            int t=v.diveDelay-(clock-v.last);
            String sneak=MinecraftClient.getInstance().options.sneakKey.getBoundKeyLocalizedText().getString();
            lines.add("深海探索者 "+g.depth()+"  水下 "+sneak+"+"+key(3)+" 突进"+(t>0?" · "+((t+19)/20)+"s":""));
        }
        if(g.soul()>0) lines.add("灵魂疾行 "+g.soul()+"  移速 +"+g.speedPercent()+"% · 灵魂残影");
        if(g.frost()>0) lines.add("冰霜行者 "+g.frost()+"  普攻与 "+key(2)+" 冰冻 "+g.frost()+" 秒");
        return lines;
    }
    static void hud(DrawContext d) {
        var c=MinecraftClient.getInstance();
        if(c.player==null || c.options.hudHidden || c.options.debugEnabled) return;
        View v=views.get(c.player.getId());
        if(v==null) return;
        int color=0xff000000|v.a.light;
        var font=c.textRenderer;
        List<String> lines=detail?bonuses(v):List.of();
        int y=9,w=detail?223:170;
        int height=detail?135+lines.size()*11:43;
        for(String line:lines) w=Math.max(w,font.getWidth(line)+14);
        String mode=key(1)+" "+(v.auto?"自主":"手动");
        String title=v.a.name+"  "+Aspect.progress(v.xp);
        w=Math.max(w,font.getWidth(title)+font.getWidth(mode)+24);
        d.getMatrices().push();
        float scale=Math.min(1,Math.min((d.getScaledWindowHeight()-6f)/(height+y),
            (d.getScaledWindowWidth()-7f)/(w+7)));
        d.getMatrices().scale(scale,scale,1);
        d.fill(7,y-3,7+w,y+height,0xb5090e1e);
        d.fill(7,y-3,9,y+height,color);
        d.drawTextWithShadow(font,title,14,y,color);
        d.drawTextWithShadow(font,mode,w-font.getWidth(mode),y,0xffeeeeff);
        d.fill(14,y+14,w-39,y+18,0xff344052);
        d.fill(14,y+14,14+(w-53)*v.sp/100,y+18,color);
        d.drawTextWithShadow(font,"SP "+v.sp,w-34,y+12,0xffcbd7e8);
        for(int i=0;i<4;i++) {
            boolean dive=i==1 && v.gear.depth()>0 && c.player.isSneaking() &&
                c.player.isSubmergedInWater() && !c.player.hasVehicle();
            int cost=dive?0:v.gear.cost(i);
            int t=Math.max(0,(dive?v.diveDelay:v.cd[i])-(clock-v.last));
            String skill=dive?"突进 · 水下沿视线冲刺":v.a.skills[i];
            String s=key(i+2)+" ";
            if(t>0) s+=(t+19)/20+"s  ";
            if(detail) s+=skill+(dive?"  0 SP":"  −"+cost+" SP");
            else if(t==0) s+=skill.substring(0,skill.indexOf(' '));
            d.drawTextWithShadow(font,s,14+(detail?0:i*40),y+27+(detail?i*12:0),
                t>0?0xff929db0:v.sp<cost?0xffdf977e:0xfff3f7ff);
        }
        if(detail) {
            d.drawTextWithShadow(font,"普攻  "+v.a.basic,14,y+76,color);
            d.drawTextWithShadow(font,"回能  近战 +5  自主 +3  击杀 +12  静蹲加速",14,y+88,0xffcbd7e8);
            d.fill(14,y+100,w,y+101,0x66596b86);
            d.drawTextWithShadow(font,lines.isEmpty()?"附魔  暂无联动":"附魔加成 · 同名等级合计",14,y+105,color);
            int row=y+117;
            for(String line:lines) {
                d.drawTextWithShadow(font,line,14,row,0xffd6e8fa);
                row+=11;
            }
            d.drawTextWithShadow(font,key(0)+" 收回   "+key(6)+" 折叠   射程 "+v.a.range+" 格",14,row+3,color);
        }
        d.getMatrices().pop();
    }
}
