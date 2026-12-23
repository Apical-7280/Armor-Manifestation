package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import org.joml.Quaternionf;

// Five independent rigs. Model space is in sixteenths, world effects in blocks.
final class Manifest extends Spirit {
    final WorldRenderContext ctx;
    static final int[] BOTH={-1,1};
    static final int MINT=0x76ffc4, PINE=0x175646, HIDE=0x98532e, COPPER=0xe69448,
        SILVER=0xb4bccd, NIGHT=0x282438, LILAC=0xb98aff, SUN=0xffbc29, IVORY=0xfff1c3,
        WINE=0x8b203d, ICE=0x8fffff, SEA=0x157ac4, BLUE=0x153475, LAVA=0xff5522,
        HOT=0xffbf39, BASALT=0x452e49;
    float t,age,z,x,c,v,fade;
    int slot,light,rank;
    Manifest(WorldRenderContext ctx) {super(ctx);this.ctx=ctx;}
    float sin(float a){return MathHelper.sin(a);}
    float cos(float a){return MathHelper.cos(a);}
    float ramp(float a,float b){return IronSpirit.ramp(age,a,b);}
    void pitch(float a){m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(a));}
    void yaw(float a){m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(a));}
    void pop(){m.pop();}
    void rod(float a,float b,float d,float e,float f,float g,float w,int color) {
        float dx=e-a,dy=f-b,dz=g-d;
        float len=MathHelper.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<.001f) return;
        m.push();m.translate(a,b,d);
        m.multiply(new Quaternionf().rotationTo(0,0,1,dx/len,dy/len,dz/len));
        box(0,0,len/2,w,w,len,color);
        pop();
    }
    // Square bipyramid with four separately lit facets per end.
    void shard(float a,float b,float d,float w,float h,int color) {
        var mat=m.peek().getPositionMatrix();
        for(int s:BOTH) for(int j=0;j<4;j++) {
            int k=(s==1?240:182)-j*20;
            for(int n=0;n<4;n++) {
                float q=(j+(n==1?1:0))*1.5707963f;
                out.vertex(mat,a+(n<2?cos(q)*w:0),b+(n<2?0:h*s),d+(n<2?sin(q)*w:0))
                    .color((color>>16&255)*k/255,(color>>8&255)*k/255,(color&255)*k/255,alpha)
                    .texture(.5f,.5f).overlay(655360).light(15728880).normal(0,1,0).next();
            }
        }
    }
    void ring(float r,float w,int n,int color,float fraction) {
        m.push();
        for(int i=0;i<n*fraction;i++) {
            box(0,r,0,6.36f*r/n,w,w,color);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(360f/n));
        }
        pop();
    }
    void floor(float r,float y,float w,int color) {
        joint(0,y,0,0);pitch(90);ring(r,w,36,color,1);pop();
    }
    void draw(PlayerEntity p,Vec3d pos,EchoClient.View state,float time,boolean first) {
        age=Math.max(0,time-state.start);t=time;slot=state.action;
        if(state.basic) age*=1.6f;
        light=state.a.light;rank=Aspect.tier(state.xp);
        float end=switch(slot){case 0->14;case 1->19;case 2->25;default->32;};
        fade=1-ramp(end*.55f,end);
        float power=ramp(0,slot==3?9:3)*fade;
        z=slot==0?power:0;x=slot==1?power:0;c=slot==2?power:0;v=slot==3?power:0;
        float angle=p.getYaw(ctx.tickDelta());
        Vec3d anchor=pos.add(new Vec3d(-1.64,1.84+.07*sin(t*.13f),-.56).rotateY(-angle*MathHelper.RADIANS_PER_DEGREE));
        var target=ctx.world().getEntityById(state.target);
        float facing=angle;
        if(z>0 && target!=null) {
            var dir=target.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos()).subtract(anchor);
            facing=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
            if(state.a==Aspect.ASH) anchor=anchor.add(dir.normalize().multiply(Math.max(0,dir.length()-1.8)*z));
        }
        if(fade>0) effects(pos,anchor,angle,state,first);
        alpha=255;
        if(first) {
            if(!state.basic && slot<4 && power>0 && (z==0 || target==null ||
               p.getRotationVec(1).dotProduct(target.getPos().subtract(p.getPos()))>0)) hands(state.a,power);
            return;
        }
        float grow=slot==4?ramp(-1,12):1;
        m.push();m.translate(anchor.x,anchor.y,anchor.z);
        if(slot==4) {
            float appear=1-grow;
            switch(state.a) {
                case LEAF -> {m.translate(0,appear*1.2,-2*appear);pitch(50*appear);}
                case CHAIN -> {m.translate(0,3*appear,0);yaw(50*appear);}
                case GOLD -> {m.translate(0,-1.6*appear,0);yaw(180*appear);}
                case GEM -> yaw(340*appear);
                case ASH -> {m.translate(0,-2*appear,0);pitch(65*appear);}
                default -> {}
            }
        }
        yaw(-facing);
        float scale=grow/15;
        m.scale(scale,scale,scale);
        switch(state.a) {
            case LEAF -> ranger();
            case CHAIN -> jailer();
            case GOLD -> oracle();
            case GEM -> prism();
            case ASH -> titan();
            default -> {}
        }
        pop();
    }

    // Stag mask, asymmetrical mantle, laced boots and a recurved longbow.
    void bow(float pull) {
        for(int s:BOTH) {
            rod(0,0,0,0,s*7,2,1.5f,HIDE);
            rod(0,s*7,2,0,s*12,-1,1.1f,COPPER);
            rod(0,s*12,-1,0,s*13,1,.8f,MINT);
            rod(0,s*12,-1,0,0,-2-8*pull,.21f,MINT);
            gem(0,s*7,2,1.7f,MINT);
        }
        box(0,0,0,2,4,2,PINE);
        rod(0,0,-2-8*pull,0,0,10-8*pull,.55f,IVORY);
        joint(0,0,10-8*pull,0);pitch(90);shard(0,0,0,1.3f,3,MINT);pop();
    }
    void ranger() {
        pitch(6+37*x-11*v);
        yaw(18*z);
        box(0,0,0,7,12,4,HIDE);
        for(int i=0;i<3;i++) box(0,-2-i*2,0,7.6f,1,4.6f,i==2?COPPER:0x613625);
        joint(0,0,2.6f,-35);box(0,0,0,1.55f,12,.5f,0x482b26);pop();
        box(0,5,0,10,3,7,PINE);
        gem(0,5,4,2,COPPER);gem(0,5,4.8f,1.2f,MINT);
        joint(0,9,0,0);pitch(-22*c);
        box(0,0,0,8,7,7,0x254936);
        box(0,3,0,6,2,6,PINE);
        box(0,-.5f,3.5f,6,5,1,DARK);
        shard(0,-.8f,4.8f,1.1f,2.5f,IVORY);
        for(int s:BOTH) {
            joint(s*2,0,4.3f,s*18);
            box(0,0,0,2.5f,.8f,.6f,MINT);
            box(0,1,0,3.4f,1,1,IVORY);
            pop();
            rod(s*3,2,0,s*7,6,0,1.2f,COPPER);
            rod(s*7,6,0,s*7,10+rank,0,1,IVORY);
            rod(s*5,4,0,s*4,8,0,.85f,IVORY);
            rod(s*7,6,0,s*10,8,0,.8f,IVORY);
            gem(s*7,10+rank,0,1,MINT);
        }
        pop();
        for(int s:BOTH) {
            joint(s*2,-6,0,s*(8+v*13));
            pitch(s*(16+42*x)+10*sin(t*.12f));
            box(0,-3,0,3.3f,6,3,NIGHT);
            m.translate(0,-5,0);pitch(28+s*15);
            box(0,-3,0,3.6f,7,4,HIDE);
            box(0,-6,1,3.8f,2,6,0x482b26);
            for(int j=0;j<3;j++) box(0,-1-j*1.4f,2,3.7f,.48f,.4f,COPPER);
            pop();
            for(int j=0;j<5;j++) {
                joint(s*(3+j),4-j*1.5f,-3,s*(36+v*56+x*38+sin(t*.14f+j)*6));
                pitch(16+x*56);
                shard(0,-6,0,2.1f,9-j*.8f,j%2==0?PINE:0x489044);
                rod(0,0,1,0,-12+j,0,.36f,MINT);
                pop();
            }
        }
        float pull=z*(1-ramp(4,7));
        float bx=-8+z*5,by=1+z*3+v*8,bz=5+z*7;
        rod(-4,3,0,bx,by,bz,2.7f,HIDE);
        rod(4,3,0,7+pull*2,1,1,2.8f,HIDE);
        rod(7+pull*2,1,1,5-6*z+2*v,-3+7*z+10*c+14*v,4,2.4f,PINE);
        joint(bx,by,bz,18-18*z+60*x-35*v);yaw(-32+32*z);bow(pull);pop();
        if(c>0) {joint(0,9,6,t*3);ring(5*c,.35f,20,MINT,1);pop();}
    }

    void link(float w,int color) {
        for(int s:BOTH) {
            box(s*w,0,0,w*.55f,w*3.25f,w*.6f,color);
            box(0,s*w*1.45f,0,w*2,w*.56f,w*.6f,color);
        }
    }
    void hook(int s) {
        box(0,0,0,4,6,4,NIGHT);
        for(int i=-1;i<=1;i++) box(0,i*2,0,4.5f,.65f,4.5f,i==0?LILAC:SILVER);
        rod(0,-2,0,0,-8,0,1.8f,SILVER);
        rod(0,-8,0,-s*4,-10,0,1.6f,SILVER);
        rod(-s*4,-10,0,-s*6,-7,0,1.45f,SILVER);
        shard(-s*6,-6,0,1.2f,3,LILAC);
    }
    void jailer() {
        // Suspended cage with a captive wisp and a train of broken links.
        yaw(9*sin(t*.09f)+25*z);
        box(0,7,0,9,3,7,NIGHT);
        box(0,10,0,7,5,6,INK);
        box(0,13,0,8,1,7,SILVER);
        for(int j=-2;j<=2;j++) box(j*1.45f,9,3.3f,.75f,6,.9f,SILVER);
        box(0,10,3.9f,6,.6f,.45f,LILAC);
        gem(0,13,3.8f,2.2f,NIGHT);gem(0,13,4.6f,1.3f,LILAC);
        for(int j=-1;j<=1;j++) box(j*3,-5,4.7f,1,2.6f,.85f,SILVER);
        joint(0,16,0,0);link(1.8f,SILVER);pop();
        for(int s:BOTH) {
            box(0,s*5,0,13,2,9,NIGHT);
            box(0,s*5,0,13.4f,.65f,9.4f,LILAC);
            for(int j=0;j<3;j++) {
                box(s*(1+j*2),0,4,.55f,9,.55f,SILVER);
                box(s*6,0,-j*3+3,.6f,9,.6f,INK);
            }
            joint(s*6,5,0,-s*22);
            box(0,0,0,5,4,8,INK);
            for(int i=0;i<3;i++) shard(s*(i-1)*2,2,0,1.2f,3+i,SILVER);
            pop();
            for(int j=0;j<5;j++) {
                joint(s*(3+sin(t*.1f+j*.42f)*(2+v*3)),-7-j*3,0,s*12);
                yaw(j%2==0?0:67);link(1.45f,j==4?LILAC:SILVER);pop();
            }
            float reach=s<0?z:0;
            for(int j=1;j<=6;j++) {
                float q=j/6f;
                joint(s*(7+q*(9+5*c-7*reach)),4+q*(-5+12*v-5*x)-sin(q*3.14f)*(4-3*reach),q*(3+17*reach),s*70);
                yaw(j%2*65);link(1.18f,j%2==0?SILVER:LILAC);pop();
            }
            joint(s*(16+5*c-7*reach),-1+12*v-5*x,3+17*reach,s*(18+55*c+110*v+sin(t*.1f)*9));
            pitch(-94*reach);hook(s);pop();
        }
        joint(0,sin(t*.15f),0,0);yaw(t*3);shard(0,0,0,3.8f,4.6f,LILAC);pop();
        gem(0,-5,5,3,0x7853a4);gem(0,-5,6,1.7f,IVORY);
    }

    void tome(float open) {
        for(int s:BOTH) {
            joint(0,0,0,0);yaw(s*(55-38*open));
            box(s*3,0,0,6,8,1,WINE);
            box(s*3,0,.7f,5.5f,7,.6f,IVORY);
            for(int j=-2;j<=2;j++) box(s*3,j,1.1f,j==2?2:4,.28f,.2f,SUN);
            pop();
        }
        box(0,0,0,.8f,9,1.5f,SUN);
    }
    void oracle() {
        // Six independent arms fold around a turning solar calendar.
        joint(0,6,-5,t*(1+v*3));
        ring(12+v*3,.78f,36,SUN,1);ring(10,.34f,32,IVORY,1);
        for(int i=0;i<16;i++) {
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(22.5f));
            shard(0,13+v*3,0,1,i%2==0?4+rank:2,i%2==0?SUN:IVORY);
        }
        pop();
        box(0,1,0,6,11,5,WINE);
        for(int i=0;i<6;i++) {
            joint(0,-5-i*2,0,0);yaw(sin(t*.09f+i*.3f)*6);
            box(0,0,0,7+i*1.65f,2.2f,6+i*.9f,i==5?SUN:IVORY);
            box(0,0,3+i*.45f,3,2.3f,.6f,WINE);
            pop();
        }
        box(0,5,0,9,3,7,SUN);gem(0,3,3.8f,3,SUN);gem(0,3,5,1.6f,WINE);
        box(0,9,0,6,6,5,0x663329);
        box(0,11,0,8,2,7,SUN);
        for(int j=-2;j<=2;j++) shard(j*1.6f,12,2,.96f,6-Math.abs(j),j%2==0?SUN:IVORY);
        gem(0,11,3.9f,1.7f,WINE);
        for(int s:BOTH) {
            box(s*1.5f,9,2.6f,1.7f,.42f,.32f,IVORY);
            box(s*3.6f,7,1,1,6,1.6f,SUN);
            for(int i=0;i<3;i++) {
                float gesture=i==0?x:i==1?c:z;
                joint(s*3,4-i*2,-2+i*1.7f,s*(53-i*31+9*sin(t*.09f+i)+gesture*48+v*46));
                pitch(-20*gesture);
                box(s*3,0,0,6,2.3f,2.4f,IVORY);
                box(s*5,0,0,1.6f,3,3,SUN);
                joint(s*6,0,0,s*(24-i*13+gesture*35));
                box(s*2.4f,0,0,5,1.8f,2,WINE);
                box(s*4.5f,0,0,1,2.6f,2.6f,SUN);
                gem(s*6,0,0,2.45f,SUN);
                shard(s*7,2,0,1+gesture+v,2+gesture*2+v*2,IVORY);
                pop();pop();
            }
        }
        joint(0,-4+sin(t*.12f)+4*v+3*z,7,0);pitch(-24+17*c);tome(.7f+.3f*v);pop();
    }
    void barrel(float power) {
        for(int j=0;j<4;j++) {
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90));
            box(0,2+power,1,2,1.4f,11,BLUE);
            box(0,2.8f+power,3,1.45f,.5f,10,ICE);
            shard(0,2+power,7,1.4f,1.7f,SEA);
        }
        box(0,0,1,1.6f,1.6f,14,WHITE);
        for(int j=0;j<3;j++) {
            joint(0,0,j*4,t*(j+1)*3);ring(3.8f+power,.4f,6,ICE,1);pop();
        }
    }
    void prism() {
        // Disconnected faceted limbs and two articulated banks of crystal vanes.
        joint(0,0,0,0);yaw(45+10*sin(t*.08f));
        shard(0,1,0,6,8,BLUE);shard(0,-8,0,3.6f,4,SEA);
        shard(0,10,0,4.6f,6,ICE);pop();
        box(0,10,3.9f,6.6f,1.8f,1.4f,BLUE);
        box(0,10,4.7f,5,.4f,.3f,WHITE);
        gem(0,10,4.9f,1.3f,ICE);
        joint(0,1,5,t*2);ring(3.4f,.68f,6,ICE,1);gem(0,0,0,2.9f,WHITE);pop();
        for(int s:BOTH) {
            joint(s*3,-9,0,s*(12+v*27));
            shard(0,-3,0,2.1f,4,BLUE);shard(0,-9,0,1.6f,5,ICE);pop();
            joint(s*3,10,0,-s*32);shard(0,3,0,1,5,SEA);pop();
            for(int j=0;j<5;j++) {
                joint(s*5,3,-3,s*(-32-j*31+13*sin(t*.08f+j)+v*19+x*40));
                pitch(c*74);
                float h=7+v*4-j*.75f;
                shard(0,h+2,0,2.2f,h,j%2==0?SEA:ICE);
                shard(0,h*2+2,0,1.2f,2+rank,WHITE);
                box(0,h,1.4f,.42f,h*1.8f,.38f,ICE);
                pop();
            }
        }
        joint(-7,2,1,17);pitch(-55*z-18*v);shard(0,-2,0,2.7f,5,SEA);pop();
        joint(-8,-3+6*z+3*x,6,0);pitch(22-22*z-22*x-65*v);barrel(z+x+v);pop();
        joint(7,2,0,24+64*c);shard(0,-3,0,2.6f,5,SEA);
        shard(0,-10,0,2.1f,4,ICE);pop();
        joint(8,-4+6*c,6,t*2);ring(3+4*c,.65f,6,ICE,1);pop();
    }

    void sword() {
        box(0,-2,0,1.5f,10,1.5f,NIGHT);
        for(int j=0;j<4;j++) box(0,-j*2,0,1.75f,.6f,1.75f,COPPER);
        box(0,3,0,10,2,3,BASALT);
        gem(0,3,2,2.5f,LAVA);
        box(0,13,0,5,18,2.2f,NIGHT);
        for(int s:BOTH) {
            rod(s*4,3,0,s*6,6,0,1.4f,LAVA);
            box(s*2.5f,13,0,.7f,18,2.6f,LAVA);
            rod(s*2.4f,22,0,0,26,0,1,HOT);
        }
        for(int j=0;j<4;j++) gem(0,7+j*4,1.15f,1.75f,j%2==0?LAVA:HOT);
        shard(0,22,0,2.4f,4,BASALT);
    }
    void titan() {
        float slash=(ramp(0,4)*55-ramp(4,9)*138)*fade;
        yaw(-20*z+38*x-16*v);
        box(0,-1,0,12,15,7,NIGHT);
        box(0,-7,0,14,2,9,COPPER);
        box(0,9,0,7,8,6,BASALT);
        box(0,9,3,6,5,1,NIGHT);
        box(0,9,4,1,6,1,LAVA);box(0,10,4,6,.7f,.6f,HOT);
        for(int s:BOTH) {
            rod(s*3,10,0,s*8,14,0,2.5f,NIGHT);
            rod(s*8,14,0,s*7,19,0,1.75f,LAVA);
            shard(s*7,19,0,1,2,HOT);
            joint(s*6,3,0,-s*21);
            box(0,0,0,8,6,10,BASALT);
            for(int i=0;i<3;i++) shard(s*(i-1)*2.6f,4,0,1.65f,4+i,i==1?LAVA:NIGHT);
            pop();
            for(int j=0;j<4;j++) {
                joint(s*3,3-j*2.15f,4,s*24);
                box(0,0,0,6,1.65f,2.3f,BASALT);
                box(0,-.88f,0,5,.4f,2,LAVA);pop();
                joint(s*(3+j*2),1,-4,s*(11+j*7+v*28));
                pitch(18+sin(t*.16f+j)*9);
                shard(0,-9,0,2.6f,13-j,j%2==0?0x6c1926:0xa73120);pop();
            }
            joint(s*4,-9,0,s*15);
            box(0,-4,0,5,8,5,NIGHT);box(0,-9,0,5,6,6,BASALT);
            box(0,-12,1,5,3,7,NIGHT);box(0,-11,0,5.3f,.6f,6.3f,LAVA);
            gem(0,-7,3,3,COPPER);pop();
        }
        shard(0,0,6,2+v,5+v,HOT);
        rod(8,2,0,10,-4+8*c,5,4,BASALT);
        box(10,-5+8*c,5,5,5,5,NIGHT);
        joint(10,-1+8*c,6,t*6);shard(0,0,0,2+c,3+2*c,LAVA);pop();
        float strike=slot==0||slot==1?slash:0;
        joint(-9,2,2,26+strike*.3f);
        pitch(-40-50*z-72*x-105*v);
        box(0,-4,0,4,9,5,BASALT);box(0,-8,0,5,5,5,NIGHT);
        m.translate(0,-8,0);pitch(40+50*z+72*x+105*v);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(6+strike-42*v));
        pitch(10+40*z);sword();pop();
        for(int j=0;j<10;j++) {
            float h=(t*.42f+j*3.7f)%21;
            shard(12*sin(j*4),h-10,-5,1-h/23,2-h/14,j%2==0?LAVA:HOT);
        }
    }

    void hands(Aspect a,float power) {
        m.push();yaw(180-ctx.camera().getYaw());pitch(-ctx.camera().getPitch());
        m.translate(0,-.72f*(1-power),0);
        switch(a) {
            case LEAF -> {
                m.translate(-.46,-.18,-1.05);yaw(157);pitch(8);
                m.scale(.044f,.044f,.044f);bow(z*(1-ramp(4,7)));
            }
            case CHAIN -> {
                for(int s:BOTH) {
                    joint(s*(.72f-.13f*power),-.16f,-1,s*30);
                    pitch(12+70*z-24*x);m.scale(.041f,.041f,.041f);hook(s);pop();
                }
            }
            case GOLD -> {
                m.translate(0,-.46,-.92);pitch(-30);
                m.scale(.045f,.045f,.045f);tome(power);
            }
            case GEM -> {
                m.translate(.53,-.27,-1.12);yaw(163);pitch(-12);
                m.scale(.05f,.05f,.05f);barrel(power);
            }
            case ASH -> {
                m.translate(.62,-.45,-1.16);
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-18+power*(ramp(3,9)*84-20)));
                pitch(-24);m.scale(.046f,.046f,.046f);sword();
            }
            default -> {}
        }
        pop();
    }

    void effects(Vec3d pos,Vec3d anchor,float angle,EchoClient.View state,boolean first) {
        alpha=(int)(220*fade);
        float u=ramp(0,slot==3?24:13);
        m.push();m.translate(pos.x,pos.y,pos.z);yaw(-angle);
        if(slot==4) {
            floor(.5f+u*1.6f,.1f,.04f,light);
            for(int j=0;j<12;j++) {
                yaw(30);shard(0,(age*.13f+j*.3f)%2.6f,1.4f,.05f,.22f,light);
            }
        } else switch(state.a) {
            case LEAF -> {
                if(slot==1) for(int s:BOTH) for(int i=0;i<6;i++)
                    rod(s*.6f,.4f+.16f*i,0,s*(1+i*.15f),.3f+i*.18f,-5*x,.03f,i%2==0?MINT:IVORY);
                if(slot==2) floor(.4f+7*u,.22f,.055f,MINT);
                if(slot==3) {
                    for(int j=0;j<12;j++) {
                        yaw(30);
                        joint(0,.05f,1.6f,0);pitch(15+60*u);
                        shard(0,1.05f*v,0,.46f*v,1.25f*v,j%2==0?MINT:PINE);pop();
                    }
                    for(int j=0;j<32;j++) {
                        yaw(137.5f+t*.014f);
                        joint(0,(age*.11f+j*.31f)%3.5f,1.4f+j%5*.52f,t*5+j);
                        shard(0,0,0,.092f,.23f,j%2==0?MINT:IVORY);pop();
                    }
                }
            }
            case GOLD -> {
                if(slot>0) {
                    float r=slot==3?3.4f:1.6f;
                    floor(r,.08f,.06f,SUN);
                    yaw(t*2);
                    for(int j=0;j<12;j++) {
                        yaw(30);
                        if(slot==1) {
                            float h=(age*.15f+j*.54f)%2.8f;
                            for(int s:BOTH) rod(0,h,1.45f,s*.19f,h-.19f,1.45f,.055f,IVORY);
                        } else if(slot==2) {
                            joint(0,1.12f,r,0);ring(.5f*c,.047f,6,SUN,1);
                            gem(0,0,0,.16f,WHITE);pop();
                        } else {
                            float h=v*(2.9f+.5f*sin(j+t*.18f));
                            box(0,h/2,r,.065f,h,.065f,IVORY);
                            shard(0,h,r,.2f,.5f,SUN);
                        }
                    }
                    if(slot==3) {
                        floor(r*.68f,.12f,.05f,IVORY);
                        floor(r,3.5f*v,.04f,SUN);
                    }
                }
            }
            case CHAIN -> {
                if(slot==2) for(int j=0;j<54;j++) {
                    yaw(360f/54);joint(0,.72f,.7f+5*u,90);yaw(j%2*60);link(.06f+.18f*u,j%2==0?LILAC:SILVER);pop();
                }
            }
            case GEM -> {
                if(slot==2) {
                    yaw(t*2);
                    for(int j=0;j<8;j++) {
                        yaw(45);joint(0,1.12f,1.65f,0);
                        ring(.78f*c,.066f,6,ICE,1);
                        shard(0,0,0,.14f,.46f,SEA);pop();
                    }
                }
                if(slot==3) {
                    yaw(t*3);
                    for(int j=0;j<8;j++) {
                        yaw(45);shard(0,3.6f*v,2.45f,.29f,.74f,j%2==0?ICE:SEA);
                    }
                }
            }
            case ASH -> {
                if(slot==0 || slot==1) {
                    joint(0,1,0,-32+22*x);pitch(90);
                    for(int i=0;i<26;i++) {
                        float q=-1.1f+i*.09f;
                        float r=(slot==0?2:4)*(.55f+.6f*u);
                        rod(r*sin(q),r*cos(q),0,r*sin(q+.09f),r*cos(q+.09f),0,.06f+.11f*x,i%3==0?HOT:LAVA);
                    }
                    pop();
                }
                if(slot==2) for(int j=0;j<18;j++) {
                    yaw(20);shard(0,(t*.17f+j*.4f)%2.3f,1.3f,.12f,.44f,LAVA);
                }
                if(slot==3) {
                    floor(.8f+5.8f*u,.12f,.105f,HOT);
                    for(int i=0;i<16;i++) {
                        yaw(22.5f);
                        float h=v*(2.2f+.6f*sin(i*7));
                        joint(0,0,1.5f,0);pitch(25+45*u);
                        shard(0,h,0,.54f,h,i%2==0?LAVA:BASALT);
                        shard(0,1.9f*h,0,.23f,.75f*v,HOT);pop();
                        box(0,.09f,3,.09f,.08f,5*v,LAVA);
                    }
                }
            }
            default -> {}
        }
        pop();
        if(slot==4) return;
        float lateral=switch(state.a){case LEAF->.46f;case GOLD->0;default->-.52f;};
        Vec3d muzzle=first?new Vec3d(lateral,state.a==Aspect.GOLD?1.19:1.4,1.12)
            .rotateY(-angle*MathHelper.RADIANS_PER_DEGREE).add(pos):anchor;
        int[] ids=slot==0?new int[]{state.target}:state.marks;
        Vec3d previous=muzzle;
        for(int id:ids) {
            var enemy=ctx.world().getEntityById(id);
            if(enemy==null) continue;
            var mid=enemy.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos()).add(0,enemy.getHeight()*.5,0);
            if(slot==0 && state.a!=Aspect.ASH || state.a==Aspect.GEM && slot==1) {
                var dir=mid.subtract(previous);
                float len=(float)dir.length();
                if(len>.02f) {
                    m.push();m.translate(previous.x,previous.y,previous.z);
                    m.multiply(new Quaternionf().rotationTo(0,0,1,(float)dir.x/len,(float)dir.y/len,(float)dir.z/len));
                    if(state.a==Aspect.CHAIN) {
                        int n=MathHelper.clamp((int)(len*4),1,40);
                        for(int i=0;i<n;i++) {
                            joint(0,0,len*i/n,i%2*80);pitch(90);link(.086f,i%2==0?SILVER:LILAC);pop();
                        }
                    } else {
                        box(0,0,len/2,.047f,.047f,len,light);
                        joint(0,0,len*ramp(0,6),age*18);
                        ring(.22f,.032f,state.a==Aspect.GEM?6:12,WHITE,1);pop();
                    }
                    pop();
                }
                previous=mid;
            }
            m.push();m.translate(mid.x,mid.y,mid.z);
            if(state.a==Aspect.CHAIN && slot!=2) {
                yaw(t*3);
                int count=slot==3?8:4;
                for(int j=0;j<count;j++) {
                    yaw(360f/count);
                    if(slot==3) {
                        box(0,0,.88f,.065f,3*v,.065f,LILAC);
                        shard(0,1.5f*v,.88f,.13f,.42f,SILVER);
                    }
                }
                for(int i=0;i<20;i++) {
                    yaw(18);
                    joint(0,.16f*sin(i*.628f)-.34f,.68f,90);
                    yaw(i%2*63);link(.098f,i%2==0?LILAC:SILVER);pop();
                }
                if(slot==3) {floor(.88f,1.15f,.055f,LILAC);floor(.88f,-.83f,.055f,LILAC);}
            }
            if(state.a==Aspect.GEM && slot==3) {
                box(0,2.8f,0,.14f*v,7,.14f*v,ICE);
                shard(0,4.1f,0,.44f,.88f,SEA);
                floor(.76f,.15f,.07f,ICE);
            }
            if(state.a==Aspect.LEAF && slot==2) {
                joint(0,1.4f,0,0);yaw(-angle);gem(0,0,0,.24f,MINT);pop();
            }
            pop();
        }
    }
}
