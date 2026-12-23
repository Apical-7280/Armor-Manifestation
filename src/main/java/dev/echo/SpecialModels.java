package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

/** The single-item companions share joints and light geometry with the armor rigs. */
abstract class SpecialModels extends ManifestEffects {
    int shell;
    float open,look;
    boolean soaring;

    SpecialModels(WorldRenderContext ctx) {super(ctx);}

    void model(EchoClient.View state) {
        switch(state.a) {
            case SKY -> traveller(state.remaining(1)>0);
            case TIDE -> keeper();
            case MASK -> wanderer();
            case RIFT -> drake();
            case BONE -> archer(state.remaining(2)>0);
            case BLIGHT -> reaper();
            case FATE -> idol();
            case WALL -> sentinel(state.remaining(1)>0);
            default -> throw new IllegalArgumentException();
        }
        if(rank>0 && detail) {
            // Each evolution adds an orbit of small, counter-rotating runes.
            for(int j=0;j<rank;j++) {
                m.push();
                yaw(t*(j==0?3:-2.4f));
                for(int i=0;i<3;i++) {
                    yaw(120);
                    shard(0,-9+2*j+sin(t*.13f+i*2),6+3*j,.42f,1.16f,j==0?light:WHITE);
                }
                pop();
            }
        }
    }
    private void core(float y,float depth,float size) {
        gem(0,y,depth,size,DARK);
        gem(0,y,depth+size*.18f,size*.72f,light);
        star(0,y,depth+size*.41f,size*(.69f+.14f*sin(t*.16f)),WHITE);
        glow(0,y,depth+size*.44f,size*2,light,120);
    }
    private void scarf(float width,int fabric,int hem,float sweep) {
        for(int s:BOTH) {
            joint(s*width*.32f,-2,-1.7f,s*(12+9*sin(.13f*t+s)+sweep*28));
            pitch(16+6*sin(t*.1f)+sweep*33);
            for(int j=0;j<3;j++) {
                pitch(5*sin(.16f*t-j*.8f+s));
                float w=width*(.78f-.14f*j);
                box(0,-2,0,w,4.2f,.62f,j==2?hem:fabric);
                if(detail) box(s*(w*.5f-.22f),-2,.34f,.41f,4.1f,.19f,hem);
                m.translate(0,-4,0);
            }
            pop();
        }
    }

    // A folding wing has a shoulder, a leading spar and five trailing feathers.
    private void traveller(boolean diving) {
        float flap=sin(t*(soaring?.25f:.135f));
        float sweep=diving?1:soaring?.7f:z*.65f;
        pitch(diving?69:soaring?38:6+z*12);
        scarf(4,shell,ICE,sweep);
        for(int s:BOTH) {
            joint(s*3,3,-1,s*(65*(1-open)+10*flap-17*sweep+v*14));
            yaw(s*(18+21*sweep-8*flap));
            rod(0,0,0,s*7,6,0,1.8f,BLUE);
            rod(s*7,6,0,s*17,8+flap,0,1.35f,shell);
            gem(s*7,6,1,2.5f,IVORY);
            for(int i=0;i<5;i++) {
                joint(s*(4+i*2.72f),3.6f+i*.9f,-.4f*i,s*(17+6*i+flap*(i+1)-sweep*13));
                pitch(12+sweep*44);
                float length=8+i*1.25f+v*3;
                shard(0,-length*.44f,0,1.92f,length*.62f,i%2==0?0xccedff:shell);
                if(detail) {
                    rod(0,0,1,0,-length*.78f,1,.43f,i%2==0?shell:light);
                    gem(0,-length*.82f,.86f,1.28f,light);
                }
                pop();
            }
            pop();
        }
        plate(0,.5f,0,7.2f,8,5,1.5f,shell);
        core(.8f,2.8f,3);
        joint(0,6.6f,.6f,0);
        pitch(look-28*sweep);
        plate(0,0,0,6.5f,5.6f,5.8f,1,0xe6f9ff);
        box(0,0,2.9f,5.2f,1.7f,.3f,BLUE);
        for(int s:BOTH) {
            box(s*1.38f,0,3.13f,1.8f,.53f,.23f,light);
            rod(s*2.6f,.3f,1,s*5,4,-2,.85f,shell);
        }
        shard(0,-1.24f,3.55f,.96f,1.8f,SUN);
        socket(0,0,4);pop();
    }

