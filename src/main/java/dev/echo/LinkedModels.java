package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

/** Articulated, texture-independent models. No third-party renderer is loaded. */
abstract class LinkedModels extends ManifestEffects {
    static final int BRASS=0xe8aa54, BRONZE=0x975031, STEEL=0x63798d, CARBON=0x1d2437, GLASS=0x55dbec;
    static final int[] BLOOMS={0x87dbff,0xff8fd1,0x7effae};
    static final int[] BUDS={0x4967ba,0x9c468e,0x2e8663};
    int metal,shade;
    float look,open;
    LinkedModels(WorldRenderContext ctx) {super(ctx);}

    void model(EchoClient.View view) {
        switch(view.a) {
            case MACHINE -> machinist(view.remaining(3)>0);
            case GARDEN -> gardener(view.remaining(3)>0);
            case ENGINE -> reactor(view);
            default -> throw new IllegalArgumentException();
        }
    }

    // Local XY cog. The teeth and spokes rotate with the axle, not the mounting plate.
    void cog(float r,float spin,int color) {
        joint(0,0,0,spin);
        int n=detail?10:6;
        ring(r*.79f,r*.21f,n*2,color,1);
        for(int i=0;i<n;i++) {
            joint(0,0,0,i*360f/n);
            box(0,r*.92f,0,r*.26f,r*.28f,r*.26f,color);
            if(i%2==0) box(0,r*.43f,0,r*.17f,r*.72f,r*.15f,color);
            pop();
        }
        box(0,0,0,r*.49f,r*.49f,r*.47f,BRONZE);
        gem(0,0,r*.26f,r*.26f,IVORY);
        pop();
    }
    void claw(float close) {
        plate(0,0,0,3.5f,3.25f,3.35f,.55f,BRONZE);
        box(0,0,1.5f,4.24f,2.6f,1.17f,BRASS);
        for(int s:BOTH) {
            joint(s*1.46f,0,1.81f,0);
            yaw(s*(27-38*close));
            box(0,0,1.65f,1.24f,1.53f,3.52f,STEEL);
            rod(0,0,3,-s*1.05f,0,4.24f,1.15f,BRASS);
            pop();
        }
    }
    private void machinist(boolean fast) {
        float turn=t*(fast?17:3.6f),reach=z*6+x*4+c*3;
        // Counter-rotating flywheels and twin copper pressure vessels.
        for(int s:BOTH) {
            joint(s*3.1f,-1,-4.5f,0);
            box(0,0,0,4.12f,11.4f,4.32f,COPPER);
            for(int j:BOTH) box(0,j*4.4f,0,4.5f,1.3f,4.68f,BRONZE);
            rod(0,5.74f,0,0,8,-1,1.51f,STEEL);
            joint(0,0,-2.6f,0);cog(3.22f,s*turn,BRASS);pop();
            pop();
        }
        plate(0,0,0,10,9,5.55f,1.13f,BRONZE);
        plate(0,0,2.73f,8.85f,7.76f,1,.75f,CARBON);
        joint(0,0,3.87f,0);cog(3.46f,turn,BRASS);pop();
        for(int s:BOTH) {
            joint(s*5,2,0,s*(12+11*sin(t*.12f+s)));
            plate(0,0,0,4.5f,4.5f,5,.78f,STEEL);
            joint(0,0,3,0);cog(1.97f,-turn*1.5f,COPPER);pop();
            float rise=fast?2.7f*sin(.35f*t+s):0;
            float extension=s<0?reach:2*v;
            rod(0,0,0,s*4,-4+rise,1,2,BRASS);
            rod(s*4,-4+rise,1,s*2,-4+rise,6+extension,1.67f,STEEL);
            rod(s*4,-3+rise,1,s*3,-3+rise,4+extension*.42f,.78f,COPPER);
            joint(s*2,-4+rise,6+extension,0);
            pitch(18-extension*4);yaw(-s*17);
            claw(.4f+.45f*sin(t*.09f+s));
            if(s<0) socket(0,0,5.6f);
            pop();pop();
        }
        joint(0,6.76f,.46f,0);pitch(look);
        plate(0,0,0,8.3f,5.5f,6.82f,1.3f,BRASS);
        box(0,0,3.19f,9.3f,2.65f,1.44f,BRONZE);
        for(int s:BOTH) {
            joint(s*2.06f,.24f,4.27f,0);
            ring(1.72f,.55f,8,BRASS,1);
            plate(0,0,0,2.63f,2.63f,.66f,.41f,CARBON);
            gem(0,0,.44f,1.5f,GLASS);
            star(-.4f,.42f,.84f,1.21f,IVORY);pop();
        }
        box(0,2.85f,0,9.82f,.83f,7.65f,STEEL);
        box(0,3.77f,0,5.5f,1.5f,4.22f,BRASS);pop();
        for(int i=0;i<=rank;i++) {
            joint((i-rank*.5f)*2.4f,-6,-.31f,0);
            box(0,0,0,1.55f,2.51f,1.64f,STEEL);
            shard(0,-2.26f,0,.58f,1.29f+.25f*cos(.31f*t+i),light);pop();
        }
    }

