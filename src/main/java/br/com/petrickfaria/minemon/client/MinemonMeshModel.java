package br.com.petrickfaria.minemon.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.GeoQuad;
import software.bernie.geckolib.cache.model.GeoVertex;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;

import java.io.IOException;
import java.util.Map;
import java.util.WeakHashMap;

/** Adds authored indexed surfaces to the GeckoLib skeleton cached by the resource loader. */
final class MinemonMeshModel {
    private static final Map<BakedGeoModel, BakedGeoModel> BAKED = new WeakHashMap<>();

    static synchronized BakedGeoModel bake(Identifier location, BakedGeoModel skeleton) {
        return BAKED.computeIfAbsent(skeleton, model -> {
            var path = location.withPath("geckolib/models/" + location.getPath() + ".geo.json");
            try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(path).openAsReader()) {
                var meshes = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("minemon_mesh");
                if (meshes == null) return model;
                var roots = new GeoBone[model.topLevelBones().length];
                for (int i = 0; i < roots.length; i++) roots[i] = bakeBone(model.topLevelBones()[i], null, meshes);
                return new BakedGeoModel(roots, model.properties());
            } catch (IOException exception) {
                throw new IllegalStateException("Could not load Minemon mesh " + path, exception);
            }
        });
    }

    private static GeoBone bakeBone(GeoBone skeleton, GeoBone parent, JsonObject meshes) {
        var children = new GeoBone[skeleton.children().length];
        var geometry = meshes.getAsJsonObject(skeleton.name());
        var part = new CuboidGeoBone(parent, skeleton.name(), children,
                geometry == null ? new GeoCube[0] : new GeoCube[]{bakeSurface(geometry)},
                skeleton.pivotX(), skeleton.pivotY(), skeleton.pivotZ(),
                skeleton.baseRotX(), skeleton.baseRotY(), skeleton.baseRotZ());
        for (int i = 0; i < children.length; i++) children[i] = bakeBone(skeleton.children()[i], part, meshes);
        return part;
    }

    private static GeoCube bakeSurface(JsonObject surface) {
        var points = surface.getAsJsonArray("vertices");
        var vertices = new GeoVertex[points.size() / 5];
        for (int i = 0; i < vertices.length; i++) {
            int offset = i * 5;
            vertices[i] = new GeoVertex(points.get(offset).getAsFloat(), points.get(offset+1).getAsFloat(),
                    points.get(offset+2).getAsFloat(), points.get(offset+3).getAsFloat(), points.get(offset+4).getAsFloat());
        }
        var faces = surface.getAsJsonArray("triangles");
        var quads = new GeoQuad[faces.size() / 3];
        for (int i = 0; i < quads.length; i++) {
            var a = vertices[faces.get(i*3).getAsInt()];
            var b = vertices[faces.get(i*3+1).getAsInt()];
            var c = vertices[faces.get(i*3+2).getAsInt()];
            var ab = new Vector3f(b.posX()-a.posX(), b.posY()-a.posY(), b.posZ()-a.posZ());
            var ac = new Vector3f(c.posX()-a.posX(), c.posY()-a.posY(), c.posZ()-a.posZ());
            var normal = ab.cross(ac);
            if (normal.lengthSquared() > 1e-18F) {
                normal.normalize();
                // The entity vertex buffer uses quads. Its second triangle is degenerate.
                quads[i] = new GeoQuad(new GeoVertex[]{a,b,c,c}, normal.x, normal.y, normal.z, Direction.UP);
            }
        }
        return new GeoCube(quads, Vec3.ZERO, Vec3.ZERO, new Vec3(1,1,1));
    }

    private MinemonMeshModel() {}
}
