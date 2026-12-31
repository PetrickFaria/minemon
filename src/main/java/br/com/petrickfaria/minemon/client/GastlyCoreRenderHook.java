package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.GastlyAura;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@net.neoforged.fml.common.EventBusSubscriber(modid=Minemon.MOD_ID,value=Dist.CLIENT)
public final class GastlyCoreRenderHook {
    private static int auraFrames;
    private static double maxDistance;
    public static int auraFramesForValidation(){return auraFrames;}
    public static double maxCameraDistanceForValidation(){return maxDistance;}
    static void record(double distance){
        auraFrames++;
        maxDistance=Math.max(maxDistance,distance);
    }

    private static final java.util.WeakHashMap<MinemonCreature,java.lang.ref.WeakReference<GastlySmokeParticle>> active =
            new java.util.WeakHashMap<>();

    @SubscribeEvent
    public static void emit(EntityTickEvent.Post event){
        if (!(event.getEntity() instanceof MinemonCreature owner) || !owner.level().isClientSide()
                || !owner.isAlive() || !owner.getSpeciesSlug().equals("gastly")) return;
        var mc=Minecraft.getInstance();
        var camera=mc.gameRenderer.getMainCamera().position();
        if(owner.getBoundingBox().distanceToSqr(camera)>GastlyAura.MAX_RENDER_DISTANCE*GastlyAura.MAX_RENDER_DISTANCE)return;
        var ref=active.get(owner);
        var emitter=ref==null?null:ref.get();
        if(emitter!=null&&emitter.isAlive())return;
        emitter=GastlySmokeParticle.attach(owner);
        if(emitter!=null)active.put(owner,new java.lang.ref.WeakReference<>(emitter));
    }
}
