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
    int accent;
    int energy(int fallback) {return accent==0?fallback:accent;}
    private int soulAlpha;
    static Identifier atlas;
    static final int[] BOTH={-1,1};
    static final float TAU=MathHelper.PI*2;
    boolean detail=true;
    final MatrixStack m;
    final VertexConsumer out;
    static final int DARK=0x191b32, INK=0x343451, WHITE=0xfff7dc;
    static final int[][] FACES={{4,5,7,6},{1,0,2,3},{0,4,6,2},{5,1,3,7},{2,6,7,3},{0,1,5,4}};
    static final int[] SHADE={255,206,208,233,255,161};

    // One small texture for all six rigs. Top left is a stepped, hand-edged
    // surface, top right is solid white, bottom right is a soft pool of light.
    private static Identifier makeAtlas() {
        NativeImage image=new NativeImage(64,64,false);
        for(int v=0;v<64;v++) for(int u=0;u<64;u++) {
            int x=u/2,y=v/2;
            int value=255;
            if(x<16 && y<16) {
                int d=x+y;
                value=231+((x/3*7+y/2*3)%9)-y/2;
                if(d==7 || d==8 || d==19) value+=10;
                if(x==0 || y==0) value=255;
                if(y==15 || x==15) value=188;
                if(y==14 || x==14) value-=10;
            }
            int opacity=255;
            if(x>=16 && y>=16) {
                float dx=(u-47.5f)/16,dy=(v-47.5f)/16;
                float falloff=Math.max(0,1-dx*dx-dy*dy);
                opacity=(int)(255*falloff*falloff*falloff);
            }
            image.setColor(u,v,(opacity<<24)|value*0x010101);
        }
        return MinecraftClient.getInstance().getTextureManager().registerDynamicTexture("armor_echo",new NativeImageBackedTexture(image));
    }
    Spirit(WorldRenderContext ctx) {
        if(atlas==null) atlas=makeAtlas();
        m=ctx.matrixStack();
        out=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucent(atlas));
    }
    static int tint(int rgb,int k) {
        return (Math.min(255,(rgb>>16&255)*k/255)<<16)
              |(Math.min(255,(rgb>>8&255)*k/255)<<8)
              |Math.min(255,(rgb&255)*k/255);
    }
    // Replay the low-detail rig along the actual path, including turns and
    // strafing. Teleports clear the history and idle poses leave no afterimage.
    void soulTrail(PlayerEntity p,EchoClient.View view,float delta,Runnable model) {
        Vec3d now=p.getLerpedPos(delta);
        int oldAlpha=alpha;
        detail=false;
        for(int n=view.soul==3?4:2;n>=2;n-=2) {
            if(view.trail[n+1]==null) continue;
            Vec3d offset=view.trail[n+1].lerp(view.trail[n],delta).subtract(now);
            double distance=offset.horizontalLengthSquared();
            if(distance<.025 || offset.lengthSquared()>12) continue;
            soulAlpha=(int)((n==4?40:50+view.soul*9)*Math.min(1,distance/.15));
            m.push();
            m.translate(offset.x,offset.y,offset.z);
            model.run();
            m.pop();
        }
        detail=true;
        soulAlpha=0;
        alpha=oldAlpha;
    }
    void vertex(Matrix4f mat,float x,float y,float z,int rgb,int opacity,float u,float v) {
        if(soulAlpha>0) {
            int light=((rgb>>16&255)+(rgb>>8&255)+(rgb&255))/3;
            rgb=(light/3<<16)|((102+light*3/5)<<8)|(155+light/3);
            opacity=opacity*soulAlpha/255;
        }
        out.vertex(mat,x,y,z).color(rgb>>16&255,rgb>>8&255,rgb&255,opacity)
            .texture(u,v).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
            .normal(0,1,0).next();
    }
    void point(Matrix4f mat,float x,float y,float z,int rgb,int opacity) {
        vertex(mat,x,y,z,rgb,opacity,.75f,.25f);
    }
    void box(float x,float y,float z,float w,float h,float d,int rgb) {
        if(alpha<=0 || w<=0 || h<=0 || d<=0) return;
        Matrix4f mat=m.peek().getPositionMatrix();
        for(int f=0;f<6;f++) {
            boolean grain=detail && (f<2?w:f<4?d:w)>=1.8f && (f<4?h:d)>=1.8f;
            int k=SHADE[f], top=tint(rgb,grain?k+18:k),bottom=tint(rgb,grain?k-10:k);
            for(int i=0;i<4;i++) {
                int n=FACES[f][i];
                vertex(mat,x+((n&1)-.5f)*w,y+((n>>1&1)-.5f)*h,z+((n>>2)-.5f)*d,
                    i<2?bottom:top,alpha,grain?(i==1 || i==2?.498f:.002f):.75f,grain?(i<2?.498f:.002f):.25f);
            }
        }
    }
    // A chamfered plate with a raised central face and sloping metal edges.
    void plate(float x,float y,float z,float w,float h,float d,float bevel,int rgb) {
        if(!detail) {box(x,y,z,w,h,d,rgb);return;}
        float cut=Math.min(bevel,Math.min(w,h)*.38f);
        float depth=Math.min(d*.43f,cut);
        box(x,y,z-depth/2,w,h,d-depth,rgb);
        Matrix4f mat=m.peek().getPositionMatrix();
        float z0=z+d/2-depth,z1=z0+depth;
        float x0=x-w/2,x1=x+w/2,y0=y-h/2,y1=y+h/2;
        int top=tint(rgb,278),low=tint(rgb,213);
        vertex(mat,x0+cut,y0+cut,z1,low,alpha,.002f,.498f);
        vertex(mat,x1-cut,y0+cut,z1,low,alpha,.498f,.498f);
        vertex(mat,x1-cut,y1-cut,z1,top,alpha,.498f,.002f);
        vertex(mat,x0+cut,y1-cut,z1,top,alpha,.002f,.002f);
        for(int s:BOTH) {
            float xx=x+s*w/2,yy=y+s*h/2;
            int edge=tint(rgb,s>0?222:168);
            point(mat,xx,y0,z0,edge,alpha);
            point(mat,xx,y1,z0,edge,alpha);
            point(mat,xx-s*cut,y1-cut,z1,top,alpha);
            point(mat,xx-s*cut,y0+cut,z1,low,alpha);
            edge=tint(rgb,s>0?310:142);
            point(mat,x0,yy,z0,edge,alpha);
            point(mat,x1,yy,z0,edge,alpha);
            point(mat,x1-cut,yy-s*cut,z1,edge,alpha);
            point(mat,x0+cut,yy-s*cut,z1,edge,alpha);
        }
    }
    // Thin overlapping light, kept on the same depth-tested layer as the model.
    void glow(float x,float y,float z,float radius,int rgb,int strength) {
        if(!detail || radius<=0 || alpha==0) return;
        rgb=energy(rgb);
        var mat=m.peek().getPositionMatrix();
        int a=alpha*strength/255;
        vertex(mat,x-radius,y-radius,z,rgb,a,.502f,.998f);
        vertex(mat,x+radius,y-radius,z,rgb,a,.998f,.998f);
        vertex(mat,x+radius,y+radius,z,rgb,a,.998f,.502f);
        vertex(mat,x-radius,y+radius,z,rgb,a,.502f,.502f);
    }
    void star(float x,float y,float z,float r,int color) {
        if(r<=0) return;
        var mat=m.peek().getPositionMatrix();
        glow(x,y,z,r*1.5f,color,132);
        for(int i=0;i<4;i++) {
            float dx=(i==0?1:i==1?-1:0)*r,dy=(i==2?1:i==3?-1:0)*r;
            point(mat,x-dy*.13f,y+dx*.13f,z,WHITE,alpha);
            point(mat,x+dx,y+dy,z,color,0);
            point(mat,x+dy*.13f,y-dx*.13f,z,WHITE,alpha);
            point(mat,x,y,z,WHITE,alpha);
        }
    }
    // Closed bands and tapered sweeps share edges, avoiding a box per segment.
    void arc(float radius,float width,int sides,float start,float sweep,int color,boolean taper) {
        if(alpha<=0 || radius<=0 || width<=0 || sweep==0) return;
        var mat=m.peek().getPositionMatrix();
        float u=MathHelper.sin(start),v=MathHelper.cos(start);
        int edge=tint(color,184);
        for(int i=0;i<sides;i++) {
            float q=(i+1f)/sides,a=start+sweep*q;
            float s=MathHelper.sin(a),c=MathHelper.cos(a);
            float w1=taper?width*i/sides:width,w2=taper?width*q:width;
            int a1=taper?alpha*i/sides:alpha,a2=taper?(int)(alpha*q):alpha;
            float r1=radius-w1*.5f,r2=radius-w2*.5f,R1=radius+w1*.5f,R2=radius+w2*.5f;
            point(mat,r1*u,r1*v,0,edge,a1);
            point(mat,r2*s,r2*c,0,edge,a2);
            point(mat,R2*s,R2*c,0,color,a2);
            point(mat,R1*u,R1*v,0,color,a1);
            if(!taper) {
                point(mat,R1*u,R1*v,-width*.4f,edge,alpha);
                point(mat,R2*s,R2*c,-width*.4f,edge,alpha);
                point(mat,R2*s,R2*c,width*.4f,color,alpha);
                point(mat,R1*u,R1*v,width*.4f,color,alpha);
            }
            u=s;v=c;
        }
    }
    void ring(float r,float w,int n,int color,float fraction) {
        arc(r,w,Math.max(1,(int)(n*fraction)),0,TAU*fraction,color,false);
    }
    // Soft-edged streak along local +Z. The two crossed ribbons stay legible
    // edge-on without the cost of a stack of translucent boxes.
    void streak(float length,float radius,int color) {
        if(length<=0 || radius<=0 || alpha<=0) return;
        color=energy(color);
        var mat=m.peek().getPositionMatrix();
        for(int s:BOTH) for(int i=0;i<2;i++) {
            float dx=i==0?s*radius:0,dy=i==1?s*radius:0;
            point(mat,0,0,0,color,alpha);
            point(mat,dx,dy,0,color,0);
            point(mat,dx,dy,length,color,0);
            point(mat,0,0,length,color,alpha);
        }
    }
    void burst(float size,float phase,int count,int color) {
        if(phase<=0 || phase>=1) return;
        int prev=alpha;
        alpha=(int)(prev*(1-phase*phase));
        float r=size*(1-(1-phase)*(1-phase));
        star(0,0,0,size*(1-phase),color);
        var mat=m.peek().getPositionMatrix();
        for(int i=0;i<count;i++) {
            float q=TAU*i/count,dx=MathHelper.sin(q),dy=MathHelper.cos(q);
            float a=r*(.38f+.33f*phase),b=r*(i%2==0?1.23f:.92f);
            float w=size*(1-phase)*.058f;
            point(mat,a*dx,a*dy,0,WHITE,alpha);
            point(mat,a*dx+w*dy,a*dy-w*dx,0,color,alpha);
            point(mat,b*dx,b*dy,0,color,0);
            point(mat,a*dx-w*dy,a*dy+w*dx,0,color,alpha);
        }
        alpha=prev;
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
}
