package br.com.petrickfaria.minemon.item;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent one-use tokens prevent cloned occupied balls from releasing/converting twice. */
public final class PokemonBallLedger extends SavedData {
    private static final net.minecraft.world.level.saveddata.SavedDataType<PokemonBallLedger> TYPE =
            new net.minecraft.world.level.saveddata.SavedDataType<>(PokemonBallLedger.DATA_NAME, PokemonBallLedger::new,
                    CompoundTag.CODEC.xmap(PokemonBallLedger::load, data -> data.save(new CompoundTag())));
    private static final String DATA_NAME = "minemon_pokeball_ledger";
    private static final String TOKENS_KEY = "ConsumedTokens";
    private final Set<UUID> consumed = new HashSet<>();

    public static PokemonBallLedger get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(TYPE);
    }

    public synchronized boolean isConsumed(UUID token) { return consumed.contains(token); }

    public synchronized boolean consume(UUID token) {
        if (token == null || !consumed.add(token)) return false;
        setDirty();
        return true;
    }

    public static PokemonBallLedger load(CompoundTag tag) {
        PokemonBallLedger data = new PokemonBallLedger();
        ListTag tokens = tag.getListOrEmpty(TOKENS_KEY);
        for (int i = 0; i < tokens.size(); i++) {
            try { data.consumed.add(UUID.fromString(tokens.getStringOr(i, ""))); }
            catch (IllegalArgumentException ignored) { }
        }
        return data;
    }

    public CompoundTag save(CompoundTag tag) {
        ListTag tokens = new ListTag();
        for (UUID token : consumed) tokens.add(StringTag.valueOf(token.toString()));
        tag.put(TOKENS_KEY, tokens);
        return tag;
    }
}
