package dev.echo;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;

// Each joint has its own local frame. Coordinates are in sixteenths of a block.
class Spirit {
    int alpha=244;
    static Identifier white;
    final MatrixStack m;
    final VertexConsumer out;
    static final int DARK=0x191b32, INK=0x343451, WHITE=0xfff7dc;
    static final int[][] FACES={{4,5,7,6},{1,0,2,3},{0,4,6,2},{5,1,3,7},{2,6,7,3},{0,1,5,4}};
    static final int[] SHADE={238,178,196,216,255,138};
    Spirit(WorldRenderContext ctx) {
        if(white==null) {
            NativeImage image=new NativeImage(1,1,false);
            image.setColor(0,0,-1);
            white=MinecraftClient.getInstance().getTextureManager().registerDynamicTexture("echo",new NativeImageBackedTexture(image));
        }
        m=ctx.matrixStack();
        out=ctx.consumers().getBuffer(RenderLayer.getEntityTranslucent(white));
    }
    void box(float x,float y,float z,float w,float h,float d,int rgb) {
        Matrix4f mat=m.peek().getPositionMatrix();
        for(int f=0;f<6;f++) {
            int k=SHADE[f];
            for(int n:FACES[f]) out.vertex(mat,x+((n&1)-.5f)*w,y+((n>>1&1)-.5f)*h,z+((n>>2)-.5f)*d)
                .color((rgb>>16&255)*k/255,(rgb>>8&255)*k/255,(rgb&255)*k/255,alpha)
                .texture(.5f,.5f).overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                .normal(0,1,0).next();
        }
    }
    void joint(float x,float y,float z,float angle) {
        m.push();
        m.translate(x,y,z);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
    }
    void gem(float x,float y,float z,float size,int color) {
        joint(x,y,z,45);
        box(0,0,0,size,size,size*.6f,color);
        m.pop();
    }
}
