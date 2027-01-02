package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.item.PokeballItem;
import br.com.petrickfaria.minemon.item.PokecOwnedSpawnEggItem;
import br.com.petrickfaria.minemon.item.PokemonBallLedger;
import br.com.petrickfaria.minemon.pokec.ActivePokemonData;
import br.com.petrickfaria.minemon.pokec.PokecPlayerData;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.registry.ModItems;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Exercises the real Creative trash control and a persisted, unloaded chest. */
final class SpawnOwnershipClientTest {
    private static final Path REPORT = Path.of("spawn-ownership.txt");
    private static final Path CHEST_OWNER = Path.of("spawn-ownership-chest.txt");
    private static final BlockPos CHEST = new BlockPos(288, 102, 8);
    private enum Step { OPEN, WORLD, STARTER, GALLERY, CREATIVE, CURSOR, DELETED, UNLOAD, ARRIVE_AT_CHEST, DONE }
    private static volatile Step step = Step.OPEN;
    private static volatile RuntimeException failure;
    private static volatile boolean pending;
    private static UUID starterId, chestId;
    private static CreativeModeInventoryScreen creative;
    private static Gallery gallery;
    private static int frames, waits;

    static void tick() {
        if (failure != null) throw failure;
        var mc = Minecraft.getInstance();
        boolean reopen = Boolean.getBoolean("minemon.clientSmokeOwnershipReopen");
        if (step != Step.DONE && ++waits > 2400) throw new IllegalStateException("Ownership client timed out at " + step);
        if (step == Step.OPEN && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            go(Step.WORLD);
            ValidationWorld.open(mc, reopen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null) return;
        switch (step) {
            case WORLD -> {
                if (mc.screen != null) return;
                if (reopen) submit(mc, SpawnOwnershipClientTest::arriveAtChest);
                else submit(mc, SpawnOwnershipClientTest::prepareStarter);
            }
            case STARTER -> {
                var ball = PokeballItem.readStoredEntity(mc.player.getMainHandItem());
                if (ball == null || !ball.identity().equals(starterId) || !mc.player.isCreative()) return;
                creative = new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true);
                mc.setScreen(creative);
                select(creative, ModItems.MINEMON_TAB.get());
                go(Step.CREATIVE);
            }
            case CREATIVE -> {
                if (++frames < 8) return;
                shot(mc, "spawn-eggs-creative.png");
                gallery = new Gallery(verifyEggModels());
                mc.setScreen(gallery);
                go(Step.GALLERY);
            }
            case GALLERY -> {
                if (++frames < 6) return;
                shot(mc, String.format(java.util.Locale.ROOT, "spawn-egg-page-%02d.png", gallery.page + 1));
                frames = 0;
                if (++gallery.page < gallery.pages()) return;
                mc.setScreen(creative);
                select(creative, BuiltInRegistries.CREATIVE_MODE_TAB.getValue(CreativeModeTabs.INVENTORY.identifier()));
                click(creative, creative.getMenu().getSlot(36));
                go(Step.CURSOR);
            }
            case CURSOR -> {
                if (++frames < 4) return;
                require(PokeballItem.isOccupied(creative.getMenu().getCarried()), "Creative inventory must lift the ball onto its cursor");
                click(creative, trash(creative));
                require(creative.getMenu().getCarried().isEmpty(), "The real Creative trash must empty its cursor");
                mc.setScreen(null);
                go(Step.DELETED);
            }
            case DELETED -> submit(mc, SpawnOwnershipClientTest::captureIntoChest);
            case UNLOAD -> submit(mc, owner -> {
                if (owner.level().hasChunkAt(CHEST)) return;
                require(ActivePokemonData.get(owner.level()).capturedCount(owner.getUUID()) == 1,
                        "Unloading a chest must keep the occupied ball counted");
                log("PASS CHEST UNLOAD: occupied ball is stored in an unloaded chunk and still counts");
                go(Step.DONE);
                mc.execute(mc::stop);
            });
            case ARRIVE_AT_CHEST -> submit(mc, SpawnOwnershipClientTest::reopenChest);
            default -> { }
        }
    }