    private void keeper() {
        pitch(9+x*43);
        // Overlapping scutes on a domed carapace, with a pale plastron.
        for(int i=-1;i<=1;i++) for(int j=-1;j<=1;j++) {
            joint(i*4,j*4,-4+Math.abs(i)+Math.abs(j),i*j*7);
            yaw(-i*22);pitch(j*19);
            plate(0,0,0,4.65f,4.7f,2.8f,.9f,(i+j)%2==0?shell:PINE);
            if(detail) gem(0,0,-1.47f,2.7f,(i+j)%2==0?0x47c49b:0x28836e);
            pop();
        }
        plate(0,-.5f,0,9.2f,11,5.3f,1.5f,0xccc992);
        for(int j=-1;j<=1;j++) box(0,-.5f+3*j,2.8f,7,2.55f,.78f,IVORY);
        core(0,3.26f,3.8f);
        for(int s:BOTH) {
            joint(s*5,1,0,s*(39+18*sin(.16f*t)+x*25+c*34));
            pitch(15+24*x);
            plate(0,-3.2f,0,3.4f,8,2.7f,.9f,shell);
            shard(0,-7,0,1.6f,3,light);
            pop();
            joint(s*3,-4,-1,s*(20+8*sin(.16f*t+s)));
            pitch(35);plate(0,-2.8f,0,3,6,2,.7f,PINE);pop();
        }
        joint(0,5.7f,1,0);pitch(look-x*26);
        plate(0,0,0,8,5.4f,7,1,shell);
        plate(0,-1.32f,3.4f,6,2.35f,2.6f,.46f,0xa3ebc0);
        for(int s:BOTH) {
            box(s*2.52f,.64f,3.46f,1.9f,1.82f,.62f,DARK);
            box(s*2.44f,.8f,3.84f,1,.96f,.2f,light);
        }
        pop();
        joint(-8+z*4,0,4+z*8,12-12*z);
        pitch(9+z*81+v*27);
        rod(0,-12,0,0,9,0,.94f,PINE);
        rod(-2.45f,6,0,2.45f,6,0,.88f,IVORY);
        for(int i=-1;i<=1;i++) shard(i*2.45f,8.65f,0,.78f,i==0?5:3.24f,i==0?light:IVORY);
        gem(0,4,0,2.2f,light);socket(0,13,0);pop();
    }

    void maskFace() {
        // Lantern ribs, slitted eyes and a stepped mouth are visible from the front.
        plate(0,0,0,7.7f,7.9f,5,1.2f,0xbb4b1c);
        for(int i=-2;i<=2;i++) {
            float d=3.1f-i*i*.22f;
            plate(i*1.59f,0,d,1.64f,8-.41f*i*i,2,.47f,i%2==0?0xf98218:0xde5a17);
        }
        for(int s:BOTH) {
            joint(s*1.9f,.93f,3.98f,s*24);
            box(0,0,0,2.6f,1.57f,.51f,NIGHT);
            box(-s*.2f,.01f,.32f,1.61f,.68f,.16f,light);
            glow(0,0,.52f,2.85f,light,140);pop();
            box(s*2.46f,-1.17f,3.89f,1.18f,1.31f,.33f,NIGHT);
        }
        box(0,-1.97f,4.12f,4.67f,1.06f,.36f,NIGHT);
        for(int i=-1;i<=1;i++) box(i*1.39f,-1.92f,4.35f,.62f,.71f,.13f,light);
        joint(0,4.6f,0,28);box(0,0,0,1.64f,2.6f,1.8f,PINE);pop();
        socket(0,0,4.5f);
    }
    private void wanderer() {
        scarf(7,shell,0x992962,x+v);
        plate(0,1,0,9,8,5,1,NIGHT);
        for(int s:BOTH) {
            joint(s*4.1f,2,0,s*(24+sin(t*.12f)*8+38*(z+v)));
            pitch(-12-50*z);plate(0,-2.2f,0,4,7,5,.96f,shell);
            box(0,-5,0,4.1f,1.12f,5.2f,0x992962);
            for(int j=-1;j<=1;j++) shard(j*1.18f,-6.44f,0,.53f,1.83f,IVORY);
            pop();
        }
        core(.8f,2.87f,2.65f);
        joint(0,6.8f,.8f,sin(t*.08f)*6-z*14);
        pitch(look+z*15);maskFace();pop();
        if(detail) for(int i=0;i<4;i++) {
            float a=t*.071f+TAU*i/4;
            float y=-2+4*sin(2*a+1.4f);
            shard(7*cos(a),y,7*sin(a),.66f,1.4f,light);
            star(7*cos(a),y,7*sin(a)+.4f,1.19f,light);
        }
    }

