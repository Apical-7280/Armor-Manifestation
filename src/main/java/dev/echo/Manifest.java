package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;

// Five independent rigs. Model space is in sixteenths, world effects in blocks.
final class Manifest extends ManifestEffects {
    Manifest(WorldRenderContext ctx) {super(ctx);}

    void draw(PlayerEntity p,Vec3d pos,EchoClient.View state,float time,boolean first) {
        equipment(state);
        age=Math.max(0,time-state.start);t=time;slot=state.action;
        if(state.basic) age*=1.6f;
        light=energy(state.a.light);rank=Aspect.tier(state.xp);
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
        detail=first || pos.lengthSquared()<22*22;
        if(((z>0 && target!=null && state.a!=Aspect.ASH) || (x>0 && state.a==Aspect.GEM))
                && (!first || !state.basic))
            viewInverse=new Matrix4f(m.peek().getPositionMatrix()).invert();
        alpha=255;
        if(first) {
            if(!state.basic && slot<4 && power>0 && (z==0 || target==null ||
               p.getRotationVec(1).dotProduct(target.getPos().subtract(p.getPos()))>0)) hands(state.a,power);
        } else {
            if(detail && state.soul>0 && fade==0) {
                Vec3d origin=anchor;
                soulTrail(p,state,ctx.tickDelta(),()->model(state.a,origin,angle));
            }
            model(state.a,anchor,facing);
        }
        if(fade>0) effects(pos,anchor,angle,state,first);
    }
    void model(Aspect aspect,Vec3d anchor,float facing) {
        float grow=slot==4?ramp(-1,12):1;
        m.push();m.translate(anchor.x,anchor.y,anchor.z);
        if(slot==4) {
            float appear=1-grow;
            switch(aspect) {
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
        if(partial) fragments(aspect);
        else switch(aspect) {
            case LEAF -> ranger();
            case CHAIN -> jailer();
            case GOLD -> oracle();
            case GEM -> prism();
            case ASH -> titan();
            default -> {}
        }
        ornaments(aspect,t);
        pop();
    }

    // Two pieces manifest just the weapon and its hands. Each animated weapon
    // still updates the same attachment point used by the full rig's attacks.
    private void fragments(Aspect aspect) {
        focusCore(t,z,aspect.light);
        switch(aspect) {
            case LEAF -> {
                float pull=z*(1-ramp(4,7));
                joint(-6+4*z,1+2*z,5+7*z,18-18*z);
                yaw(-32+32*z);
                rod(0,-.5f,-1,2,-2,-6,2.22f,HIDE);
                plate(0,0,0,2.94f,2.86f,3,.45f,HIDE);
                box(1.45f,-1.57f,-4,2.69f,2.6f,1.06f,COPPER);
                bow(pull);pop();
                joint(5-7*z,1+2*z,3+7*z-8*pull,-25);
                plate(0,0,0,2.65f,2.72f,2.6f,.38f,HIDE);
                rod(0,0,-.7f,4,-2,-4,2.2f,PINE);
                gem(1.6f,-.62f,-.83f,1.31f,MINT);pop();
            }
            case CHAIN -> {
                for(int side:BOTH) {
                    float reach=side<0?z:0;
                    for(int i=0;i<4;i++) {
                        float q=(i+1)/5f;
                        joint(side*(3+q*(8-4*reach)),1-3*sin(q*3.14f),q*(3+16*reach),side*75);
                        yaw(i%2==0?0:64);link(1.1f,i%2==0?SILVER:LILAC);pop();
                    }
                    joint(side*(11-4*reach),0,3+16*reach,side*(20+8*sin(t*.1f)));
                    pitch(-94*reach);hook(side);pop();
                }
            }
            case GOLD -> {
                joint(0,-2+sin(t*.12f)+3*z,6+3*z,0);pitch(-21+13*z);
                for(int side:BOTH) {
                    rod(side*6,-2,0,side*9,-4,-4,2.4f,WINE);
                    plate(side*6,-2,0,2.88f,2.65f,3,.4f,SUN);
                    for(int j=0;j<3;j++) box(side*(5.3f+j*.65f),-1,1.5f,.56f,1.92f,.77f,IVORY);
                }
                tome(.72f+.28f*z);pop();
            }
            case GEM -> {
                joint(-6,-1+4*z,5+3*z,0);pitch(16-16*z);
                shard(0,0,-6,2.98f,4,SEA);barrel(z);pop();
                joint(7,0,2,t*2);
                ring(3.2f,.48f,6,ICE,1);shard(0,0,0,1.92f,3.64f,SEA);
                gem(0,0,2,1.84f,WHITE);pop();
            }
            case ASH -> {
                float strike=slot==0?(ramp(0,4)*55-ramp(4,9)*138)*fade:0;
                joint(-7+4*z,-5+6*z,4+6*z,25+strike);
                pitch(10+38*z);
                rod(0,0,0,-3,-1,-7,3.7f,BASALT);
                plate(0,-1,0,5,4,4,.72f,NIGHT);
                box(-1.76f,-.65f,-4,4.8f,4.6f,1,LAVA);
                sword();pop();
                joint(7,-2+z*4,3,t*2);
                shard(0,0,0,2.56f,4,LAVA);gem(0,0,2.26f,1.68f,HOT);pop();
            }
            default -> {}
        }
    }

    // Stag mask, asymmetrical mantle, laced boots and a recurved longbow.
    void bow(float pull) {
        for(int s:BOTH) {
            rod(0,0,0,0,s*7,2,1.5f,HIDE);
            rod(0,s*7,2,0,s*12,-1,1.1f,COPPER);
            rod(0,s*12,-1,0,s*13,1,.8f,MINT);
            rod(0,s*12,-1,0,0,-2-8*pull,.21f,MINT);
            gem(0,s*7,2,1.7f,MINT);
            if(detail) {
                rod(.67f,s*2,.65f,.67f,s*6.7f,2,.28f,0xf4bc6a);
                rod(-.67f,s*2,.65f,-.67f,s*6.7f,2,.28f,0xf4bc6a);
                for(int i=0;i<3;i++) {
                    float y=8+i*.72f;
                    joint(0,s*y,2-(y-7)*.6f,0);
                    pitch(-s*31);box(0,0,0,1.35f,.33f,1.4f,i==1?IVORY:PINE);pop();
                }
                joint(0,s*6,2,0);pitch(s*35);
                box(0,0,0,1.82f,.48f,1.85f,COPPER);pop();
            }
        }
        box(0,0,0,2,4,2,PINE);
        if(detail) for(int j=-2;j<=2;j++) {
            joint(0,.78f*j,0,8);
            box(0,0,0,2.1f,.28f,2.1f,j==0?COPPER:0x36826a);pop();
        }
        rod(0,0,-2-8*pull,0,0,10-8*pull,.55f,IVORY);
        for(int s:BOTH) rod(0,0,1-8*pull,s*.88f,0,-1.4f-8*pull,.44f,MINT);
        joint(0,0,10-8*pull,0);pitch(90);shard(0,0,0,1.3f,3,MINT);pop();
        socket(0,0,12-8*pull);
    }
    void ranger() {
        pitch(6+37*x-11*v);
        yaw(18*z);
        plate(0,0,0,7,12,4,.6f,HIDE);
        for(int i=0;i<3;i++) box(0,-2-i*2,0,7.6f,1,4.6f,i==2?COPPER:0x613625);
        joint(0,0,2.6f,-35);box(0,0,0,1.55f,12,.5f,0x482b26);
        if(detail) {
            for(int j=-4;j<=4;j++) box(.41f,j,.31f,.21f,.53f,.17f,COPPER);
            plate(0,.6f,.44f,2.2f,1.9f,.45f,.18f,COPPER);
            box(0,.6f,.72f,1.35f,.98f,.21f,0x52312b);
        }
        pop();
        plate(0,5,0,10,3,7,.68f,PINE);
        if(detail) {
            plate(0,-6,2.65f,2.3f,1.5f,.88f,.22f,0x593730);
            gem(0,-6,3.2f,.94f,COPPER);
            joint(0,.7f,-3,-29);
            box(0,-1,0,3.2f,9,2.8f,0x58302a);
            for(int s:BOTH) box(0,-1+s*3.6f,0,3.5f,.72f,3.1f,COPPER);
            for(int j=-1;j<=1;j++) {
                box(j,5,0,.31f,4, .32f,IVORY);
                shard(j,7-j*.52f,0,.66f,1.8f,MINT);
            }
            pop();
        }
        gem(0,5,4,2,COPPER);gem(0,5,4.8f,1.2f,MINT);
        joint(0,9,0,0);pitch(-22*c);
        plate(0,0,0,8,7,7,.78f,0x254936);
        box(0,3,0,6,2,6,PINE);
        box(0,-.5f,3.5f,6,5,1,DARK);
        shard(0,-.8f,4.8f,1.1f,2.5f,IVORY);
        for(int s:BOTH) {
            if(detail) {
                joint(s*2.96f,-1.18f,4.1f,-s*22);
                plate(0,0,0,.85f,3.7f,.75f,.2f,0xd9b578);
                gem(0,-1.5f,.5f,.76f,MINT);pop();
                rod(s*2.9f,1.35f,3.97f,0,2.2f,4.03f,.42f,COPPER);
                rod(s*3.3f,2.4f,-3.6f,0,-1.2f,-3.7f,.46f,PINE);
                joint(s*3.63f,.95f,-.4f,-s*53);yaw(22*s);leaf(1.18f,4.4f,0x479662);pop();
                joint(s*5.9f,5,.04f,-s*48);
                box(0,0,0,1.56f,1.21f,1.56f,PINE);
                box(0,.5f,0,1.65f,.3f,1.65f,COPPER);pop();
            }
            joint(s*2,0,4.3f,s*18);
            box(0,0,0,2.5f,.8f,.6f,MINT);
            box(0,1,0,3.4f,1,1,IVORY);
            glow(0,-.15f,.62f,2.1f,MINT,130);
            pop();
            rod(s*3,2,0,s*7,6,0,1.2f,COPPER);
            rod(s*7,6,0,s*7,10+rank,0,1,IVORY);
            rod(s*5,4,0,s*4,8,0,.85f,IVORY);
            rod(s*7,6,0,s*10,8,0,.8f,IVORY);
            gem(s*7,10+rank,0,1,MINT);
        }
        gem(0,2.12f,4.35f,1.05f,MINT);
        pop();
        for(int s:BOTH) {
            joint(s*4.48f,4,0,s*20);
            plate(0,0,0,3.3f,2.9f,5,.61f,0x327250);
            box(0,-1,0,3.5f,.54f,5.25f,COPPER);pop();
            joint(s*2,-6,0,s*(8+v*13));
            pitch(s*(16+42*x)+10*sin(t*.12f));
            box(0,-3,0,3.3f,6,3,NIGHT);
            m.translate(0,-5,0);pitch(28+s*15);
            box(0,-3,0,3.6f,7,4,HIDE);
            box(0,-6,1,3.8f,2,6,0x482b26);
            for(int j=0;j<3;j++) box(0,-1-j*1.4f,2,3.7f,.48f,.4f,COPPER);
            if(detail) {
                box(0,-4,0,3.85f,.72f,4.24f,0x482b26);
                gem(0,-1,2.4f,1.65f,PINE);gem(0,-1,3,1,MINT);
                box(0,-6.93f,1,3.88f,.45f,6.18f,NIGHT);
            }
            pop();
            for(int j=0;j<5;j++) {
                joint(s*(3+j),4-j*1.5f,-3,s*(36+v*56+x*38+sin(t*.14f+j)*6));
                pitch(16+x*56);
                pitch(180);yaw(s*(34+j*5));leaf(2.2f,15-j*.9f,j%2==0?PINE:0x489044);
                pop();
            }
        }
        float pull=z*(1-ramp(4,7));
        float bx=-8+z*5,by=1+z*3+v*8,bz=5+z*7;
        rod(-4,3,0,bx,by,bz,2.7f,HIDE);
        rod(4,3,0,7+pull*2,1,1,2.8f,HIDE);
        rod(7+pull*2,1,1,5-6*z+2*v,-3+7*z+10*c+14*v,4,2.4f,PINE);
        plate(5-6*z+2*v,-3+7*z+10*c+14*v,4,2.72f,2.5f,2.75f,.48f,0x633c2d);
        plate(bx,by,bz,2.56f,2.73f,2.57f,.36f,0x623725);
        joint(bx,by,bz,18-18*z+60*x-35*v);yaw(-32+32*z);bow(pull);pop();
        if(c>0) {joint(0,9,6,t*3);ring(5*c,.35f,20,MINT,1);pop();}
    }

    void hook(int s) {
        plate(0,0,0,4,6,4,.67f,NIGHT);
        for(int i=-1;i<=1;i++) box(0,i*2,0,4.5f,.65f,4.5f,i==0?LILAC:SILVER);
        rod(0,-2,0,0,-8,0,1.8f,SILVER);
        rod(0,-8,0,-s*4,-10,0,1.6f,SILVER);
        rod(-s*4,-10,0,-s*6,-7,0,1.45f,SILVER);
        shard(-s*6,-6,0,1.2f,3,LILAC);
        if(s<0) socket(-s*6,-3,0);
        if(detail) {
            for(int side:BOTH) {
                gem(0,0,side*2.5f,2.01f,INK);
                gem(0,0,side*3.08f,1.31f,LILAC);
                glow(0,0,side*3.55f,2.7f,LILAC,135);
                rod(-s*.31f,-3,side*.91f,-s*.31f,-7.7f,side*.91f,.36f,0x735594);
                rod(-s*.31f,-7.7f,side*.91f,-s*4,-9.62f,side*.8f,.32f,LILAC);
            }
            box(0,-3.65f,0,2.3f,.74f,2.3f,INK);
            joint(0,3.05f,0,0);pitch(-90);
            gem(0,0,0,2.52f,0x625c82);gem(0,0,.82f,1.68f,INK);
            gem(0,0,1.35f,.92f,LILAC);pop();
            gem(-s*4,-10,0,1.86f,NIGHT);
            rod(-s*6,-6,0,-s*4.45f,-6.87f,0,.71f,LILAC);
        }
    }
    void jailer() {
        // Suspended cage with a captive wisp and a train of broken links.
        yaw(9*sin(t*.09f)+25*z);
        plate(0,7,0,9,3,7,.62f,NIGHT);
        plate(0,10,0,7,5,6,.67f,INK);
        box(0,13,0,8,1,7,SILVER);
        for(int j=-2;j<=2;j++) box(j*1.45f,9,3.3f,.75f,6,.9f,SILVER);
        box(0,10,3.9f,6,.6f,.45f,LILAC);
        glow(0,10,4.32f,3.5f,LILAC,135);
        gem(0,13,3.8f,2.2f,NIGHT);gem(0,13,4.6f,1.3f,LILAC);
        for(int j=-1;j<=1;j++) box(j*3,-5,4.7f,1,2.6f,.85f,SILVER);
        joint(0,16,0,0);link(1.8f,SILVER);pop();
        for(int s:BOTH) {
            box(0,s*5,0,13,2,9,NIGHT);
            box(0,s*5,0,13.4f,.65f,9.4f,LILAC);
            if(detail) {
                box(0,s*5.89f,0,13.3f,.35f,9.3f,SILVER);
                for(int side:BOTH) {
                    plate(side*5.55f,s*5,4.77f,1.65f,2.34f,1.1f,.28f,INK);
                    gem(side*5.55f,s*5,5.44f,.85f,SILVER);
                    box(side*3.15f,s*4.1f,4,1.17f,1.41f,1.17f,0x776b98);
                }
                box(s*3.45f,10,0,1.35f,5.65f,6.4f,0x635d81);
                gem(s*3.45f,10,3.74f,1.2f,SILVER);
            }
            for(int j=0;j<3;j++) {
                box(s*(1+j*2),0,4,.55f,9,.55f,SILVER);
                box(s*(1+j*2),0,-4,.48f,9,.48f,0x777393);
                box(s*6,0,-j*3+3,.6f,9,.6f,INK);
            }
            joint(s*6,5,0,-s*22);
            plate(0,0,0,5,4,8,.74f,INK);
            box(0,1,0,5.16f,.52f,8.21f,SILVER);
            gem(s*1,-.2f,4.1f,1.45f,LILAC);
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
        joint(0,sin(t*.15f)*.57f,0,0);yaw(t*3);
        shard(0,0,0,3.45f,4.2f,LILAC);
        if(detail) {
            pitch(70);ring(3.86f,.23f,16,0xe8d1ff,1);
            for(int j=0;j<3;j++) {
                joint(0,3.86f,0,0);gem(0,0,0,.82f,IVORY);pop();
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(120));
            }
        }
        pop();
        glow(0,.1f,3.69f,4.9f,LILAC,184);
        gem(0,-5,4.8f,3.66f,INK);gem(0,-5,5.57f,2.96f,0x7853a4);gem(0,-5,6.26f,2.05f,IVORY);
        box(0,-5.2f,7,.37f,1.03f,.28f,NIGHT);gem(0,-4.75f,7,.64f,NIGHT);
    }

    void tome(float open) {
        for(int s:BOTH) {
            joint(0,0,0,0);yaw(s*(55-38*open));
            plate(s*3,0,0,6,8,1,.33f,WINE);
            plate(s*3,0,.7f,5.5f,7,.6f,.23f,IVORY);
            for(int j=-2;j<=2;j++) {
                float line=j==2?2:j==-2?2.6f:j==0?3.45f:4;
                box(s*(1+line/2),j,1.08f,line,.24f,.16f,j==2?WINE:0xae6826);
            }
            if(detail) {
                box(s*5.45f,0,1.04f,.21f,6.55f,.18f,SUN);
                for(int side:BOTH) {
                    box(s*3.04f,side*3.08f,1.04f,4.89f,.17f,.16f,SUN);
                    gem(s*5.53f,side*3.53f,.1f,.91f,SUN);
                }
                gem(s*4.51f,2,1.15f,.79f,0xf89632);
                gem(s*3,0,-.65f,2.9f,SUN);
                gem(s*3,0,-1.31f,1.63f,WINE);
                gem(s*3,0,-1.76f,.76f,IVORY);
            }
            pop();
        }
        box(0,0,0,.8f,9,1.5f,SUN);
        box(.9f,-4.22f,1.12f,.62f,2.6f,.14f,WINE);
        gem(.9f,-5.52f,1.21f,.6f,SUN);
        socket(0,1,1.4f);
    }
    void oracle() {
        // Six independent arms fold around a turning solar calendar.
        joint(0,6,-5,t*(1+v*3));
        ring(12+v*3,.78f,36,SUN,1);ring(10,.34f,32,IVORY,1);
        for(int i=0;i<16;i++) {
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(22.5f));
            shard(0,13+v*3,0,1,i%2==0?4+rank:2,i%2==0?SUN:IVORY);
            if(detail && i%2==0) {
                gem(0,12+v*3,.84f,1.35f,WINE);
                gem(0,12+v*3,1.37f,.7f,IVORY);
                box(0,10.55f,0,.44f,2.4f,.6f,SUN);
            }
        }
        pop();
        box(0,1,0,6,11,5,WINE);
        for(int i=0;i<6;i++) {
            joint(0,-5-i*2,0,0);yaw(sin(t*.09f+i*.3f)*6);
            box(0,0,0,7+i*1.65f,2.2f,6+i*.9f,i==5?SUN:IVORY);
            box(0,0,3+i*.45f,3,2.3f,.6f,WINE);
            if(detail) {
                for(int s:BOTH) {
                    box(s*1.58f,0,3.15f+i*.45f,.29f,2.32f,.58f,SUN);
                    box(s*(2.42f+.78f*i),0,3+i*.45f,.59f,2.24f,.35f,i==5?WINE:0xe8bf69);
                    box(s*(2.2f+.42f*i),0,-3-i*.45f,.95f,2.28f,.4f,WINE);
                }
                if(i==4) {
                    box(0,-.65f,0,13.95f,.4f,10,WINE);
                    for(int j=-2;j<=2;j++) gem(2.65f*j,0,5.28f,.96f,SUN);
                }
            }
            pop();
        }
        plate(0,5,0,9,3,7,.64f,SUN);
        gem(0,3,3.8f,3,SUN);gem(0,3,5,1.6f,WINE);gem(0,3,5.54f,.7f,IVORY);
        plate(0,9,0,6,6,5,.66f,0x663329);
        plate(0,11,0,8,2,7,.4f,SUN);
        box(0,10.15f,3.5f,7.62f,.29f,.32f,WINE);
        for(int j=-2;j<=2;j++) shard(j*1.6f,12,2,.96f,6-Math.abs(j),j%2==0?SUN:IVORY);
        gem(0,11,3.9f,1.7f,WINE);
        gem(0,11,4.6f,.85f,SUN);
        if(detail) star(0,11,4.92f,.76f+.22f*sin(t*.13f),IVORY);
        for(int s:BOTH) {
            box(s*1.5f,9,2.62f,1.7f,.46f,.32f,IVORY);
            glow(s*1.5f,9,2.87f,1.72f,SUN,125);
            box(s*3.6f,7,1,1,6,1.6f,SUN);
            if(detail) {
                joint(s*3.58f,10,2.48f,s*(4+3*sin(t*.11f)));
                box(0,-1.8f,0,.3f,3.67f,.28f,IVORY);
                gem(0,-2.59f,.16f,1.35f,SUN);gem(0,-2.59f,.73f,.76f,WINE);
                shard(0,-4.1f,0,.6f,1.4f,IVORY);pop();
                rod(0,3.12f,3.66f,s*3.98f,5.64f,3.69f,.44f,WINE);
                rod(0,4.27f,3.64f,s*3.31f,6.28f,3.68f,.34f,IVORY);
                box(s*2.41f,0,-2.49f,.55f,9,.4f,SUN);
            }
            for(int i=0;i<3;i++) {
                float gesture=i==0?x:i==1?c:z;
                joint(s*3,4-i*2,-2+i*1.7f,s*(53-i*31+9*sin(t*.09f+i)+gesture*48+v*46));
                pitch(-20*gesture);
                plate(s*3,0,0,6,2.3f,2.4f,.41f,IVORY);
                box(s*5,0,0,1.6f,3,3,SUN);
                joint(s*6,0,0,s*(24-i*13+gesture*35));
                plate(s*2.4f,0,0,5,1.8f,2,.32f,WINE);
                box(s*4.5f,0,0,1,2.6f,2.6f,SUN);
                gem(s*6,0,0,2.45f,SUN);
                if(detail) {
                    gem(-s*.86f,0,1.62f,1.22f,WINE);
                    box(s*3.54f,0,0,.32f,2.25f,2.22f,IVORY);
                    gem(s*6,0,.87f,1.56f,0xbd6a20);
                    gem(s*6,0,1.43f,.97f,IVORY);
                    glow(s*6,0,1.82f,2.9f,SUN,(int)(52+142*Math.max(gesture,v)));
                }
                shard(s*7,2,0,1+gesture+v,2+gesture*2+v*2,IVORY);
                pop();pop();
            }
        }
        joint(0,-4+sin(t*.12f)+4*v+3*z,7,0);pitch(-24+17*c);tome(.7f+.3f*v);pop();
    }
    void barrel(float power) {
        for(int j=0;j<4;j++) {
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90));
            plate(0,2+power,1,2,1.4f,11,.32f,BLUE);
            box(0,2.8f+power,3,1.45f,.5f,10,ICE);
            shard(0,2+power,7,1.4f,1.7f,SEA);
            if(detail) {
                box(0,3.07f+power,1.4f,.71f,.25f,6,SEA);
                box(0,3.22f+power,-1.6f+6*power,.45f,.16f,1.8f,WHITE);
                gem(0,2+power,7.91f,.86f,WHITE);
                box(0,2+power,-4.57f,1.47f,.87f,.24f,SEA);
                box(0,2+power,-4.75f,.91f,.34f,.18f,ICE);
            }
        }
        box(0,0,1,1.42f,1.42f,14,WHITE);
        if(detail) {
            joint(0,0,-4.2f,t*2);
            ring(3.45f+power,.34f,6,SEA,1);
            ring(1.67f,.29f,6,ICE,1);
            star(0,0,-2,1.32f,ICE);pop();
        }
        joint(0,0,8.1f,-t*3);ring(1.45f+power*.5f,.38f,6,SEA,1);
        star(0,0,.32f,1.25f+power*2,ICE);pop();
        socket(0,0,8.5f);
        for(int j=0;j<3;j++) {
            joint(0,0,j*4,t*(j+1)*3);ring(3.8f+power,.4f,6,ICE,1);pop();
        }
    }
    void prism() {
        // Disconnected faceted limbs and two articulated banks of crystal vanes.
        joint(0,0,0,0);yaw(45+10*sin(t*.08f));
        shard(0,1,0,6,8,BLUE);shard(0,-8,0,3.6f,4,SEA);
        shard(0,10,0,4.6f,6,ICE);pop();
        plate(0,10,3.9f,6.6f,1.8f,1.4f,.41f,BLUE);
        box(0,10,4.7f,5,.4f,.3f,WHITE);
        gem(0,10,4.9f,1.3f,ICE);gem(0,10,5.36f,.69f,WHITE);
        glow(0,10,5.64f,2.13f,ICE,140);
        joint(0,1,5,t*2);
        ring(3.4f,.68f,6,ICE,1);
        if(detail) {
            ring(2.43f,.23f,6,SEA,1);
            for(int i=0;i<6;i++) {
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(60));
                gem(0,3.44f,.35f,.81f,WHITE);
                box(0,2.84f,0,.32f,1.24f,.31f,SEA);
            }
        }
        gem(0,0,0,2.84f,SEA);gem(0,0,.89f,1.96f,ICE);gem(0,0,1.63f,1.18f,WHITE);
        glow(0,0,2,4.17f,ICE,145);
        pop();
        if(detail) {
            joint(0,1,-4.94f,-t*1.25f);
            ring(2.91f,.53f,6,SEA,1);gem(0,0,0,2.48f,ICE);gem(0,0,-1,1.28f,WHITE);pop();
            for(int side:BOTH) {
                rod(0,15.73f,0,side*2.62f,10.98f,2.8f,.32f,WHITE);
                rod(side*2.62f,9.06f,2.8f,0,4.15f,.4f,.36f,SEA);
                joint(side*5,3,-3,t*side*2.5f);ring(2.66f,.45f,6,ICE,1);pop();
            }
        }
        for(int s:BOTH) {
            joint(s*3,-9,0,s*(12+v*27));
            shard(0,-3,0,2.1f,4,BLUE);shard(0,-9,0,1.6f,5,ICE);
            joint(0,-6,0,t*.7f);gem(0,0,1.1f,1.71f,SEA);gem(0,0,1.67f,.92f,WHITE);pop();
            rod(0,-8,1.43f,0,-13.88f,.08f,.34f,SEA);pop();
            joint(s*3,10,0,-s*32);shard(0,3,0,1,5,SEA);pop();
            for(int j=0;j<5;j++) {
                joint(s*5,3,-3,s*(-32-j*31+13*sin(t*.08f+j)+v*19+x*40));
                pitch(c*74);
                float h=7+v*4-j*.75f;
                shard(0,h+2,0,2.2f,h,j%2==0?SEA:ICE);
                shard(0,h*2+2,0,1.2f,2+rank,WHITE);
                if(detail) {
                    // Crystal splitting plane, with a highlight moving towards the tip.
                    rod(0,2,0,0,h+2,2.23f,.31f,ICE);
                    rod(0,h+2,2.23f,0,2*h+2,0,.27f,WHITE);
                    rod(0,h+2,-2.23f,s*2.21f,h+2,0,.3f,SEA);
                    rod(s*2.21f,h+2,0,0,2*h+2.1f,0,.28f,ICE);
                    gem(0,h+2,2.3f,1.21f,BLUE);
                    gem(0,h+2,2.83f,.73f,WHITE);
                    float glint=1-Math.abs((t*.055f+j*.4f)%2-1);
                    star(0,2*h+2.2f,1.06f,glint*1.85f,ICE);
                }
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
        plate(0,3,0,10,2,3,.5f,BASALT);
        gem(0,-7,0,1.96f,BASALT);
        gem(0,3,2,2.5f,LAVA);
        plate(0,13,0,5,18,2.2f,.57f,NIGHT);
        for(int s:BOTH) {
            rod(s*4,3,0,s*6,6,0,1.4f,LAVA);
            box(s*2.5f,13,0,.7f,18,2.6f,LAVA);
            rod(s*2.4f,22,0,0,26,0,1,HOT);
            if(detail) {
                box(s*2.83f,13,0,.28f,17.76f,1.3f,HOT);
                rod(s*2.17f,5,1.25f,s*4.45f,7.66f,1.24f,.77f,BASALT);
                gem(0,3,s*2.7f,1.37f,HOT);
                for(int j=0;j<4;j++) {
                    float y=7+j*4;
                    gem(0,y,s*1.1f,1.93f,BASALT);
                    gem(0,y,s*1.69f,1.23f,j%2==0?LAVA:HOT);
                    rod(0,y+1.33f,s*1.32f,s*1.56f,y+2.02f,s*1.32f,.3f,LAVA);
                    rod(s*1.56f,y+2.02f,s*1.32f,s*2.45f,y+1.64f,s*1.32f,.32f,HOT);
                }
                glow(0,3,s*3.12f,3.53f,LAVA,150);
            }
        }
        if(!detail) for(int j=0;j<4;j++) gem(0,7+j*4,1.15f,1.75f,j%2==0?LAVA:HOT);
        shard(0,22,0,2.4f,4,BASALT);
    }
    void titan() {
        float slash=(ramp(0,4)*55-ramp(4,9)*138)*fade;
        yaw(-20*z+38*x-16*v);
        plate(0,-1,0,12,15,7,.83f,NIGHT);
        plate(0,-7,0,14,2,9,.49f,COPPER);
        plate(0,-7,4.51f,5,3,1.23f,.44f,NIGHT);
        gem(0,-7,5.3f,2.19f,BASALT);gem(0,-7,5.99f,1.28f,LAVA);
        plate(0,9,0,7,8,6,.83f,BASALT);
        plate(0,9,3,6,5,1,.56f,NIGHT);
        box(0,9,4,1,6,1,LAVA);box(0,10,4,6,.7f,.6f,HOT);
        glow(0,10,4.62f,3.83f,LAVA,154);
        box(0,10,4.57f,2.35f,.36f,.17f,IVORY);
        gem(0,12.18f,3.41f,1.59f,NIGHT);gem(0,12.18f,3.91f,.89f,LAVA);
        for(int s:BOTH) {
            if(detail) {
                rod(s*.72f,10.57f,4,s*3.46f,11.58f,3.54f,.86f,BASALT);
                rod(s*2.79f,9.42f,3.88f,s*1.37f,6.57f,3.87f,.73f,BASALT);
                for(int j=0;j<3;j++) box(s*(1.18f+j*.41f),7.5f+j*.58f,3.5f,.52f,.24f,.25f,LAVA);
                joint(s*5.58f,12.17f,0,-s*39);
                box(0,0,0,3,1.28f,3,BASALT);box(0,.36f,0,3.19f,.34f,3.2f,COPPER);pop();
                joint(s*7.66f,15.4f,0,s*11);box(0,0,0,2.27f,1.69f,2.28f,NIGHT);
                box(0,.83f,0,2.39f,.35f,2.41f,HOT);pop();
                plate(s*4.51f,-7,4.55f,2.65f,1.9f,.61f,.27f,BASALT);
                gem(s*4.51f,-7,5,.94f,HOT);
            }
            rod(s*3,10,0,s*8,14,0,2.5f,NIGHT);
            rod(s*8,14,0,s*7,19,0,1.75f,LAVA);
            shard(s*7,19,0,1,2,HOT);
            joint(s*6,3,0,-s*21);
            plate(0,0,0,8,6,10,.95f,BASALT);
            box(0,-1.97f,0,8.23f,.85f,10.25f,NIGHT);
            box(0,-1.62f,0,8.26f,.25f,10.29f,LAVA);
            if(detail) {
                rod(s*2.81f,2.62f,5.1f,s*.13f,.36f,5.08f,.37f,LAVA);
                rod(s*.13f,.36f,5.08f,s*1.6f,-1.59f,5.07f,.37f,HOT);
                rod(s*.33f,.55f,5.1f,-s*1.64f,1.24f,5.1f,.23f,LAVA);
                gem(s*2.72f,.09f,5.14f,1.09f,COPPER);
            }
            for(int i=0;i<3;i++) shard(s*(i-1)*2.6f,4,0,1.65f,4+i,i==1?LAVA:NIGHT);
            pop();
            for(int j=0;j<4;j++) {
                joint(s*3,3-j*2.15f,4,s*24);
                plate(0,0,0,6,1.65f,2.3f,.31f,BASALT);
                if(detail) box(1.58f*s,-.31f,1.19f,1.65f,.23f,.2f,0x724553);
                box(0,-.88f,0,5,.4f,2,LAVA);pop();
                joint(s*(3+j*2),1,-4,s*(11+j*7+v*28));
                pitch(18+sin(t*.16f+j)*9);
                shard(0,-9,0,2.6f,13-j,j%2==0?0x6c1926:0xa73120);
                if(detail) {
                    rod(0,-9,-2.6f,s*.72f,-13,-1.57f,.42f,LAVA);
                    rod(s*.72f,-13,-1.57f,0,-22+j,0,.36f,HOT);
                }
                pop();
            }
            joint(s*4,-9,0,s*15);
            plate(0,-4,0,5,8,5,.72f,NIGHT);plate(0,-9,0,5,6,6,.62f,BASALT);
            box(0,-12,1,5,3,7,NIGHT);box(0,-11,0,5.3f,.6f,6.3f,LAVA);
            gem(0,-7,3,3,COPPER);gem(0,-7,4,1.97f,NIGHT);gem(0,-7,4.65f,.97f,LAVA);
            plate(0,-11.91f,4.08f,5.11f,1.66f,1.3f,.38f,BASALT);
            box(0,-4.12f,0,5.16f,.67f,5.23f,BASALT);pop();
        }
        shard(0,0,6,2+v,5+v,HOT);
        shard(0,0,8,1.15f+v*.42f,3.08f,LAVA);
        glow(0,0,9.42f,4.4f+sin(t*.21f)*.53f,LAVA,147);
        star(0,.5f,9.48f,1.28f+2*v,HOT);
        rod(8,2,0,10,-4+8*c,5,4,BASALT);
        plate(10,-5+8*c,5,5,5,5,.56f,NIGHT);
        for(int i=0;i<3;i++) plate(8.52f+i*1.47f,-5+8*c,7.54f,1.29f,3.18f,1.15f,.21f,BASALT);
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
                m.translate(.68,-.47,-1.2);
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-18+power*(ramp(3,9)*84-20)));
                pitch(-24);m.scale(.041f,.041f,.041f);sword();
            }
            default -> {}
        }
        pop();
    }
}
