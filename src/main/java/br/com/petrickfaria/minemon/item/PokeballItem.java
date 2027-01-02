package br.com.petrickfaria.minemon.item;

import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.mixin.CustomDataAccessor;
import br.com.petrickfaria.minemon.pokec.PokecSpecies;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.pokec.ActivePokemonData;
import br.com.petrickfaria.minemon.pokec.WildEncounterManager;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.damagesource.DamageSource;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;


/** Empty Pokéballs store only a domesticated Minemon owned by the interacting player. */
public final class PokeballItem extends Item {
    private static final String DATA_KEY = "MinemonStoredPokemon";
    private static final String POKEMON_KEY = "Pokemon";
    private static final String SLUG_KEY = "Species";
    private static final String OWNER_KEY = "Owner";
    private static final String OWNER_NAME_KEY = "OwnerName";
    private static final String TOKEN_KEY = "Token";
    private static final String HEALTH_KEY = "Health";
    private static final String MAX_HEALTH_KEY = "MaxHealth";
    private static final String SLEEPING_KEY = "Sleeping";
    private final boolean masterBall;

    public record StoredPokemon(String species, UUID owner, String ownerName, UUID token,
                                int level, float health, float maxHealth, CompoundTag entityData) { }
    public record StoredEntity(String entityType, UUID owner, String ownerName, UUID token, CompoundTag entityData) {
        public UUID identity() { return entityData.read("UUID", UUIDUtil.CODEC).orElse(null); }
    }

    private record StoredHeader(Identifier type, UUID owner, UUID token) {}

    public PokeballItem(Properties properties) { this(properties, false); }
    public PokeballItem(Properties properties, boolean masterBall) { super(properties); this.masterBall = masterBall; }
    public boolean isMasterBall() { return masterBall; }

    /** Forge's stack-aware limit lets empty balls stack to 64 and stored balls to one. */
    @Override public int getMaxStackSize(ItemStack stack) { return isOccupied(stack) ? 1 : 64; }

    public static boolean isOccupied(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof PokeballItem
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(DATA_KEY);
    }

