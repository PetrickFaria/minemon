package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.entity.SpeciesDefinitions;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** GeckoLib/Forge client adapter for Cobblemon 1.8.2's ghostly_smoke emitter. */
public final class GastlySmokeParticle extends SingleQuadParticle {
    private static final java.util.concurrent.atomic.AtomicInteger LARGE_COUNT=new java.util.concurrent.atomic.AtomicInteger(),SMALL_COUNT=new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger FAR_RENDER_COUNT=new java.util.concurrent.atomic.AtomicInteger();
    private static volatile double MAX_RENDER_DISTANCE_FOR_VALIDATION;
    private static volatile SpriteSet LARGE_SPRITES,SMALL_SPRITES;
    public static int largeSpawnsForValidation(){return LARGE_COUNT.get();}
    public static int smallSpawnsForValidation(){return SMALL_COUNT.get();}
    public static int farRendersForValidation(){return FAR_RENDER_COUNT.get();}
    public static double maxRenderDistanceForValidation(){return MAX_RENDER_DISTANCE_FOR_VALIDATION;}
    private static final java.util.concurrent.atomic.AtomicInteger SPAWN_COUNT = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger NATIVE_EMITTER_COUNT = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger NATIVE_SOURCE_SAMPLE_COUNT = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger NATIVE_TICK_COUNT = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger NATIVE_LARGE_SLOT = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger NATIVE_SMALL_SLOT = new java.util.concurrent.atomic.AtomicInteger();
    private static volatile double MAX_NATIVE_EMITTER_DRIFT;
    private static volatile double MAX_NATIVE_SOURCE_DISTANCE_FROM_GASTLY;
    private final SpriteSet sprites;
    private final net.minecraft.world.entity.Entity owner;
    private final int slot;
    private final boolean small;
    private final boolean followsOwner;
    private final double emitterX, emitterY, emitterZ;

    private GastlySmokeParticle(ClientLevel level, double x, double y, double z,
                                double xd, double yd, double zd, SpriteSet sprites,boolean small,
                                net.minecraft.world.entity.Entity owner,int slot,boolean followsOwner) {
        super(level, x, y, z, xd, yd, zd, sprites.get(0,1));
        this.sprites = sprites;
        this.emitterX=x;this.emitterY=y;this.emitterZ=z;
        this.owner=owner;this.slot=slot;this.small=small;this.followsOwner=followsOwner;
        // Particle's default constructor adds random velocity. Keep native and
        // attached aura sprites within a compact body radius. GeckoLib's
        // xd/yd/zd are motion values, never entity IDs.
        this.xd = this.yd = this.zd = 0;
        this.lifetime = br.com.petrickfaria.minemon.entity.GastlyAura.LIFETIME; // Native maximum lifetime: 0.8 s.
        this.gravity = 0.0F;
        this.friction = 0.96F;
        this.hasPhysics = false;
        this.setAlpha(br.com.petrickfaria.minemon.entity.GastlyAura.OPACITY);
        this.setSpriteFromAge(sprites);
        this.setColor(0xBE / 255.0F, 0x81 / 255.0F, 0xE8 / 255.0F);
        this.updateSourceSize(0.0F);
        if(followsOwner)this.followBody();
    }

    public static int spawnCountForValidation() {
        return SPAWN_COUNT.get();
    }
    public static int nativeEmitterCountForValidation(){return NATIVE_EMITTER_COUNT.get();}
    public static int nativeSourceSampleCountForValidation(){return NATIVE_SOURCE_SAMPLE_COUNT.get();}
    public static int nativeEmitterTickCountForValidation(){return NATIVE_TICK_COUNT.get();}
    public static double maxNativeEmitterDriftForValidation(){return MAX_NATIVE_EMITTER_DRIFT;}
    public static double maxNativeSourceDistanceFromGastlyForValidation(){return MAX_NATIVE_SOURCE_DISTANCE_FROM_GASTLY;}
    public static Particle createNativeSmokeForValidation(ClientLevel level,double x,double y,double z,
                                                           double xd,double yd,double zd){
        SpriteSet sprites=LARGE_SPRITES;
        if(sprites==null)return null;
        return new Provider(sprites).createParticle(
                br.com.petrickfaria.minemon.registry.ModParticles.GASTLY_GHOSTLY_SMOKE.get(),
                level,x,y,z,xd,yd,zd,level.random);
    }

