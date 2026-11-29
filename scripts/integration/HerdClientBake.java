package net.mandomc.verification;

import static java.nio.charset.StandardCharsets.UTF_8;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import com.google.gson.*;
import net.minecraft.client.resources.model.cuboid.*;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.resources.Identifier;
import org.joml.Vector3fc;
import com.mojang.blaze3d.platform.NativeImage;

/** Bake the actual shipped herd bone resources with the installed 26.3 Minecraft client. */
public final class HerdClientBake {
    static final class Sprite extends TextureAtlasSprite {
        Sprite(Identifier id,SpriteContents contents,int w,int h) {super(id,contents,w,h,0,0,0);}
    }
    public static void main(String[] args) throws Exception {
        var out=Path.of(args[1]);Files.createDirectories(out);
        try(var zip=new ZipFile(args[0])) {
            var entries=zip.stream().filter(e->e.getName().matches("assets/modelengine/models/(bantha|dewback)/[^/]+\\.json")).toList();
            int faces=0;
            for(var entry:entries) {
                var raw=zip.getInputStream(entry).readAllBytes();
                var json=JsonParser.parseString(new String(raw,UTF_8)).getAsJsonObject();
                var texture=json.getAsJsonObject("textures").entrySet().stream().filter(e->!e.getKey().equals("particle")).findFirst().orElseThrow().getValue().getAsString();
                var pair=texture.split(":",2);var tex="assets/"+pair[0]+"/textures/"+pair[1]+".png";
                var pixels=NativeImage.read(zip.getInputStream(zip.getEntry(tex)));int w=pixels.getWidth(),h=pixels.getHeight();
                var id=Identifier.parse(texture);var sprite=new Sprite(id,new SpriteContents(id,new FrameSize(w,h),pixels),w,h);
                var material=new BakedQuad.MaterialInfo(sprite,null,null,null,null,-1,null,0);
                var interner=new ModelBaker.Interner(){public Vector3fc vector(Vector3fc v){return v;}public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo m){return m;}};
                var cuboid=CuboidModel.fromStream(new StringReader(new String(raw,UTF_8)));
                var geometry=(UnbakedCuboidGeometry)cuboid.geometry();var state=new ModelState(){};
                var name=entry.getName().substring("assets/modelengine/models/".length()).replace('/','_').replace(".json","");
                try(var writer=new PrintWriter(out.resolve(name+".quads").toFile(),UTF_8)) {
                    for(var element:geometry.elements())for(var face:element.faces().entrySet()) {
                        var f=face.getValue();var q=FaceBakery.bakeQuad(interner,element.from(),element.to(),f.uvs(),f.rotation(),material,face.getKey(),state,element.rotation());
                        writer.print(q.direction());for(int i=0;i<4;i++){var p=q.position(i);long uv=q.packedUV(i);writer.printf(java.util.Locale.ROOT," %.9f %.9f %.9f %.9f %.9f",p.x(),p.y(),p.z(),UVPair.unpackU(uv),UVPair.unpackV(uv));}writer.println();faces++;
                    }
                }
                Files.write(out.resolve(name+".png"),zip.getInputStream(zip.getEntry(tex)).readAllBytes());sprite.close();
            }
            System.out.println("Minecraft26.3 CuboidModel/FaceBakery: "+entries.size()+" shipped bone models / "+faces+" native baked faces");
        }
    }
}
