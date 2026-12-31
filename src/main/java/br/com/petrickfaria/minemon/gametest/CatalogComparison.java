package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.entity.*;
import br.com.petrickfaria.minemon.registry.ModEntities;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** One real creature per 16x16 cell. The identical Forge fixture is installed
 * in an archived source tree by tools/install_catalog_fixture.py. */
@net.neoforged.fml.common.EventBusSubscriber(modid="minemon_gen1")
public final class CatalogComparison {
    private static boolean combatProbe(MinemonCreature mob) {
        return mob.getTags().contains("catalog-combat-probe");
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void shotLaunched(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel
                && event.getEntity() instanceof br.com.petrickfaria.minemon.entity.ElementalProjectile shot
                && shot.getOwner() instanceof MinemonCreature shooter && combatProbe(shooter)) {
            var victim = shooter.getTarget();
            System.out.println("[CATALOG SHOT] "+shooter.getSpeciesSlug()+" shot="+shot.getUUID()+" pos="+shot.position()
                    +" velocity="+shot.getDeltaMovement()+" target="+(victim==null?null:victim.getBoundingBox())
                    +" aim="+shooter.attackAimPoint(victim)+" damage="+shot.damageForValidation());
        }
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void shotImpact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        var shot=event.getProjectile();
        if (shot.getOwner() instanceof MinemonCreature shooter && combatProbe(shooter)) {
            var impact=event.getRayTraceResult();
            System.out.println("[CATALOG IMPACT] "+shooter.getSpeciesSlug()+" shot="+shot.getUUID()+" hit="+impact.getType()
                    +" pos="+impact.getLocation()+" travelTicks="+shot.tickCount);
        }
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void shotSegment(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof br.com.petrickfaria.minemon.entity.ElementalProjectile shot
                && shot.getOwner() instanceof MinemonCreature shooter && combatProbe(shooter)
                && shooter.getTarget() != null) {
            var target = shooter.getTarget();
            System.out.println("[CATALOG SEGMENT] "+shooter.getSpeciesSlug()+" shot="+shot.getUUID()+" age="+shot.tickCount
                    +" pos="+shot.position()+" velocity="+shot.getDeltaMovement()+" target="+target.getBoundingBox()
                    +" hittable="+target.canBeHitByProjectile());
        }
    }

    private static final class Sample {
        final MinemonCreature mob;
        final BlockPos cell;
        Vec3 previous;
        double distance, maxStep, minY=Double.MAX_VALUE, maxY=-Double.MAX_VALUE;
        int slept, obstruction, moved, awake, responded;
        Cow attacker;
        boolean returned;
        final boolean fixedHover;

        Sample(ServerLevel level,String slug,BlockPos base){
            cell=base;
            var profile = SpeciesBehaviorProfiles.profile(slug);
            fixedHover = profile == SpeciesBehaviorProfiles.Profile.FLOAT_HALF || profile == SpeciesBehaviorProfiles.Profile.FLOAT_LOW;
            boolean water=SpeciesBehaviorProfiles.isAquatic(slug);
            for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                boolean border=x==0||z==0||x==15||z==15;
                for(int y=0;y<=(border?18:water?14:3);y++){
                    boolean ledge=(x==10 && z>=6 && z<10 && y<=(water?7:1));
                    var block=border||y==0||ledge?Blocks.STONE:water?Blocks.WATER:Blocks.AIR;
                    level.setBlock(base.offset(x,y,z),block.defaultBlockState(),2);
                }
            }
            mob=ModEntities.SPECIES.get(slug).get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if(mob==null)throw new IllegalStateException(slug);
            mob.snapTo(base.getX()+6.5,base.getY()+(water?8:SpeciesBehaviorProfiles.isAirborne(slug)?5:1),base.getZ()+7.5,0,0);
            mob.setPersistenceRequired();
            if (java.util.Set.of("blastoise", "voltorb", "golem", "rhyhorn", "doduo").contains(slug)) mob.addTag("catalog-combat-probe");
            if(!level.addFreshEntity(mob))throw new IllegalStateException("Spawn failed "+slug);
            previous=mob.position();
        }