    @Override
    public void tick() {
        if (aura != null) {
            if (owner.isRemoved() || !owner.isAlive()) remove();
            else setPos(owner.getX(), owner.getY(), owner.getZ());
            return;
        }
        super.tick();
        if(followsOwner){
            if(owner==null || owner.isRemoved()){remove();return;}
            followBody();
        }
        if(Boolean.getBoolean("minemon.clientSmokeTest")&&followsOwner){
            NATIVE_TICK_COUNT.incrementAndGet();
            double dx=x-owner.getX(),dy=y-owner.getY(),dz=z-owner.getZ();
            MAX_NATIVE_EMITTER_DRIFT=Math.max(MAX_NATIVE_EMITTER_DRIFT,Math.sqrt(dx*dx+dy*dy+dz*dz));
        }
        if (this.removed) return;
        float progress = (float) this.age / (float) this.lifetime;
        this.setSpriteFromAge(this.sprites);
        this.setColor(lerp(progress, 0xBE, 0x7B) / 255.0F,
                lerp(progress, 0x81, 0x23) / 255.0F,
                lerp(progress, 0xE8, 0xD6) / 255.0F);
        // Cobblemon's variable.shrink curve controls the sprite size. Its
        // eight native nodes expand quickly and taper slightly near the end.
        this.updateSourceSize(progress);
    }

    private void updateSourceSize(float progress) {
        float[] nodes = {0.0F, 0.81F, 1.0F, 1.0F, 1.0F, 1.0F, 0.98F, 0.90F};
        float position = Math.min(1.0F, Math.max(0.0F, progress)) * (nodes.length - 1);
        int low = (int) position;
        int high = Math.min(nodes.length - 1, low + 1);
        float sample = nodes[low] + (nodes[high] - nodes[low]) * (position - low);
        this.quadSize = (small?br.com.petrickfaria.minemon.entity.GastlyAura.SMALL_SIZE:br.com.petrickfaria.minemon.entity.GastlyAura.LARGE_SIZE) * SpeciesDefinitions.get("gastly").scale() * sample;
    }

    private void followBody(){ followBody(1.0F); }
    private void followBody(float partialTick){
        if(owner==null)return;
        float scale=SpeciesDefinitions.get("gastly").scale();
        double angle=slot*2.3999632297+owner.tickCount*.012;
        // Keep the approved orbit; the normal core pass records its opaque silhouette.
        double bodyWidth=br.com.petrickfaria.minemon.entity.ModelMetrics.bodyWidth("gastly")*scale;
        double radius=br.com.petrickfaria.minemon.entity.GastlyAura.particleOrbitRadius(bodyWidth);
        double center=br.com.petrickfaria.minemon.entity.ModelMetrics.bodyCenterY("gastly")*scale;
        if(owner instanceof br.com.petrickfaria.minemon.entity.MinemonCreature pokemon && pokemon.isDefeated())center+=br.com.petrickfaria.minemon.entity.ModelMetrics.defeatedOffset("gastly",scale);
        double height=br.com.petrickfaria.minemon.entity.ModelMetrics.bodyHeight("gastly")*scale;
        net.minecraft.world.phys.Vec3 renderPosition=owner.getPosition(partialTick);
        double px=renderPosition.x+Math.cos(angle)*radius,pz=renderPosition.z+Math.sin(angle)*radius;
        double py=renderPosition.y+center+((slot%3)-.65)*height*.32*br.com.petrickfaria.minemon.entity.GastlyAura.RADIAL_DISTRIBUTION_SCALE;
        this.xo=this.x;this.yo=this.y;this.zo=this.z;setPos(px,py,pz);
    }
    private static int lerp(float t, int from, int to) {
        return Math.round(from + (to - from) * Math.min(1.0F, Math.max(0.0F, t)));
    }

    @Override protected Layer getLayer(){ return Layer.TRANSLUCENT; }

    // Submit the original twelve slots as one particle group. Keep their
    // sprites and lifecycle across frames instead of allocating per draw.
    private GastlySmokeParticle[] aura;
    static GastlySmokeParticle attach(br.com.petrickfaria.minemon.entity.MinemonCreature owner) {
        if (LARGE_SPRITES==null || SMALL_SPRITES==null || !(owner.level() instanceof ClientLevel level)) return null;
        var group = new GastlySmokeParticle(level,owner.getX(),owner.getY(),owner.getZ(),
                0,0,0,LARGE_SPRITES,false,owner,0,false);
        group.aura = new GastlySmokeParticle[12];
        group.setSize(4,4);
        for (int i=0;i<group.aura.length;i++)
            group.aura[i] = new GastlySmokeParticle(level,owner.getX(),owner.getY(),owner.getZ(),
                    0,0,0,i<5?LARGE_SPRITES:SMALL_SPRITES,i>=5,owner,i,true);
        net.minecraft.client.Minecraft.getInstance().particleEngine.add(group);
        return group;
    }

