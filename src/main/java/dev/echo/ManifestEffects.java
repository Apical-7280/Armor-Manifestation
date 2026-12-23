package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

// Camera-relative spell geometry shared by the five non-mechanical rigs.
abstract class ManifestEffects extends TrimmedSpirit {
    final WorldRenderContext ctx;
    static final int MINT=0x76ffc4, PINE=0x175646, HIDE=0x98532e, COPPER=0xe69448,
        SILVER=0xb4bccd, NIGHT=0x282438, LILAC=0xb98aff, SUN=0xffbc29, IVORY=0xfff1c3,
        WINE=0x8b203d, ICE=0x8fffff, SEA=0x157ac4, BLUE=0x153475, LAVA=0xff5522,
        HOT=0xffbf39, BASALT=0x452e49;
    float t,age,z,x,c,v,fade;
    int slot,light,rank;
    Matrix4f viewInverse;
    Vec3d muzzle;
    ManifestEffects(WorldRenderContext ctx) {super(ctx);this.ctx=ctx;}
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
    // Sample the actual attachment point after all the weapon's joints have moved.
    void socket(float x,float y,float z) {
        if(viewInverse==null) return;
        Vector3f q=m.peek().getPositionMatrix().transformPosition(new Vector3f(x,y,z));
        viewInverse.transformPosition(q);
        muzzle=new Vec3d(q.x,q.y,q.z);
    }
    // Keep the square crystal silhouette, with lit tips and a darker lower cut.
    void shard(float a,float b,float d,float w,float h,int color) {
        if(w<=0 || h<=0 || alpha<=0) return;
        var mat=m.peek().getPositionMatrix();
        float dx=w,dz=0;
        for(int j=0;j<4;j++) {
            int k=(j%2==0?242:182)-(j>1?23:0);
            for(int s:BOTH) {
                int side=s>0?k:k-46;
                int tip=tint(color,s>0?318:k+32);
                point(mat,a+dx,b,d+dz,tint(color,side+30),alpha);
                point(mat,a-dz,b,d+dx,tint(color,side-23),alpha);
                point(mat,a,b+h*s,d,tip,alpha);
                point(mat,a,b+h*s,d,tip,alpha);
            }
            float old=dx;dx=-dz;dz=old;
        }
    }
    void floor(float r,float y,float w,int color) {
        joint(0,y,0,0);pitch(90);ring(r,w,36,color,1);pop();
    }
    // A folded leaf. The center rib remains visible from either side of the cloak.
    void leaf(float width,float height,int color) {
        var mat=m.peek().getPositionMatrix();
        for(int s:BOTH) {
            int tone=tint(color,s<0?250:184);
            point(mat,0,0,0,tint(color,135),alpha);
            point(mat,s*width*.72f,height*.19f,0,tone,alpha);
            point(mat,s*width,height*.48f,0,tone,alpha);
            point(mat,0,height*.49f,width*.39f,tint(color,295),alpha);
            point(mat,0,height*.49f,width*.39f,tint(color,295),alpha);
            point(mat,s*width,height*.48f,0,tone,alpha);
            point(mat,s*width*.62f,height*.76f,0,tint(color,208),alpha);
            point(mat,0,height,0,MINT,alpha);
        }
        if(detail) {
            rod(0,0,0,0,height*.49f,width*.4f,width*.095f,MINT);
            rod(0,height*.49f,width*.4f,0,height,0,width*.085f,MINT);
        }
    }
    // Flat sides and cut corners give each chain link a forged profile.
    static final float[] LINK_X={-.56f,.56f,1,1,.56f,-.56f,-1,-1};
    static final float[] LINK_Y={1.45f,1.45f,1,-1,-1.45f,-1.45f,-1,1};
    void link(float w,int color) {
        var mat=m.peek().getPositionMatrix();
        float d=w*.23f;
        for(int j=0;j<8;j++) {
            int n=(j+1)%8;
            float x1=w*LINK_X[j],y1=w*LINK_Y[j],x2=w*LINK_X[n],y2=w*LINK_Y[n];
            int face=tint(color,j==0 || j==7?300:j==3 || j==4?185:244);
            int side=tint(color,j<2 || j>6?215:138);
            point(mat,x1*.73f,y1*.81f,d,side,alpha);point(mat,x2*.73f,y2*.81f,d,side,alpha);
            point(mat,x2*1.25f,y2*1.18f,d,face,alpha);point(mat,x1*1.25f,y1*1.18f,d,face,alpha);
            point(mat,x1*1.25f,y1*1.18f,d,face,alpha);point(mat,x2*1.25f,y2*1.18f,d,face,alpha);
            point(mat,x2*1.25f,y2*1.18f,-d,side,alpha);point(mat,x1*1.25f,y1*1.18f,-d,side,alpha);
            if(detail) {
                point(mat,x1*.73f,y1*.81f,-d,side,alpha);point(mat,x2*.73f,y2*.81f,-d,side,alpha);
                point(mat,x2*1.25f,y2*1.18f,-d,face,alpha);point(mat,x1*1.25f,y1*1.18f,-d,face,alpha);
            }
        }
    }

