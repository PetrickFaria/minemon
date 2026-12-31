package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.item.PokeballItem;
import br.com.petrickfaria.minemon.item.PokemonBallLedger;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid="minemon_gen1")
public final class MasterBallRestartCheck {
    private static String[] pending;
    private static long verifyAfter;

    private MasterBallRestartCheck() {}

    @SubscribeEvent
    public static void reopen(ServerStartedEvent event) throws Exception {
        if (!Boolean.getBoolean("minemon.verifyMasterBallRestart")) return;
        ServerLevel level = event.getServer().overworld();
        pending = Files.readString(Path.of("master-ball-restart.txt")).strip().split(" ");
        BlockPos chest = parsePosition(pending, 0);
        for (int dx : new int[]{-8, 0, 8}) for (int dz : new int[]{-8, 0, 8}) {
            var chunk = new net.minecraft.world.level.ChunkPos(chest.offset(dx, 0, dz));
            level.setChunkForced(chunk.x, chunk.z, true);
        }
        verifyAfter = level.getGameTime() + 40;
    }

    @SubscribeEvent
    public static void verify(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) throws Exception {
        if (pending == null || event.getServer().overworld().getGameTime() < verifyAfter) return;
        String[] fields = pending;
        pending = null;
        ServerLevel level = event.getServer().overworld();
        BlockPos chest = parsePosition(fields, 0);
        BlockPos post = parsePosition(fields, 6);
        UUID owner = UUID.fromString(fields[3]), identity = UUID.fromString(fields[4]);
        var container = (Container) level.getBlockEntity(chest);
        ItemStack occupied = container.getItem(0);
        var stored = PokeballItem.readStoredEntity(occupied);
        require(stored != null && identity.equals(stored.identity()), "A chest must persist the occupied ball");
        require(PokemonBallLedger.get(level).blocksJoin(identity), "World ledger must persist suspended identity");
        require(level.getEntity(identity) == null, "The suspended worker must be absent after restart");
        Class<?> employment = Class.forName("br.com.kraftcity.employment.EmploymentData");
        Object jobs = employment.getMethod("get", ServerLevel.class).invoke(null, level);
        Object assignment = employment.getMethod("assigned", UUID.class).invoke(jobs, identity);
        require(assignment != null && !(boolean) assignment.getClass().getMethod("canHire").invoke(assignment),
                "The station must remain occupied after restart");
        Class<?> workforce = Class.forName("br.com.kraftcity.workforce.WorkforceData");
        Object workers = workforce.getMethod("get", ServerLevel.class).invoke(null, level);
        Object progress = workforce.getMethod("progress", UUID.class, Identifier.class)
                .invoke(workers, identity, Identifier.parse(fields[5]));
        require((int) progress.getClass().getMethod("level").invoke(progress) == 5,
                "Worker level must persist across a server process restart");
        require(post.equals(assignment.getClass().getField("pos").get(assignment)), "Original block remains assigned");

        var player = new ServerPlayer(level.getServer(), level, new GameProfile(owner, "RestartVerifier"),
                ClientInformation.createDefault());
        player.connection = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RestartConnection")).connection;
        player.snapTo(chest.getX()+.5, chest.getY(), chest.getZ()+1.5, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, container.removeItemNoUpdate(0));
        BlockPos ground = chest.below().north(2);
        var click = new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false);
        var result = occupied.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, click));
        require(result.consumesAction(), "Release after restart must succeed, result=" + result);
        require(level.getEntity(identity) instanceof Villager villager
                && villager.getInventory().getItem(0).getCount() == 7,
                "Release after restart must restore worker and inventory, entity=" + level.getEntity(identity));
        System.out.println("PASS MASTER BALL RESTART: chest, durable token, absent worker, same post/level 5, release with same UUID");
        event.getServer().halt(false);
    }

    private static BlockPos parsePosition(String[] fields, int start) {
        return new BlockPos(Integer.parseInt(fields[start]), Integer.parseInt(fields[start+1]), Integer.parseInt(fields[start+2]));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
