package br.com.petrickfaria.minemon.item;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

/** Optional integration with KraftCity's server-side UUID-based registries. */
final class MasterBallCompatibility {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final String RESIDENCE = "br.com.residenciasaldeoes.data.ResidenceData";
    private static final String EMPLOYMENT = "br.com.kraftcity.employment.EmploymentData";

    private MasterBallCompatibility() {}

    static boolean canCapture(ServerPlayer player, Mob mob) {
        return player.level().mayInteract(player, mob.blockPosition())
                && !(mob instanceof net.minecraft.world.entity.npc.villager.Villager villager && (villager.isTrading() || villager.isSleeping()));
    }

    static boolean canRelease(ServerLevel level, UUID identity) {
        if (!ModList.get().isLoaded("residenciasaldeoes")) return true;
        try {
            Object station = lookup(EMPLOYMENT, "assigned", level, identity);
            Object home = lookup(RESIDENCE, "owner", level, identity);
            return sameDimension(level, station) && sameDimension(level, home);
        } catch (ReflectiveOperationException | LinkageError error) {
            LOGGER.warn("Could not validate KraftCity links for {}", identity, error);
            return false;
        }
    }

    private static boolean sameDimension(ServerLevel level, Object reference) throws ReflectiveOperationException {
        return reference == null || level.dimension().equals(reference.getClass().getField("dimension").get(reference));
    }

    private static Object registry(String name, ServerLevel level) throws ReflectiveOperationException {
        return Class.forName(name).getMethod("get", ServerLevel.class).invoke(null, level);
    }

    private static Object lookup(String name, String method, ServerLevel level, UUID identity)
            throws ReflectiveOperationException {
        Object data = registry(name, level);
        return data.getClass().getMethod(method, UUID.class).invoke(data, identity);
    }

    static void destroyed(ServerLevel level, UUID identity) {
        if (ModList.get().isLoaded("residenciasaldeoes")) {
            try {
                Object residence = registry(RESIDENCE, level);
                residence.getClass().getMethod("unlink", ServerLevel.class, UUID.class)
                        .invoke(residence, level, identity);
                Class.forName("br.com.kraftcity.employment.Employment")
                        .getMethod("release", ServerLevel.class, UUID.class).invoke(null, level, identity);
            } catch (ReflectiveOperationException | LinkageError error) {
                LOGGER.error("Could not end KraftCity links for captured entity {}", identity, error);
            }
        }
        NeoForge.EVENT_BUS.post(new StoredMobDestroyedEvent(level, identity));
    }
}
