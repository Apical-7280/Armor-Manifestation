package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Positions from the server are world coordinates. Models and effects share
 * one camera-relative frame, including the moving claw and tracked petals. */
final class LinkedSpirit extends LinkedModels {
    private Vec3d camera;
    LinkedSpirit(WorldRenderContext ctx) {super(ctx);}

    void draw(PlayerEntity p,Vec3d pos,EchoClient.View state,float time,boolean first) {
        camera=ctx.camera().getPos();
        t=time;age=Math.max(0,time-state.start)*(state.basic?1.48f:1);slot=state.action;
        rank=Aspect.tier(state.xp);
        partial=!state.set.single() && state.set.pieces()==2;
        metal=state.a==Aspect.GARDEN?Math.min(2,state.set.variant()):0;
        light=state.a==Aspect.GARDEN?BLOOMS[metal]:state.a.light;
        shade=state.a==Aspect.GARDEN?BUDS[metal]:state.a.shell;
        detail=first || pos.lengthSquared()<22*22;
        float end=slot==0?16:slot==1?21:slot==2?25:31;
        fade=slot<0?0:1-ramp(.56f*end,end);
        float power=ramp(0,slot==3?9:3)*fade;
        z=slot==0?power:0;x=slot==1?power:0;c=slot==2?power:0;v=slot==3?power:0;
        open=slot==4?ramp(-1,13):1;
        float angle=p.getYaw(ctx.tickDelta()),facing=angle;
        look=MathHelper.clamp(p.getPitch(ctx.tickDelta())*.51f,-32,32);
        Vec3d home=pos.add(new Vec3d(-1.65,1.82+.085*sin(t*.13f),-.61).rotateY(-angle*MathHelper.RADIANS_PER_DEGREE));
        Vec3d target=fade>0 && state.target>0?mid(state.target):null;
        if(target!=null) {
            var dir=target.subtract(home);
            facing=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
            look=MathHelper.clamp((float)Math.toDegrees(Math.atan2(-dir.y,dir.horizontalLength())),-42,42);
        }
        if(!first) {
            if(fade>0 || state.a==Aspect.MACHINE || state.remaining(0)>0)
                viewInverse=new Matrix4f(m.peek().getPositionMatrix()).invert();
            m.push();m.translate(home.x,home.y-(1-open)*1.17,home.z);
            yaw(-facing+(1-open)*(state.a==Aspect.MACHINE?180:83));
            pitch((p.isSprinting()?12:0)+2*sin(.18f*t));
            m.scale(open/15.5f,open/15.5f,open/15.5f);
            alpha=(int)(244*open);model(state);pop();
        }
        Vec3d from=first?pos.add(new Vec3d(-.6,1.25,.76).rotateY(-angle*MathHelper.RADIANS_PER_DEGREE)):
            muzzle!=null?muzzle:home;
        if(fade>0 && slot==4) {
            alpha=(int)(fade*220);
            place(pos);summon(ramp(0,15));pop();
        }
        if(first && target!=null && target.dotProduct(p.getRotationVec(1))<=0) target=null;
        switch(state.a) {
            case MACHINE -> machinery(state,from,pos,target);
            case GARDEN -> garden(state,from,target);
            case ENGINE -> engine(state,from,pos,target,first,angle);
        }
    }
    private Vec3d mid(int id) {
        var entity=ctx.world().getEntityById(id);
        if(entity==null) return null;
        return entity.getLerpedPos(ctx.tickDelta()).subtract(camera).add(0,entity.getHeight()*.5,0);
    }
    private void place(Vec3d p) {m.push();m.translate(p.x,p.y,p.z);}
    private void orient(Vec3d delta) {
        var u=delta.normalize();
        if(u.lengthSquared()>.1) m.multiply(new Quaternionf().rotationTo(0,0,1,(float)u.x,(float)u.y,(float)u.z));
    }
    private void impact(Vec3d point,float start) {
        place(point);m.multiply(ctx.camera().getRotation());m.translate(0,0,.44);
        burst(.71f,ramp(start,start+8),10,light);pop();
    }