    private void drake() {
        for(int i=0;i<6;i++) {
            float size=6-i*.6f;
            joint(2.1f*sin(.15f*t-.56f*i),2-i*2.8f,-3-i*1.18f,cos(t*.12f+i)*9);
            pitch(25);plate(0,0,0,size,3.6f,size,.84f,i%2==0?shell:NIGHT);
            shard(0,1,-size*.54f,.85f,2,light);pop();
        }
        for(int s:BOTH) {
            joint(s*4,2,-3,s*(28+7*sin(t*.1f)-z*19));
            yaw(s*22);
            rod(0,0,0,s*7,5,0,1.5f,shell);
            for(int i=0;i<3;i++) {
                rod(s*7,5,0,s*(10+3*i),-6+4*i,0,.75f,NIGHT);
                shard(s*(7+2*i),-2+i*2,0,2.25f,7-i*1.38f,i%2==0?shell:0x783a98);
            }
            pop();
        }
        joint(0,4+v*2,z*5,0);pitch(look-22*v+z*6);
        plate(0,1,0,10,7.6f,9,1.66f,NIGHT);
        plate(0,.58f,5.33f,6.6f,3.36f,6.5f,.81f,shell);
        for(int s:BOTH) {
            rod(s*3,3,-1,s*5,7,-4,1.7f,0x9381b8);
            rod(s*5,7,-4,s*7,9,-8,.93f,LILAC);
            rod(s*4,2,-1,s*8,3,-5,1.16f,shell);
            joint(s*3.29f,2.21f,4.32f,s*19);
            box(0,0,0,2.78f,1.12f,.5f,light);
            box(0,0,.3f,.32f,1.24f,.19f,NIGHT);
            glow(0,0,.65f,3.77f,light,180);pop();
            box(s*1.7f,2,6.93f,1.06f,.88f,1.9f,NIGHT);
            shard(s*2.32f,-1.66f,7.28f,.55f,1.35f,IVORY);
        }
        joint(0,-1.96f,1,0);pitch(3+31*z+10*v);
        plate(0,0,3.17f,6.2f,1.64f,7.2f,.5f,NIGHT);
        box(0,.84f,3.65f,4.6f,.26f,5.66f,0x9e4acc);pop();
        star(0,-1.75f,7,3.4f*z,light);socket(0,-1.8f,8);pop();
    }

