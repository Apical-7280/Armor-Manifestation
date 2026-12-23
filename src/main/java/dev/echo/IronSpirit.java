package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import org.joml.Quaternionf;

// Independent full-body rig. Local +Z is forward, origin is the chest bearing.
final class IronSpirit extends TrimmedSpirit {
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
        equipment(v);
        detail=first || pos.lengthSquared()<22*22;
        rank=Aspect.tier(v.xp);
        float t=(time-v.start)*(v.basic?2:1);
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
        if((act==4 && t<13) || (!ult && charge>0) || guard>0) {
            m.push();m.translate(pos.x,pos.y+.1,pos.z);
            float weight=act==4?1-ramp(t,6,13):Math.max(guard,charge);
            float radius=act==4?1.59f*ramp(t,0,12):guard>0?1.17f:2.06f-.92f*charge;
            alpha=(int)(193*weight);
            halo(radius,-yaw+t*4,.041f,0);
            if(guard>0 && !first) {
                turn(-yaw+t*1.4f);
                for(int i=0;i<8;i++) {
                    turn(45);
                    joint(0,.75f*guard,radius,0);
                    plate(0,0,0,.29f,.44f,.07f,.057f,BRASS);
                    gem(0,0,.06f,.142f,HOT);
                    star(0,0,.13f,.141f,WHITE);
                    m.pop();
                }
            }
            alpha=255;m.pop();
        }
        if(ult && t<hit) {
            m.push();m.translate(pos.x,pos.y+.08,pos.z);
            halo(2.9f-.095f*t,t*5,.065f,0);
            halo(1.3f+.08f*t,-t*4,.04f,0);
            for(int i=0;i<10;i++) {
                turn(36);
                float h=(t*.29f+i*.77f)%4;
                box(0,h,2,.04f,.7f,.04f,i%2==0?FIRE:HOT);
                star(0,h+.32f,2,.13f,HOT);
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
                joint(0,0,-4,t*6);
                ring(6.04f,.48f,12,HOT,1);
                arc(6.92f,.74f,15,0,3.75f,FIRE,true);
                m.pop();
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
            m.multiply(ctx.camera().getRotation());
            m.translate(0,0,.42f);
            roll(t*18);
            float cycle=(t%2.5f)/2.5f;
            alpha=(int)(222*rush);
            burst(v.basic?.56f:.89f,cycle,10,HOT);
            alpha=(int)(185*(1-cycle)*rush);
            arc(.28f+.52f*cycle,.051f,20,0,4.83f,FIRE,true);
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
        if(detail && v.soul>0 && t>32) {
            float heading=yaw;
            soulTrail(p,v,ctx.tickDelta(),()->{
                turn(-heading);
                m.scale(1/14f,1/14f,1/14f);
                figure(time,t,0,0,0,0);
            });
        }
        turn(-yaw);
        m.translate(0,(ult?.92:.22)*charge-.77*crash,.58*crash-(ult?1.55*charge:0));
        m.scale(size/14,size/14,size/14);
        pitch(23*crash-13*charge+11*rush);
        turn(10*rush*MathHelper.sin(t*1.78f));
        figure(time,t,charge,crash,rush,guard);
        m.pop();
    }
    void figure(float time,float t,float charge,float crash,float rush,float guard) {
        if(partial) focusCore(time,rush,FIRE);
        else body(time,charge,crash);
        for(int side:BOTH) {
            if(partial) {
                joint(side*12,2,0,side*13);
                plate(0,0,0,6.15f,4.1f,6.44f,.65f,STEEL);
                box(0,1.1f,0,6.5f,.67f,6.77f,PLATE);
                gem(0,0,3.27f,2.34f,BRASS);gem(0,0,4.03f,1.54f,energy(FIRE));m.pop();
            } else leg(side,charge,crash,rush,time);
            arm(side,t,rush,charge,crash,guard);
        }
        ornaments(Aspect.IRON,time);
    }

    void body(float time,float lift,float crash) {
        // Deep, tapered boiler, overlapping breastplates and hot rotating flywheel.
        box(0,-3,0,14,15,8,JOINT);
        plate(0,1,0,19,8,10,.77f,STEEL);
        plate(0,2,0,20,4,11,.69f,PLATE);
        box(0,1,-5.8f,11,9,2,SHAFT);
        for(int j=0;j<3;j++) {
            box(0,-1+j*2,-7,8-j,.8f,.6f,FIRE);
            box(0,-.35f+j*2,-7.2f,9-j,.5f,1.1f,STEEL);
        }
        for(int s:BOTH) {
            joint(s*5,-1,-5.6f,-s*18);
            box(0,0,0,2,11,2,BRASS);
            box(0,0,-1,1,8,.5f,JOINT);
            if(detail) {
                for(int j:BOTH) box(0,j*3.72f,0,2.28f,1.11f,2.75f,STEEL);
                box(0,-.88f,-1.39f,.54f,4.8f,.23f,FIRE);
            }
            m.pop();
        }
        for(int i=0;i<3;i++) {
            float front=4.92f-i*.31f;
            plate(0,-6-i*2,.68f,13-2*i,1.65f,2*(front-.68f),.38f,STEEL);
            box(0,-6-i*2,front,5-i,.52f,.4f,i==2?BRASS:FIRE);
            if(detail) for(int s:BOTH) box(s*(5-i),-6-i*2,front,.52f,.65f,.4f,SHAFT);
        }
        box(0,-12,0,13,2.5f,8.12f,SHAFT);
        box(0,-12,4,5,3,2,BRASS);
        box(0,-12,5,3,1,1,JOINT);
        box(0,-12,5.41f,2.08f,.56f,.36f,FIRE);
        for(int s:BOTH) {
            joint(s*5,1,5,19*s);
            plate(0,0,0,10,5,3,.54f,PLATE);
            box(0,2,1.55f,9,.7f,.3f,EDGE);
            box(0,-2,1.55f,9,.55f,.3f,BRASS);
            box(s*3,.25f,1.7f,1,1,.5f,SHAFT);
            if(detail) {
                box(s*3,.25f,2,.57f,.54f,.25f,STEEL);
                for(int i=0;i<2;i++) box(s*(.65f+i*.88f),.28f,1.54f,.41f,1.65f,.22f,BRASS);
            }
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
            plate(0,3,0,8.8f,3,11.8f,.5f,PLATE);
            box(0,4.55f,0,7,.5f,10,EDGE);
            box(0,1,0,9,1,12,BRASS);
            box(0,-.8f,0,9,2,12,STEEL);
            for(int j=-1;j<=1;j++) box(j*2.1f,-.8f,6,.95f,1.4f,.45f,JOINT);
            for(int j=0;j<rank;j++) box(s*(3-j*1.4f),3,0,.8f,3.2f,12,FIRE);
            if(detail) {
                for(int j:BOTH) {
                    box(j*2.16f,3,5.97f,.67f,.66f,.34f,SHAFT);
                    box(j*2.16f,3,6.17f,.4f,.4f,.22f,EDGE);
                }
                joint(s*4.49f,1,0,0);turn(s*90);
                gem(0,0,0,4.35f,SHAFT);gem(0,0,1.42f,3,BRASS);
                gem(0,0,2.4f,1.87f,STEEL);box(0,0,3,.53f,1.6f,.17f,JOINT);m.pop();
            }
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
        glow(0,-1,9.06f,4.66f+lift,FIRE,112);
        star(0,-1,9.1f,1.1f+.32f*MathHelper.sin(time*.18f)+lift,HOT);
        joint(0,8,1,0);
        pitch(-crash*14+lift*12);
        plate(0,0,0,8,8,7,.56f,STEEL);
        plate(0,2,0,8.6f,3,8,.54f,PLATE);
        box(0,3.8f,0,6,.9f,7,EDGE);
        box(0,-.35f,3.65f,8.3f,2.6f,1.1f,JOINT);
        box(0,-2.8f,3.4f,6.8f,2.5f,2,SHAFT);
        for(int s:BOTH) {
            joint(s*2,0,4.3f,s*13);
            box(0,0,0,3.2f,.85f,.42f,0xff4617);
            box(0,1,0,4.3f,1.15f,1,PLATE);
            box(-s*.42f,0,.3f,1.3f,.48f,.18f,HOT);
            glow(0,0,.57f,2.2f,FIRE,137);
            m.pop();
            plate(s*3.45f,-2.3f,3.9f,1.45f,3,1.7f,.38f,PLATE);
            box(s*4.25f,.5f,-.5f,1.5f,5,4,BRASS);
            box(s*1.55f,-2.75f,4.5f,.45f,1.9f,.5f,STEEL);
            if(detail) {
                box(s*2.29f,-2.73f,4.44f,.32f,1.6f,.5f,JOINT);
                box(s*2.73f,2.64f,4,.54f,.44f,.24f,BRASS);
                joint(s*4.92f,.34f,-.58f,0);turn(s*90);
                gem(0,0,0,2.87f,SHAFT);gem(0,0,.97f,1.78f,STEEL);m.pop();
            }
        }
        plate(0,-.4f,4.9f,1.7f,5.7f,1.8f,.33f,PLATE);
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
        plate(0,-2,2,5,6,3,.52f,STEEL);
        gem(0,0,3,3,PLATE);
        gem(0,0,3.97f,1.52f,SHAFT);gem(0,0,4.5f,.91f,BRASS);
        if(detail) {
            box(s*2.52f,-2.5f,0,.55f,4.5f,1.11f,BRASS);
            box(0,-3.34f,3.59f,3.57f,.44f,.31f,SHAFT);
        }
        box(0,-5,0,5.2f,.65f,5.2f,FIRE);
        box(0,-7,1,5.5f,3,7,JOINT);
        plate(0,-6,3.2f,5.6f,2,3,.42f,PLATE);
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
        plate(0,0,0,8.5f,8.5f,4,.58f,PLATE);
        box(0,0,2,8.7f,8.7f,.8f,BRASS);
        box(0,0,3.6f,7.7f,7,3.5f,JOINT);
        for(int j=0;j<4;j++) {
            float x=(j-1.5f)*1.9f;
            plate(x,1.3f,5,1.68f,3.5f,2.6f,.29f,STEEL);
            box(x,1.6f,6.35f,1.48f,2,.35f,EDGE);
            if(detail) box(x,.21f,6.32f,1.29f,.32f,.36f,BRASS);
            box(x,-1.4f,5,1.68f,1.7f,2.1f,SHAFT);
        }
        box(-side*3.5f,-1,4,2.5f,3,4,STEEL);
        for(int j=-1;j<=1;j++) {
            box(j*1.8f,4.28f,0,.9f,.45f,3.4f,SHAFT);
            if(detail) box(j*1.8f,4.53f,-.14f,.32f,.16f,2.14f,FIRE);
        }
        if(detail) for(int s:BOTH) {
            for(int k:BOTH) {
                box(s*3.25f,4.31f,k*1.19f,.64f,.27f,.63f,STEEL);
                box(s*3.25f,4.49f,k*1.19f,.35f,.12f,.35f,EDGE);
            }
            box(s*4.28f,.1f,-.17f,.25f,4.06f,1.62f,SHAFT);
            box(s*4.47f,.1f,-.17f,.17f,2.69f,.69f,BRASS);
        }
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
        if(punch>.25f) {
            alpha=(int)(203*punch);
            joint(0,0,5,s*t*10);
            arc(6.51f,.64f,14,0,3.75f,HOT,true);
            arc(6.51f,.64f,14,3.14f,2.56f,FIRE,true);
            m.pop();
            alpha=255;
        }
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
        for(int s:BOTH) for(int j=rush>0?4:0;j>=0;j--) {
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
            if(guard>0) {
                glow(0,4.52f,-3.42f,3.34f,FIRE,(int)(142*guard));
                star(0,4.52f,-3.55f,1.18f*guard,HOT);
            }
            m.pop();
        }
        alpha=255;
        m.pop();
    }
    void halo(float r,float rotation,float width,float h) {
        if(r<.12f) return;
        m.push();turn(rotation);
        joint(0,h,0,0);pitch(90);
        ring(r,width*1.29f,48,energy(HOT),1);
        for(int i=0;i<4;i++) arc(r+.11f,width*.65f,10,i*TAU/4,1.22f,WHITE,true);
        m.pop();
        for(int j=0;j<12;j++) {
            turn(30);
            box(0,h,r-.16f,width,.04f,.34f,FIRE);
            gem(0,h,r,.11f,WHITE);
        }
        m.pop();
    }
    void quake(Vec3d pos,float t,boolean ult) {
        m.push();m.translate(pos.x,pos.y+.1,pos.z);
        float span=(float)trims.reach(ult?6:4);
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
                float b=.082f+.034f*(i%4);
                box(0,0,0,b,b*.82f,b*1.3f,i%3==0?SHAFT:STEEL);
                box(0,-b*.42f,0,b,.022f,b*1.3f,FIRE);
                m.pop();
            }
            if(i%2==0 && t<16) {
                float k=(1-t/16);
                float len=span*(.4f+i%5*.1f);
                // Break the line into alternating segments and a thinner branch.
                float x=0;
                for(int j=0;j<4;j++) {
                    float dx=(j%2==0?1:-1)*(.14f+.053f*(i%4));
                    float dz=len*.25f;
                    float length=MathHelper.sqrt(dx*dx+dz*dz);
                    joint(x,0,.55f+j*dz,0);
                    turn((float)Math.toDegrees(Math.atan2(dx,dz)));
                    box(0,0,length*.5f,.094f*k,.041f,length+.034f,FIRE);
                    box(0,.024f,length*.5f,.034f*k,.015f,length,HOT);
                    if(j==2) {turn(49);box(0,0,dz*.4f,.044f*k,.031f,dz*.8f,HOT);}
                    m.pop();
                    x+=dx;
                }
                if(ult) {
                    float h=3.4f*k*k*(.5f+i%3*.25f);
                    box(0,h/2,len+.55f,.044f*k,h,.044f*k,HOT);
                    star(0,h,len+.55f,.23f*k,WHITE);
                }
            }
        }
        m.pop();
    }
}
