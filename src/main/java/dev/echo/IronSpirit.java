package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import org.joml.Quaternionf;

// Independent full-body rig. Local +Z is forward, origin is the chest bearing.
final class IronSpirit extends Spirit {
    static final int PLATE=0xeee8d6, EDGE=0xfff7e1, STEEL=0x999fa3, SHAFT=0x414957,
        JOINT=0x232736, BRASS=0xc68138, FIRE=0xff7916, HOT=0xffdf74, VINE=0x477352;
    final WorldRenderContext ctx;
    int rank;
    IronSpirit(WorldRenderContext ctx) {super(ctx);this.ctx=ctx;alpha=255;}
    static float ramp(float x,float a,float b) {
        float t=MathHelper.clamp((x-a)/(b-a),0,1);
        return t*t*(3-2*t);
    }
    static float beat(float t,int side) {
        return (float)Math.pow(.5+.5*side*Math.sin(t*1.78),1.6);
    }
    void pitch(float a) {m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(a));}
    void turn(float a) {m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(a));}
    void roll(float a) {m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(a));}

    void render(PlayerEntity p,Vec3d pos,EchoClient.View v,float time,boolean first) {
        rank=Aspect.tier(v.xp);
        float t=time-v.start;
        if(v.basic) t*=2;
        int act=v.action;
        boolean ult=act==3, slam=ult||act==1;
        float hit=ult?Echo.FALL:Echo.SLAM;
        float charge=slam?ramp(t,0,ult?12:6)*(1-ramp(t,hit-4,hit)):0;
        float crash=slam?ramp(t,hit-3,hit)*(1-ramp(t,hit+3,hit+11)):0;
        float guard=act==2?ramp(t,0,3)*(1-ramp(t,16,23)):0;
        float rush=act==0?ramp(t,0,2)*(1-ramp(t,13,18)):0;
        float yaw=p.getYaw(ctx.tickDelta());
        if(v.impact!=null && time-v.impactStart<22)
            quake(v.impact.subtract(ctx.camera().getPos()),time-v.impactStart,v.ultimate);
        if(ult && t<hit) {
            m.push();m.translate(pos.x,pos.y+.08,pos.z);
            halo(2.9f-.095f*t,t*5,0.065f,0);
            halo(1.3f+.08f*t,-t*4,.04f,0);
            for(int i=0;i<10;i++) {
                turn(36);
                float h=(t*.29f+i*.77f)%4;
                box(0,h,2,.04f,.7f,.04f,i%2==0?FIRE:HOT);
            }
            m.pop();
        }
        if(ult && t>6 && t<hit+6) {
            // Four spectral pile drivers descend in unison with the main fists.
            m.push();
            m.translate(pos.x,pos.y,pos.z);
            turn(-yaw+45);
            float drop=ramp(t,hit-5,hit);
            float reveal=ramp(t,6,14)*(1-ramp(t,hit+1,hit+6));
            for(int i=0;i<4;i++) {
                turn(90);
                m.push();
                m.translate(0,.46+(1-drop)*(1.45+.34*reveal),2.45);
                pitch(90);
                roll(20);
                m.scale(.068f,.068f,.068f);
                alpha=(int)(220*reveal);
                gauntlet(i%2==0?1:-1,false);
                alpha=(int)(140*reveal);
                for(int j=0;j<4;j++) {
                    roll(90);
                    box(0,4.6f,-2,7,.28f,.6f,HOT);
                    box(0,3,-9,.42f,.42f,18+drop*15,FIRE);
                }
                m.pop();
            }
            m.pop();alpha=255;
        }
        var target=ctx.world().getEntityById(v.target);
        if(rush>0 && target!=null) {
            Vec3d point=target.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos());
            m.push();
            m.translate(point.x,point.y+target.getHeight()*.6,point.z);
            turn(-ctx.camera().getYaw());
            roll(t*18);
            float cycle=(t%2.5f)/2.5f;
            alpha=(int)(220*(1-cycle)*rush);
            for(int i=0;i<9;i++) {
                roll(40);
                box(0,.32f+.64f*cycle,0,.045f,.2f+.32f*cycle,.05f,i%2==0?HOT:WHITE);
            }
            alpha=255;m.pop();
        }
        if(first) {
            if(v.basic) return;
            if(rush>0 && target!=null && p.getRotationVec(1).dotProduct(target.getPos().subtract(p.getPos()))<0) return;
            if(rush+charge+crash+guard>0) hands(t,rush,charge,crash,guard);
            return;
        }
        float size=(act==4?ramp(t,-1,11):1)*(1+(ult?.16f*charge+.19f*crash:0));
        Vec3d base=pos.add(new Vec3d(-1.68,2.14+.055*Math.sin(time*.14),-.68).rotateY(-yaw*MathHelper.RADIANS_PER_DEGREE));
        if(rush>0 && target!=null) {
            Vec3d dir=target.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos()).add(0,1,0).subtract(base);
            yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
            base=base.add(dir.normalize().multiply(rush*Math.max(0,dir.length()-2.15)));
            base=base.add(new Vec3d(-.5*rush,.38*rush,0).rotateY(-p.getYaw(ctx.tickDelta())*MathHelper.RADIANS_PER_DEGREE));
        }
        m.push();
        m.translate(base.x,base.y,base.z);
        turn(-yaw);
        m.translate(0,(ult?.92:.22)*charge-.77*crash,.58*crash-(ult?1.55*charge:0));
        m.scale(size/14,size/14,size/14);
        pitch(23*crash-13*charge+11*rush);
        turn(10*rush*MathHelper.sin(t*1.78f));
        body(time,charge,crash);
        for(int side:new int[]{-1,1}) {
            leg(side,charge,crash,rush,time);
            arm(side,t,rush,charge,crash,guard);
        }
        m.pop();
    }

    void body(float time,float lift,float crash) {
        // Deep, tapered boiler, overlapping breastplates and hot rotating flywheel.
        box(0,-3,0,14,15,8,JOINT);
        box(0,1,0,19,8,10,STEEL);
        box(0,2,0,20,4,11,PLATE);
        box(0,1,-5.8f,11,9,2,SHAFT);
        for(int j=0;j<3;j++) {
            box(0,-1+j*2,-7,8-j,.8f,.6f,FIRE);
            box(0,-.35f+j*2,-7.2f,9-j,.5f,1.1f,STEEL);
        }
        for(int s:new int[]{-1,1}) {
            joint(s*5,-1,-5.6f,-s*18);
            box(0,0,0,2,11,2,BRASS);
            box(0,0,-1,1,8,.5f,JOINT);
            m.pop();
        }
        for(int i=0;i<3;i++) {
            box(0,-6-i*2,0,13-2*i,1.65f,9-i,STEEL);
            box(0,-6-i*2,4.5f-i*.5f,5-i,.52f,.4f,i==2?BRASS:FIRE);
        }
        box(0,-12,0,13,3,8,SHAFT);
        box(0,-12,4,5,3,2,BRASS);
        box(0,-12,5,3,1,1,JOINT);
        for(int s:new int[]{-1,1}) {
            joint(s*5,1,5,19*s);
            box(0,0,0,10,5,3,PLATE);
            box(0,2,1.55f,9,.7f,.3f,EDGE);
            box(0,-2,1.55f,9,.55f,.3f,BRASS);
            box(s*3,.25f,1.7f,1,1,.5f,SHAFT);
            m.pop();
            // Twin fluted smokestacks, staggered shoulder lamellae.
            joint(s*7,4,-5,-s*14);
            box(0,0,0,4,13,4,SHAFT);
            for(int j=0;j<3;j++) box(0,3+j*1.6f,0,4.5f,.8f,4.5f,j==1?FIRE:STEEL);
            box(0,6.7f,0,3,.5f,3,HOT);
            for(int i=0;i<3;i++) {
                float a=(time*.19f+i*2)%6;
                gem(s*.2f*a,7+a,0,(1-a/6)*(1+lift*1.2f),i==1?HOT:FIRE);
            }
            m.pop();
            joint(s*12,3,0,-s*12);
            box(0,0,0,8,7,11,SHAFT);
            box(0,3,0,8.8f,3,11.8f,PLATE);
            box(0,4.55f,0,7,.5f,10,EDGE);
            box(0,1,0,9,1,12,BRASS);
            box(0,-.8f,0,9,2,12,STEEL);
            for(int j=-1;j<=1;j++) box(j*2.1f,-.8f,6,.95f,1.4f,.45f,JOINT);
            for(int j=0;j<rank;j++) box(s*(3-j*1.4f),3,0,.8f,3.2f,12,FIRE);
            m.pop();
        }
        for(int j=0;j<8;j++) {
            joint(0,-1,7,j*45+time*(1+lift*3));
            box(0,3.5f,0,2.8f,1.3f,1.8f,j%2==0?BRASS:SHAFT);
            box(0,2.48f,.4f,1.8f,.55f,1,FIRE);
            m.pop();
        }
        gem(0,-1,7,3.1f,FIRE);
        gem(0,-1,8,1.85f,HOT);
        gem(0,-1,8.65f,.9f,WHITE);
        joint(0,8,1,0);
        pitch(-crash*14+lift*12);
        box(0,0,0,8,8,7,STEEL);
        box(0,2,0,8.6f,3,8,PLATE);
        box(0,3.8f,0,6,.9f,7,EDGE);
        box(0,-.35f,3.65f,8.3f,2.6f,1.1f,JOINT);
        box(0,-2.8f,3.4f,6.8f,2.5f,2,SHAFT);
        for(int s:new int[]{-1,1}) {
            joint(s*2,0,4.3f,s*13);
            box(0,0,0,3.2f,.85f,.42f,0xff4617);
            box(0,1,0,4.3f,1.15f,1,PLATE);
            box(-s*.42f,0,.3f,1.3f,.48f,.18f,HOT);
            m.pop();
            box(s*3.45f,-2.3f,3.9f,1.45f,3,1.7f,PLATE);
            box(s*4.25f,.5f,-.5f,1.5f,5,4,BRASS);
            box(s*1.55f,-2.75f,4.5f,.45f,1.9f,.5f,STEEL);
        }
        box(0,-.4f,4.9f,1.7f,5.7f,1.8f,PLATE);
        box(0,-2.8f,5,1.8f,.75f,2,BRASS);
        m.pop();
        // A flowering vine draped over one shoulder.
        for(int i=0;i<7;i++) {
            float x=-14+i*.85f,y=6-i*1.1f;
            box(x,y,6.6f,1.1f,1.6f,.65f,VINE);
            if(i%2==0) gem(x-1,y,6.8f,1.3f,0x87aa48);
        }
        gem(-12,4,7.6f,2,0xb52d24);
        gem(-12,4,8.3f,.86f,HOT);
    }
    void leg(int s,float lift,float crash,float rush,float time) {
        joint(s*4,-13,0,s*(9+crash*9));
        pitch(s*(10+24*lift+15*rush)+3*MathHelper.sin(time*.09f));
        box(0,-2,0,5,6,5,JOINT);
        box(0,-1,0,6,4,6,PLATE);
        box(0,-3,0,6,.65f,6,BRASS);
        m.translate(0,-5,0);
        pitch(18+lift*32+crash*36);
        box(0,-3,0,5,7,5,SHAFT);
        box(0,-2,2,5,6,3,STEEL);
        gem(0,0,3,3,PLATE);
        box(0,-5,0,5.2f,.65f,5.2f,FIRE);
        box(0,-7,1,5.5f,3,7,JOINT);
        box(0,-6,3,5.6f,2,3,PLATE);
        m.pop();
    }
    // Align a piston along the line between two animated joints.
    void link(float x,float y,float z,float X,float Y,float Z,float width,int color) {
        float dx=X-x,dy=Y-y,dz=Z-z;
        float len=MathHelper.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<.01f) return;
        m.push();m.translate(x,y,z);
        m.multiply(new Quaternionf().rotationTo(0,0,1,dx/len,dy/len,dz/len));
        box(0,0,len/2,width,width,len,color);
        box(0,0,len*.4f,width+.45f,width+.45f,.85f,BRASS);
        box(0,0,len*.5f,width+.25f,width+.25f,.5f,FIRE);
        m.pop();
    }
    void gauntlet(int side,boolean ghost) {
        if(ghost) {
            box(0,0,0,7,7,8,HOT);
            box(0,0,-3,8,8,1,FIRE);
            for(int j=-1;j<=1;j++) box(j*2.7f,2,-7,.3f,.35f,10,WHITE);
            return;
        }
        box(0,0,-2,8,8,7,STEEL);
        box(0,0,-4,8.5f,8.5f,2,SHAFT);
        box(0,0,-3,8.7f,8.7f,.65f,FIRE);
        box(0,0,0,8.5f,8.5f,4,PLATE);
        box(0,0,2,8.7f,8.7f,.8f,BRASS);
        box(0,0,3.6f,7.7f,7,3.5f,JOINT);
        for(int j=0;j<4;j++) {
            float x=(j-1.5f)*1.9f;
            box(x,1.3f,5,1.68f,3.5f,2.6f,STEEL);
            box(x,1.6f,6.35f,1.48f,2,.35f,EDGE);
            box(x,-1.4f,5,1.68f,1.7f,2.1f,SHAFT);
        }
        box(-side*3.5f,-1,4,2.5f,3,4,STEEL);
        for(int j=-1;j<=1;j++) box(j*1.8f,4.28f,0,.9f,.45f,3.4f,SHAFT);
        gem(0,0,-5.1f,4,BRASS);
        gem(0,0,-6.4f,2.4f,FIRE);
        gem(0,0,-7.2f,1,HOT);
    }
    void arm(int s,float t,float rush,float lift,float crash,float guard) {
        float punch=beat(t,s)*rush;
        float ex=s*(14-4*guard), ey=-5+lift*15+crash, ez=1+8*punch+5*guard;
        link(s*12,2,0,ex,ey,ez,4.7f,SHAFT);
        box(ex,ey,ez,5.5f,5.5f,5.5f,JOINT);
        float x=s*(13-8*punch-7*lift-5*crash-8*guard);
        float y=-9+lift*25+crash*2+guard*11+rush*(7+2*MathHelper.sin(t*1.2f));
        float z=6+lift*2+crash*4+guard*5+rush*5+10*punch;
        link(ex,ey,ez,x,y,z,5,STEEL);
        joint(x,y,z,-s*(8+guard*35));
        pitch(55*(1-rush)-lift*120+crash*10-guard*125);
        gauntlet(s,false);
        m.pop();
        if(rush>0) for(int j=1;j<=4;j++) {
            float past=t-j*.27f, q=beat(past,s)*rush;
            alpha=(int)((110-j*19)*rush);
            joint(s*(13-8*q),-9+rush*(7+2*MathHelper.sin(past*1.2f)),6+rush*5+10*q,-s*8);
            gauntlet(s,true);
            m.pop();alpha=255;
        }
    }
    void hands(float t,float rush,float charge,float crash,float guard) {
        m.push();
        turn(180-ctx.camera().getYaw());
        pitch(-ctx.camera().getPitch());
        for(int s:new int[]{-1,1}) for(int j=rush>0?4:0;j>=0;j--) {
            float past=t-j*.29f;
            float q=beat(past,s)*rush;
            float visible=Math.max(rush,Math.max(guard,charge+crash));
            float x=.69f-.32f*q-.26f*guard+.35f*(1-visible);
            float y=-.37f+.21f*q+.12f*MathHelper.sin(past*1.2f)*rush+.67f*charge-.16f*crash+.28f*guard;
            m.push();
            m.translate(s*x,y-.48f*(1-visible),-.9f-.68f*q);
            turn(180);roll(s*19);pitch(38*crash-50*charge-65*guard);
            m.scale(.044f,.044f,.044f);
            alpha=j==0?255:(int)((117-21*j)*rush);
            gauntlet(-s,j!=0);
            m.pop();
        }
        m.pop();
    }
    void halo(float r,float rotation,float width,float h) {
        m.push();turn(rotation);
        for(int j=0;j<48;j++) {
            turn(7.5f);
            box(0,h,r,r*.133f,width,width*1.8f,j%4==0?WHITE:HOT);
            if(j%4==0) box(0,h,r-.16f,width,.04f,.34f,FIRE);
        }
        m.pop();
    }
    void quake(Vec3d pos,float t,boolean ult) {
        m.push();m.translate(pos.x,pos.y+.1,pos.z);
        float span=ult?6:4;
        for(int i=0;i<(ult?3:2);i++) {
            float a=(t-i*2.6f)/12;
            if(a<0 || a>=1) continue;
            alpha=(int)(255*(1-a*a));
            halo(.55f+span*a*(2-a),t*2+i*11,.14f*(1-a),.17f*i);
        }
        alpha=255;
        // Ballistic chunks and radial fissures. No world writes.
        int count=ult?36:22;
        for(int i=0;i<count;i++) {
            turn(137.508f);
            float vel=.19f+.042f*(i%5)+(ult?.12f:0);
            float y=vel*t-.026f*t*t;
            float r=.8f+i%6*.22f+t*(.067f+i%4*.026f);
            if(y>0) {
                joint(0,y,r,t*(i%2==0?16:-18));
                pitch(t*13);
                float b=.11f+.045f*(i%4);
                box(0,0,0,b,b*.82f,b*1.3f,i%3==0?SHAFT:STEEL);
                box(0,-b*.42f,0,b,.022f,b*1.3f,FIRE);
                m.pop();
            }
            if(i%2==0 && t<16) {
                float k=(1-t/16);
                float len=span*(.4f+i%5*.1f);
                box(0,0,len/2+.55f,.08f*k,.045f,len,FIRE);
                if(ult) {
                    float h=3.4f*k*k*(.5f+i%3*.25f);
                    box(0,h/2,len,.065f*k,h,.065f*k,HOT);
                    gem(0,h,len,.15f*k,WHITE);
                }
            }
        }
        m.pop();
    }
}