    void effects(Vec3d pos,Vec3d anchor,float angle,EchoClient.View state,boolean first) {
        alpha=(int)(228*fade);
        if(alpha==0) return;
        float travel=ramp(0,slot==3?24:13);
        m.push();
        m.translate(pos.x,pos.y,pos.z);
        yaw(-angle);
        if(slot>=1 && slot<=3) {
            float reach=(float)trims.reach(1);
            m.scale(reach,1,reach);
        }
        if(slot==4) summon(travel);
        else switch(state.a) {
            case LEAF -> forest(travel,first);
            case CHAIN -> shackles(travel,first);
            case GOLD -> sanctuary(first);
            case GEM -> refraction(first);
            case ASH -> inferno(travel,first);
            default -> {}
        }
        pop();
        if(slot==4) return;

        // The muzzle is sampled in the same camera-relative frame as the target.
        // Basic attacks in first person have no held model. Start at the shoulder.
        Vec3d previous=muzzle!=null?muzzle:first?
            new Vec3d(-.65,1.34,.68).rotateY(-angle*MathHelper.RADIANS_PER_DEGREE).add(pos):anchor;
        if(slot==0) {
            var target=ctx.world().getEntityById(state.target);
            if(target==null) return;
            Vec3d mid=target.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos()).add(0,target.getHeight()*.5,0);
            if(state.a!=Aspect.ASH && (!first || muzzle!=null || mid.dotProduct(
                    Vec3d.fromPolar(ctx.camera().getPitch(),ctx.camera().getYaw()))>0))
                ray(previous,mid,state.a,0,state.basic);
            onTarget(mid,state.a,0,state.basic);
        } else if(switch(state.a) {
            case CHAIN,GEM,ASH -> slot!=2;
            case LEAF -> slot==2;
            default -> false;
        }) {
            for(int i=0;i<state.marks.length;i++) {
                var enemy=ctx.world().getEntityById(state.marks[i]);
                if(enemy==null) continue;
                Vec3d mid=enemy.getLerpedPos(ctx.tickDelta()).subtract(ctx.camera().getPos()).add(0,enemy.getHeight()*.5,0);
                if(state.a==Aspect.GEM && slot==1) ray(previous,mid,state.a,i,false);
                onTarget(mid,state.a,i,false);
                previous=mid;
            }
        }
    }

    void summon(float u) {
        float r=.5f+u*1.6f;
        floor(r,.1f,.038f,light);
        joint(0,.12f,0,0);pitch(90);
        for(int j=0;j<3;j++) arc(r*.91f,.064f,12,j*TAU/3+age*.11f,1.46f,light,true);
        pop();
        for(int j=0;j<12;j++) {
            yaw(30);
            float h=(age*.13f+j*.3f)%2.6f;
            shard(0,h,1.4f,.048f,.19f,light);
            if(j%3==0) star(0,h,1.4f,.19f,light);
        }
    }

    void forest(float u,boolean first) {
        if(slot==1) {
            // Ribbons sweep back from the mantle, shedding leaves as they thin.
            for(int s:BOTH) {
                for(int j=0;j<3;j++) {
                    joint(s*.47f,1.21f-j*.36f,0,s*(35-j*20));
                    yaw(s*(-13-j*3));pitch(172+j*5);
                    streak((4.85f-j*.57f)*x,.097f,j==1?IVORY:MINT);
                    pop();
                }
                for(int j=0;j<7;j++) {
                    float h=(age*.083f+j*.18f)%1;
                    joint(s*(.6f+h*(.95f+.45f*sin(j*2))),1.43f-h*.84f+.38f*cos(j),-h*4.82f,s*(age*9+j*29));
                    pitch(-48+h*90);leaf(.094f*(1-h*.74f),.38f*(1-h*.71f),j%2==0?MINT:0x79bc48);
                    pop();
                }
            }
        }
        if(slot==2) {
            float radius=.4f+7*u;
            floor(radius,.18f,.045f,MINT);
            joint(0,.19f,0,0);pitch(90);
            for(int j=0;j<6;j++) {
                float q=j*TAU/6+age*.092f;
                arc(radius*.91f,.11f,10,q,.77f,MINT,true);
                star(sin(q+.77f)*radius*.91f,cos(q+.77f)*radius*.91f,0,.24f,IVORY);
            }
            pop();
        }
        if(slot==3) {
            floor(.45f+2.69f*u,.08f,.05f,MINT);
            // Open from the outside in. The front row lies low to keep the
            // player's hands and the horizon visible inside the crown.
            for(int row=0;row<2;row++) {
                for(int j=0;j<12;j++) {
                    yaw(30);
                    float open=ramp(1+row*3,9+row*3)*fade;
                    if(open<=0) continue;
                    joint(0,.06f,1.26f-row*.34f,0);
                    pitch(28+45*u+11*row+sin(t*.16f+j)*4);
                    float h=open*(row==0?1.81f:1.29f)*(first?.76f:1);
                    leaf(.35f*open,h,row==0?(j%2==0?0x278860:PINE):0x72d894);
                    star(0,h,.018f,.112f+.045f*sin(j+t*.22f),IVORY);
                    pop();
                }
                yaw(15);
            }
            for(int j=0;j<23;j++) {
                yaw(137.5f);
                float phase=(age*.028f+j*.27f)%1;
                float h=phase*3.16f,r=1.21f+(j%5)*.42f+sin(phase*5)*.24f;
                joint(0,h,r,age*6+j*43);
                float size=sin(phase*MathHelper.PI)*v;
                if(j%3==0) star(0,0,0,.26f*size,IVORY);
                else {yaw(t*3+j*7);leaf(.096f*size,.36f*size,j%2==0?MINT:0x98cd63);}
                pop();
            }
        }
    }

    void shackles(float u,boolean first) {
        if(slot==1 || slot==3) {
            // Ring of links leaving the caster, followed by the locks on each mob.
            int old=alpha;
            alpha=(int)(alpha*(1-ramp(5,13)));
            if(alpha>0) {
                float r=.7f+5.2f*ramp(0,13);
                floor(r,.12f,.053f,LILAC);
                for(int j=0;j<12;j++) {
                    yaw(30);joint(0,.15f,r,0);
                    pitch(94);link(.079f+.11f*u,SILVER);pop();
                }
            }
            alpha=old;
        }
        if(slot==2) {
            float r=.7f+5.1f*u;
            for(int j=0;j<48;j++) {
                yaw(7.5f);joint(0,(first?.41f:.77f)+.14f*sin(t*.33f+j*TAU/12),r,90);
                yaw(j%2*60);link(r*.046f,j%2==0?LILAC:SILVER);pop();
            }
            // A small stationary ward remains even when there are no enemies.
            yaw(-t*2);
            if(!first) for(int j=0;j<6;j++) {
                yaw(60);joint(0,1.02f,1.06f,0);
                float h=.32f*c;
                gem(0,0,0,h,NIGHT);gem(0,0,.093f,h*.72f,LILAC);
                star(0,0,.19f,.17f*c,IVORY);
                pop();
            }
            floor(1.06f,.12f,.042f,LILAC);
        }
    }

    void shield(float radius,int color,int accent) {
        if(radius<=.01f) return;
        var mat=m.peek().getPositionMatrix();
        for(int i=0;i<6;i++) {
            float q=TAU*i/6,d=TAU*(i+1)/6;
            point(mat,0,0,-.022f,color,0);
            point(mat,sin(q)*radius,cos(q)*radius,-.022f,color,alpha/3);
            point(mat,sin(d)*radius,cos(d)*radius,-.022f,color,alpha/3);
            point(mat,0,0,-.022f,color,0);
        }
        ring(radius,radius*.068f,6,color,1);
        ring(radius*.85f,radius*.027f,6,accent,1);
        star(0,radius,.02f,radius*.22f,WHITE);
    }

    void sanctuary(boolean first) {
        if(slot==0) return;
        float r=slot==3?3.4f:1.6f;
        if(first) alpha=alpha*2/3;
        floor(r,.08f,.06f,SUN);
        yaw(age*(slot==3?.95f:2));
        for(int j=0;j<12;j++) {
            yaw(30);
            if(slot==1) {
                float h=(age*.15f+j*.54f)%2.8f;
                for(int s:BOTH) rod(0,h,1.45f,s*.19f,h-.19f,1.45f,.043f,IVORY);
                gem(0,h-.33f,1.45f,.095f,SUN);
                star(0,h+.07f,1.45f,.18f,SUN);
            } else if(slot==2) {
                joint(0,(first?.73f:1.12f)+.075f*sin(j+age*.39f),r,0);
                shield(.49f*c,SUN,IVORY);
                gem(0,0,0,.146f,WHITE);gem(0,0,.049f,.084f,SUN);
                pop();
            } else {
                float h=v*(j%2==0?3.47f:2.58f);
                joint(0,.11f,r,0);pitch(-90);streak(h,.147f,SUN);pop();
                box(0,h/2,r,.041f,h,.041f,IVORY);
                shard(0,h,r,.145f,.37f,SUN);
                star(0,h,r,.35f*v,IVORY);
                shard(0,.25f,r,.135f,.24f,SUN);
                // High arches link neighboring columns above the player's head.
                if(j%2==0 && v>0) for(int k=0;k<8;k++) {
                    float q=k*TAU/48,d=(k+1)*TAU/48;
                    rod(sin(q)*r,h+.44f*v*sin(3*q),cos(q)*r,sin(d)*r,h+.44f*v*sin(3*d),cos(d)*r,.042f,IVORY);
                }
            }
        }
        if(slot==3) {
            floor(r*.68f,.12f,.041f,IVORY);
            floor(r,3.47f*v,.043f,SUN);
            joint(0,.11f,0,0);pitch(90);
            for(int j=0;j<12;j++) {
                m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(30));
                shard(0,2.83f,0,.21f,.45f,SUN);
                gem(0,2.16f,.01f,.19f,IVORY);
            }
            pop();
        }
    }

    void refraction(boolean first) {
        if(slot==2) {
            if(first) alpha=alpha*2/3;
            yaw(t*2);
            for(int j=0;j<8;j++) {
                yaw(45);joint(0,first?.61f:1.12f,1.65f,0);
                shield((first?.67f:.74f)*c,ICE,SEA);
                shard(0,0,0,.102f,.28f,SEA);
                star(0,0,.15f,.19f*c,ICE);pop();
            }
        }
        if(slot==3) {
            yaw(t*3);
            for(int j=0;j<8;j++) {
                yaw(45);
                joint(0,3.56f*v,2.45f,0);
                yaw(t*4);shard(0,0,0,.24f,.61f,j%2==0?ICE:SEA);
                pitch(90);ring(.34f,.031f,6,ICE,1);pop();
            }
            joint(0,3.56f*v,0,0);pitch(90);
            ring(2.45f,.041f,8,SEA,1);ring(2.29f,.026f,8,ICE,1);pop();
        }
    }
    void inferno(float u,boolean first) {
        if(slot==0 || slot==1) {
            // Accelerate the hot leading edge through the same fan as the sword.
            float swing=ramp(1,9);
            float r=(slot==0?2:4)*(.54f+.64f*u);
            float q=-1.15f+2.3f*swing;
            float span=Math.min(1.96f,2.3f*swing);
            joint(0,first?.87f:1.07f,0,-31+22*x);pitch(90);
            arc(r,.085f+.16f*x,30,q-span,span,LAVA,true);
            arc(r+.069f+.06f*x,.044f+.055f*x,30,q-span*.87f,span*.87f,HOT,true);
            arc(r*.89f,.027f,20,q-span+.12f,span*.74f,IVORY,true);
            star(r*sin(q),r*cos(q),0,.23f+.2f*x,HOT);
            for(int j=0;j<15;j++) {
                float a=q-j*span/15;
                float dr=r-.055f*(j%4);
                joint(dr*sin(a),dr*cos(a),-.13f*(j%3),-a*57.296f+54);
                shard(0,0,0,.032f,.16f*(1-j/16f),j%2==0?HOT:LAVA);
                pop();
            }
            pop();
        }
        if(slot==2) {
            yaw(age*4);
            for(int j=0;j<18;j++) {
                yaw(20);
                float h=(age*.11f+j*.4f)%2.32f;
                float w=(first?.06f:.12f)*sin(h*1.35f);
                joint(0,h,1.36f,-15);
                shard(0,0,0,w,w*3.42f,LAVA);
                shard(0,-.04f,-w,w*.49f,w*1.95f,HOT);
                glow(0,0,0,3*w,LAVA,148);pop();
            }
            floor(1.29f,.1f,.045f,HOT);
        }
        if(slot==3) {
            floor(.8f+5.8f*u,.12f,.071f,HOT);
            for(int i=0;i<16;i++) {
                yaw(22.5f);
                float h=v*(i%2==0?1.76f:1.28f)*(first?.65f:1);
                if(h<=0) continue;
                joint(0,.07f,1.33f,0);
                pitch(28+43*u+(i%2)*13+(first?10:0));
                float w=h*.248f;
                shard(0,h,0,w,h,i%2==0?BASALT:0xab2921);
                for(int s:BOTH) {
                    rod(0,0,0,0,h,s*w,.067f*v,LAVA);
                    rod(0,h,s*w,0,2*h,0,.061f*v,HOT);
                    rod(0,h,s*w,s*w*.75f,1.15f*h,0,.046f*v,LAVA);
                }
                shard(0,1.9f*h,0,.137f*v,.4f*v,HOT);
                star(0,2.14f*h,0,.24f*v,HOT);
                pop();
                float r=.84f+5.6f*u;
                rod(0,.09f,.88f,.22f,.09f,r*.57f,.059f*v,LAVA);
                rod(.22f,.09f,r*.57f,0,.09f,r,.053f*v,HOT);
                for(int j=0;j<2;j++) {
                    float phase=(age*.061f+j*.48f+i*.24f)%1;
                    float lift=phase*(1-phase)*5;
                    shard(.24f*sin(i+j),.12f+lift,1.57f+phase*3.65f,.047f*v,.19f*v,j==0?HOT:LAVA);
                }
            }
        }
    }

    void ray(Vec3d start,Vec3d end,Aspect aspect,int index,boolean basic) {
        Vec3d dir=end.subtract(start);
        float len=(float)dir.length();
        if(len<.04f) return;
        m.push();m.translate(start.x,start.y,start.z);
        m.multiply(new Quaternionf().rotationTo(0,0,1,(float)dir.x/len,(float)dir.y/len,(float)dir.z/len));
        float progress=ramp(index*1.65f,5+index*1.65f);
        float size=basic?.66f:1;
        if(aspect==Aspect.CHAIN) {
            int count=MathHelper.clamp(Math.round(len/.24f),1,44);
            float stride=len/count;
            for(int i=0;i<count;i++) {
                float q=(i+.5f)/count;
                if(q>progress+.09f) break;
                joint(0,0,len*q,i%2*80);
                pitch(90);link(stride*.36f*size,Math.abs(q-progress)<.08f?IVORY:i%2==0?SILVER:LILAC);pop();
            }
            star(0,0,len*progress,.23f*size,LILAC);
        } else {
            float reach=len*progress;
            int old=alpha;
            alpha=(int)(alpha*.75f);
            streak(reach,.111f*size,light);
            alpha=old;
            box(0,0,reach/2,.025f*size,.025f*size,reach,WHITE);
            joint(0,0,reach,age*14);
            if(aspect==Aspect.LEAF) {
                pitch(90);shard(0,0,0,.093f*size,.33f*size,MINT);
                for(int s:BOTH) rod(0,-.12f,0,s*.14f,-.35f,0,.042f*size,MINT);
            } else {
                int n=aspect==Aspect.GEM?6:12;
                ring(.194f*size,.024f*size,n,light,1);
                star(0,0,0,.31f*size,light);
            }
            pop();
            if(detail && !basic) {
                for(int j=0;j<3;j++) {
                    float q=.15f+.85f*((age*.118f+j/3f)%1);
                    joint(0,0,q*reach,t*7+j*120);
                    if(aspect==Aspect.LEAF) {
                        joint(0,.105f,0,25);pitch(80);leaf(.039f,.2f,MINT);pop();
                    } else if(aspect==Aspect.GOLD) {
                        gem(0,.102f,0,.085f,SUN);
                        gem(0,-.102f,0,.085f,IVORY);
                    } else ring(.104f,.021f,6,ICE,1);
                    pop();
                }
            }
        }
        pop();
    }

    void onTarget(Vec3d mid,Aspect a,int index,boolean basic) {
        m.push();m.translate(mid.x,mid.y,mid.z);
        if(slot==0 || slot==1 && a==Aspect.GEM) {
            m.push();m.multiply(ctx.camera().getRotation());
            m.translate(0,0,.39f);
            burst(basic?.47f:.73f,ramp(3+index*1.65f,12+index*1.65f),a==Aspect.GEM?6:10,light);
            pop();
        }
        if(a==Aspect.CHAIN) cage();
        if(a==Aspect.GEM && slot==3) crystalColumn(index);
        if(a==Aspect.LEAF && slot==2) {
            m.push();m.multiply(ctx.camera().getRotation());
            gem(0,1.38f,0,.25f,PINE);gem(0,1.38f,.077f,.158f,MINT);
            for(int s:BOTH) rod(s*.29f,1.42f,0,0,1.17f,0,.037f,MINT);
            star(0,1.38f,.151f,.16f,IVORY);pop();
        }
        if(a==Aspect.ASH && slot!=0) {
            for(int j=0;j<7;j++) {
                yaw(51.43f);
                float q=(age*.082f+j*.32f)%1;
                shard(0,-.64f+q*1.74f,.5f+.31f*q,.052f,.18f,j%2==0?HOT:LAVA);
            }
        }
        pop();
    }

    void cage() {
        yaw(age*3);
        if(slot==3) {
            float h=2.46f*v;
            float r=.89f;
            for(int j=0;j<8;j++) {
                yaw(45);
                box(0,-.84f+h*.5f,r,.066f,h,.066f,j%2==0?LILAC:0x776299);
                box(0,-.84f+h*.5f,r+.032f,.022f,h,.02f,IVORY);
                box(0,-.8f,r,.15f,.25f,.15f,INK);
                shard(0,h-.81f,r,.136f,.32f*v,SILVER);
                gem(0,h-1.09f,r,.158f,LILAC);
            }
            floor(r,h-1.08f,.071f,LILAC);
            floor(r,h-1.19f,.028f,IVORY);
            floor(r,-.82f,.065f,LILAC);
        }
        int links=slot==0?14:18;
        float radius=slot==0?.58f:.69f;
        for(int i=0;i<links;i++) {
            yaw(360f/links);
            float y=slot==1?-.61f:-.33f;
            joint(0,y+.11f*sin(i*TAU/links*2),radius,90);
            yaw(i%2*64);link(.09f,i%2==0?LILAC:SILVER);pop();
        }
        if(slot==3 || slot==1) {
            for(int j=0;j<4;j++) {
                yaw(90);joint(0,slot==1?-.56f:-.36f,slot==1?.74f:.93f,0);
                gem(0,0,0,.244f,NIGHT);
                gem(0,0,.082f,.179f,LILAC);
                gem(0,0,.144f,.085f,WHITE);
                pop();
            }
        }
    }

    void crystalColumn(int index) {
        float height=4.37f;
        float progress=ramp(2+index*.47f,9+index*.47f);
        float len=(height+.82f)*progress;
        joint(0,height,0,0);pitch(90);
        streak(len,.27f*v,ICE);
        box(0,0,len/2,.067f*v,.067f*v,len,WHITE);
        pop();
        yaw(t*3+index*19);
        shard(0,height,0,.39f*v,.86f*v,SEA);
        star(0,height,.4f,.48f*v,ICE);
        for(int j=0;j<3;j++) {
            yaw(120);
            shard(0,height+.2f,.51f,.112f*v,.45f*v,ICE);
        }
        joint(0,height-.69f,0,0);pitch(90);ring(.61f*v,.041f,6,ICE,1);pop();
        joint(0,height-len+.16f,0,0);pitch(90);ring(.51f*v,.041f,6,ICE,1);pop();
        if(progress>.82f) {
            floor(.74f,-.79f,.05f,SEA);
            floor(.64f,-.78f,.034f,ICE);
            for(int j=0;j<6;j++) {
                yaw(60);
                shard(0,-.71f,.74f,.064f,.18f*v,ICE);
            }
        }
    }
}
