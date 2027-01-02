package br.com.petrickfaria.minemon.item;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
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
    private static final String READY_AT = "BreedingReadyAt";
    private final Set<UUID> consumed = new HashSet<>();

    private final CompoundTag storedBodies = new CompoundTag();
    private final Set<UUID> dead = new HashSet<>();
    private final Set<UUID> transitioning = new HashSet<>();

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

    /** The entity UUID is held across saves and across every dimension. */
    public boolean reserve(UUID entity, UUID token, UUID owner, boolean masterBall, CompoundTag body) {
        String key = entity.toString();
        if (storedBodies.contains(key) || dead.contains(entity) || isConsumed(token)) return false;
        CompoundTag entry = new CompoundTag();
        entry.store("Token", UUIDUtil.CODEC, token);
        entry.store("Owner", UUIDUtil.CODEC, owner);
        entry.putBoolean("MasterBall", masterBall);
        entry.put("Body", body.copy());
        storedBodies.put(key, entry);
        setDirty();
        return true;
    }

    public void rollback(UUID entity) {
        storedBodies.remove(entity.toString());
        setDirty();
    }

    public boolean blocksJoin(UUID entity) {
        return dead.contains(entity) || storedBodies.contains(entity.toString()) && !transitioning.contains(entity);
    }

    public boolean isDestroyed(UUID entity) { return dead.contains(entity); }

    /** The death set only grows within the lifetime of this world data. */
    public int destroyedCount() { return dead.size(); }

    private CompoundTag matchingEntry(UUID entity, UUID token) {
        CompoundTag entry = storedBodies.getCompoundOrEmpty(entity.toString());
        return entry.read("Token", UUIDUtil.CODEC).filter(token::equals).isPresent() ? entry : null;
    }

    boolean hasStoredRecord(UUID entity, UUID token, UUID owner) {
        var entry = matchingEntry(entity, token);
        return entry != null && !isConsumed(token) && !isDestroyed(entity) && !isReleasing(entity)
                && entry.read("Owner", UUIDUtil.CODEC).map(owner::equals).orElse(true);
    }

    public CompoundTag body(UUID entity, UUID token, long gameTime) {
        var entry = matchingEntry(entity, token);
        if (entry == null || dead.contains(entity) || isConsumed(token)) return null;
        var body = entry.getCompoundOrEmpty("Body").copy();
        if (entry.contains(READY_AT)) {
            long remaining = Math.max(0, entry.getLongOr(READY_AT, gameTime) - gameTime);
            body.putInt("Age", (int) Math.min(Integer.MAX_VALUE, remaining));
        }
        return body;
    }

    /** Snapshot used by the server after resolving the UUID from the trainer's own roster. */
    public CompoundTag collectionBody(UUID entity) {
        return storedBodies.getCompoundOrEmpty(entity.toString()).getCompoundOrEmpty("Body").copy();
    }

    public boolean setBreedingCooldown(UUID entity, UUID token, long readyAt) {
        var entry = matchingEntry(entity, token);
        if (entry == null || dead.contains(entity) || isConsumed(token) || isReleasing(entity)) return false;
        entry.putLong(READY_AT, readyAt);
        setDirty();
        return true;
    }

    public boolean isReleasing(UUID entity) { return transitioning.contains(entity); }

    public boolean beginRelease(UUID entity) { return transitioning.add(entity); }

    public void endRelease(UUID entity) { transitioning.remove(entity); }

    public boolean finish(UUID entity, UUID token) {
        if (storedBodies.contains(entity.toString()) && matchingEntry(entity, token) == null) return false;
        if (!consume(token)) return false;
        rollback(entity);
        return true;
    }

    public boolean destroy(UUID entity, UUID token, UUID owner) {
        if (!hasStoredRecord(entity, token, owner) || !finish(entity, token)) return false;
        dead.add(entity);
        setDirty();
        return true;
    }

    record Recovery(UUID token, CompoundTag body, boolean masterBall) {}

    Recovery recovery(UUID entity, UUID owner, long gameTime) {
        var entry = storedBodies.getCompoundOrEmpty(entity.toString());
        UUID token = entry.read("Token", UUIDUtil.CODEC).orElse(null);
        if (token == null || !hasStoredRecord(entity, token, owner)) return null;
        var snapshot = body(entity, token, gameTime);
        if (snapshot == null || snapshot.isEmpty()) return null;
        // Old tame Pokémon could use either kind. Wild captures required a Master Ball.
        boolean masterBall = entry.getBooleanOr("MasterBall", !snapshot.contains("Owner"));
        return new Recovery(token, snapshot, masterBall);
    }

    boolean rekey(UUID entity, UUID previous, UUID replacement, UUID owner, boolean masterBall) {
        if (!hasStoredRecord(entity, previous, owner) || isConsumed(replacement)) return false;
        var entry = matchingEntry(entity, previous);
        if (!consume(previous)) return false;
        entry.store("Token", UUIDUtil.CODEC, replacement);
        entry.store("Owner", UUIDUtil.CODEC, owner);
        entry.putBoolean("MasterBall", masterBall);
        setDirty();
        return true;
    }

    public static PokemonBallLedger load(CompoundTag tag) {
        PokemonBallLedger data = new PokemonBallLedger();
        data.storedBodies.merge(tag.getCompoundOrEmpty("StoredBodies"));
        ListTag tokens = tag.getListOrEmpty(TOKENS_KEY);
        for (int i = 0; i < tokens.size(); i++) {
            try { data.consumed.add(UUID.fromString(tokens.getStringOr(i, ""))); }
            catch (IllegalArgumentException ignored) { }
        }
        ListTag deaths = tag.getListOrEmpty("DestroyedEntities");
        for (int i = 0; i < deaths.size(); i++) {
            try { data.dead.add(UUID.fromString(deaths.getStringOr(i, ""))); }
            catch (IllegalArgumentException ignored) { }
        }
        return data;
    }

    public CompoundTag save(CompoundTag tag) {
        ListTag tokens = new ListTag();
        for (UUID token : consumed) tokens.add(StringTag.valueOf(token.toString()));
        tag.put(TOKENS_KEY, tokens);
        tag.put("StoredBodies", storedBodies.copy());
        ListTag deaths = new ListTag();
        for (UUID id : dead) deaths.add(StringTag.valueOf(id.toString()));
        tag.put("DestroyedEntities", deaths);
        return tag;
    }
}
