package br.com.petrickfaria.minemon.pokec;

import br.com.petrickfaria.minemon.item.PokemonBallLedger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

/** Durable owner-to-entity index; unloaded chunks continue to occupy a trainer slot. */
public final class ActivePokemonData extends SavedData {
    private static final net.minecraft.world.level.saveddata.SavedDataType<ActivePokemonData> TYPE =
            new net.minecraft.world.level.saveddata.SavedDataType<>(ActivePokemonData.STORAGE_KEY, ActivePokemonData::new,
                    CompoundTag.CODEC.xmap(ActivePokemonData::load, data -> data.save(new CompoundTag())));
    private static final String STORAGE_KEY = "minemon_active_pokemon";
    private final CompoundTag owners = new CompoundTag();
    private final Map<UUID, Integer> reconciledDeaths = new HashMap<>();
    private long rosterRevision;
    public record Entry(UUID id, String species, String name, int level, String behavior) { }

    public static ActivePokemonData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    static ActivePokemonData load(CompoundTag tag) {
        ActivePokemonData data = new ActivePokemonData();
        data.owners.merge(tag.getCompoundOrEmpty("Owners"));
        return data;
    }

    public int count(UUID owner) { return entries(owner).size(); }

    public int capturedCount(UUID owner) {
        return owner == null ? 0 : owners.getCompoundOrEmpty(owner.toString()).size();
    }

    public boolean canActivate(UUID owner, UUID pokemon) {
        return entries(owner).stream().noneMatch(entry -> !entry.id().equals(pokemon));
    }

    public void store(UUID owner, UUID pokemon, String species, int level) {
        CompoundTag stored = record(owner, pokemon);
        stored.putBoolean("stored", true);
        stored.putString("species", species);
        stored.putInt("level", level);
        putRecord(owner, pokemon, stored);
    }

    public boolean hasCapacity(UUID owner, int trainerLevel) {
        return owner != null && capturedCount(owner) < Math.max(1, Math.min(TrainerProgression.MAX_LEVEL, trainerLevel));
    }

    public static boolean hasCapacity(ServerPlayer owner) {
        if (owner == null) return false;
        var roster = get(owner.level());
        roster.reconcileDestroyed(owner.getUUID(), PokemonBallLedger.get(owner.level()));
        return roster.hasCapacity(owner.getUUID(), PokecPlayerData.trainerLevel(owner));
    }

    /** Repairs saved rosters only when the world ledger recorded a final loss. */
    public void reconcileDestroyed(UUID owner, PokemonBallLedger balls) {
        int knownDeaths = balls.destroyedCount();
        if (owner == null || knownDeaths == 0 || reconciledDeaths.getOrDefault(owner, -1) == knownDeaths) return;
        var entries = owners.getCompoundOrEmpty(owner.toString());
        for (var idText : List.copyOf(entries.keySet())) {
            try {
                var id = UUID.fromString(idText);
                if (balls.isDestroyed(id)) remove(owner, id);
            } catch (IllegalArgumentException ignored) {
                // Preserve undocumented keys from older or externally edited worlds.
            }
        }
        if (!entries.isEmpty()) reconciledDeaths.put(owner, knownDeaths);
    }

    public boolean isStored(UUID owner, UUID pokemon) {
        return owner != null && pokemon != null && record(owner, pokemon).getBooleanOr("stored", false);
    }