    private void skull(int bone,int shadow) {
        plate(0,.32f,0,6.5f,5.68f,5.62f,1.12f,bone);
        plate(0,-2.4f,.65f,4.47f,2,4.48f,.4f,bone);
        for(int s:BOTH) {
            joint(s*1.63f,.2f,2.84f,s*12);
            box(0,0,0,2.32f,1.93f,.52f,shadow);
            gem(-s*.23f,0,.37f,.81f,light);
            glow(0,0,.68f,2.15f,light,130);pop();
            box(s*.89f,-2.63f,2.94f,.32f,1.28f,.2f,shadow);
        }
        gem(0,-1.34f,3,.8f,shadow);
    }
    private void archer(boolean watching) {
        float aim=watching?1:Math.max(z+x,v);
        float draw=(z+x+v)*(1-ramp(3,6));
        scarf(4,0x314151,shell,aim*.3f);
        rod(0,-6,0,0,4,0,1.45f,IVORY);
        for(int s:BOTH) for(int i=0;i<3;i++) {
            float y=2-i*2;
            rod(0,y,0,s*(4-.55f*i),y-.5f,1,.79f,IVORY);
            rod(s*(4-.55f*i),y-.5f,1,s*1.34f,y-1.16f,2.35f,.73f,light);
        }
        joint(0,6,0,-5*aim);pitch(look);
        plate(0,1,-1.5f,8,7.6f,5.6f,1.43f,0x344b66);
        box(0,3.72f,.52f,8.28f,1.62f,6.36f,shell);
        for(int s:BOTH) box(s*3.67f,.12f,.29f,1.28f,6.7f,4.68f,shell);
        skull(0xf3ebd2,NIGHT);pop();
        float bx=-6+aim*4.4f,by=-.4f+aim*3.8f,bz=5+6*aim;
        rod(-3,2,0,-6,by,4,1.45f,IVORY);
        rod(-6,by,4,bx,by,bz,1.34f,shell);
        rod(3,2,0,6,by,2-5*draw,1.45f,IVORY);
        float pull=3+6*draw;
        rod(6,by,2-5*draw,bx,by,bz-pull,1.34f,IVORY);
        joint(bx,by,bz,29-23*aim);
        for(int s:BOTH) {
            rod(0,0,0,0,7*s,2.6f,1.18f,shell);
            rod(0,7*s,2.6f,0,s*11,-.5f,1.05f,IVORY);
            rod(0,s*11,-.5f,0,0,-pull,.16f,light);
            gem(0,7*s,2.72f,1.67f,light);
        }
        plate(0,0,0,2.5f,3,2,.44f,shell);
        if(draw>0 || watching || age>9) {
            rod(0,0,-pull,0,0,10-pull,.39f,IVORY);
            joint(0,0,10-pull,0);pitch(90);shard(0,0,0,.82f,2.46f,light);pop();
        }
        if(x>0 || watching) {
            ring(4,.23f,16,light,1);
            for(int j=0;j<4;j++) {
                joint(0,0,0,90*j);box(0,4,0,.36f,2.4f,.45f,light);pop();
            }
        }
        socket(0,0,3);pop();
    }
    private void reaper() {
        scarf(6.4f,shell,0x647879,x+v);
        plate(0,0,-.4f,7.9f,9.6f,5,1.38f,NIGHT);
        for(int s:BOTH) {
            joint(s*4,2,0,s*(21+16*x+38*v));
            plate(0,0,0,5,4.2f,5.4f,1,shell);
            shard(0,3,0,1.26f,3.72f,NIGHT);
            rod(0,-1,0,0,-4,2,1.8f,INK);
            rod(0,-4,2,-s*1.8f,-3,5,1.56f,shell);pop();
            for(int j=0;j<3;j++) rod(s*3.4f,2-2*j,2,s*.8f,.2f-2*j,2.77f,.72f,0x889178);
        }
        core(0,3.18f,3.33f);
        joint(0,6.55f,0,0);pitch(look-17*v);skull(shell,0x131126);
        for(int s:BOTH) {
            joint(s*3.01f,3,-.2f,-s*19);shard(0,1,0,1.23f,4.45f,INK);
            gem(0,2.2f,1,1.12f,light);pop();
        }
        pop();
        // The scythe pivots around both wrists and follows through past the target.
        joint(-4+5*z,-1,6,20-95*z+38*x);
        yaw(-28+78*z);pitch(17+27*v);
        box(0,0,0,1.12f,25,1.12f,shell);
        for(int j=0;j<5;j++) {
            float angle=j*.26f;
            joint(4.2f+12*sin(angle),12*cos(angle),0,-(float)Math.toDegrees(angle));
            plate(0,0,0,3.58f,3.62f-j*.58f,1.24f,.53f,0x76818a);
            box(0,-1.46f+j*.29f,.69f,3.72f,.44f,.38f,light);
            pop();
        }
        gem(0,11.5f,0,3.6f,INK);gem(0,11.5f,.86f,2.26f,light);
        socket(3,11,1);pop();
    }

