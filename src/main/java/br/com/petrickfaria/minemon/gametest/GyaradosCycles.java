package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.entity.WaterMovementGoal;
import br.com.petrickfaria.minemon.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The same fixture also runs on Forge via tools/install_cycle_fixture.py. */
public final class GyaradosCycles {
    public static void run(GameTestHelper h, int depth) {
        var level=h.getLevel();
        level.setDayTime(1000);
        for (int x=0;x<24;x++) for(int z=0;z<24;z++) for(int y=0;y<=depth+9;y++){
            boolean wall=x==0||x==23||z==0||z==23;
            boolean column=x==15 && z>=10 && z<=13 && y<depth-3;
            h.setBlock(BlockPos.containing(x,y,z),y==0||wall||column ? Blocks.STONE : y<=depth ? Blocks.WATER : Blocks.AIR);
        }
        var fish=h.spawn(ModEntities.SPECIES.get("gyarados").get(),BlockPos.containing(7,depth/2,8));
        double floor=h.absolutePos(BlockPos.ZERO).getY()+1;
        Vec3[] previous={fish.position()};
        double[] maxStep={0}, horizontal={0};
        int[] tick={0}, stage={0}, stable={0}, elapsed={0};
        h.onEachTick(()->{
            if(fish.isRemoved())h.fail("Gyarados disappeared");
            var delta=fish.position().subtract(previous[0]);
            previous[0]=fish.position();
            maxStep[0]=Math.max(maxStep[0],delta.length());
            horizontal[0]+=delta.horizontalDistance();
            if(delta.length()>=.6 || !level.noCollision(fish,fish.getBoundingBox()))h.fail("Discontinuous movement or collision "+delta);
            boolean night=stage[0]%2==1;
            double top=WaterMovementGoal.surfaceAt(fish,fish.blockPosition());
            double target=night?floor:WaterMovementGoal.surfaceSwimY(fish,top);
            double y=fish.getY()-floor;
            if(tick[0]++%40==0)System.out.println("[CYCLE] depth="+depth+" stage="+stage[0]+" tick="+tick[0]
                    +" position="+fish.position()+" yAboveFloor="+y+" targetAboveFloor="+(target-floor)+" speed="+delta.length()
                    +" sleeping="+fish.isSleeping()+" resting="+fish.isNightResting()+" navDone="+fish.getNavigation().isDone());
            boolean ok=night ? fish.isSleeping() && Math.abs(y)<.1 :
                    !fish.isSleeping() && !fish.isNightResting() && Math.abs(fish.getY()-target)<1.0 && y>1;
            stable[0]=ok?stable[0]+1:0;
            if(++elapsed[0]>=900)h.fail("Cycle timed out depth="+depth+" stage="+stage[0]+" y="+y+" target="+(target-floor));
            if(stable[0]<(night?100:60) || (!night && horizontal[0]<1))return;
            System.out.println("[CYCLE STAGE PASS] depth="+depth+" stage="+stage[0]+" ticks="+elapsed[0]+" yAboveFloor="+y
                    +" targetAboveFloor="+(target-floor)+" horizontal="+horizontal[0]+" maxStep="+maxStep[0]);
            if(++stage[0]==5){fish.discard();h.succeed();return;}
            stable[0]=elapsed[0]=0;
            horizontal[0]=0;
            level.setDayTime(stage[0]%2==1?18000:1000);
        });
    }
}