    void blossom(float size,int petals,float angle) {
        joint(0,0,0,angle);
        for(int i=0;i<petals;i++) {
            joint(0,0,0,i*360f/petals);
            pitch(-17+6*sin(.15f*t+i));
            shard(0,size*.57f,0,size*.26f,size*.56f,i%2==0?light:IVORY);
            pop();
        }
        gem(0,0,size*.11f,size*.53f,SUN);
        glow(0,0,size*.33f,size*1.38f,light,132);
        pop();
    }
    private void gardener(boolean tree) {
        float lifted=tree?.76f:v;
        if(!partial) {
            // Segmented seedpod skirt, opening like a flower during a blessing.
            for(int j=0;j<7;j++) {
                m.push();yaw(j*360f/7);
                joint(0,-2,1.8f,0);pitch(162-24*lifted+6*sin(t*.12f+j));
                leaf(2.16f,10.4f+sin(t*.11f+j),j%2==0?shade:PINE);pop();pop();
            }
            plate(0,.5f,0,6.28f,8,4.31f,1.04f,shade);
            for(int s:BOTH) {
                joint(s*3,1,-1,s*(39+19*lifted+5*sin(.12f*t)));
                pitch(-26);leaf(2.8f,12+metal*2,shade);
                if(metal>0) {pitch(28);leaf(2.23f,8.4f,light);}
                pop();
                rod(s*2.9f,2,0,s*6,-1+4*c,2,1.5f,PINE);
                rod(s*6,-1+4*c,2,s*5.41f,1+4*c,5+5*z,1.2f,shade);
                joint(s*5.41f,1+4*c,5+5*z,0);blossom(2.3f,6,t*s*1.6f);pop();
            }
            joint(0,6.3f,.48f,4*sin(.091f*t));pitch(look);
            plate(0,0,0,6.7f,5.8f,5.72f,.96f,IVORY);
            box(0,.24f,2.78f,5.8f,2.4f,.56f,PINE);
            for(int s:BOTH) {
                gem(s*1.32f,.2f,3.11f,1.13f,light);
                joint(s*2.71f,2,0,-s*27);leaf(1.87f,5+metal*1.31f,shade);pop();
            }
            for(int i=-1;i<=1;i++) {
                joint(i*2.44f,2.5f+cos(i*1.93f),2.48f,0);
                blossom(i==0?2.43f:1.81f,6+metal,t*.53f);pop();
            }
            pop();
        }
        joint(0,.61f,partial?0:3.2f,0);blossom(partial?4.87f:2.69f,6+metal*2,t*2);socket(0,0,1.7f);pop();
        for(int j=0;j<3+metal+rank;j++) {
            float a=t*.06f+TAU*j/(3+metal+rank);
            joint(7.4f*cos(a),sin(a*2)*3-2,7.4f*sin(a),a*54);
            shard(0,0,0,.69f,2,j%2==0?light:IVORY);pop();
        }
    }

    void emitter(float recoil) {
        plate(0,0,0,4.84f,4.46f,7.45f,.75f,STEEL);
        box(0,0,4.26f,3.34f,3.08f,4.31f,CARBON);
        joint(0,0,6.54f,t*4);
        ring(1.68f,.45f,8,light,1);
        gem(0,0,0,1.53f,GLASS);
        star(0,0,.78f,1.12f+recoil*2.23f,WHITE);pop();
        for(int s:BOTH) {
            box(s*2.22f,0,2.58f,.77f,2.88f,8.9f,INK);
            box(s*2.63f,0,2.58f,.18f,1.13f,7.48f,light);
        }
    }
    private void reactor(EchoClient.View state) {
        boolean shield=state.remaining(2)>0;
        boolean lock=state.remaining(3)>LinkedPowers.FLASH;
        boolean visor=(state.modules&LinkedResources.VISION)!=0;
        if(!partial) {
            plate(0,0,0,9.84f,10,6.5f,1.58f,CARBON);
            for(int s:BOTH) {
                joint(s*3.36f,1,2.5f,s*18);
                plate(0,0,0,3.21f,7.72f,2.52f,.85f,STEEL);
                box(0,.41f,1.36f,.57f,5.78f,.37f,GLASS);pop();
                joint(s*4,-4,-3,s*15);
                pitch(18+45*x);
                plate(0,0,0,3.32f,6.94f,4,.56f,shade);
                box(0,-3.2f,0,3.48f,1.39f,4.19f,CARBON);
                boolean boosted=(state.modules&LinkedResources.BOOST)!=0;
                shard(0,-4.74f,0,1.28f,(boosted?3.7f:2.6f)+6*x+sin(t*.3f),light);pop();
            }
            joint(0,7,0,0);pitch(look-24*v);
            plate(0,0,0,7.68f,6.6f,6.92f,1.27f,shade);
            box(0,0,3.48f,6.62f,2,.81f,CARBON);
            box(0,0,3.94f,visor?6.6f:4.23f,.62f,.15f,visor?SUN:light);
            if(visor) star(-2,0,4.11f,2.26f,SUN);
            for(int s:BOTH) {
                joint(s*3.81f,1,0,s*7);
                box(0,0,0,1.43f,4.59f,3.98f,STEEL);
                box(0,3,-.42f,.5f,4,.78f,light);pop();
            }
            pop();
        }
        joint(0,0,partial?0:4.2f,t*3);
        ring(2.94f,.57f,6,STEEL,1);
        ring(2.16f,.27f,12,light,1);
        gem(0,0,0,2,CARBON);
        star(0,0,.71f,2.2f+z,light);pop();
        for(int s:BOTH) {
            joint(s*(partial?5.8f:7.8f),1.1f+sin(.13f*t+s)+4*v,1.3f+3*z,0);
            pitch(lock?-65:look*.71f);
            if(!partial) rod(-s*3,2,-1,0,0,0,1.81f,STEEL);
            emitter(z);
            if(s<0) socket(0,0,7);
            pop();
            for(int i=0;i<rank+(shield?1:0);i++) {
                joint(s*(9.2f+i),-3.5f-i*1.8f,1,s*19);
                box(0,0,0,3.46f,.84f,2.6f,STEEL);
                box(0,0,1.41f,2.31f,.48f,.26f,GLASS);pop();
            }
        }
    }
}