    private void idol() {
        float spread=(z+x+c+v)*.7f+sin(t*.18f)*.17f;
        joint(0,6,-3,t*2);
        ring(7,.7f,12,SUN,1);ring(6.2f,.25f,24,light,1);
        for(int i=0;i<8;i++) {
            joint(0,0,0,45*i);gem(0,7,0,i%2==0?1.94f:1.32f,IVORY);pop();
        }
        pop();
        for(int s:BOTH) {
            for(int j=0;j<3;j++) {
                joint(s*3,2-j,-1,s*(39+j*28+spread*19-42*(1-open)));
                yaw(s*14);pitch(-8+12*sin(t*.13f+j));
                float length=10-j;
                shard(0,-length*.55f,0,2.14f,length*.64f,j==1?IVORY:SUN);
                rod(0,0,1,0,-length*.97f,1,.54f,j==1?shell:light);
                gem(0,-length*.75f,1.48f,1.83f,shell);pop();
            }
            joint(s*3,1,1,s*(26+spread*46));
            pitch(-34-spread*22);
            plate(0,-2,0,2.86f,6,3,.65f,0xe4a440);
            box(0,-4,0,3.26f,1.46f,3.38f,shell);pop();
        }
        shard(0,-5,0,3,7,shell);
        plate(0,0,0,7.13f,8,5,1.26f,0xe8ae42);
        core(.43f,2.82f,4.25f);
        joint(0,6,.8f,0);pitch(look-10*c);
        plate(0,0,0,7,6,5,1.25f,IVORY);
        box(0,2,0,7.7f,1.25f,5.8f,0xe5a530);
        for(int s:BOTH) {
            box(s*1.5f,.03f,2.55f,1.64f,2.02f,.44f,PINE);
            gem(s*1.52f,.35f,2.89f,.94f,MINT);
        }
        gem(0,2.42f,3,1.68f,shell);pop();socket(0,0,4);
    }
    private void sentinel(boolean guarding) {
        float brace=guarding?1:Math.max(c,v);
        scarf(5,BLUE,light,brace*.4f);
        plate(0,-.2f,0,10,10,6,1.76f,shell);
        core(1.2f,3.33f,3.42f);
        joint(0,6.32f,0,0);pitch(look+10*brace);
        plate(0,0,0,7.3f,6.7f,6.38f,1.16f,0x97a8c1);
        box(0,.08f,3.12f,6.4f,1.71f,.54f,NIGHT);
        box(0,.12f,3.43f,5.32f,.48f,.19f,light);
        box(0,-.65f,3.71f,.97f,4.65f,.97f,shell);
        for(int j=0;j<3;j++) box((j-1)*2.36f,3.42f,0,1.54f,2.35f,3.61f,shell);
        pop();
        for(int s:BOTH) {
            joint(s*5,2,0,s*(9+brace*13));
            plate(0,0,0,5.5f,5.5f,6.5f,.91f,0x849bb4);
            box(0,1.75f,0,5.77f,.72f,6.82f,light);
            rod(0,-1,0,0,-4,4,2.45f,INK);pop();
            joint(s*(6-2.28f*brace),-2+brace*2,7+z*9,s*(6-6*brace+14*z));
            yaw(s*(31-25*brace-17*z));
            bulwark();pop();
        }
        socket(0,0,8+z*9);
    }
    void bulwark() {
        plate(0,0,0,7.3f,14.2f,2.76f,1.19f,0xb3c6da);
        plate(0,0,1.23f,5.85f,12.7f,1.57f,.91f,shell);
        box(0,0,2.11f,.86f,12.18f,.44f,light);
        box(0,1.5f,2.11f,5.72f,.89f,.44f,light);
        for(int s:BOTH) for(int j:BOTH) gem(s*2.91f,j*6.2f,1.38f,.91f,IVORY);
        core(1.5f,2.5f,2.8f);
    }
}
