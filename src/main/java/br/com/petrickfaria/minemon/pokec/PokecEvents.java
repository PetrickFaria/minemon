package br.com.petrickfaria.minemon.pokec;

import br.com.petrickfaria.minemon.Minemon;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid=Minemon.MOD_ID)
public final class PokecEvents {
    @SubscribeEvent public static void lootDownedOnAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !(event.getTarget() instanceof MinemonCreature wild)
                || !WildEncounterManager.isDowned(wild)) return;
        WildEncounterManager.loot(wild,player);
        event.setCanceled(true);
    }

    @SubscribeEvent public static void playerPokemonAttack(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        // A trainer under attack calls every nearby active companion into defense,
        // including companions whose normal mode is sit, free, or sleep.
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer defending
                && event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker
                && attacker != defending) {
            var defenseArea = defending.getBoundingBox().inflate(16.0D);
            for (MinemonCreature companion : defending.level().getEntitiesOfClass(MinemonCreature.class, defenseArea,
                    pokemon -> pokemon.isTame() && defending.getUUID().equals(pokemon.getOwnerUUID())
                            && !pokemon.isDefeated() && pokemon.isAlive())) {
                companion.focusTrainerDefenseTarget(attacker);
            }
        }
        if (!(event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || event.getSource().getDirectEntity() != player) return;
        if (event.getEntity() instanceof MinemonCreature target && target.isRocketSpecial()) return;
        if (event.getEntity() instanceof MinemonCreature wild && WildEncounterManager.isDowned(wild)) {
            WildEncounterManager.loot(wild, player);
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof MinemonCreature wild && (wild.isDefeated() || !wild.isAlive())) {
            event.setCanceled(true);
            return;
        }
        var area=event.getEntity().getBoundingBox().inflate(16.0D);
        for (MinemonCreature companion : event.getEntity().level().getEntitiesOfClass(MinemonCreature.class, area,
                pokemon -> pokemon.isTame() && player.getUUID().equals(pokemon.getOwnerUUID())
                        && !pokemon.isDefeated() && pokemon.isAlive())) {
            companion.focusTrainerDefenseTarget(event.getEntity());
        }
        if (!(event.getEntity() instanceof MinemonCreature wild)) return;
        // Owned Pokémon remain protected. MinemonCreature caps direct player melee
        // before delegating to Forge's damage pipeline, regardless of weapon modifiers.
        if (wild.isTame()) { event.setCanceled(true); return; }
        // Preserve the active-encounter one-HP floor; only its owned companion can
        // put it into the capture-ready downed state.
        if (br.com.petrickfaria.minemon.pokec.WildEncounterManager.isEncounter(wild)&&wild.getHealth()<=1.0F)
            event.setCanceled(true);
    }
    @SubscribeEvent public static void serverStarting(ServerStartingEvent event){
        PokecEconomy.load();
        if (event.getServer().overworld() != null) WildEncounterManager.loadConfig(event.getServer().overworld());
    }
    @SubscribeEvent public static void wildEncounters(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
            WildEncounterManager.tickPlayer(player);
    }
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void denyStoredEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && event.getEntity() instanceof net.minecraft.world.entity.Mob
                && br.com.petrickfaria.minemon.item.PokemonBallLedger.get(level).blocksJoin(event.getEntity().getUUID()))
            event.setCanceled(true);
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void useMasterBallOnSpecificTarget(PlayerInteractEvent.EntityInteractSpecific event) {
        var result = captureWithMasterBall(event);
        if (result != net.minecraft.world.InteractionResult.PASS) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void useMasterBall(PlayerInteractEvent.EntityInteract event) {
        var result = captureWithMasterBall(event);
        if (result != net.minecraft.world.InteractionResult.PASS) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    private static net.minecraft.world.InteractionResult captureWithMasterBall(PlayerInteractEvent event) {
        var target = event instanceof PlayerInteractEvent.EntityInteractSpecific specific
                ? specific.getTarget() : ((PlayerInteractEvent.EntityInteract) event).getTarget();
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof br.com.petrickfaria.minemon.item.PokeballItem ball)
                || !ball.isMasterBall() || !(target instanceof net.minecraft.world.entity.Mob mob))
            return net.minecraft.world.InteractionResult.PASS;
        return ball.interactLivingEntity(stack, event.getEntity(), mob, event.getHand());
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void trackActivePokemon(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !(event.getEntity() instanceof MinemonCreature pokemon)
                || br.com.petrickfaria.minemon.item.PokemonBallLedger.get(level).isReleasing(pokemon.getUUID())) return;
        if (WildEncounterManager.isEncounter(pokemon)) WildEncounterManager.trackLoaded(pokemon);
        else ActivePokemonData.register(pokemon);
    }
    @SubscribeEvent public static void untrackRemovedPokemon(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        // Explicit kill is final. Generic discard can signal transfer by a mod.
        // Fire, explosions, inventory clear and natural expiry have their own hooks.
        if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity drop
                && drop.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.KILLED) {
            br.com.petrickfaria.minemon.item.PokeballItem.destroyStored(drop.getItem(), level);
            return;
        }
        if (!(event.getEntity() instanceof MinemonCreature)) return;
        if (br.com.petrickfaria.minemon.item.PokemonBallLedger.get(level).blocksJoin(event.getEntity().getUUID())) {
            if (WildEncounterManager.isEncounter((MinemonCreature) event.getEntity()))
                WildEncounterManager.untrackRemoved((MinemonCreature) event.getEntity());
            return;
        }
        var reason = event.getEntity().getRemovalReason();
        if (reason == net.minecraft.world.entity.Entity.RemovalReason.DISCARDED
                || reason == net.minecraft.world.entity.Entity.RemovalReason.KILLED)
            if (WildEncounterManager.isEncounter((MinemonCreature) event.getEntity()))
                WildEncounterManager.untrackRemoved((MinemonCreature) event.getEntity());
            else ActivePokemonData.unregister(event.getEntity());
    }
    @SubscribeEvent public static void companionExperience(LivingDeathEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob defeated)
            WildEncounterManager.awardCompanionExperience(defeated, event.getSource());
    }
    @SubscribeEvent public static void recordCompanionCombatDamage(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide() || event.getNewDamage() <= 0.0F) return;
        MinemonCreature attacker = WildEncounterManager.pokemonAttacker(event.getSource());
        if (attacker != null) WildEncounterManager.recordCompanionHit(event.getEntity(), attacker);
    }
    @SubscribeEvent public static void pokemonSoulDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof MinemonCreature pokemon) || event.getEntity().level().isClientSide()) return;
        // Wild Pokémon can reward souls; a domesticated Pokémon's protection and ownership rules remain intact.
        if (pokemon.isTame()) return;
        var marker = pokemon.getPersistentData();
        if (marker.getBooleanOr("MinemonSoulDropHandled", false)) return;
        marker.putBoolean("MinemonSoulDropHandled", true);
        var preview = PokemonSoulConversion.preview(pokemon.getSpeciesSlug(), pokemon.getPokemonLevel());
        if (preview == null || preview.soulType() == null) return;
        int count = PokemonSoulConversion.rollDeathDrops(pokemon.getSpeciesSlug(), pokemon.getPokemonLevel(), pokemon.getRandom()::nextDouble);
        if (count <= 0) return;
        for(var awarded:PokemonSoulConversion.rollSoulTypes(pokemon.getSpeciesSlug(),count,pokemon.getRandom()::nextDouble).entrySet()){
            var soul=ModItems.SOULS.get(awarded.getKey().id());
            if(soul==null)continue;
            for(int remaining=awarded.getValue();remaining>0;remaining-=Math.min(remaining,soul.get().getDefaultInstance().getMaxStackSize())){
                int stackSize=Math.min(remaining,soul.get().getDefaultInstance().getMaxStackSize());
                event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(pokemon.level(),pokemon.getX(),pokemon.getY(),pokemon.getZ(),new ItemStack(soul.get(),stackSize)));
            }
        }
    }
    @SubscribeEvent public static void clonePlayer(PlayerEvent.Clone event){PokecPlayerData.copyOnRespawn(event.getOriginal(),event.getEntity());if(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)PokecTransactions.recoverEscrow(player);}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){if(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player){PokecTransactions.recoverEscrow(player);br.com.petrickfaria.minemon.item.PokeballItem.countLegacyInventory(player);TrainerXpLedger.deliver(player);br.com.petrickfaria.minemon.network.MinemonNetwork.syncTrainer(player);}}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)PokecTransactions.recoverEscrow(player);PokecTransactions.clearTransactions(event.getEntity().getUUID());}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("pokec")
            .then(Commands.literal("recuperar").executes(ctx -> listRecoverable(ctx.getSource().getPlayerOrException()))
                    .then(Commands.argument("pokemon", net.minecraft.commands.arguments.UuidArgument.uuid())
                            .then(Commands.literal("confirmar").executes(ctx -> {
                                var player = ctx.getSource().getPlayerOrException();
                                var id = net.minecraft.commands.arguments.UuidArgument.getUuid(ctx, "pokemon");
                                if (!br.com.petrickfaria.minemon.item.PokeballItem.recoverStoredPokemon(player, id)) {
                                    ctx.getSource().sendFailure(Component.translatable("message.minemon.recover_unavailable"));
                                    return 0;
                                }
                                ctx.getSource().sendSuccess(() -> Component.translatable("message.minemon.recover_success"), false);
                                return 1;
                            }))))
            .then(Commands.literal("coins").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("player",EntityArgument.player()).then(Commands.argument("amount",IntegerArgumentType.integer(0)).executes(ctx->{
                var target=EntityArgument.getPlayer(ctx,"player");int amount=IntegerArgumentType.getInteger(ctx,"amount");PokecPlayerData.setCoins(target,amount);br.com.petrickfaria.minemon.network.MinemonNetwork.refreshPokec(target);
                ctx.getSource().sendSuccess(()->Component.literal("Saldo de "+target.getName().getString()+" definido para "+amount+" PokéCoins."),true);return 1;
            }))))
            .then(Commands.literal("reload").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(ctx->{PokecEconomy.load();for(var p:ctx.getSource().getServer().getPlayerList().getPlayers())br.com.petrickfaria.minemon.network.MinemonNetwork.refreshPokec(p);ctx.getSource().sendSuccess(()->Component.literal("Configuração da economia PokéC recarregada."),true);return 1;})));
    }

    private static int listRecoverable(net.minecraft.server.level.ServerPlayer player) {
        var roster = ActivePokemonData.get(player.level());
        var ledger = br.com.petrickfaria.minemon.item.PokemonBallLedger.get(player.level());
        roster.reconcileDestroyed(player.getUUID(), ledger);
        var entries = roster.capturedEntries(player.getUUID()).stream()
                .filter(entry -> roster.isStored(player.getUUID(), entry.id())).toList();
        if (entries.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.minemon.recover_empty"));
            return 0;
        }
        player.sendSystemMessage(Component.translatable("message.minemon.recover_help"));
        for (var entry : entries) {
            var species = PokecSpecies.get(entry.species());
            String name = entry.name().isBlank() && species != null ? species.name() : entry.name();
            boolean backedUp = !ledger.collectionBody(entry.id()).isEmpty();
            var row = Component.translatable(backedUp ? "message.minemon.recover_entry" : "message.minemon.recover_no_snapshot",
                    name, entry.id().toString());
            if (backedUp) row.withStyle(style -> style.withClickEvent(new net.minecraft.network.chat.ClickEvent.SuggestCommand(
                    "/pokec recuperar " + entry.id() + " confirmar")));
            player.sendSystemMessage(row);
        }
        return entries.size();
    }
    private PokecEvents(){}
}
