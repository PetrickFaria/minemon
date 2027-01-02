package br.com.petrickfaria.minemon.network;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.menu.PokecMenu;
import br.com.petrickfaria.minemon.menu.PokemonInfoMenu;
import br.com.petrickfaria.minemon.pokec.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.BlockPos;

import java.util.*;

/** Directional play payloads. Only a playback cue crosses the wire for custom audio. */
public final class MinemonNetwork {
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("13");
        registrar.playToClient(PlayCreatureSound.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, PlayCreatureSound msg) -> PlayCreatureSound.encode(msg, buffer), PlayCreatureSound::decode), PlayCreatureSound::handle);
        registrar.playToClient(PokecCollection.TYPE, StreamCodec.of(PokecCollection::encode, PokecCollection::decode), PokecCollection::handle);
        registrar.playToServer(PokecRequest.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, PokecRequest msg) -> PokecRequest.encode(msg, buffer), PokecRequest::decode), PokecRequest::handle);
        registrar.playToServer(PokecAction.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, PokecAction msg) -> PokecAction.encode(msg, buffer), PokecAction::decode), PokecAction::handle);
        registrar.playToClient(PokecState.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, PokecState msg) -> PokecState.encode(msg, buffer), PokecState::decode), PokecState::handle);
        registrar.playToServer(BlackListAction.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, BlackListAction msg) -> BlackListAction.encode(msg, buffer), BlackListAction::decode), BlackListAction::handle);
        registrar.playToClient(BlackListState.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, BlackListState msg) -> BlackListState.encode(msg, buffer), BlackListState::decode), BlackListState::handle);
        registrar.playToClient(TrainerState.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, TrainerState msg) -> TrainerState.encode(msg, buffer), TrainerState::decode), TrainerState::handle);
        registrar.playToServer(BlackListOpenRequest.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, BlackListOpenRequest msg) -> BlackListOpenRequest.encode(msg, buffer), BlackListOpenRequest::decode), BlackListOpenRequest::handle);
        registrar.playToServer(PokemonManagerRequest.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, PokemonManagerRequest msg) -> PokemonManagerRequest.encode(msg, buffer), PokemonManagerRequest::decode), PokemonManagerRequest::handle);
        registrar.playToServer(PokemonManagerMode.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, PokemonManagerMode msg) -> PokemonManagerMode.encode(msg, buffer), PokemonManagerMode::decode), PokemonManagerMode::handle);
        registrar.playToServer(PokemonForm.TYPE, StreamCodec.of(PokemonForm::encode, PokemonForm::decode), PokemonForm::handle);
        registrar.playToClient(PokemonManagerState.TYPE, StreamCodec.of((RegistryFriendlyByteBuf buffer, PokemonManagerState msg) -> PokemonManagerState.encode(msg, buffer), PokemonManagerState::decode), PokemonManagerState::handle);
        registrar.playToServer(CreativeBallDiscard.TYPE, StreamCodec.of(CreativeBallDiscard::encode, CreativeBallDiscard::decode), CreativeBallDiscard::handle);
    }

    public static void discardCreativeBall(int slot, UUID identity, UUID token) {
        ClientPacketDistributor.sendToServer(new CreativeBallDiscard(slot, identity, token));
    }

    private record CreativeBallDiscard(int slot, UUID identity, UUID token) implements CustomPacketPayload {
        private static final Type<CreativeBallDiscard> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "creative_ball_discard"));

        @Override public Type<CreativeBallDiscard> type() { return TYPE; }

        static void encode(RegistryFriendlyByteBuf buffer, CreativeBallDiscard packet) {
            buffer.writeVarInt(packet.slot);
            buffer.writeUUID(packet.identity);
            buffer.writeUUID(packet.token);
        }

        static CreativeBallDiscard decode(RegistryFriendlyByteBuf buffer) {
            return new CreativeBallDiscard(buffer.readVarInt(), buffer.readUUID(), buffer.readUUID());
        }

        static void handle(CreativeBallDiscard packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    br.com.petrickfaria.minemon.item.PokeballItem.discardFromCreativeTrash(
                            player, packet.slot, packet.identity, packet.token);
                }
            });
        }
    }

    public static void requestPokemonManagement() { ClientPacketDistributor.sendToServer(new PokemonManagerRequest()); }
    public static void setManagedPokemonBehavior(UUID pokemon, String behavior) {
        ClientPacketDistributor.sendToServer(new PokemonManagerMode(pokemon, behavior));
    }
    public static void cyclePokemonForm(UUID pokemon, int containerId) {
        ClientPacketDistributor.sendToServer(new PokemonForm(pokemon, containerId));
    }

    private record PokemonForm(UUID pokemon, int containerId) implements CustomPacketPayload {
        private static final Type<PokemonForm> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "pokemon_form"));
        @Override public Type<PokemonForm> type() { return TYPE; }

        static void encode(RegistryFriendlyByteBuf buffer, PokemonForm message) {
            buffer.writeUUID(message.pokemon);
            buffer.writeVarInt(message.containerId);
        }
        static PokemonForm decode(RegistryFriendlyByteBuf buffer) {
            return new PokemonForm(buffer.readUUID(), buffer.readVarInt());
        }
        static void handle(PokemonForm message, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()
                        || !(player.containerMenu instanceof PokecMenu menu) || menu.containerId != message.containerId
                        || !menu.stillValid(player)) return;
                var data = ActivePokemonData.get(player.level());
                if (!data.owns(player.getUUID(), message.pokemon)) return;
                if (player.level().getEntity(message.pokemon) instanceof MinemonCreature pokemon
                        && pokemon.cycleOwnedModelForm(player)) menu.broadcastChanges();
            });
        }
    }
    private static void syncPokemonManagement(ServerPlayer player) {
        var data = br.com.petrickfaria.minemon.pokec.ActivePokemonData.get((net.minecraft.server.level.ServerLevel)player.level());
        PacketDistributor.sendToPlayer(player, new PokemonManagerState(data.entries(player.getUUID())));
    }
    private record PokemonManagerRequest() implements CustomPacketPayload {
        private static final Type<PokemonManagerRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "pokemon_manager_request"));
        @Override public Type<PokemonManagerRequest> type() { return TYPE; }

        static void encode(PokemonManagerRequest m, RegistryFriendlyByteBuf b) { }
        static PokemonManagerRequest decode(RegistryFriendlyByteBuf b) { return new PokemonManagerRequest(); }
        static void handle(PokemonManagerRequest m, IPayloadContext c) {
             var player=(ServerPlayer) c.player(); c.enqueueWork(() -> { if (player != null) syncPokemonManagement(player); });
        }
    }
    private record PokemonManagerMode(UUID pokemon, String behavior) implements CustomPacketPayload {
        private static final Type<PokemonManagerMode> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "pokemon_manager_mode"));
        @Override public Type<PokemonManagerMode> type() { return TYPE; }

        static void encode(PokemonManagerMode m, RegistryFriendlyByteBuf b) { b.writeUUID(m.pokemon); b.writeUtf(m.behavior, 16); }
        static PokemonManagerMode decode(RegistryFriendlyByteBuf b) { return new PokemonManagerMode(b.readUUID(), b.readUtf(16)); }
        static void handle(PokemonManagerMode m, IPayloadContext c) {
             var player=(ServerPlayer) c.player(); c.enqueueWork(() -> {
                if (player == null || !java.util.List.of("follow", "sit", "free").contains(m.behavior)) return;
                var data = br.com.petrickfaria.minemon.pokec.ActivePokemonData.get((net.minecraft.server.level.ServerLevel)player.level());
                if (!data.owns(player.getUUID(), m.pokemon) || !data.setBehavior(player.getUUID(), m.pokemon, m.behavior)) return;
                for (var level : player.level().getServer().getAllLevels()) {
                    var entity = level.getEntity(m.pokemon);
                    if (entity instanceof MinemonCreature pokemon) {
                        if (!pokemon.isOwnedBy(player)) return;
                        pokemon.applyManagedBehavior(m.behavior);
                        break;
                    }
                }
                if (player.containerMenu instanceof PokecMenu menu) menu.broadcastChanges();
                else syncPokemonManagement(player);
            });
        }
    }
    public record PokemonManagerRow(UUID id, String species, String name, int level, String behavior) { }
    private record PokemonManagerState(java.util.List<br.com.petrickfaria.minemon.pokec.ActivePokemonData.Entry> entries) implements CustomPacketPayload {
        private static final Type<PokemonManagerState> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "pokemon_manager_state"));
        @Override public Type<PokemonManagerState> type() { return TYPE; }

        static void encode(PokemonManagerState m, RegistryFriendlyByteBuf b) {
            int size=Math.min(2048,m.entries.size()); b.writeVarInt(size);
            for(int i=0;i<size;i++){var e=m.entries.get(i);b.writeUUID(e.id());b.writeUtf(e.species(),64);b.writeUtf(e.name(),128);b.writeVarInt(e.level());b.writeUtf(e.behavior(),16);}
        }
        static PokemonManagerState decode(RegistryFriendlyByteBuf b) {
            int size=Math.max(0,Math.min(2048,b.readVarInt())); var rows=new java.util.ArrayList<br.com.petrickfaria.minemon.pokec.ActivePokemonData.Entry>(size);
            for(int i=0;i<size;i++)rows.add(new br.com.petrickfaria.minemon.pokec.ActivePokemonData.Entry(b.readUUID(),b.readUtf(64),b.readUtf(128),b.readVarInt(),b.readUtf(16)));
            return new PokemonManagerState(java.util.List.copyOf(rows));
        }
        static void handle(PokemonManagerState m,IPayloadContext c) {
             c.enqueueWork(() -> onClient(() -> br.com.petrickfaria.minemon.client.PokemonManagementClient.open(m.entries)));
        }
    }

    public static void syncTrainer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new TrainerState(
                PokecPlayerData.trainerLevel(player), PokecPlayerData.trainerXp(player)));
    }

    private record TrainerState(int level, double xp) implements CustomPacketPayload {
        private static final Type<TrainerState> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "trainer_state"));
        @Override public Type<TrainerState> type() { return TYPE; }

        static void encode(TrainerState m, RegistryFriendlyByteBuf b) { b.writeVarInt(m.level()); b.writeDouble(m.xp); }
        static TrainerState decode(RegistryFriendlyByteBuf b) { return new TrainerState(b.readVarInt(), b.readDouble()); }
        static void handle(TrainerState m, IPayloadContext c) {
             c.enqueueWork(() -> onClient(() -> br.com.petrickfaria.minemon.client.TrainerHud.update(m.level(), m.xp)));

        }
    }

    public static void playForTracking(MinemonCreature creature) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(creature,
                new PlayCreatureSound(creature.getId(), creature.getUUID()));
    }

    public static void syncCapturedPokemon(ServerPlayer trainer, int menuId, List<CapturedPokemon> rows) {
        PacketDistributor.sendToPlayer(trainer, new PokecCollection(menuId, rows));
    }

    private record PokecCollection(int menuId, List<CapturedPokemon> rows) implements CustomPacketPayload {
        private static final Type<PokecCollection> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "pokec_collection"));
        private static final int MAX_ROWS = 2048;
        @Override public Type<PokecCollection> type() { return TYPE; }

        static void encode(RegistryFriendlyByteBuf buffer, PokecCollection packet) {
            buffer.writeVarInt(packet.menuId());
            int count = Math.min(packet.rows().size(), MAX_ROWS);
            buffer.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                var row = packet.rows().get(i);
                buffer.writeUUID(row.id());
                buffer.writeUtf(row.species(), 64);
                String name = row.name();
                if (name.codePointCount(0, name.length()) > 128) name = name.substring(0, name.offsetByCodePoints(0, 128));
                buffer.writeUtf(name, 256);
                buffer.writeVarInt(row.level());
                buffer.writeVarInt(row.experienceHalfUnits());
                buffer.writeFloat(row.health());
                buffer.writeFloat(row.maxHealth());
                buffer.writeBoolean(row.shiny());
                buffer.writeBoolean(row.stored());
                buffer.writeUtf(row.behavior(), 16);
                buffer.writeUtf(row.textureForm(), 32);
            }
        }

        static PokecCollection decode(RegistryFriendlyByteBuf buffer) {
            int id = buffer.readVarInt(), count = buffer.readVarInt();
            if (count < 0 || count > MAX_ROWS) throw new io.netty.handler.codec.DecoderException("Invalid number of captured Pokémon");
            var rows = new ArrayList<CapturedPokemon>(count);
            for (int i = 0; i < count; i++) {
                rows.add(new CapturedPokemon(buffer.readUUID(), buffer.readUtf(64), buffer.readUtf(256),
                        buffer.readVarInt(), buffer.readVarInt(), buffer.readFloat(), buffer.readFloat(),
                        buffer.readBoolean(), buffer.readBoolean(), buffer.readUtf(16), buffer.readUtf(32)));
            }
            return new PokecCollection(id, List.copyOf(rows));
        }

        static void handle(PokecCollection packet, IPayloadContext context) {
            context.enqueueWork(() -> onClient(() ->
                    br.com.petrickfaria.minemon.menu.PokecScreen.updateCollection(packet.menuId(), packet.rows())));
        }
    }

    public static void requestPokecState(BlockPos pos){ClientPacketDistributor.sendToServer(new PokecRequest(pos));}
    public static void performPokecAction(BlockPos pos,String slug,PokecTransactions.Action action){ClientPacketDistributor.sendToServer(new PokecAction(pos,slug,action.ordinal(),java.util.concurrent.ThreadLocalRandom.current().nextLong()));}
    private static void syncPokec(ServerPlayer player){
        var unlocked = PokecPlayerData.unlocked(player);
        var data = PokecPlayerData.catalogDeposits(player);
        var prices = new LinkedHashMap<String,Integer>();
        var requirements = new LinkedHashMap<String,Integer>();
        var economy = PokecEconomy.get();
        for (var species : PokecSpecies.ordered()) {
            prices.put(species.slug(), economy.coins(species.slug()));
            requirements.put(species.slug(), economy.souls(species.slug()));
        }
        boolean free=false;
        PokecMenu menu=(PokecMenu)player.containerMenu;
        var preview = menu.conversionPreview();
        PacketDistributor.sendToPlayer(player,new PokecState(PokecPlayerData.coins(player),free,PokecPlayerData.starterChosen(player),unlocked,data,prices,requirements,menu.selectedSlug(),menu.stagedCoins(),menu.stagedSouls(),menu.conversionBall(),menu.conversionOutput(),menu.conversionResult(), preview == null ? "" : preview.species(), preview == null ? "" : preview.rarity(), preview == null ? "" : preview.stage().name(), preview == null || preview.soulType() == null ? "" : preview.soulType().name(), preview == null ? 0 : preview.level(), preview == null ? 0 : preview.base(), preview == null ? 0 : preview.minimum(), preview == null ? 0 : preview.maximum(), menu.isConversionConfirming(player.tickCount)));
    }
    public static void refreshPokec(ServerPlayer player){if(player.containerMenu instanceof PokecMenu)syncPokec(player);}

    public static void openBlackList(ServerPlayer player, MinemonCreature pokemon) {
        if (player == null || pokemon == null || !pokemon.isOwnedBy(player) || !pokemon.isAlive()) return;
        PacketDistributor.sendToPlayer(player, new BlackListState(
                pokemon.getId(), pokemon.getUUID(), pokemon.getBlackListOverrides(), true));
    }
    public static void requestBlackList(MinemonCreature pokemon) {
        if (pokemon != null) ClientPacketDistributor.sendToServer(new BlackListOpenRequest(pokemon.getId(), pokemon.getUUID()));
    }
    public static void setBlackListTarget(int entityId, UUID uuid, Identifier type, boolean selected) {
        ClientPacketDistributor.sendToServer(new BlackListAction(entityId, uuid, type, selected));
    }
    private static boolean validPokemonMenu(ServerPlayer player, int entityId, UUID uuid) {
        if (!(player.containerMenu instanceof PokemonInfoMenu menu) || !menu.stillValid(player)) return false;
        MinemonCreature pokemon = menu.pokemon();
        return pokemon != null && pokemon.getId() == entityId && pokemon.getUUID().equals(uuid)
                && pokemon.isOwnedBy(player);
    }
    private static void syncBlackList(ServerPlayer player, MinemonCreature pokemon, boolean open) {
        PacketDistributor.sendToPlayer(player, new BlackListState(
                pokemon.getId(), pokemon.getUUID(), pokemon.getBlackListOverrides(), open));
    }

    private record BlackListOpenRequest(int entityId, UUID pokemon) implements CustomPacketPayload {
        private static final Type<BlackListOpenRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "black_list_open_request"));
        @Override public Type<BlackListOpenRequest> type() { return TYPE; }

        static void encode(BlackListOpenRequest m, RegistryFriendlyByteBuf b) { b.writeVarInt(m.entityId); b.writeUUID(m.pokemon); }
        static BlackListOpenRequest decode(RegistryFriendlyByteBuf b) { return new BlackListOpenRequest(b.readVarInt(), b.readUUID()); }
        static void handle(BlackListOpenRequest m, IPayloadContext context) {

            ServerPlayer player = (ServerPlayer) context.player();
            context.enqueueWork(() -> {
                if (player == null || !validPokemonMenu(player, m.entityId, m.pokemon)) return;
                MinemonCreature pokemon = ((PokemonInfoMenu) player.containerMenu).pokemon();
                syncBlackList(player, pokemon, true);
            });

        }
    }

    private record BlackListAction(int entityId, UUID pokemon, Identifier targetId, boolean selected) implements CustomPacketPayload {
        private static final Type<BlackListAction> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "black_list_action"));
        @Override public Type<BlackListAction> type() { return TYPE; }

        static void encode(BlackListAction m, RegistryFriendlyByteBuf b) { b.writeVarInt(m.entityId); b.writeUUID(m.pokemon); b.writeIdentifier(m.targetId); b.writeBoolean(m.selected); }
        static BlackListAction decode(RegistryFriendlyByteBuf b) { return new BlackListAction(b.readVarInt(), b.readUUID(), b.readIdentifier(), b.readBoolean()); }
        static void handle(BlackListAction m, IPayloadContext context) {
             ServerPlayer player = (ServerPlayer) context.player();
            context.enqueueWork(() -> {
                if (player == null || !validPokemonMenu(player, m.entityId, m.pokemon)) return;
                MinemonCreature pokemon = ((PokemonInfoMenu) player.containerMenu).pokemon();
                var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(m.targetId);
                if (type == null || type.getCategory() == net.minecraft.world.entity.MobCategory.MISC) return;
                pokemon.setBlackListOverride(m.targetId, m.selected);
                syncBlackList(player, pokemon, false);
            });

        }
    }

    private record BlackListState(int entityId, UUID pokemon, Map<String, Boolean> overrides, boolean open) implements CustomPacketPayload {
        private static final Type<BlackListState> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "black_list_state"));
        @Override public Type<BlackListState> type() { return TYPE; }

        static void encode(BlackListState m, RegistryFriendlyByteBuf b) {
            b.writeVarInt(m.entityId); b.writeUUID(m.pokemon);
            int size = Math.min(4096, m.overrides.size()); b.writeVarInt(size);
            int written = 0;
            for (var entry : new TreeMap<>(m.overrides).entrySet()) {
                if (written++ >= size) break;
                b.writeUtf(entry.getKey(), 256); b.writeBoolean(entry.getValue());
            }
            b.writeBoolean(m.open);
        }
        static BlackListState decode(RegistryFriendlyByteBuf b) {
            int entityId = b.readVarInt(); UUID pokemon = b.readUUID(); int size = Math.min(4096, b.readVarInt());
            Map<String, Boolean> state = new TreeMap<>();
            for (int i = 0; i < size; i++) state.put(b.readUtf(256), b.readBoolean());
            return new BlackListState(entityId, pokemon, state, b.readBoolean());
        }
        static void handle(BlackListState m, IPayloadContext context) {

            context.enqueueWork(() -> onClient(() -> {
                        var minecraft = net.minecraft.client.Minecraft.getInstance();
                        if (minecraft.screen instanceof br.com.petrickfaria.minemon.menu.PokemonInfoScreen info) {
                            if (m.open) info.openBlackList(m.entityId, m.pokemon, m.overrides);
                            else info.replaceBlackListOverrides(m.overrides);
                        }
                    }));

        }
    }

    private record PokecRequest(BlockPos pos) implements CustomPacketPayload {
        private static final Type<PokecRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "pokec_request"));
        @Override public Type<PokecRequest> type() { return TYPE; }

        static void encode(PokecRequest m,RegistryFriendlyByteBuf b){b.writeBlockPos(m.pos);}static PokecRequest decode(RegistryFriendlyByteBuf b){return new PokecRequest(b.readBlockPos());}
        static void handle(PokecRequest m,IPayloadContext c){ServerPlayer p=(ServerPlayer) c.player();c.enqueueWork(()->{if(p!=null&&p.containerMenu instanceof PokecMenu menu&&menu.pos().equals(m.pos)&&menu.stillValid(p))syncPokec(p);});}
    }
    private record PokecAction(BlockPos pos,String slug,int action,long id) implements CustomPacketPayload {
        private static final Type<PokecAction> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "pokec_action"));
        @Override public Type<PokecAction> type() { return TYPE; }

        static void encode(PokecAction m,RegistryFriendlyByteBuf b){b.writeBlockPos(m.pos);b.writeUtf(m.slug,64);b.writeByte(m.action);b.writeLong(m.id);}
        static PokecAction decode(RegistryFriendlyByteBuf b){return new PokecAction(b.readBlockPos(),b.readUtf(64),b.readUnsignedByte(),b.readLong());}
        static void handle(PokecAction m,IPayloadContext c){ServerPlayer p=(ServerPlayer) c.player();c.enqueueWork(()->{if(p==null||m.action<0||m.action>=PokecTransactions.Action.values().length)return;PokecTransactions.perform(p,m.pos,m.slug,PokecTransactions.Action.values()[m.action],m.id);if(p.containerMenu instanceof PokecMenu menu&&menu.pos().equals(m.pos))syncPokec(p);});}
    }
    private record PokecState(int coins,boolean freeAvailable,boolean starterChosen,Set<String> unlocked,Map<String,Integer> deposits,Map<String,Integer> prices,Map<String,Integer> requirements,String selectedSlug,int stagedCoins,int stagedSouls,net.minecraft.world.item.ItemStack conversionBall,net.minecraft.world.item.ItemStack conversionOutput,int conversionResult,String conversionSpecies,String conversionRarity,String conversionStage,String conversionType,int conversionLevel,int conversionBase,int conversionMinimum,int conversionMaximum,boolean conversionConfirming) implements CustomPacketPayload {
        private static final Type<PokecState> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "pokec_state"));
        @Override public Type<PokecState> type() { return TYPE; }

        static void encode(PokecState m,RegistryFriendlyByteBuf b){b.writeVarInt(m.coins);b.writeBoolean(m.freeAvailable);b.writeBoolean(m.starterChosen);b.writeVarInt(m.deposits.size());m.deposits.forEach((slug,count)->{b.writeUtf(slug,64);b.writeBoolean(m.unlocked.contains(slug));b.writeVarInt(count);b.writeVarInt(m.prices.getOrDefault(slug,0));b.writeVarInt(m.requirements.getOrDefault(slug,0));});b.writeUtf(m.selectedSlug,64);b.writeVarInt(m.stagedCoins);b.writeVarInt(m.stagedSouls);net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.encode(b, m.conversionBall);net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.encode(b, m.conversionOutput);b.writeInt(m.conversionResult);b.writeUtf(m.conversionSpecies,64);b.writeUtf(m.conversionRarity,32);b.writeUtf(m.conversionStage,32);b.writeUtf(m.conversionType,32);b.writeVarInt(m.conversionLevel);b.writeVarInt(m.conversionBase);b.writeVarInt(m.conversionMinimum);b.writeVarInt(m.conversionMaximum);b.writeBoolean(m.conversionConfirming);}
        static PokecState decode(RegistryFriendlyByteBuf b){int coins=b.readVarInt();boolean free=b.readBoolean(),starterChosen=b.readBoolean();int n=b.readVarInt();if(n<0||n>br.com.petrickfaria.minemon.pokec.PokecSpecies.ALL.size())throw new io.netty.handler.codec.DecoderException("Invalid PokéC roster length: "+n);Set<String> unlocked=new HashSet<>();Map<String,Integer> deposits=new LinkedHashMap<>(),prices=new LinkedHashMap<>(),requirements=new LinkedHashMap<>();for(int i=0;i<n;i++){String slug=b.readUtf(64);if(b.readBoolean())unlocked.add(slug);deposits.put(slug,b.readVarInt());prices.put(slug,b.readVarInt());requirements.put(slug,b.readVarInt());}return new PokecState(coins,free,starterChosen,unlocked,deposits,prices,requirements,b.readUtf(64),b.readVarInt(),b.readVarInt(),net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.decode(b),net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.decode(b),b.readInt(),b.readUtf(64),b.readUtf(32),b.readUtf(32),b.readUtf(32),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean());}
        static void handle(PokecState m,IPayloadContext c){c.enqueueWork(()->onClient(() ->br.com.petrickfaria.minemon.menu.PokecScreen.updateState(m.coins,m.freeAvailable,m.starterChosen,m.unlocked,m.deposits,m.prices,m.requirements,m.selectedSlug,m.stagedCoins,m.stagedSouls,m.conversionBall,m.conversionOutput,m.conversionResult,m.conversionSpecies,m.conversionRarity,m.conversionStage,m.conversionType,m.conversionLevel,m.conversionBase,m.conversionMinimum,m.conversionMaximum,m.conversionConfirming)));}
    }

    public record PlayCreatureSound(int entityId, UUID uuid) implements CustomPacketPayload {
        private static final Type<PlayCreatureSound> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "play_creature_sound"));
        @Override public Type<PlayCreatureSound> type() { return TYPE; }

        private static void encode(PlayCreatureSound message, RegistryFriendlyByteBuf buffer) {
            buffer.writeVarInt(message.entityId);
            buffer.writeUUID(message.uuid);
        }

        private static PlayCreatureSound decode(RegistryFriendlyByteBuf buffer) {
            return new PlayCreatureSound(buffer.readVarInt(), buffer.readUUID());
        }

        private static void handle(PlayCreatureSound message, IPayloadContext context) {

            context.enqueueWork(() -> {
                {
                    onClient(() -> br.com.petrickfaria.minemon.client.CustomCreatureAudio.play(message.entityId, message.uuid));
                }
            });

        }
    }

    private static void onClient(Runnable action) { action.run(); }

    private MinemonNetwork() {}
}
