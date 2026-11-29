package net.mandomc.verification;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;

/** Export the actual Minecraft classic player mesh in its native seated pose for fit review. */
public final class HerdRiderBake {
    static final class Capture implements VertexConsumer {
        final List<float[]> vertices=new ArrayList<>();float[] current;
        void flush(){if(current!=null){vertices.add(current);current=null;}}
        public VertexConsumer addVertex(float x,float y,float z){flush();current=new float[]{x,y,z,0,0};return this;}
        public VertexConsumer setUv(float u,float v){current[3]=u;current[4]=v;return this;}
        public VertexConsumer setColor(int r,int g,int b,int a){return this;}
        public VertexConsumer setColor(int c){return this;}
        public VertexConsumer setUv1(int a,int b){return this;}
        public VertexConsumer setUv2(int a,int b){return this;}
        public VertexConsumer setUv3(float a,float b){return this;}
        public VertexConsumer setNormal(float x,float y,float z){return this;}
        public VertexConsumer setLineWidth(float w){return this;}
    }
    public static void main(String[] args)throws Exception {
        var root=LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE,false),64,64).bakeRoot();
        var player=new PlayerModel(root,false);var state=new AvatarRenderState();state.isPassenger=true;state.mainArm=HumanoidArm.RIGHT;
        state.leftArmPose=HumanoidModel.ArmPose.EMPTY;state.rightArmPose=HumanoidModel.ArmPose.EMPTY;state.speedValue=1;state.scale=1;state.ageScale=1;
        player.setupAnim(state);var poses=new PoseStack();poses.mulPose(new org.joml.Matrix4f().rotationY((float)Math.PI));poses.scale(-.9375f,-.9375f,.9375f);poses.translate(0,-1.501,0);
        var sink=new Capture();player.renderToBuffer(poses,sink,0xf000f0,0,0xffffffff);sink.flush();
        try(var w=new PrintWriter(args[0],java.nio.charset.StandardCharsets.UTF_8)) {
            for(int i=0;i<sink.vertices.size();i+=4){w.print("rider");for(int j=0;j<4;j++)for(float f:sink.vertices.get(i+j))w.printf(Locale.ROOT," %.9f",f);w.println();}
        }
        System.out.println("Actual Minecraft26.3 PlayerModel seated pose: "+sink.vertices.size()/4+" quads");
    }
}