    private void machinery(EchoClient.View state,Vec3d from,Vec3d pos,Vec3d target) {
        if(slot==0 && target!=null) {
            alpha=(int)(fade*238);
            float q=ramp(0,6);
            Vec3d at=from.lerp(target,q).add(0,.49*sin(MathHelper.PI*q),0);
            place(at);orient(target.subtract(from));pitch(66);
            cog(state.basic?.27f:.48f,age*36,BRASS);pop();
            impact(target,5);
            for(int id:state.marks) {
                Vec3d next=mid(id);
                if(next!=null) {
                    place(next);pitch(73);cog(.28f,age*43,light);pop();
                    impact(next,6);
                }
            }
        }
        if(state.reach!=null && state.remaining(1)>0) {
            float q=(12-state.remaining(1)+ctx.tickDelta())/12;
            extension(from,state.reach.subtract(camera),sin(q*MathHelper.PI),MathHelper.clamp((q-.35f)*5,0,1));
        }
        if(state.aid!=null && state.remaining(2)>0) {
            float q=state.remaining(2)*.41f;
            Vec3d grip=state.aid.subtract(camera).add(.085*sin(q),.085*cos(q),0);
            extension(from,grip,Math.min(1,state.remaining(2)/5f),.88f);
        }
        if(state.remaining(3)<=0) return;
        alpha=(int)(219*Math.min(1,state.remaining(3)/10f));
        place(pos);
        floor(5,.15f,.041f,BRASS);
        yaw(9*t);
        for(int i=0;i<4;i++) {
            yaw(90);
            float reach=2.2f+1.91f*(.5f+.5f*cos(t*MathHelper.PI/6+i*MathHelper.PI));
            joint(0,.81f+.15f*sin(.45f*t+i),1.1f,0);
            rod(0,0,0,0,.24f,reach*.5f,.145f,BRONZE);
            rod(0,.24f,reach*.5f,0,0,reach,.108f,STEEL);
            joint(0,0,reach,t*19);cog(.49f,-t*34,BRASS);
            streak(.54f,.18f,light);pop();pop();
        }
        pop();
    }
    private void extension(Vec3d start,Vec3d goal,float q,float grip) {
        Vec3d end=start.lerp(goal,q);
        Vec3d elbow=start.lerp(end,.46).add(0,.29+.37*(1-q),0);
        alpha=229;
        place(start);orient(elbow.subtract(start));
        float len=(float)start.distanceTo(elbow);
        box(0,0,len*.5f,.12f,.12f,len,BRONZE);pop();
        place(elbow);orient(end.subtract(elbow));
        len=(float)elbow.distanceTo(end);
        cog(.19f,t*9,BRASS);
        box(0,0,len*.5f,.083f,.083f,len,STEEL);
        box(0,0,len*.18f,.13f,.13f,len*.36f,BRASS);
        m.translate(0,0,len-.22f);m.scale(.054f,.054f,.054f);claw(grip);pop();
    }