    /** The returned stack data must not be modified. */
    private static CompoundTag storedTag(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof PokeballItem)) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(DATA_KEY)) return null;
        return ((CustomDataAccessor) (Object) data).minemon$readOnlyTag().getCompoundOrEmpty(DATA_KEY);
    }

    public static StoredPokemon readStored(ItemStack stack) {
        CompoundTag data = storedTag(stack);
        if (data == null) return null;
        CompoundTag entityData = data.getCompoundOrEmpty(POKEMON_KEY);
        var owner = data.read(OWNER_KEY, UUIDUtil.CODEC).orElse(null);
        var token = data.read(TOKEN_KEY, UUIDUtil.CODEC).orElse(null);
        if (owner == null || token == null || entityData.isEmpty()) return null;
        String species = data.getStringOr(SLUG_KEY, "");
        if (PokecSpecies.get(species) == null || !ModEntities.SPECIES.containsKey(species)) return null;
        return new StoredPokemon(species, owner, data.getStringOr(OWNER_NAME_KEY, ""),
                token, Math.max(1, data.getIntOr("Level", 0)),
                data.getFloatOr(HEALTH_KEY, 0F), data.getFloatOr(MAX_HEALTH_KEY, 0F), entityData.copy());
    }

    private static StoredHeader storedHeader(CompoundTag data) {
        if (data == null || data.getCompoundOrEmpty(POKEMON_KEY).isEmpty()) return null;
        String typeName = data.getStringOr("EntityType", "");
        if (typeName.isBlank()) return null;
        var type = Identifier.tryParse(typeName);
        if (type == null || net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(type) == null) return null;
        var owner = data.read(OWNER_KEY, UUIDUtil.CODEC).orElse(null);
        var token = data.read(TOKEN_KEY, UUIDUtil.CODEC).orElse(null);
        return owner == null || token == null ? null : new StoredHeader(type, owner, token);
    }

    public static StoredEntity readStoredEntity(ItemStack stack) {
        CompoundTag data = storedTag(stack);
        var header = storedHeader(data);
        if (header == null) return null;
        CompoundTag restoredData = data.getCompoundOrEmpty(POKEMON_KEY).copy();
        // The ball record is the durable snapshot. Apply its canonical values after
        // copying the entity payload so health/sleep survive item-stack NBT reloads.
        if (data.contains(HEALTH_KEY)) restoredData.putFloat("Health", data.getFloatOr(HEALTH_KEY, 0F));
        if (data.contains(SLEEPING_KEY)) restoredData.putBoolean("MinemonSleeping", data.getBooleanOr(SLEEPING_KEY, false));
        return new StoredEntity(data.getStringOr("EntityType", ""), header.owner(), data.getStringOr(OWNER_NAME_KEY, ""),
                header.token(), restoredData);
    }

    public static ItemStack emptyBall() { return new ItemStack(br.com.petrickfaria.minemon.registry.ModItems.POKEBALL.get()); }
    public static ItemStack emptyBall(ItemStack ball) {
        if (ball == null || ball.isEmpty() || !(ball.getItem() instanceof PokeballItem)) return emptyBall();
        ItemStack result = ball.copy(); result.setCount(1); clearStored(result); return result;
    }

    public static void store(ItemStack ball, Mob creature, ServerPlayer owner) {
        CompoundTag entityData;
        try (var problems = new ProblemReporter.ScopedCollector(() -> "Minemon capture " + creature.getUUID(), com.mojang.logging.LogUtils.getLogger())) {
            var output = TagValueOutput.createWithContext(problems, creature.registryAccess());
            if (!creature.save(output) || !problems.isEmpty())
                throw new IllegalStateException("Entity cannot be serialized");
            entityData = output.buildResult();
        }
        // Keep the live state authoritative in the stored payload. In particular,
        // do not let an earlier NBT snapshot restore full health or wake a sleeper.
        entityData.putFloat("Health", creature.getHealth());
        if (creature instanceof MinemonCreature pokemon) {
            entityData.putBoolean("MinemonSleeping", pokemon.isSleeping());
            entityData.putBoolean("MinemonDefeated", pokemon.isDefeated());
        }
        var typeId = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(creature.getType());
        if (typeId == null) throw new IllegalStateException("Minemon entity has no registered type");
        entityData.putString("id", typeId.toString());

        CompoundTag data = new CompoundTag();
        data.put(POKEMON_KEY, entityData);
        if (creature instanceof MinemonCreature pokemon) data.putString(SLUG_KEY, pokemon.getSpeciesSlug());
        data.putString("EntityType", typeId.toString());
        data.store(OWNER_KEY, net.minecraft.core.UUIDUtil.CODEC, owner.getUUID());
        data.putString(OWNER_NAME_KEY, owner.getGameProfile().name());
        data.store(TOKEN_KEY, net.minecraft.core.UUIDUtil.CODEC, UUID.randomUUID());
        data.putInt("Level", creature instanceof MinemonCreature pokemon ? pokemon.getPokemonLevel() : 0);
        data.putFloat(HEALTH_KEY, creature.getHealth());
        data.putFloat(MAX_HEALTH_KEY, creature.getMaxHealth());
        if (creature instanceof MinemonCreature pokemon) data.putBoolean(SLEEPING_KEY, pokemon.isSleeping());
        writeStored(ball, data);
    }

    private static void writeStored(ItemStack ball, CompoundTag data) {
        CustomData.update(DataComponents.CUSTOM_DATA, ball, tag -> tag.put(DATA_KEY, data));
        ball.set(DataComponents.MAX_STACK_SIZE, 1);
    }

    private static void clearStored(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(DATA_KEY));
        stack.set(DataComponents.MAX_STACK_SIZE, 64);
    }

    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player,
                                                            LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Mob mob) || isOccupied(stack)) return InteractionResult.PASS;
        if (player.isSpectator()) return InteractionResult.FAIL;
        if (player.level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer) || !(player.level() instanceof ServerLevel))
            return InteractionResult.FAIL;
        if (!masterBall && mob instanceof MinemonCreature wild
                && br.com.petrickfaria.minemon.pokec.WildEncounterManager.isEncounter(wild)) {
            if (!br.com.petrickfaria.minemon.pokec.WildEncounterManager.isDowned(wild)
                    || !serverPlayer.getUUID().equals(br.com.petrickfaria.minemon.pokec.WildEncounterManager.owner(wild)))
                return InteractionResult.FAIL;
            countLegacyInventory(serverPlayer);
            if (!ActivePokemonData.hasCapacity(serverPlayer)) return fail(serverPlayer, "capture_capacity");
            var outcome = WildEncounterManager.attemptCapture(wild, serverPlayer);
            if (outcome == br.com.petrickfaria.minemon.pokec.WildEncounterManager.CaptureResult.INVALID)
                return InteractionResult.FAIL;
            br.com.petrickfaria.minemon.pokec.WildEncounterManager.markCapturePending(wild);
            boolean launched=br.com.petrickfaria.minemon.entity.CaptureBallProjectile.launch((ServerLevel) player.level(),
                    serverPlayer,wild,outcome==br.com.petrickfaria.minemon.pokec.WildEncounterManager.CaptureResult.CAPTURED,
                    outcome==br.com.petrickfaria.minemon.pokec.WildEncounterManager.CaptureResult.EXPIRED,masterBall,hand);
            if(!launched){br.com.petrickfaria.minemon.pokec.WildEncounterManager.abortCaptureAttempt(wild);return InteractionResult.FAIL;}
            stack.shrink(1);
            return InteractionResult.CONSUME;
        }
        if (mob instanceof MinemonCreature creature && creature.isTame() && !creature.isOwnedBy(player))
            return InteractionResult.FAIL;
        if (!masterBall && (!(mob instanceof MinemonCreature creature)
                || !creature.isTame() || !creature.canBeStoredInPokeball()))
            return InteractionResult.FAIL;
        if (mob.isRemoved() || (!mob.isAlive() && !(mob instanceof MinemonCreature creature && creature.isDefeated()))
                || mob.isPassenger() || mob.isVehicle()) return InteractionResult.FAIL;

        if (masterBall && mob instanceof MinemonCreature creature && !creature.isTame()) {
            countLegacyInventory(serverPlayer);
            if (!ActivePokemonData.hasCapacity(serverPlayer)) return fail(serverPlayer, "capture_capacity");
            if (WildEncounterManager.isDowned(creature)
                    && !serverPlayer.getUUID().equals(WildEncounterManager.owner(creature)))
                return InteractionResult.FAIL;
        }
        if (masterBall && (mob.isLeashed() || mob.isMultipartEntity() || mob instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
                || !MasterBallCompatibility.canCapture(serverPlayer, mob)))
            return fail(serverPlayer, "cannot_store");
        ItemStack occupied = stack.copy();
        occupied.setCount(1);
        try { store(occupied, mob, serverPlayer); }
        catch (RuntimeException invalidEntity) { return InteractionResult.FAIL; }
        if (!registerStored(occupied, serverPlayer.level())) return fail(serverPlayer, "cannot_store");
        StoredEntity record = readStoredEntity(occupied);

        if (stack.getCount() == 1) player.setItemInHand(hand, occupied);
        else {
            stack.shrink(1);
            if (!player.getInventory().add(occupied)) {
                stack.grow(1);
                PokemonBallLedger.get(serverPlayer.level()).rollback(record.identity());
                if (mob instanceof MinemonCreature pokemon && pokemon.isTame()) ActivePokemonData.register(pokemon);
                else ActivePokemonData.get(serverPlayer.level()).remove(serverPlayer.getUUID(), record.identity());
                return InteractionResult.FAIL;
            }
        }
        if (masterBall) {
            // A non-destructive removal preserves UUID-based external links.
            mob.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        } else {
            mob.discard();
        }
        return InteractionResult.CONSUME;
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack ball = player.getItemInHand(hand);
        if (!isOccupied(ball)) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel))
            return InteractionResult.FAIL;
        var hit=getPlayerPOVHitResult(level,player,net.minecraft.world.level.ClipContext.Fluid.NONE);
        if(hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS)
            hit=getPlayerPOVHitResult(level,player,net.minecraft.world.level.ClipContext.Fluid.ANY);
        net.minecraft.world.phys.Vec3 target = player.position().add(player.getLookAngle().scale(1.5D));
        BlockPos origin = hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK
                ? (level.getFluidState(hit.getBlockPos()).is(net.minecraft.tags.FluidTags.WATER)
                   ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection()))
                : BlockPos.containing(target.x, target.y, target.z);
        return release(ball, serverPlayer, serverLevel, hand, origin)
                ? InteractionResult.CONSUME
                : InteractionResult.FAIL;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        ItemStack ball = context.getItemInHand();
        if (!isOccupied(ball)) return InteractionResult.PASS;
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !(context.getLevel() instanceof ServerLevel level))
            return InteractionResult.FAIL;
        BlockPos origin = context.getClickedPos().relative(context.getClickedFace());
        return release(ball, player, level, context.getHand(), origin) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }

    private static boolean release(ItemStack ball, ServerPlayer player, ServerLevel level,
                                   InteractionHand hand, BlockPos origin) {
        if (ball.getCount() != 1 || player.isSpectator()) return false;
        StoredEntity stored = readStoredEntity(ball);
        if (stored == null || stored.identity() == null || !stored.owner().equals(player.getUUID())) return false;
        PokemonBallLedger ledger = PokemonBallLedger.get(level);
        UUID identity = stored.identity();
        if (ledger.isConsumed(stored.token()) || exists(level, identity)) return false;
        CompoundTag entityData = ledger.body(identity, stored.token(), level.getGameTime());
        if (entityData == null) {
            if (ledger.blocksJoin(identity)) return false;
            entityData = stored.entityData();
        }
        if (!MasterBallCompatibility.canRelease(level, identity)) {
            fail(player, "wrong_work_dimension");
            return false;
        }
        Identifier entityId = Identifier.tryParse(entityData.getStringOr("id", stored.entityType()));
        var entityType = entityId == null ? null : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(entityId);
        if (entityType == null) return false;
        Entity restoredEntity;
        try (var problems = new ProblemReporter.ScopedCollector(() -> "Minemon capture " + identity, com.mojang.logging.LogUtils.getLogger())) {
            restoredEntity = entityType.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if (!(restoredEntity instanceof Mob)) return false;
            restoredEntity.load(TagValueInput.create(problems, level.registryAccess(), entityData));
            if (!problems.isEmpty() || !identity.equals(restoredEntity.getUUID())) return false;
        } catch (RuntimeException invalidData) {
            return false;
        }
        if (restoredEntity instanceof MinemonCreature pokemon && pokemon.isTame()) {
            if (!player.getUUID().equals(pokemon.getOwnerUUID())) return false;
            var roster = ActivePokemonData.get(level);
            roster.reconcileDestroyed(player.getUUID(), ledger);
            if (!roster.canActivate(player.getUUID(), identity)) {
                fail(player, "active_pokemon");
                return false;
            }
        } else if (!((PokeballItem) ball.getItem()).isMasterBall()) return false;

        BlockPos safe = findSafePosition(level, restoredEntity, origin);
        if (safe == null) {
            fail(player, "no_release_space");
            return false;
        }
        if (!ledger.beginRelease(identity)) return false;
        try {
            restoredEntity.snapTo(safe.getX() + 0.5D, safe.getY(), safe.getZ() + 0.5D, player.getYRot(), 0.0F);
            if (!level.addFreshEntity(restoredEntity)) return false;
            if (!ledger.finish(identity, stored.token())) {
                restoredEntity.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                return false;
            }
        } finally {
            ledger.endRelease(identity);
        }
        if (restoredEntity instanceof MinemonCreature pokemon && pokemon.isTame()) {
            ActivePokemonData.register(pokemon);
        } else {
            ActivePokemonData.get(level).remove(stored.owner(), identity);
            if (restoredEntity instanceof MinemonCreature pokemon && WildEncounterManager.isEncounter(pokemon))
                WildEncounterManager.trackLoaded(pokemon);
        }
        clearStored(ball);
        ball.setCount(1);
        player.setItemInHand(hand, ball);
        return true;
    }

    private static InteractionResult fail(ServerPlayer player, String message) {
        player.displayClientMessage(Component.translatable("message.minemon." + message), true);
        return InteractionResult.FAIL;
    }

    private static boolean exists(ServerLevel level, UUID identity) {
        for (ServerLevel world : level.getServer().getAllLevels())
            if (world.getEntity(identity) != null) return true;
        return false;
    }

    /** Called after serialization succeeds and before removing the source mob. */
    public static boolean registerStored(ItemStack ball, ServerLevel level) {
        StoredEntity record = readStoredEntity(ball);
        if (record == null || record.identity() == null
                || !PokemonBallLedger.get(level).reserve(record.identity(), record.token(), record.owner(),
                        ((PokeballItem) ball.getItem()).isMasterBall(), record.entityData()))
            return false;
        if (readStored(ball) != null) {
            int age = record.entityData().getIntOr("Age", 0);
            if (age > 0)
                PokemonBallLedger.get(level).setBreedingCooldown(record.identity(), record.token(), level.getGameTime() + age);
        }
        recordCaptured(ball, record, level);
        return true;
    }

    private static void recordCaptured(ItemStack ball, StoredEntity record, ServerLevel level) {
        StoredPokemon pokemon = readStored(ball);
        if (pokemon != null) ActivePokemonData.get(level).store(pokemon.owner(), record.identity(), pokemon.species(), pokemon.level());
    }

    public static void countLegacyInventory(ServerPlayer player) {
        ActivePokemonData.get(player.level()).reconcileDestroyed(player.getUUID(), PokemonBallLedger.get(player.level()));
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            adoptLegacy(player.getInventory().getItem(slot), player.level());
    }

    private static void adoptLegacy(ItemStack ball, ServerLevel level) {
        CompoundTag data = storedTag(ball);
        if (data == null) return;
        UUID identity = data.getCompoundOrEmpty(POKEMON_KEY).read("UUID", UUIDUtil.CODEC).orElse(null);
        if (identity == null) return;
        var ledger = PokemonBallLedger.get(level);
        if (ledger.blocksJoin(identity)) return;
        UUID token = data.read(TOKEN_KEY, UUIDUtil.CODEC).orElse(null);
        if (token == null || ledger.isConsumed(token) || exists(level, identity)) return;
        registerStored(ball, level);
    }

    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity holder, net.minecraft.world.entity.EquipmentSlot slot) {
        if (holder.tickCount % 40 == 0) adoptLegacy(stack, level);
    }

    /** Consumes only a matching record, shared by PokéC and confirmed item loss. */
    public static boolean destroyStored(ItemStack ball, ServerLevel level) {
        StoredEntity record = readStoredEntity(ball);
        return record != null && ball.getCount() == 1
                && destroyStored(record.identity(), record.token(), record.owner(), level);
    }

    private static boolean destroyStored(UUID identity, UUID token, UUID owner, ServerLevel level) {
        if (identity == null || exists(level, identity)) return false;
        PokemonBallLedger ledger = PokemonBallLedger.get(level);
        if (!ledger.destroy(identity, token, owner)) return false;
        ActivePokemonData.get(level).remove(owner, identity);
        MasterBallCompatibility.destroyed(level, identity);
        return true;
    }

    /** Creative edits to individual slots cannot distinguish a move from a trash click. */
    public static boolean discardFromCreativeTrash(ServerPlayer player, int slot, UUID identity, UUID token) {
        if (!player.isCreative() || player.containerMenu != player.inventoryMenu) return false;
        var menu = player.inventoryMenu;
        if (slot >= 1 && slot <= 45) {
            var target = menu.getSlot(slot);
            if (!matches(target.getItem(), identity, token) || !destroyStored(target.getItem(), player.level())) return false;
            target.setByPlayer(ItemStack.EMPTY);
        } else if (slot == -1) {
            var carried = menu.getCarried();
            if (!carried.isEmpty()) {
                if (!matches(carried, identity, token) || !destroyStored(carried, player.level())) return false;
                menu.setCarried(ItemStack.EMPTY);
            } else {
                // Some Creative cursor actions are entirely local. The owner must
                // name the current token explicitly, and a ball still present in
                // a server slot or in PokéC escrow takes precedence.
                if (heldByPlayer(player, identity, token)
                        || !destroyStored(identity, token, player.getUUID(), player.level())) return false;
            }
        } else return false;
        menu.broadcastChanges();
        return true;
    }

    private static boolean matches(ItemStack stack, UUID identity, UUID token) {
        StoredEntity record = readStoredEntity(stack);
        return record != null && identity.equals(record.identity()) && token.equals(record.token());
    }

    private static boolean heldByPlayer(ServerPlayer player, UUID identity, UUID token) {
        var menu = player.containerMenu;
        return menu.slots.stream().anyMatch(slot -> matches(slot.getItem(), identity, token))
                || matches(menu.getCarried(), identity, token)
                || matches(player.inventoryMenu.getCarried(), identity, token)
                || matches(br.com.petrickfaria.minemon.pokec.PokecPlayerData.conversionBall(player), identity, token)
                || player.getInventory().getNonEquipmentItems().stream().anyMatch(stack -> matches(stack, identity, token))
                || matches(player.getOffhandItem(), identity, token);
    }

    /** Reissues the world ledger's existing body and invalidates any older copy of the item. */
    public static boolean recoverStoredPokemon(ServerPlayer player, UUID identity) {
        var level = player.level();
        var owner = player.getUUID();
        var ledger = PokemonBallLedger.get(level);
        var roster = ActivePokemonData.get(level);
        roster.reconcileDestroyed(owner, ledger);
        if (player.isSpectator() || !roster.isStored(owner, identity) || exists(level, identity)) return false;
        var recovery = ledger.recovery(identity, owner, level.getGameTime());
        int slot = player.getInventory().getFreeSlot();
        if (recovery == null || slot < 0 || heldByPlayer(player, identity, recovery.token())) return false;
        var body = recovery.body();
        String entityType = body.getStringOr("id", "");
        if (!entityType.startsWith("minemon_gen1:") || !body.read("UUID", UUIDUtil.CODEC).filter(identity::equals).isPresent())
            return false;
        String species = entityType.substring("minemon_gen1:".length());
        if (!ModEntities.SPECIES.containsKey(species) || PokecSpecies.get(species) == null) return false;
        UUID replacement = UUID.randomUUID();
        var data = new CompoundTag();
        data.put(POKEMON_KEY, body);
        data.putString(SLUG_KEY, species);
        data.putString("EntityType", entityType);
        data.store(OWNER_KEY, UUIDUtil.CODEC, owner);
        data.putString(OWNER_NAME_KEY, player.getGameProfile().name());
        data.store(TOKEN_KEY, UUIDUtil.CODEC, replacement);
        int pokemonLevel = Math.max(1, body.getIntOr("MinemonPokemonLevel", 1));
        data.putInt("Level", pokemonLevel);
        float maximum = (float) br.com.petrickfaria.minemon.entity.PokemonProgression.healthForRarity(
                br.com.petrickfaria.minemon.pokec.PokecEconomy.get().rarity(species), pokemonLevel);
        data.putFloat(HEALTH_KEY, body.getFloatOr("Health", maximum));
        data.putFloat(MAX_HEALTH_KEY, maximum);
        data.putBoolean(SLEEPING_KEY, body.getBooleanOr("MinemonSleeping", false));
        ItemStack restored = new ItemStack(recovery.masterBall() ? br.com.petrickfaria.minemon.registry.ModItems.MASTER_BALL.get()
                : br.com.petrickfaria.minemon.registry.ModItems.POKEBALL.get());
        writeStored(restored, data);
        if (!ledger.rekey(identity, recovery.token(), replacement, owner, recovery.masterBall())) return false;
        player.getInventory().setItem(slot, restored);
        player.containerMenu.broadcastChanges();
        return true;
    }

    @Override public void onDestroyed(ItemEntity item, DamageSource source) {
        if (item.level() instanceof ServerLevel level) destroyStored(item.getItem(), level);
    }

    private static BlockPos findSafePosition(ServerLevel level, Entity entity, BlockPos origin) {
        for (int radius = 0; radius <= 2; radius++) {
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos feet = origin.offset(dx, dy, dz), floor = feet.below();
                    if (!level.hasChunkAt(feet) || !level.getWorldBorder().isWithinBounds(feet)
                            || !level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                            || level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()
                                && !level.getFluidState(feet).is(net.minecraft.tags.FluidTags.WATER)
                            || level.getFluidState(feet).is(net.minecraft.tags.FluidTags.LAVA)
                            || level.getFluidState(feet.above()).is(net.minecraft.tags.FluidTags.LAVA)
                            || unsafe(level, feet) || unsafe(level, floor) || unsafe(level, feet.above())) continue;
                    double x = feet.getX() + 0.5D, y = feet.getY(), z = feet.getZ() + 0.5D;
                    AABB box = entity.getBoundingBox().move(x - entity.getX(), y - entity.getY(), z - entity.getZ());
                    if (level.noCollision(entity, box)) return feet;
                }
            }
        }
        return null;
    }

    private static boolean unsafe(ServerLevel level, BlockPos pos) {
        var block = level.getBlockState(pos).getBlock();
        return block == Blocks.FIRE || block == Blocks.SOUL_FIRE || block == Blocks.LAVA
                || block == Blocks.MAGMA_BLOCK || block == Blocks.CACTUS || block == Blocks.SWEET_BERRY_BUSH
                || block == Blocks.WITHER_ROSE || block == Blocks.CAMPFIRE || block == Blocks.SOUL_CAMPFIRE;
    }

    @Override public Component getName(ItemStack stack) {
        CompoundTag data = storedTag(stack);
        var header = storedHeader(data);
        if (header == null) return Component.translatable(masterBall ? "item.minemon.master_ball" : "item.minemon.pokeball");
        String slug = data.getStringOr(SLUG_KEY, "");
        var species = PokecSpecies.get(slug);
        if (species != null && ModEntities.SPECIES.containsKey(slug))
            return Component.translatable(masterBall ? "item.minemon.master_ball.stored" : "item.minemon.pokeball.stored", species.name());
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(header.type());
        return Component.translatable("item.minemon.ball.stored_mob", type.getDescription().getString());
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        StoredEntity storedEntity = readStoredEntity(stack);
        if (storedEntity == null) { tooltip.accept(Component.translatable(masterBall ? "tooltip.minemon.master_ball.empty" : "tooltip.minemon.pokeball.empty")); return; }
        StoredPokemon stored = readStored(stack);
        if (stored != null) {
            PokecSpecies.Entry species = PokecSpecies.get(stored.species());
            tooltip.accept(Component.translatable("tooltip.minemon.pokeball.species", species == null ? stored.species() : species.name()));
            tooltip.accept(Component.translatable("tooltip.minemon.pokeball.level", stored.level()));
            tooltip.accept(Component.translatable("tooltip.minemon.pokeball.health", stored.health(), stored.maxHealth()));
        } else tooltip.accept(Component.translatable("tooltip.minemon.ball.mob", storedEntity.entityType()));
        tooltip.accept(Component.translatable("tooltip.minemon.pokeball.owner", storedEntity.ownerName()));
    }

    @Override public boolean isFoil(ItemStack stack) { return isOccupied(stack); }
}