    public static void register(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof br.com.petrickfaria.minemon.entity.MinemonCreature pokemon
                && pokemon.level() instanceof ServerLevel level && pokemon.isTame() && pokemon.getOwnerUUID() != null) {
            ActivePokemonData data = get(level);
            data.add(pokemon.getOwnerUUID(), pokemon.getUUID());
            data.snapshot(pokemon);
            data.applyStoredBehavior(pokemon);
        }
    }

    private void snapshot(br.com.petrickfaria.minemon.entity.MinemonCreature pokemon) {
        CompoundTag record = record(pokemon.getOwnerUUID(), pokemon.getUUID());
        record.remove("stored");
        record.putString("species", pokemon.getSpeciesSlug());
        record.putString("name", pokemon.getName().getString());
        record.putInt("level", pokemon.getPokemonLevel());
        writeVitals(record, pokemon);
        if (!record.contains("behavior")) record.putString("behavior", behaviorOf(pokemon));
        putRecord(pokemon.getOwnerUUID(), pokemon.getUUID(), record);
    }

    public static void updateSnapshot(br.com.petrickfaria.minemon.entity.MinemonCreature pokemon) {
        if (pokemon == null || !(pokemon.level() instanceof ServerLevel level) || !pokemon.isTame() || pokemon.getOwnerUUID() == null) return;
        ActivePokemonData data = get(level);
        data.add(pokemon.getOwnerUUID(), pokemon.getUUID());
        CompoundTag record = data.record(pokemon.getOwnerUUID(), pokemon.getUUID());
        record.putString("species", pokemon.getSpeciesSlug());
        record.putString("name", pokemon.getName().getString());
        record.putInt("level", pokemon.getPokemonLevel());
        writeVitals(record, pokemon);
        record.putString("behavior", behaviorOf(pokemon));
        data.putRecord(pokemon.getOwnerUUID(), pokemon.getUUID(), record);
    }

    private static void writeVitals(CompoundTag record, br.com.petrickfaria.minemon.entity.MinemonCreature pokemon) {
        record.putFloat("Health", pokemon.getHealth());
        record.putInt("MinemonPokemonExperienceHalfUnits", pokemon.getPokemonExperienceHalfUnits());
        record.putBoolean("MinemonShiny", pokemon.isShiny());
        if (pokemon.textureForm().isEmpty()) record.remove("MinemonTextureForm");
        else record.putString("MinemonTextureForm", pokemon.textureForm());
    }

    private static String behaviorOf(br.com.petrickfaria.minemon.entity.MinemonCreature pokemon) {
        return pokemon.isOrderedToSit() ? "sit" : pokemon.isFreeMode() ? "free" : "follow";
    }

    private void applyStoredBehavior(br.com.petrickfaria.minemon.entity.MinemonCreature pokemon) {
        String behavior = record(pokemon.getOwnerUUID(), pokemon.getUUID()).getStringOr("behavior", "");
        if (!behavior.isEmpty()) {
            // Duplicate registration must preserve an active sleep state for
            // stay/free modes. A saved explicit follow command takes priority
            // over that sleep state and must wake the companion after reload.
            boolean preserveSleep = pokemon.isSleeping() && !behavior.equals("follow");
            pokemon.applyManagedBehavior(behavior);
            if (preserveSleep && !pokemon.isSleeping()) pokemon.setSleeping(true);
        }
    }

    public List<Entry> entries(UUID owner) { return entries(owner, false); }

    public List<Entry> capturedEntries(UUID owner) { return entries(owner, true); }

    public long rosterRevision() { return rosterRevision; }

    public List<CapturedPokemon> collection(ServerPlayer trainer) {
        var owner = trainer.getUUID();
        var world = trainer.level();
        reconcileDestroyed(owner, PokemonBallLedger.get(world));
        return capturedEntries(owner).stream()
                .filter(entry -> PokecSpecies.get(entry.species()) != null)
                .map(entry -> collectionEntry(world, owner, entry)).toList();
    }

    private CapturedPokemon collectionEntry(ServerLevel world, UUID owner, Entry entry) {
        boolean stored = record(owner, entry.id()).getBooleanOr("stored", false);
        if (!stored) {
            for (var level : world.getServer().getAllLevels()) {
                if (level.getEntity(entry.id()) instanceof br.com.petrickfaria.minemon.entity.MinemonCreature pokemon
                        && owner.equals(pokemon.getOwnerUUID())) {
                    return new CapturedPokemon(entry.id(), entry.species(), pokemon.getName().getString(),
                            pokemon.getPokemonLevel(), pokemon.getPokemonExperienceHalfUnits(), pokemon.getHealth(),
                            pokemon.getMaxHealth(), pokemon.isShiny(), false, behaviorOf(pokemon), pokemon.textureForm());
                }
            }
        }
        var body = stored ? br.com.petrickfaria.minemon.item.PokemonBallLedger.get(world).collectionBody(entry.id())
                : record(owner, entry.id());
        int experience = body.getIntOr("MinemonPokemonExperienceHalfUnits",
                body.getIntOr("MinemonPokemonExperience", 0) * 2);
        float maxHealth = (float) br.com.petrickfaria.minemon.entity.PokemonProgression.healthForRarity(
                PokecEconomy.get().rarity(entry.species()), entry.level());
        String name = entry.name().isEmpty() ? PokecSpecies.get(entry.species()).name() : entry.name();
        return new CapturedPokemon(entry.id(), entry.species(), name, entry.level(), Math.max(0, experience),
                body.getFloatOr("Health", maxHealth), maxHealth, body.getBooleanOr("MinemonShiny", false),
                stored, entry.behavior(), body.getStringOr("MinemonTextureForm", ""));
    }

    private List<Entry> entries(UUID owner, boolean includeStored) {
        if (owner == null) return List.of();
        CompoundTag entities = owners.getCompoundOrEmpty(owner.toString());
        List<Entry> result = new ArrayList<>();
        for (String idText : entities.keySet()) {
            try {
                UUID id = UUID.fromString(idText);
                CompoundTag stored = entities.getCompoundOrEmpty(idText);
                if (!includeStored && stored.getBooleanOr("stored", false)) continue;
                result.add(new Entry(id, stored.getStringOr("species", ""), stored.getStringOr("name", ""),
                        Math.max(1, stored.getIntOr("level", 0)), stored.getStringOr("behavior", "").isEmpty() ? "follow" : stored.getStringOr("behavior", "")));
            } catch (IllegalArgumentException ignored) { }
        }
        result.sort(Comparator.comparing(Entry::species).thenComparing(Entry::name).thenComparing(Entry::id));
        return List.copyOf(result);
    }

    public boolean setBehavior(UUID owner, UUID pokemon, String behavior) {
        if (owner == null || pokemon == null || !List.of("follow", "sit", "free").contains(behavior)) return false;
        CompoundTag ownerData = owners.getCompoundOrEmpty(owner.toString());
        if (!ownerData.contains(pokemon.toString())) return false;
        CompoundTag record = ownerData.getCompoundOrEmpty(pokemon.toString());
        record = record.copy();
        record.putString("behavior", behavior);
        putRecord(owner, pokemon, record);
        return true;
    }

    public boolean owns(UUID owner, UUID pokemon) {
        return owner != null && pokemon != null && owners.getCompoundOrEmpty(owner.toString()).contains(pokemon.toString())
                && !record(owner, pokemon).getBooleanOr("stored", false);
    }

    private CompoundTag record(UUID owner, UUID pokemon) {
        CompoundTag all = owners.getCompoundOrEmpty(owner.toString());
        CompoundTag value = all.getCompoundOrEmpty(pokemon.toString()).copy();
        // Migrate old boolean-only entries without changing their UUID identity.
        if (value.isEmpty() && all.getBooleanOr(pokemon.toString(), false)) value.putBoolean("registered", true);
        return value;
    }

    private void putRecord(UUID owner, UUID pokemon, CompoundTag value) {
        CompoundTag all = owners.getCompoundOrEmpty(owner.toString());
        String key = pokemon.toString();
        var previous = all.get(key);
        if (value.equals(previous)) return;
        if (previous == null) reconciledDeaths.remove(owner);
        all.put(key, value);
        owners.put(owner.toString(), all);
        rosterRevision++;
        setDirty();
    }

    public static void unregister(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof br.com.petrickfaria.minemon.entity.MinemonCreature pokemon
                && pokemon.level() instanceof ServerLevel level && pokemon.getOwnerUUID() != null)
            get(level).remove(pokemon.getOwnerUUID(), pokemon.getUUID());
    }

    public void add(UUID owner, UUID pokemon) {
        if (owner == null || pokemon == null) return;
        CompoundTag entities = owners.getCompoundOrEmpty(owner.toString());
        if (entities.contains(pokemon.toString())) return;
        reconciledDeaths.remove(owner);
        rosterRevision++;
        entities.putBoolean(pokemon.toString(), true);
        owners.put(owner.toString(), entities);
        setDirty();
    }

    public void remove(UUID owner, UUID pokemon) {
        if (owner == null || pokemon == null) return;
        CompoundTag entities = owners.getCompoundOrEmpty(owner.toString());
        if (!entities.contains(pokemon.toString())) return;
        rosterRevision++;
        entities.remove(pokemon.toString());
        if (entities.isEmpty()) {
            owners.remove(owner.toString());
            reconciledDeaths.remove(owner);
        }
        else owners.put(owner.toString(), entities);
        setDirty();
    }

    public CompoundTag save(CompoundTag tag) { tag.put("Owners", owners.copy()); return tag; }
}