    @Override public void extract(net.minecraft.client.renderer.state.QuadParticleRenderState state,
                                  net.minecraft.client.Camera camera, float partial) {
        if (aura == null) { super.extract(state,camera,partial);return; }
        if (owner.getBoundingBox().distanceToSqr(camera.position())>2500 || owner.isRemoved())return;
        for (var sprite:aura) {
            int phase = sprite.small ? 1+(sprite.slot-5)*2 : sprite.slot*3;
            if (owner.tickCount<phase) continue;
            sprite.age = Math.floorMod(owner.tickCount-phase,sprite.lifetime);
            sprite.setSpriteFromAge(sprite.sprites);
            float progress=Math.clamp((sprite.age+partial)/sprite.lifetime,0F,1F);
            sprite.setColor(lerp(progress,0xBE,0x7B)/255F,lerp(progress,0x81,0x23)/255F,lerp(progress,0xE8,0xD6)/255F);
            sprite.updateSourceSize(progress);
            sprite.followBody(partial);
            sprite.xo=sprite.x;sprite.yo=sprite.y;sprite.zo=sprite.z;
            sprite.extract(state,camera,partial);
            if (MinemonRenderer.VALIDATING) {
                SPAWN_COUNT.incrementAndGet();
                (sprite.small?SMALL_COUNT:LARGE_COUNT).incrementAndGet();
            }
        }
        if (MinemonRenderer.VALIDATING) GastlyCoreRenderHook.record(Math.sqrt(owner.distanceToSqr(camera.position())));
    }

    @Override protected void extractRotatedQuad(net.minecraft.client.renderer.state.QuadParticleRenderState state,
                net.minecraft.client.Camera camera, org.joml.Quaternionf rotation, float partial){
        if(owner==null){super.extractRotatedQuad(state,camera,rotation,partial);return;}
        var relative=new net.minecraft.world.phys.Vec3(xo+(x-xo)*partial,yo+(y-yo)*partial,zo+(z-zo)*partial)
                .subtract(camera.position());
        float ratio=(float)GastlyCoreMask.depthRatio(owner,camera,relative,partial);
        float size=quadSize;
        quadSize*=ratio;
        try {
            extractRotatedQuad(state, rotation,(float)relative.x*ratio,(float)relative.y*ratio,(float)relative.z*ratio,partial);
        } finally {quadSize=size;}
        if(Boolean.getBoolean("minemon.clientSmokeTest")){
            double distance=relative.length();

            if(distance>=32)FAR_RENDER_COUNT.incrementAndGet();
            MAX_RENDER_DISTANCE_FOR_VALIDATION=Math.max(MAX_RENDER_DISTANCE_FOR_VALIDATION,distance);
        }
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final boolean small;
        public Provider(SpriteSet sprites){this(sprites,false);}
        public Provider(SpriteSet sprites,boolean small) {
            this.sprites = sprites;this.small=small;
            if(small)SMALL_SPRITES=sprites;else LARGE_SPRITES=sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double xd, double yd, double zd, net.minecraft.util.RandomSource random) {
            NATIVE_EMITTER_COUNT.incrementAndGet();
            if(Boolean.getBoolean("minemon.clientSmokeTest")){
                double closest=Double.POSITIVE_INFINITY;
                for(var entity:level.entitiesForRendering())if(entity instanceof br.com.petrickfaria.minemon.entity.MinemonCreature pokemon
                        &&pokemon.getSpeciesSlug().equals("gastly"))
                    closest=Math.min(closest,entity.distanceToSqr(x,y,z));
                if(Double.isFinite(closest)){
                    NATIVE_SOURCE_SAMPLE_COUNT.incrementAndGet();
                    MAX_NATIVE_SOURCE_DISTANCE_FROM_GASTLY=Math.max(
                            MAX_NATIVE_SOURCE_DISTANCE_FROM_GASTLY,Math.sqrt(closest));
                }
            }
            br.com.petrickfaria.minemon.entity.MinemonCreature owner=null;
            double closest=Double.POSITIVE_INFINITY;
            for(var entity:level.entitiesForRendering())if(entity instanceof br.com.petrickfaria.minemon.entity.MinemonCreature pokemon
                    &&pokemon.getSpeciesSlug().equals("gastly")){
                double distance=entity.distanceToSqr(x,y,z);
                if(distance<closest){closest=distance;owner=pokemon;}
            }
            int slot=small?5+Math.floorMod(NATIVE_SMALL_SLOT.getAndIncrement(),7)
                    :Math.floorMod(NATIVE_LARGE_SLOT.getAndIncrement(),5);
            GastlySmokeParticle particle=new GastlySmokeParticle(level, x, y, z, xd, yd, zd,
                    this.sprites,small,owner,slot,owner!=null);
            if(Boolean.getBoolean("minemon.clientSmokeTest")){
                double dx=particle.x-particle.emitterX,dy=particle.y-particle.emitterY,dz=particle.z-particle.emitterZ;
                MAX_NATIVE_EMITTER_DRIFT=Math.max(MAX_NATIVE_EMITTER_DRIFT,Math.sqrt(dx*dx+dy*dy+dz*dz));
            }
            return particle;
        }
    }
}
