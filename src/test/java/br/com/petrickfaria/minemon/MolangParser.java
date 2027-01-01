package br.com.petrickfaria.minemon;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.objects.Reference2DoubleOpenHashMap;
import java.util.Map;
import java.util.function.Supplier;
import software.bernie.geckolib.animation.state.*;
import software.bernie.geckolib.loading.json.typeadapter.*;
import software.bernie.geckolib.loading.json.raw.*;
import software.bernie.geckolib.loading.definition.geometry.GeometryDescription;
import software.bernie.geckolib.cache.animation.Animation;
import software.bernie.geckolib.loading.math.MathParser;
import software.bernie.geckolib.loading.math.value.Variable;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/** Sample actual GeckoLib 5 expressions with an animation clock in seconds. */
public final class MolangParser {
    // Use the same deserializers outside FML. Loading the global game resource
    // manager here would require a running client and populated registries.
    static final com.google.gson.Gson GSON = new com.google.gson.GsonBuilder()
        .registerTypeAdapter(Animation.KeyframeMarkers.class, KeyFrameMarkersAdapter.deserializer())
        .registerTypeAdapter(BakedAnimations.class, BakedAnimationsAdapter.deserializer())
        .registerTypeAdapter(GeometryDescription.class, GeometryDescription.gsonDeserializer())
        .registerTypeAdapter(Cube.class, Cube.deserializer())
        .registerTypeAdapter(UVUnion.class, UVUnion.deserializer())
        .registerTypeAdapter(UVFaces.class, UVFaces.deserializer())
        .create();
    private double time;
    private final Reference2DoubleOpenHashMap<Variable> queries = new Reference2DoubleOpenHashMap<>();

    public void setValue(String key, double value) {
        if (key.equals("query.anim_time")) time = value;
        else queries.put(MathParser.getVariableFor(key), value);
    }
    public Supplier<Double> parseExpression(String text) {
        var value = MathParser.compileMolang(text);
        return () -> value.get(new ControllerState(new AnimationPoint(null,null,null,time,null),
                null,0,0,false,null,new GeoRenderState.Impl(),queries));
    }
    static Animation bake(Map.Entry<String,JsonElement> entry, MolangParser parser) {
        var clips = new JsonObject();
        clips.add(entry.getKey(),entry.getValue());
        return GSON.fromJson(clips,BakedAnimations.class).getAnimation(entry.getKey());
    }
}
