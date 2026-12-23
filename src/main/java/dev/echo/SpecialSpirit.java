package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Casts move with the player. Decoys and the end star live in world space. */
final class SpecialSpirit extends SpecialModels {
    SpecialSpirit(WorldRenderContext ctx) {super(ctx);}

    void draw(PlayerEntity p,Vec3d pos,EchoClient.View state,float time,boolean first,boolean hidden) {
        t=time;slot=state.action;age=Math.max(0,time-state.start)*(state.basic?1.43f:1);
        rank=Aspect.tier(state.xp);
        light=state.a.light;shell=state.a.shell;
        detail=first || pos.lengthSquared()<22*22;
        float end=switch(slot){case 0->15;case 1->20;case 2->23;default->31;};
        fade=slot<0?0:1-ramp(end*.54f,end);
        float power=ramp(0,slot==3?8:3)*fade;
        z=slot==0?power:0;x=slot==1?power:0;c=slot==2?power:0;v=slot==3?power:0;
        open=slot==4?ramp(-1,13):1;
        float yaw=p.getYaw(ctx.tickDelta());
        look=MathHelper.clamp(p.getPitch(ctx.tickDelta())*.48f,-28,28);
        soaring=p.isFallFlying();

        // An invisible wearer must not be given away by the companion or a ray.
        if(state.a==Aspect.MASK && state.anchor!=null && state.remaining(2)>0) decoys(state);
        if(hidden) return;
        Vec3d home=pos.add(new Vec3d(-1.56,1.77+.085*sin(t*.124f),soaring?-1.35:-.58)
            .rotateY(-yaw*MathHelper.RADIANS_PER_DEGREE));
        Vec3d target=fade>0 && state.target>0 && state.target!=p.getId()?mid(state.target):null;
        float facing=yaw;
        if(target!=null) {
            var dir=target.subtract(home);
            facing=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
            if(state.a==Aspect.WALL || state.a==Aspect.BLIGHT)
                home=home.add(dir.normalize().multiply(Math.max(0,dir.length()-1.72)*z));
            look=MathHelper.clamp((float)Math.toDegrees(Math.atan2(-dir.y,dir.horizontalLength())),-38,38);
        }
        if(!first) {
            if(fade>0 && (target!=null || state.marks.length>0))
                viewInverse=new Matrix4f(m.peek().getPositionMatrix()).invert();
            m.push();
            float appear=1-open;
            m.translate(home.x,home.y+appear*(state.a==Aspect.SKY?1.3:-.94),home.z);
            yaw(-facing+appear*(state.a==Aspect.RIFT?260:65));
            pitch((p.isSprinting()?10:0)+4*sin(.093f*t));
            float scale=open/15.5f;
            m.scale(scale,scale,scale);
            alpha=(int)(open*(p.isInvisible()?89:247));
            model(state);
            pop();
        }

        m.push();
        m.translate(pos.x,pos.y,pos.z);
        yaw(-yaw);
        sustained(state,first);
        if(fade>0) {
            alpha=(int)(228*fade);
            if(slot==4) summon(ramp(0,16));
            else cast(state,first,power);
        }
        pop();
        if(state.a==Aspect.RIFT && state.anchor!=null && state.remaining(3)>0) starField(state);
        if(slot==4 || fade<=0) return;
        Vec3d start=first?pos.add(new Vec3d(-.6,1.27,.74).rotateY(-yaw*MathHelper.RADIANS_PER_DEGREE)):
            muzzle!=null?muzzle:home;
        alpha=(int)(230*fade);
        if(target!=null && (!first || target.dotProduct(p.getRotationVec(ctx.tickDelta()))>0))
            strike(start,target,state,0);
        for(int i=0;i<state.marks.length;i++) {
            if(state.marks[i]==state.target) continue;
            Vec3d point=mid(state.marks[i]);
            if(point==null) continue;
            if(state.a==Aspect.RIFT && slot==2 && target!=null) ray(point,target,state.a,0,true);
            else strike(start,point,state,i);
        }
    }
    private Vec3d mid(int id) {
        var target=ctx.world().getEntityById(id);
        if(target==null) return null;
        return target.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos()).add(0,target.getHeight()*.5,0);
    }
    private void strike(Vec3d from,Vec3d to,EchoClient.View state,int index) {
        boolean volley=slot==3 && state.a==Aspect.BONE;
        if(state.a==Aspect.BONE) {
            if(volley) from=to.add(.7,5+index%3,-.36);
            arrow(from,to,volley?index*1.37f:3,state.basic);
        } else if(state.a==Aspect.BLIGHT && slot==1) {
            ray(to,from,state.a,0,true);
        } else if(state.a!=Aspect.WALL && state.a!=Aspect.MASK) {
            ray(from,to,state.a,0,state.basic || index>0);
        }
        m.push();m.translate(to.x,to.y,to.z);
        m.multiply(ctx.camera().getRotation());
        m.translate(0,0,.42);
        float delay=volley?index*1.37f+4:state.a==Aspect.BONE?7:4;
        burst(state.basic?.43f:.79f,ramp(delay,delay+7),9,light);
        if(state.a==Aspect.MASK) {
            joint(0,1.27f+.28f*sin(age*.38f),0,0);
            m.scale(.044f,.044f,.044f);maskFace();pop();
        }
        if(state.a==Aspect.BONE && slot==1) {
            float radius=.48f-ramp(0,7)*.32f;
            ring(radius,.024f,20,light,1);
            for(int s:BOTH) {
                box(radius*s,0,0,.18f,.026f,.026f,light);
                box(0,radius*s,0,.026f,.18f,.026f,light);
            }
        }
        pop();
    }
    private void arrow(Vec3d from,Vec3d to,float delay,boolean basic) {
        Vec3d delta=to.subtract(from);
        float length=(float)delta.length();
        if(length<.1f || age<delay || age>delay+10) return;
        float q=ramp(delay,delay+5),head=q*length;
        float tail=Math.max(0,head-Math.min(length*.62f,6)*(1-ramp(delay+4,delay+9)));
        m.push();m.translate(from.x,from.y,from.z);
        m.multiply(new Quaternionf().rotationTo(0,0,1,(float)delta.x/length,(float)delta.y/length,(float)delta.z/length));
        m.translate(0,0,tail);
        float size=basic?.58f:1;
        streak(head-tail,.115f*size,light);
        box(0,0,(head-tail)/2,.027f*size,.027f*size,head-tail,IVORY);
        m.translate(0,0,head-tail);
        pitch(90);shard(0,0,0,.1f*size,.34f*size,WHITE);
        for(int s:BOTH) rod(0,-.13f,0,s*.17f,-.37f,0,.057f*size,light);
        pop();
    }

    private void decoys(EchoClient.View state) {
        float f=Math.min(1,state.remaining(2)/12f);
        for(int s:BOTH) {
            Vec3d point=SpecialPowers.decoy(state.anchor,s).subtract(ctx.camera().getPos());
            m.push();m.translate(point.x,point.y,point.z);
            alpha=(int)(160*f);
            floor(.61f,.1f,.027f,light);
            m.translate(0,1.48+.08*sin(t*.13f+s),0);
            yaw(180-ctx.camera().getYaw()+sin(t*.08f)*18);
            m.scale(.0625f,.0625f,.0625f);
            maskFace();
            for(int i=-2;i<=2;i++) {
                joint(i*1.88f,-4,0,i*9+6*sin(t*.14f+i));
                shard(0,-6,0,2,7+sin(t*.18f+i)*2,shell);pop();
            }
            pop();
        }
    }
    private void starField(EchoClient.View state) {
        Vec3d point=state.anchor.subtract(ctx.camera().getPos());
        float left=state.remaining(3);
        float charge=1-left/100;
        m.push();m.translate(point.x,point.y,point.z);
        alpha=175;
        floor(6,-.78f,.036f,light);
        yaw(t*5);
        shard(0,0,0,.31f+charge*.28f,.58f+charge*.4f,shell);
        for(int s:BOTH) {
            joint(0,0,0,44*s);pitch(61);
            ring(.74f+.3f*charge,.046f,16,light,1);
            for(int j=0;j<3;j++) arc((left*.065f+j*1.71f)%5.2f+.4f,.074f,13,t*.1f+j*2.1f,1.83f,light,true);
            pop();
        }
        pop();
        m.push();m.translate(point.x,point.y,point.z);
        m.multiply(ctx.camera().getRotation());
        star(0,0,.56f,.6f+.75f*charge+.14f*sin(t*.37f),light);
        if(left<10) burst(4.6f,1-left/10,18,light);
        pop();
    }

    private void sustained(EchoClient.View state,boolean first) {
        alpha=164;
        if(state.a==Aspect.SKY && (state.remaining(1)>0 || state.remaining(3)>0 && soaring)) {
            for(int s:BOTH) {
                joint(s*.62f,1,0,0);pitch(state.remaining(1)>0?-90:180);
                for(int j=0;j<3;j++) {
                    joint(s*j*.21f,j*.09f,.15f,0);
                    streak(2.9f-j*.5f,.072f,light);pop();
                }
                pop();
            }
        }
        if(state.a==Aspect.FATE && state.remaining(2)>0) {
            joint(0,.19f,0,0);pitch(90);
            for(int j=0;j<3;j++) arc(.88f,.054f,12,t*.078f+TAU*j/3,1.66f,light,true);
            pop();
        }
        if(state.a==Aspect.WALL && state.remaining(1)>0) {
            for(int s:BOTH) {
                joint(s*.79f,first?.91f:1.1f,.87f,0);
                yaw(s*32);m.scale(.045f,.045f,.045f);
                alpha=first?103:158;
                bulwark();pop();
            }
        }
        if(state.remaining(3)<=0) return;
        float r=switch(state.a) {
            case TIDE,BLIGHT,WALL -> 6;
            case FATE -> 8;
            default -> 0;
        };
        if(r==0) return;
        alpha=(int)(145*Math.min(1,state.remaining(3)/14f));
        floor(r,.12f,.04f,light);
        float wave=(state.remaining(3)%40)/40f;
        if(state.a==Aspect.TIDE || state.a==Aspect.BLIGHT) {
            float radius=state.a==Aspect.BLIGHT?wave:1-wave;
            floor(.3f+radius*(r-.3f),.17f,.038f,light);
        }
        for(int j=0;j<12;j++) {
            joint(0,.14f,0,0);
            yaw(30*j+sin(t*.047f)*6);
            float rise=(t*.027f+j*.37f)%1;
            if(state.a==Aspect.WALL) {
                joint(0,.42f+.08f*sin(j+t*.14f),r,0);
                ring(.44f,.038f,6,light,1);
                gem(0,0,0,.17f,IVORY);pop();
            } else if(state.a==Aspect.FATE) {
                gem(0,.2f,r,.19f,light);
                star(0,.18f+rise,r,.22f,WHITE);
            } else if(state.a==Aspect.TIDE) {
                joint(0,.2f+rise,r,0);ring(.065f+rise*.06f,.022f,9,light,1);pop();
            } else shard(0,rise*.5f,r,.078f,.38f+rise*.2f,light);
            pop();
        }
    }
    private void cast(EchoClient.View state,boolean first,float power) {
        if(state.basic) return;
        float travel=ramp(0,slot==3?22:14);
        switch(state.a) {
            case SKY,TIDE -> {
                if(slot==2 || slot==3 && state.a==Aspect.TIDE) {
                    floor(.4f+5.6f*travel,.16f,.052f,light);
                    for(int j=0;j<9;j++) {
                        yaw(40);
                        joint(0,travel*1.83f,1+travel*2.8f,t*3);
                        shard(0,0,0,.079f,.4f,light);pop();
                    }
                } else for(int s:BOTH) {
                    joint(s*.71f,.93f,.27f,s*35);
                    pitch(slot==1 && state.a==Aspect.SKY?-90:165);
                    for(int j=0;j<4;j++) {
                        joint(0,j*.21f,0,0);yaw(s*(3+j*6));
                        streak(power*(4-j*.39f),.12f,light);pop();
                    }
                    pop();
                }
            }
            case MASK -> {
                int count=slot==3?8:4;
                for(int j=0;j<count;j++) {
                    yaw(360f/count);
                    joint(0,.5f+travel*.38f,.6f+travel*(slot==3?4:1.35f),15*sin(t*.12f+j));
                    m.scale(.036f,.036f,.036f);
                    maskFace();pop();
                }
            }
            case RIFT -> {
                if(slot==0) {
                    for(int j=0;j<9;j++) {
                        joint(-.54f,.96f,1,0);yaw((j-4)*6);
                        pitch(look*.4f+sin(j+t*.18f)*4);
                        streak(1+travel*(6+j%3),.145f,light);pop();
                    }
                } else if(slot==1) {
                    for(int j=0;j<3;j++) {
                        joint(0,1,-travel*(1+2*j),t*4);
                        ring(1.3f,.074f,12,j==1?WHITE:light,1);pop();
                    }
                } else floor(1.61f*power,.25f,.044f,light);
            }
            case BONE -> {
                if(slot==2) {
                    for(int s:BOTH) {
                        joint(s*.88f,.86f,1.2f,s*23);
                        shard(0,0,0,.091f,.47f,light);pop();
                    }
                } else if(slot==3) floor(.5f+travel*3,.12f,.043f,light);
            }
            case BLIGHT -> {
                joint(0,.78f,0,0);pitch(84);
                for(int s:BOTH)
                    arc(.62f+power*(slot==1?4.4f:1.5f),.21f,20,t*.28f+s*1.57f,2.38f,light,true);
                pop();
            }
            case FATE -> {
                for(int j=0;j<8;j++) {
                    yaw(45);
                    float y=(travel+j*.37f)%1*1.83f;
                    joint(0,y,1.24f+travel*1.58f,0);
                    box(0,0,0,.29f,.082f,.052f,light);
                    box(0,0,0,.081f,.31f,.058f,light);
                    glow(0,0,.04f,.42f,light,130);pop();
                }
                floor(.38f+travel*3.5f,.14f,.058f,light);
            }
            case WALL -> {
                if(slot==1) return;
                for(int j=-2;j<=2;j++) {
                    joint(0,.68f,0,0);yaw(j*23);
                    m.translate(0,0,.67+power*1.23);
                    float scale=(first?.039f:.057f)*power;
                    m.scale(scale,scale,scale);bulwark();pop();
                }
            }
        }
    }
}
