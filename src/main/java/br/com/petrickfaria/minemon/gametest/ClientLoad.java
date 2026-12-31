package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles;
import br.com.petrickfaria.minemon.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import java.util.*;

/** Development only. Fixed camera, identical arena before/during/after the load. */
@EventBusSubscriber(modid="minemon_gen1",value=Dist.CLIENT)
public final class ClientLoad {
    private static final List<MinemonCreature> actors = new ArrayList<>();
    private static final List<Long> frames = new ArrayList<>();
    private static final String[] names = {"empty","loaded","sustained","recovery"};
    private static int phase=-1, initialTick,peak,low;
    private static volatile boolean ready;
    private static boolean opened;
    private static long origin,last,cpu;
    private static long processMillis(){
        return ProcessHandle.current().info().totalCpuDuration().orElseThrow().toMillis();
    }

    private static void prepare(Minecraft mc) {
        var server=mc.getSingleplayerServer();
        var level=server.overworld();
        if(phase==0) {
            level.setDayTime(1000);
            level.getGameRules().set(GameRules.ADVANCE_TIME,false,server);
            level.getGameRules().set(GameRules.SPAWN_MOBS,false,server);
            var player=server.getPlayerList().getPlayers().getFirst();
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(level,0,141,0,Set.of(),0,90,false);
            for(int x=-33;x<=33;x++)for(int z=-31;z<=31;z++){
                level.setBlock(new BlockPos(x,100,z),Blocks.STONE.defaultBlockState(),2);
            }
        }
        if(phase==0 || phase==1){
            int index=0;
            for(String slug:new TreeSet<>(ModEntities.SPECIES.keySet())){
                int x=(index%13-6)*5,z=index/13*5-27;
                index++;
                boolean water=SpeciesBehaviorProfiles.isAquatic(slug);
                if(phase==0 && water){
                    for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=90;y<=100;y++){
                        boolean edge=Math.abs(dx)==2 || Math.abs(dz)==2 || y==90;
                        level.setBlock(new BlockPos(x+dx,y,z+dz),(edge?Blocks.STONE:Blocks.WATER).defaultBlockState(),2);
                    }
                }
                if(phase==1){
                    var entity=Objects.requireNonNull(ModEntities.SPECIES.get(slug).get().create(level,EntitySpawnReason.TRIGGERED));
                    entity.snapTo(x+.5,water?99:SpeciesBehaviorProfiles.isAirborne(slug)?105:101,z+.5,0,0);
                    entity.setPersistenceRequired();
                    if(!level.addFreshEntity(entity))throw new IllegalStateException(slug);
                    actors.add(entity);
                }
            }
        }
        if(phase==3)actors.forEach(MinemonCreature::discard);
        ready=true;
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if(!Boolean.getBoolean("minemon.clientLoad"))return;
        var mc=Minecraft.getInstance();
        if(!opened && mc.screen instanceof TitleScreen && mc.getOverlay()==null){
            opened=true;
            ValidationWorld.open(mc,false);
            return;
        }
        var server=mc.getSingleplayerServer();
        if(server==null||mc.level==null||mc.player==null||mc.screen!=null||phase>=names.length)return;
        long now=System.nanoTime();
        if(phase<0){
            phase=0;
            server.execute(()->prepare(mc));
            return;
        }
        if(!ready)return;
        if(origin==0){ origin=now; return; }
        if(now-origin<5_000_000_000L)return;
        int visible=0;
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof MinemonCreature)visible++;
        if(last==0){
            initialTick=server.getTickCount();cpu=processMillis();last=now;
            peak=low=visible;
            return;
        }
        frames.add(now-last);last=now;
        peak=Math.max(peak,visible);low=Math.min(low,visible);
        if(now-origin<20_000_000_000L)return;
        double seconds=frames.stream().mapToLong(Long::longValue).sum()*1e-9;
        frames.sort(null);
        var runtime=Runtime.getRuntime();
        System.out.printf(Locale.ROOT,"[CLIENT LOAD] %s tracked=%d..%d frames=%d fps=%.2f p95FrameMs=%.1f tps=%.2f avgTickMs=%.2f heapMiB=%d cpuMs=%d%n",
                names[phase],low,peak,frames.size(),frames.size()/seconds,frames.get((frames.size()-1)*95/100)*1e-6,
                (server.getTickCount()-initialTick)/seconds,server.getAverageTickTimeNanos()*1e-6,
                (runtime.totalMemory()-runtime.freeMemory())>>20,processMillis()-cpu);
        if(phase==1)net.minecraft.client.Screenshot.grab(mc.gameDirectory,"load.png",mc.getMainRenderTarget(),1,m->{});
        frames.clear();origin=last=0;ready=false;
        if(++phase==names.length){mc.stop();return;}
        server.execute(()->prepare(mc));
    }
}
