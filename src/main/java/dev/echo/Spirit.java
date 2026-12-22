package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;

// Each joint has its own local frame. Coordinates are in sixteenths of a block.
class Spirit {
    int alpha=244;
    static Identifier white;
    final MatrixStack m;
    final VertexConsumer out;
    static final int DARK=0x191b32, INK=0x343451, WHITE=0xfff7dc;
    static final int[][] FACES={{4,5,7,6},{1,0,2,3},{0,4,6,2},{5,1,3,7},{2,6,7,3},{0,1,5,4}};
    static final int[] SHADE={238,178,196,216,255,138};
    Spirit(WorldRenderContext ctx) {
        if(white==null) {
            NativeImage image=new NativeImage(1,1,false);
            image.setColor(0,0,-1);
            white=MinecraftClient.getInstance().getTextureManager().registerDynamicTexture("echo",new NativeImageBackedTexture(image));
        }
        m=ctx.matrixStack();
        out=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucent(white));
    }
    void box(float x,float y,float z,float w,float h,float d,int rgb) {
        Matrix4f mat=m.peek().getPositionMatrix();
        for(int f=0;f<6;f++) {
            int k=SHADE[f];
            for(int n:FACES[f]) out.vertex(mat,x+((n&1)-.5f)*w,y+((n>>1&1)-.5f)*h,z+((n>>2)-.5f)*d)
                .color((rgb>>16&255)*k/255,(rgb>>8&255)*k/255,(rgb&255)*k/255,alpha)
                .texture(.5f,.5f).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                .normal(0,1,0).next();
        }
    }
    void joint(float x,float y,float z,float angle) {
        m.push();
        m.translate(x,y,z);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
    }
    void gem(float x,float y,float z,float size,int color) {
        joint(x,y,z,45);
        box(0,0,0,size,size,size*.6f,color);
        m.pop();
    }
    static void fists(WorldRenderContext ctx,EchoClient.View v,float age) {
        if(v.action!=0 || age<0 || age>13 || v.a.range>6) return;
        var target=ctx.world().getEntityById(v.target);
        if(target==null || MinecraftClient.getInstance().player.getRotationVec(1).dotProduct(
                target.getPos().subtract(ctx.camera().getPos()))<0) return;
        Spirit s=new Spirit(ctx);
        var m=s.m;
        m.push();
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180-ctx.camera().getYaw()));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-ctx.camera().getPitch()));
        for(int side:new int[]{-1,1}) {
            float t=Math.max(0,MathHelper.sin(age*.96f)*side);
            m.push();
            m.translate(side*(.67-.29*t),-.41+.24*t,-.79-.64*t);
            m.scale(.047f,.047f,.047f);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side*23));
            s.box(0,0,0,7,6,8,v.a.shell);
            s.box(0,0,2,7.2f,6.2f,1,v.a.light);
            s.gem(0,0,4.1f,3.1f,DARK);
            s.gem(0,0,5.2f,2,v.a.light);
            for(int j=-1;j<=1;j++) s.box(j*2,2,-4,1.85f,3,2,INK);
            m.pop();
        }
        m.pop();
    }
    static void pulse(WorldRenderContext ctx,Vec3d pos,EchoClient.View v,float age) {
        if(v.action!=3 || age<0 || age>20) return;
        Spirit s=new Spirit(ctx);
        var m=s.m;
        m.push();
        m.translate(pos.x,pos.y+.13,pos.z);
        float radius=.9f+age*.24f;
        float h=MathHelper.sin(age*.157f);
        for(int j=0;j<32;j++) {
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(11.25f));
            s.box(0,0,radius,.17f*radius,.065f*h,.075f,v.a.light);
            if(j%4==0) {
                s.box(0,.6f*h,radius,.048f,1.2f*h,.048f,v.a.light);
                s.gem(0,1.28f*h,radius,.17f*h,WHITE);
            }
        }
        m.pop();
    }
    static void draw(WorldRenderContext ctx,PlayerEntity p,Vec3d pos,EchoClient.View v,float time) {
        Spirit s=new Spirit(ctx);
        var m=s.m;
        float age=time-v.start;
        float yaw=p.getYaw(ctx.tickDelta());
        float swing=age<13 && v.action<4 ? MathHelper.sin(Math.max(0,age)*.24f):0;
        Vec3d origin=pos.add(new Vec3d(-1.34,1.76+.065*Math.sin(time*.12),-.54).rotateY(-yaw*MathHelper.RADIANS_PER_DEGREE));
        var target=ctx.world().getEntityById(v.target);
        if(swing>0 && v.action==0 && target!=null) {
            Vec3d delta=target.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos()).subtract(origin);
            yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
            if(v.a.range<=6) origin=origin.add(delta.normalize().multiply(Math.min(3,Math.max(0,delta.length()-1))*swing));
        }
        m.push();
        m.translate(origin.x,origin.y,origin.z);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        float scale=(v.action==4?MathHelper.clamp(age/9,.02f,1):1)/13f;
        m.scale(scale,scale,scale);
        s.body(v,time,swing,age);
        m.pop();
    }
    void body(EchoClient.View v,float time,float swing,float age) {
        Aspect a=v.a;
        int l=a.light,c=a.shell,rank=Aspect.tier(v.xp);
        boolean iron=a==Aspect.IRON;
        float wave=MathHelper.sin(time*.12f);
        // Broken aureole and rotating rank marks.
        int count=a==Aspect.GOLD?24:12;
        for(int i=0;i<count;i++) {
            joint(0,5,-5,i*360f/count+time*(v.auto?2:1));
            float r=10+rank+2*swing;
            box(0,r,0,count==24?2.45f:3,.42f,.5f,i%3==0?WHITE:l);
            if(i%3==0) gem(0,r+1.5f,0,1+rank*.35f,l);
            m.pop();
        }
        box(0,0,0,8,9,4,DARK);
        box(0,2,0,iron?12:10,4,5,c);
        box(0,-4,0,7,1,4.6f,c);
        gem(0,1,3,3.5f,INK);
        gem(0,1,4,2.1f,l);
        gem(0,1,4.7f,.85f,WHITE);
        for(int k=0;k<3;k++) box(0,-1.5f-k,2.1f,5-k,.4f,.4f,l);
        // Floating lower plates and fading trail.
        for(int k=0;k<4;k++) {
            joint(0,-6-k*2.6f,-k*.8f,0);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time*2+k*22));
            box(0,0,0,5-k,1.5f-k*.23f,5-k,k%2==0?c:l);
            m.pop();
        }
        box(0,7,0,6,6,5.5f,c);
        box(0,6.7f,2.8f,5.3f,4,1,DARK);
        box(0,9,2.8f,6.6f,1,1.5f,c);
        gem(0,9,3.7f,1.35f,l);
        if(iron) box(0,6.2f,3.7f,1.1f,2.8f,1.1f,c);
        if(a==Aspect.LEAF) {
            box(0,10,0,7,1.8f,6,0x19564d);
            box(0,4.6f,1,8,2,6,0x22866c);
            box(0,-1,-3,8,12,1,0x19564d);
        }
        for(int side:new int[]{-1,1}) {
            box(side*1.55f,7.3f,3.38f,1.85f,.65f,.3f,l);
            joint(side*3,8,0,-side*23);
            box(0,0,0,1.35f,5,3,INK);
            if(!iron) box(0,3,0,1,4,1.5f,l);
            if(a==Aspect.ASH) box(0,5,-1,2,4,3,c);
            if(a==Aspect.GOLD) box(-side*2,3,0,1,4,2,c);
            m.pop();
            joint(side*3,-5,0,side*(14+wave*3));
            box(0,-2,0,2.5f,6,4,c);
            box(0,-4,2,2.6f,.7f,.5f,l);
            m.pop();
            // Material-specific back ornaments.
            for(int j=0;j<3;j++) {
                joint(side*(6+j*2),3-j*2,-4,-side*(26+12*j+wave*4));
                if(a==Aspect.GEM || a==Aspect.LEAF || a==Aspect.GOLD) {
                    box(0,3,0,1.8f,10-j,1.6f,c);
                    box(0,8-j*.5f,0,1.3f,2,1.2f,l);
                } else if(a==Aspect.CHAIN) {
                    for(int n=0;n<6;n++) {
                        float y=-2*n;
                        box(-.8f,y,0,.4f,2,.6f,c);
                        box(.8f,y,0,.4f,2,.6f,c);
                        box(0,y+1,0,2,.4f,.6f,l);
                    }
                } else if(a==Aspect.ASH) gem(0,3+wave,0,3-j*.5f,j==0?l:c);
                m.pop();
            }
            float strike=v.action==0 && iron && age<13?
                Math.max(0,MathHelper.sin(age*.98f)*side):swing;
            joint(side*(iron?8:7),2,0,side*(12+wave*3+strike*8));
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-16-strike*(v.action==3?127:78)));
            box(0,-2,0,3.4f,7,3.4f,INK);
            box(0,0,0,iron?6:5,3.8f,6,c);
            box(0,.6f,0,iron?6.3f:5.3f,.55f,6.3f,l);
            gem(0,0,3.2f,1.65f,l);
            m.translate(0,-4,0);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-20+strike*16));
            float width=iron?6:4;
            box(0,-2,0,width,5,width,c);
            box(0,-3,0,width+.3f,.75f,width+.3f,l);
            box(0,-5,0,width-.4f,2.6f,width-.4f,DARK);
            for(int j=-1;j<=1;j++) box(j*width*.29f,-6,1,width*.24f,1.5f,2,c);
            if(iron) {
                box(side,-1,width/2+.1f,.65f,4,.3f,0x549752);
                gem(side*1.65f,-1,width/2+.2f,1,0x80c363);
            }
            if(rank>0) gem(0,-1,width/2+.3f,rank,l);
            m.pop();
        }
    }
}