    private void garden(EchoClient.View state,Vec3d from,Vec3d target) {
        if(state.petal!=0 && state.remaining(0)>0) {
            Vec3d to=mid(state.petal);
            if(to!=null) {
                float q=1-(state.remaining(0)-ctx.tickDelta())/10;
                for(int i=0;i<3+metal;i++) petal(from,to,q,i);
            }
        } else if(slot==0 && state.basic && target!=null) {
            alpha=(int)(fade*203);
            petal(from,target,ramp(0,5),0);
            impact(target,4);
        }
        if(x>0) for(int id:state.marks) {
            var mob=ctx.world().getEntityById(id);
            if(mob==null) continue;
            alpha=(int)(232*fade);
            place(mob.getLerpedPos(ctx.tickDelta()).subtract(camera));
            float r=mob.getWidth()*.59f+.1f;
            for(int i=0;i<10;i++) {
                float h=mob.getHeight()*ramp(0,7)/11;
                yaw(63);joint(0,h*i,r,0);
                rod(0,0,0,r*.89f,h,-r*.55f,.078f,PINE);
                if(i%2==0) {joint(0,0,.03f,51);leaf(.096f,.33f,light);pop();}
                pop();
            }
            pop();
        }
        if(state.aid!=null && state.remaining(2)>0) {
            alpha=(int)(212*Math.min(1,state.remaining(2)/14f));
            place(state.aid.subtract(camera));
            floor(6+metal,.088f,.033f,light);
            float h=1.54f+.14f*sin(t*.14f);
            rod(0,0,0,0,h,0,.067f,PINE);
            for(int s:BOTH) {
                joint(0,h*.45f,0,s*54);leaf(.18f,.69f,PINE);pop();
            }
            joint(0,h,0,0);yaw(180-ctx.camera().getYaw());blossom(.48f,7,t*3);pop();
            for(int j=0;j<4;j++) {
                yaw(90);
                float q=(t*.035f+j*.25f)%1;
                shard(0,q*1.7f,.58f,.047f,.14f,IVORY);
            }
            pop();
        }
        if(state.anchor!=null && state.remaining(3)>0) tree(state);
    }
    private void petal(Vec3d start,Vec3d target,float q,int index) {
        Vec3d delta=target.subtract(start);
        float radius=sin(MathHelper.PI*q)*(.37f+index*.17f);
        place(start);orient(delta);
        joint(0,0,(float)delta.length()*q,index*138+q*275);
        joint(radius,0,0,t*8+index*45);
        pitch(72);shard(0,0,0,.089f,.32f,index%2==0?light:IVORY);
        star(0,0,0,.19f,light);pop();pop();pop();
    }

    private void tree(EchoClient.View state) {
        Vec3d at=state.anchor.subtract(camera);
        float left=state.remaining(3)-ctx.tickDelta();
        float grow=MathHelper.clamp((180+rank*30-left)/20,.06f,1);
        float life=Math.min(grow,Math.min(1,left/17f));
        place(at);
        alpha=(int)(life*165);
        floor(8+metal,.11f,.042f,light);
        float pulse=(30-left%30)/30;
        floor(.42f+pulse*(7.58f+metal),.18f,.03f,IVORY);
        m.scale(grow,grow,grow);
        // Hollow roots and a transparent trunk leave a clear view from the cast point.
        alpha=(int)(life*(at.horizontalLengthSquared()<2?43:152));
        for(int j=0;j<5;j++) {
            yaw(72);
            rod(0,.06f,1.61f,0,1.33f,.25f,.24f,PINE);
            rod(0,1.33f,.25f,.16f,4.61f,.12f,.23f,shade);
        }
        alpha=(int)(life*194);
        int branches=detail?9:6;
        for(int i=0;i<branches;i++) {
            yaw(360f/branches);
            float h=3.84f+i%3*.83f,reach=3.67f-(i%3)*.69f;
            rod(0,h-1.16f,0,0,h,reach*.62f,.22f,PINE);
            rod(0,h,reach*.62f,.33f,h+.51f,reach,.11f,shade);
            joint(.33f,h+.52f+.09f*sin(t*.093f+i),reach,0);
            yaw(18);pitch(56);
            blossom(.95f+i%2*.17f,7,t*.57f+i*51);
            for(int s:BOTH) {
                joint(s*.22f,0,0,s*66);leaf(.43f,1.74f,shade);pop();
            }
            pop();
            float q=(t*.023f+i*.29f)%1;
            joint(.65f*sin(t*.11f+i),h*(1-q),reach+q*2,t*2+i*24);
            shard(0,0,0,.087f,.24f,light);pop();
        }
        joint(0,5.89f,0,0);yaw(180-ctx.camera().getYaw());blossom(1.47f,10,t*1.37f);pop();
        pop();
        if(pulse<.54f) for(int j=0;j<state.volley.length;j++) {
            Vec3d target=mid(state.volley[j]);
            if(target==null) continue;
            Vec3d branch=at.add(2.32*cos(j*2.4f)*grow,4.62*grow,2.32*sin(j*2.4f)*grow);
            petal(branch,target,pulse/.54f,j);
        }
    }