        void tick(ServerLevel level,int tick) {
            // These species travel vertically to a fixed hover height. Start their
            // displacement after the entire catalog is present, independent of setup time.
            if (tick == 0 && fixedHover) {
                mob.snapTo(mob.getX(), cell.getY() + 4, mob.getZ(), mob.getYRot(), mob.getXRot());
                mob.setDeltaMovement(Vec3.ZERO);
                previous = mob.position();
            }
            var pos=mob.position();
            double step=pos.distanceTo(previous);
            previous=pos;
            var slug=mob.getSpeciesSlug();
            boolean nocturnal=SpeciesBehaviorProfiles.isNocturnal(slug);
            if(tick >= (fixedHover ? 1 : 20) && tick < 260){
                distance+=step;
                if(step>.01)moved++;
                minY=Math.min(minY,pos.y-cell.getY());
                maxY=Math.max(maxY,pos.y-cell.getY());
            }
            if(tick>=20){
                maxStep=Math.max(step,maxStep);
                if(!level.noCollision(mob,mob.getBoundingBox()))obstruction++;
            }
            if((nocturnal?tick>=1080&&tick<1260:tick>=750&&tick<930)&&mob.isSleeping()) slept++;
            if(tick>=1320&&tick<1380&&!mob.isSleeping()&&!mob.isNightResting())awake++;
            if(tick==1380){
                attacker=EntityType.COW.create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
                attacker.setNoAi(true);
                attacker.setNoGravity(true);
                attacker.snapTo(pos.x+(pos.x-cell.getX()<8?3:-3),pos.y,pos.z,0,0);
                level.addFreshEntity(attacker);
                if(mob.hurtOrSimulate(attacker.damageSources().mobAttack(attacker),1))responded|=1;
            }
            if(attacker!=null && tick<=1560){
                if(mob.getTarget()==attacker)responded|=2;
                if(attacker.getHealth()<attacker.getMaxHealth())responded|=4;
                if(tick==1560){
                    if(responded!=7)System.out.println("[RETALIATION] "+slug+" shooter="+mob.position()
                        +" target="+attacker.position()+" ready="+mob.combatReady()+" canFire="+mob.canFireAt(attacker)
                        +" aim="+mob.attackAimPoint(attacker)+" hp="+attacker.getHealth()+" bits="+responded);
                    attacker.discard();
                }
            }
            if(tick==1620)returned=mob.getTarget()==null;
            if(tick%60==0)System.out.printf(Locale.ROOT,"[TRAJECTORY] %s,%d,%.3f,%.3f,%.3f,%.4f,%s,%s,%s,%s%n",
                    slug,tick,pos.x-cell.getX(),pos.y-cell.getY(),pos.z-cell.getZ(),step,mob.isSleeping(),mob.isNightResting(),
                    mob.getNavigation().isDone(),mob.getTarget()!=null);
        }
        boolean report(){
            String slug=mob.getSpeciesSlug();
            System.out.printf(Locale.ROOT,"[CATALOG] %s,%s,%d,%.4f,%.4f,%.4f,%.4f,%d,%d,%d,%d,%s,%s%n",
                    slug,SpeciesBehaviorProfiles.profile(slug),moved,distance,minY,maxY,maxStep,obstruction,slept,awake,responded,returned,mob.isAlive());
            return mob.isAlive() && moved>0 && obstruction==0 && slept>=60 && awake==60 && responded==7 && returned;
        }
    }

    public static void compare(GameTestHelper h){
        var level=h.getLevel();
        var origin=h.absolutePos(BlockPos.ZERO).offset(64,2,64);
        var specimens=new ArrayList<Sample>();
        var chunks=new HashSet<ChunkPos>();
        var species=SpeciesDefinitions.ALL.values().stream().sorted(Comparator.comparingInt(SpeciesDefinitions.Definition::nationalPokedexNumber)).toList();
        if(!ModEntities.SPECIES.keySet().equals(SpeciesDefinitions.ALL.keySet()))h.fail("Registry mismatch");
        level.setDayTime(1000);
        long[] started={0};
        int[] counter={0};
        int setupTicks = Math.ceilDiv(species.size(), 10);
        h.onEachTick(()->{
            int t=counter[0]++-setupTicks;
            if(t<0){
                int batchStart = (t + setupTicks) * 10;
                for(int i=batchStart;i<Math.min(batchStart + 10,species.size());i++){
                    var base=origin.offset((i%13)*16,0,(i/13)*16);
                    for(int dx:new int[]{0,15})for(int dz:new int[]{0,15}){
                        var chunk=new ChunkPos(base.offset(dx,0,dz));
                        if(chunks.add(chunk))level.setChunkForced(chunk.x,chunk.z,true);
                    }
                    specimens.add(new Sample(level,species.get(i).slug(),base));
                }
                return;
            }
            if(t==0)started[0]=System.nanoTime();
            if(t==260)level.setDayTime(18000);
            if(t==930)level.setDayTime(6000);
            if(t==1260)level.setDayTime(1000);
            for(var sample:specimens)sample.tick(level,t);
            if(t%100==0){
                var runtime=Runtime.getRuntime();
                System.out.println("[LOAD] tick="+t+" count="+specimens.size()+" heapMiB="+((runtime.totalMemory()-runtime.freeMemory())>>20)
                        +" elapsedMs="+(System.nanoTime()-started[0])/1000000+" cpuMs="+ProcessHandle.current().info().totalCpuDuration().orElseThrow().toMillis());
            }
            if(t==1620){
                var failures=new ArrayList<String>();
                for(var sample:specimens){
                    if(!sample.report())failures.add(sample.mob.getSpeciesSlug());
                    sample.mob.discard();
                }
                for(var chunk:chunks)level.setChunkForced(chunk.x,chunk.z,false);
                if(!failures.isEmpty())h.fail("Catalog observations requiring review: "+failures);
                h.succeed();
            }
        });
    }
}
