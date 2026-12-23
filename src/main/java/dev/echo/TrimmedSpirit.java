package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Trim ornaments in rig space, shared by all six animated bodies. */
abstract class TrimmedSpirit extends Spirit {
    Trims trims=Trims.NONE;
    boolean partial;
    TrimmedSpirit(WorldRenderContext ctx) {super(ctx);}

    void equipment(EchoClient.View view) {
        partial=view.set.pieces()==2;
        trims=view.trims;
        accent=trims.color(0);
    }

    // The two-piece form suspends the articulated weapons from a moving core.
    void focusCore(float time,float attack,int color) {
        int light=energy(color);
        joint(0,1,0,time*1.7f);
        float size=4.4f+attack;
        ring(size,.44f,8,INK,1);
        for(int side:BOTH) {
            arc(size,.32f,9,side*MathHelper.PI/2,2.35f,light,true);
            gem(0,side*size,.37f,1.6f,light);
            gem(0,side*size,.91f,.7f,WHITE);
        }
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time*3));
        gem(0,0,0,3.9f,DARK);
        gem(0,0,.74f,3,light);
        gem(0,0,-.74f,3,light);
        glow(0,0,1.8f,6+attack*2,light,174);
        m.pop();
    }

    void ornaments(Aspect aspect,float time) {
        if(trims.code()==0) return;
        int primary=accent;
        accent=0; // each ornament keeps its own material, even with several colors
        float shoulder=switch(aspect) {
            case IRON -> 17;
            case ASH -> 12;
            case CHAIN,GEM -> 10;
            default -> 8;
        };
        float crown=partial?8:switch(aspect) {
            case IRON -> 15;
            case LEAF,ASH -> 16;
            default -> 19;
        };
        for(int slot=0;slot<4;slot++) {
            var inlay=trims.material(slot);
            if(inlay==null) continue;
            float bob=.37f*MathHelper.sin(time*.13f+slot);
            for(int s:BOTH) {
                if(slot==0 && s<0) continue;
                float x=s*switch(slot) {
                    case 0 -> 0;
                    case 1 -> shoulder;
                    case 2 -> partial?4.4f:shoulder*.68f;
                    default -> partial?7:shoulder*.57f;
                };
                float y=switch(slot) {
                    case 0 -> crown;
                    case 1 -> partial?5:6.7f;
                    case 2 -> partial?-3:-6.6f;
                    default -> partial?-8:aspect==Aspect.IRON?-20:-15;
                };
                float z=slot==0?2:slot==1?-1:slot==2?3:0;
                joint(x,y+bob,z,slot==0?0:s*(slot==1?-22:12));
                float scale=(slot==0?1.08f:slot==1?.93f:.74f)*(partial?.78f:1);
                m.scale(scale,scale,scale);
                if(detail) {
                    mounting(inlay,time+slot*5);
                    // A matching relief on both faces stays visible in rear view.
                    for(int face:BOTH) {
                        m.push();
                        if(face<0) m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
                        m.translate(0,0,.61f);
                        emblem(trims.motif(slot),inlay.light);
                        m.pop();
                    }
                } else gem(0,0,0,3.3f,inlay.light);
                m.pop();
            }
        }
        accent=primary;
    }

    private void mounting(Trims.Inlay inlay,float time) {
        int c=inlay.light,d=inlay.dark;
        box(0,0,0,4.25f,4.15f,1,d);
        box(0,0,0,3.86f,3.76f,1.08f,DARK);
        float pulse=.5f+.5f*MathHelper.sin(time*.17f);
        switch(inlay) {
            case REDSTONE -> {
                for(int s:BOTH) {
                    box(s*2.3f,0,0,.28f,4.48f,.54f,c);
                    gem(s*2.3f,s*(pulse*4-2),0,.89f,WHITE);
                }
            }
            case LAPIS -> {
                for(int s:BOTH) {
                    box(0,s*2.42f,0,3.72f,.36f,.55f,c);
                    for(int i=-1;i<=1;i++) box(i*1.32f,s*2.83f,0,.37f,i==0?1.4f:.84f,.53f,c);
                }
            }
            case EMERALD -> {
                glow(0,0,.8f,5.7f,c,108+(int)(pulse*92));
                glow(0,0,-.8f,5.7f,c,108+(int)(pulse*92));
                for(int s:BOTH) star(s*2.26f,s*2.26f,0,.7f+.68f*pulse,c);
            }
            case AMETHYST,DIAMOND -> {
                for(int s:BOTH) {
                    joint(s*2.36f,inlay==Trims.Inlay.DIAMOND?0:1.35f,0,s*27);
                    gem(0,0,0,2.24f,d);gem(0,.44f,0,1.86f,c);
                    gem(0,1.15f,0,.78f,WHITE);m.pop();
                }
            }
            case NETHERITE -> {
                for(int s:BOTH) {
                    joint(s*2.43f,0,0,-s*14);
                    box(0,0,0,1.52f,5,1.8f,d);
                    box(0,1.77f,0,1.62f,.4f,1.92f,c);
                    box(0,-1.68f,0,1.62f,.36f,1.92f,INK);m.pop();
                }
            }
            case QUARTZ -> {
                ring(3.26f,.3f,24,c,1);
                arc(3.71f,.34f,12,time*.08f,2.1f,WHITE,true);
            }
            case COPPER -> {
                for(int s:BOTH) {
                    float bend=s*(2.7f+.78f*MathHelper.sin((int)(time*.5f)*4));
                    stroke(s*2,-2,bend,.22f,.25f,c);
                    stroke(bend,.22f,s*2,2,.25f,c);
                    gem(bend,.22f,0,.68f,WHITE);
                }
            }
            case IRON -> {
                for(int s:BOTH) for(int q:BOTH) box(s*2,q*2,0,.82f,.82f,1.35f,c);
            }
            case GOLD -> {
                for(int s:BOTH) {
                    joint(s*1.55f,-2.28f,0,s*(12+9*pulse));
                    box(0,-.74f,0,.32f,1.65f,.34f,c);gem(0,-1.8f,0,1.19f,c);m.pop();
                }
            }
        }
    }

    private void stroke(float x,float y,float u,float v,float width,int color) {
        float dx=u-x,dy=v-y;
        joint((x+u)/2,(y+v)/2,0,(float)Math.toDegrees(Math.atan2(dy,dx)));
        box(0,0,0,MathHelper.sqrt(dx*dx+dy*dy)+width*.45f,width,.22f,color);
        m.pop();
    }

    private void emblem(Trims.Motif pattern,int c) {
        switch(pattern) {
            case SENTRY -> {
                box(0,1.32f,0,3.17f,.45f,.28f,c);
                for(int s:BOTH) {
                    box(s*1.4f,.43f,0,.42f,1.98f,.26f,c);
                    stroke(s*1.4f,-.52f,0,-1.54f,.43f,c);
                }
                gem(0,.15f,.13f,.9f,WHITE);
            }
            case DUNE -> {
                for(int s:BOTH) for(int i=0;i<2;i++) stroke(s*1.55f,-1.33f+i*1.31f,0,.12f+i*1.31f,.48f,c);
            }
            case COAST -> {
                for(int i=0;i<2;i++) {
                    float y=-1.2f+i*1.47f;
                    stroke(-1.55f,y,-.33f,y,.45f,c);stroke(-.33f,y,.38f,y+.82f,.45f,c);
                    stroke(.38f,y+.82f,1.55f,y+.82f,.45f,c);
                }
            }
            case WILD -> {
                box(0,0,0,.45f,3.14f,.2f,c);gem(0,1.28f,.16f,.86f,WHITE);
                for(int s:BOTH) stroke(0,-.74f,s*1.43f,.84f,.68f,c);
            }
            case WARD -> {
                for(int s:BOTH) {
                    stroke(s*1.55f,1.44f,s*.92f,-.28f,.62f,c);
                    stroke(s*.92f,-.28f,0,-1.48f,.44f,c);
                }
                box(0,.43f,.14f,.46f,1.55f,.22f,WHITE);
            }
            case EYE -> {
                for(int s:BOTH) for(int q:BOTH) stroke(s*1.7f,0,0,q*1.25f,.37f,c);
                gem(0,0,.18f,1.2f,c);box(0,0,.58f,.26f,1.06f,.22f,WHITE);
            }
            case VEX -> {
                gem(0,-.38f,0,1.23f,c);
                for(int s:BOTH) {
                    stroke(s*.36f,0,s*1.52f,1.55f,.52f,c);
                    stroke(s*1.52f,1.55f,s*1.42f,-.56f,.36f,c);
                }
            }
            case TIDE -> {
                box(0,0,0,.4f,3.32f,.27f,c);box(0,-.32f,0,2.88f,.42f,.26f,c);
                for(int s:BOTH) box(s*1.23f,.51f,0,.4f,1.86f,.28f,c);
            }
            case SNOUT -> {
                box(0,0,0,3.28f,1.95f,.28f,c);
                for(int s:BOTH) box(s*.78f,-.04f,.2f,.58f,1.05f,.28f,DARK);
            }
            case RIB -> {
                box(0,0,0,.34f,3.48f,.25f,WHITE);
                for(int s:BOTH) for(int i=-1;i<=1;i++) stroke(0,i+.37f,s*(1.3f+i*.21f),i-.29f,.37f,c);
            }
            case SPIRE -> {
                for(int s:BOTH) stroke(s*1.36f,-1.5f,0,1.65f,.39f,c);
                box(0,-.96f,0,.43f,1.47f,.3f,WHITE);
            }
            case WAYFINDER -> {
                ring(1.37f,.28f,12,c,1);stroke(-.98f,-1.06f,.98f,1.06f,.45f,WHITE);
                gem(.9f,.96f,.22f,.78f,c);
            }
            case SHAPER -> {
                for(int s:BOTH) {
                    box(s*.52f,s*1.27f,0,2.09f,.48f,.26f,c);
                    box(s*1.32f,s*.44f,0,.48f,2.13f,.26f,c);
                }
                gem(0,0,.12f,.82f,WHITE);
            }
            case SILENCE -> {
                for(int i=-2;i<=2;i++) box(i*.68f,0,0,.37f,3.55f-.99f*Math.abs(i),.24f,i==0?WHITE:c);
            }
            case RAISER -> {
                for(int s:BOTH) {
                    stroke(0,1.52f,s*1.52f,.36f,.43f,c);
                    box(s*.88f,-.59f,0,.48f,1.74f,.23f,c);
                }
            }
            case HOST -> {
                ring(1.34f,.43f,4,c,1);
                for(int s:BOTH) for(int q:BOTH) gem(s*1.3f,q*1.3f,0,.56f,WHITE);
            }
        }
    }
}