    private static void prepareStarter(ServerPlayer owner) {
        var level = owner.level();
        makeFloor(level, 4, 13);
        owner.teleportTo(8.5D, 102, 8.5D);
        owner.getInventory().setSelectedSlot(0);
        require(PokecPlayerData.claimStarter(owner, "charmander"), "A new world must allow claiming a starter");
        var egg = ModItems.EGGS.get("charmander").get();
        owner.setItemInHand(InteractionHand.MAIN_HAND, PokecOwnedSpawnEggItem.ownedStack(
                egg.getDefaultInstance(), owner.getUUID(), owner.getGameProfile().name()));
        require(egg.useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, onTop(new BlockPos(6, 101, 8)))).consumesAction(),
                "The registered starter egg must hatch in the world");
        PokecPlayerData.finishStarterEgg(owner);
        var starter = level.getEntitiesOfClass(MinemonCreature.class, new AABB(4, 101, 3, 13, 107, 13),
                pokemon -> pokemon.isOwnedBy(owner)).getFirst();
        starterId = starter.getUUID();
        var empty = PokeballItem.emptyBall();
        owner.setItemInHand(InteractionHand.MAIN_HAND, empty);
        require(ModItems.POKEBALL.get().interactLivingEntity(empty, owner, starter, InteractionHand.MAIN_HAND).consumesAction(),
                "The starter must be recalled into its ball");
        owner.setGameMode(GameType.CREATIVE);
        owner.inventoryMenu.broadcastChanges();
        go(Step.STARTER);
    }

    private static void captureIntoChest(ServerPlayer owner) {
        var level = owner.level();
        var ledger = PokemonBallLedger.get(level);
        if (!ledger.isDestroyed(starterId)) return;
        var roster = ActivePokemonData.get(level);
        require(roster.count(owner.getUUID()) == 0 && roster.capturedCount(owner.getUUID()) == 0,
                "Deleting the starter in Creative must clear both active ownership and captured count");
        owner.setGameMode(GameType.SURVIVAL);
        var wild = ModEntities.SPECIES.get("pikachu").get().create(level, EntitySpawnReason.TRIGGERED);
        wild.snapTo(9.5D, 102, 8.5D, 0, 0);
        chestId = wild.getUUID();
        require(level.addFreshEntity(wild), "Spawn the next wild Pokémon");
        var master = ModItems.MASTER_BALL.get().getDefaultInstance();
        owner.setItemInHand(InteractionHand.MAIN_HAND, master);
        require(ModItems.MASTER_BALL.get().interactLivingEntity(master, owner, wild, InteractionHand.MAIN_HAND).consumesAction()
                && roster.capturedCount(owner.getUUID()) == 1, "The Master Ball must capture again at trainer level one");
        log("PASS CREATIVE TRASH: starter removed and a new capture succeeds at trainer level one");

        level.getChunkAt(CHEST);
        makeFloor(level, 285, 294);
        level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
        var chest = (ChestBlockEntity) level.getBlockEntity(CHEST);
        chest.setItem(0, owner.getMainHandItem());
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        owner.teleportTo(520.5D, 102, 8.5D);
        save(CHEST_OWNER, owner.getUUID() + "\n" + chestId + "\n", false);
        go(Step.UNLOAD);
    }

    private static void arriveAtChest(ServerPlayer owner) {
        var lines = read(CHEST_OWNER);
        require(owner.getUUID().equals(UUID.fromString(lines.get(0))), "The same trainer must reopen the world");
        chestId = UUID.fromString(lines.get(1));
        var level = owner.level();
        var ledger = PokemonBallLedger.get(level);
        var roster = ActivePokemonData.get(level);
        require(!level.hasChunkAt(CHEST) && roster.capturedCount(owner.getUUID()) == 1 && ledger.blocksJoin(chestId),
                "Reopening before loading the chest must preserve the capture and reserve the original UUID");
        level.getChunkAt(CHEST);
        owner.teleportTo(290.5D, 102, 8.5D);
        go(Step.ARRIVE_AT_CHEST);
    }

    private static void reopenChest(ServerPlayer owner) {
        var level = owner.level();
        var feet = new BlockPos(289, 102, 7);
        // A forced terrain load is not enough for entity tracking immediately
        // after teleporting. Wait until a real player could interact here.
        if (!level.isPositionEntityTicking(feet)) return;
        var chest = (ChestBlockEntity) level.getBlockEntity(CHEST);
        var ball = chest.removeItem(0, 1);
        var copy = ball.copy();
        require(PokeballItem.readStoredEntity(ball).identity().equals(chestId), "The original ball must still be in the chest");
        owner.setItemInHand(InteractionHand.MAIN_HAND, ball);
        var context = new UseOnContext(owner, InteractionHand.MAIN_HAND, onTop(feet.below()));
        var released = ModItems.MASTER_BALL.get().useOn(context);
        require(released.consumesAction(), "The restored Master Ball must release in the reloaded chunk: " + released);
        require(level.getEntity(chestId) != null, "The original UUID must be tracked after release");
        owner.setItemInHand(InteractionHand.MAIN_HAND, copy);
        require(!ModItems.MASTER_BALL.get().useOn(context).consumesAction(),
                "A copy of the used token must not duplicate the entity");
        log("PASS WORLD REOPEN: recovered Master Ball from a saved chest, released UUID once");
        go(Step.DONE);
        var mc = Minecraft.getInstance();
        mc.execute(mc::stop);
    }

    private static void submit(Minecraft mc, Consumer<ServerPlayer> operation) {
        if (pending) return;
        pending = true;
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { operation.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException exception) { failure = exception; }
            finally { pending = false; }
        });
    }

    private static void makeFloor(net.minecraft.server.level.ServerLevel level, int fromX, int toX) {
        for (var pos : BlockPos.betweenClosed(fromX, 101, 4, toX, 101, 12)) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
    }

    private static BlockHitResult onTop(BlockPos floor) {
        return new BlockHitResult(Vec3.atCenterOf(floor).add(0, .5, 0), Direction.UP, floor, false);
    }

    private record Icon(int dex, ItemStack stack) {}

    private static List<Icon> verifyEggModels() {
        var creativeItems = new HashSet<>(ValidationWorld.tab().stream().map(ItemStack::getItem).toList());
        var icons = br.com.petrickfaria.minemon.pokec.PokecSpecies.ordered().stream().map(species -> {
            var egg = (net.minecraft.world.item.SpawnEggItem) ModItems.EGGS.get(species.slug()).get();
            require(creativeItems.contains(egg), "Missing creative egg: " + species.slug());
            var stack = egg.getDefaultInstance();
            var quads = ValidationWorld.quads(ValidationWorld.item(stack));
            require(quads.stream().map(quad -> quad.tintIndex()).collect(java.util.stream.Collectors.toSet())
                    .containsAll(Set.of(0, 1, 2)), "A spawn egg must bake three color layers: " + species.slug());
            require(egg.getType(stack) == ModEntities.SPECIES.get(species.slug()).get(),
                    "The egg must spawn its registered species: " + species.slug());
            return new Icon(br.com.petrickfaria.minemon.entity.SpeciesDefinitions.get(species.slug()).nationalPokedexNumber(), stack);
        }).sorted(java.util.Comparator.comparingInt(Icon::dex)).toList();
        require(icons.size() == ModItems.EGGS.size(), "Every registered Pokémon needs a creative egg");
        log("PASS CREATIVE EGGS: " + icons.size() + " baked icons with three tints and the correct entity types");
        return icons;
    }

    private static final class Gallery extends Screen {
        private final List<Icon> icons;
        private int page;

        Gallery(List<Icon> icons) {
            super(Component.literal("Minemon · Ovos de spawn"));
            this.icons = icons;
        }

        private int columns() { return Math.max(1, (width - 24) / 29); }
        private int rows() { return Math.max(1, (height - 42) / 30); }
        int pages() { return (icons.size() + columns() * rows() - 1) / (columns() * rows()); }

        @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, width, height, 0xff171c24);
            graphics.drawString(font, getTitle(), 12, 12, 0xffece7da);
            graphics.drawString(font, (page + 1) + " / " + pages(), width - 58, 12, 0xffdde2ed);
            int first = page * columns() * rows();
            for (int i = 0; i < columns() * rows() && first + i < icons.size(); i++) {
                var egg = icons.get(first + i);
                int x = 12 + (i % columns()) * 29;
                int y = 30 + (i / columns()) * 30;
                graphics.fill(x, y, x + 26, y + 27, 0xff35404e);
                graphics.renderItem(egg.stack(), x + 5, y + 1);
                graphics.drawCenteredString(font, Integer.toString(egg.dex()), x + 13, y + 18, 0xfff1ead9);
            }
        }
    }

    private static void select(CreativeModeInventoryScreen screen, CreativeModeTab tab) {
        invoke(screen, "selectTab", new Class<?>[] {CreativeModeTab.class}, tab);
    }

    private static void click(CreativeModeInventoryScreen screen, Slot slot) {
        invoke(screen, "slotClicked", new Class<?>[] {Slot.class, int.class, int.class, ClickType.class},
                slot, slot.index, 0, ClickType.PICKUP);
    }

    private static Slot trash(CreativeModeInventoryScreen screen) {
        try {
            var field = CreativeModeInventoryScreen.class.getDeclaredField("destroyItemSlot");
            field.setAccessible(true);
            return (Slot) field.get(screen);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot access the real Creative trash slot", exception);
        }
    }

    private static void invoke(CreativeModeInventoryScreen screen, String name, Class<?>[] types, Object... args) {
        try {
            Method method = CreativeModeInventoryScreen.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(screen, args);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot operate the real Creative inventory", exception);
        }
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), 1, message -> {});
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static void go(Step next) {
        frames = waits = 0;
        step = next;
    }

    private static void log(String line) {
        System.out.println(line);
        save(REPORT, line + "\n", true);
    }

    private static void save(Path path, String text, boolean append) {
        try {
            if (append) Files.writeString(path, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            else Files.writeString(path, text);
        } catch (java.io.IOException exception) { throw new java.io.UncheckedIOException(exception); }
    }

    private static List<String> read(Path path) {
        try { return Files.readAllLines(path); }
        catch (java.io.IOException exception) { throw new java.io.UncheckedIOException(exception); }
    }
}