    private void engine(EchoClient.View state,Vec3d from,Vec3d pos,Vec3d target,boolean first,float angle) {
        if(slot==0 && target!=null) {
            alpha=(int)(244*fade);
            Vec3d dir=target.subtract(from);
            float length=(float)dir.length()*ramp(0,2.6f);
            place(from);orient(dir);
            streak(length,state.basic?.081f:.152f,light);
            box(0,0,length*.5f,.031f,.031f,length,WHITE);
            if(!state.basic) for(int j=0;j<4;j++) {
                joint(0,0,length*((age*.14f+j*.25f)%1),t*8+j*44);
                ring(.17f,.026f,6,light,1);pop();
            }
            pop();impact(target,2);
        }
        place(pos);yaw(-angle);
        if(state.remaining(1)>0) {
            alpha=(int)(196*Math.min(1,state.remaining(1)/5f));
            for(int s:BOTH) {
                joint(s*.52f,.69f,0,0);pitch(180);
                streak(4.37f,.13f,light);
                for(int j=0;j<3;j++) {
                    joint(0,0,.29f+j*.86f,0);
                    ring(.22f+j*.058f,.032f,6,light,1);pop();
                }
                pop();
            }
        }
        if(state.remaining(2)>0) {
            alpha=(int)((first?84:169)*Math.min(1,state.remaining(2)/12f));
            floor(1.07f,.13f,.034f,light);
            for(int j=0;j<state.charges;j++) {
                m.push();yaw(t*3+j*360f/state.charges);
                joint(0,.84f+.07f*sin(t*.19f+j),1.11f,0);
                ring(.56f,.055f,6,light,1);ring(.47f,.022f,6,IVORY,1);
                gem(0,0,0,.21f,light);pop();pop();
            }
        }
        pop();
        if(state.anchor!=null && state.remaining(3)>0) orbital(state);
    }
    private void orbital(EchoClient.View state) {
        float left=state.remaining(3)-ctx.tickDelta();
        float charge=MathHelper.clamp(1-(left-LinkedPowers.FLASH)/LinkedPowers.LOCK,0,1);
        float blast=MathHelper.clamp(1-left/LinkedPowers.FLASH,0,1);
        place(state.anchor.subtract(camera));
        alpha=(int)((1-blast)*222);
        floor(4.5f,.12f,.04f,light);
        floor(4.18f-charge*3.54f,.15f,.065f,WHITE);
        for(int j=0;j<4;j++) {
            yaw(90);box(0,.13f,4.41f,.093f,.12f,.81f,light);
        }
        // Rotate the array in its own plane, keeping the beam vertical.
        joint(0,8.3f+1.4f*(1-charge),0,0);pitch(90);
        ring(2.41f,.081f,24,light,1);
        ring(1.38f+.26f*charge,.06f,8,WHITE,1);
        for(int j=0;j<6;j++) {
            joint(0,0,0,j*60+t*4);
            plate(0,2.41f,0,.59f,.73f,.25f,.1f,STEEL);
            gem(0,2.41f,.17f,.42f,light);
            arc(1.98f,.13f,8,0,.91f,light,true);
            pop();
        }
        pop();
        if(blast>0) {
            floor(.64f+blast*4.6f,.21f,.13f,WHITE);
            for(int s:BOTH) {
                joint(0,0,0,0);pitch(-90);
                streak(12,s<0?1.54f:.62f,s<0?light:WHITE);pop();
            }
            box(0,5.5f,0,.36f*(1-blast),11,.36f*(1-blast),WHITE);
            joint(0,.9f,0,0);m.multiply(ctx.camera().getRotation());burst(3.59f,blast,20,light);pop();
        } else {
            box(0,4.24f,0,.022f,8.4f,.022f,light);
            for(int i=0;i<6;i++) {
                yaw(60);
                shard(0,(t*.17f+i*1.41f)%8,.56f,.067f,.26f,light);
            }
        }
        pop();
    }
}
