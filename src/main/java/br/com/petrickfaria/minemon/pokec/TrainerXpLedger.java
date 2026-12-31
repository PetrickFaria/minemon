package br.com.petrickfaria.minemon.pokec;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Durable queue for trainer XP earned while the owner is offline. */
public final class TrainerXpLedger extends SavedData {
    private static final net.minecraft.world.level.saveddata.SavedDataType<TrainerXpLedger> TYPE =
            new net.minecraft.world.level.saveddata.SavedDataType<>(TrainerXpLedger.STORAGE_KEY, TrainerXpLedger::new,
                    CompoundTag.CODEC.xmap(TrainerXpLedger::load, data -> data.save(new CompoundTag())));
    private static final String STORAGE_KEY = "minemon_trainer_xp_ledger";
    private final CompoundTag pending = new CompoundTag();

    public static TrainerXpLedger get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(TYPE);
    }

    private static TrainerXpLedger load(CompoundTag tag) {
        TrainerXpLedger data = new TrainerXpLedger();
        data.pending.merge(tag.getCompoundOrEmpty("Pending"));
        return data;
    }

    public static void queue(ServerLevel level, UUID playerId, double xp) {
        if (playerId == null || !Double.isFinite(xp) || xp <= 0.0D) return;
        TrainerXpLedger data = get(level);
        String key = playerId.toString();
        double total = data.pending.getDoubleOr(key, 0D);
        if (!Double.isFinite(total) || total < 0.0D) total = 0.0D;
        data.pending.putDouble(key, total + xp);
        data.setDirty();
    }

    public static double pending(ServerLevel level, UUID playerId) {
        if (playerId == null) return 0.0D;
        double value = get(level).pending.getDoubleOr(playerId.toString(), 0D);
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    public static void deliver(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return;
        TrainerXpLedger data = get(level);
        String key = player.getUUID().toString();
        double value = data.pending.getDoubleOr(key, 0D);
        if (!Double.isFinite(value) || value <= 0.0D) return;
        data.pending.remove(key);
        data.setDirty();
        PokecPlayerData.addTrainerXp(player, value);
    }

    public CompoundTag save(CompoundTag tag) {
        tag.put("Pending", pending.copy());
        return tag;
    }
}
