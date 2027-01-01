package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.client.MinemonRenderer;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles;
import br.com.petrickfaria.minemon.entity.SpeciesDefinitions;
import br.com.petrickfaria.minemon.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Records production animation selection and frame times in an integrated client world. */
final class AnimationShowcaseClientTest {
    private enum Medium { GROUND, AIR, WATER }
    private enum State {
        IDLE(0), TRAVEL(.10), FAST(.34), SIT(0), SLEEP(0);
        final double speed;
        State(double speed) { this.speed = speed; }
    }
    private record Scene(int dex, String slug, Medium medium, State state, int duration, String clip) {
        static Scene parse(String line) {
            var fields = line.split("\t");
            return new Scene(Integer.parseInt(fields[2]), fields[3], Medium.valueOf(fields[5]),
                    State.valueOf(fields[6]), Integer.parseInt(fields[7]), fields[8]);
        }
    }
    private record Subject(int index, MinemonCreature mob, Vec3 center, double radius) {}

    private static final int FLOOR = 102;
    private static final int WATER_Z = 20;
    private static final int LEAD = 18;
    private static final int TAIL = 22;
    private static final Path FRAMES = Path.of("showcase-frames.tsv");
    private static final List<Scene> SCENES = readScenes();
    private static final StringBuilder timeline = new StringBuilder();
    private static volatile Subject subject;
    private static volatile RuntimeException serverFailure;
    private static boolean opening, done, rendered, expected;
    private static int index = -1, elapsed, waiting, lastSample;
    private static String observedClip = "";

    private static List<Scene> readScenes() {
        var plan = Path.of(System.getProperty("minemon.animationShowcasePlan"));
        try {
            var scenes = Files.readAllLines(plan).stream().skip(1).map(Scene::parse).toList();
            if (scenes.isEmpty()) throw new IllegalArgumentException("Empty animation showcase " + plan);
            return scenes;
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
    }

    static void tick() {
        if (done) {
            if (ShowcaseFrameRecorder.ACTIVE) ShowcaseFrameRecorder.finish(Minecraft.getInstance());
            return;
        }
        if (serverFailure != null) throw serverFailure;
        var client = Minecraft.getInstance();
        if (client.player == null || client.getSingleplayerServer() == null) {
            if (!opening && client.screen instanceof TitleScreen && client.getOverlay() == null) open(client);
            return;
        }
        if (client.screen != null) return;
        if (index == -1) {
            client.options.hideGui = true;
            next(client);
            return;
        }
        var current = subject;
        if (current == null || current.index() != index || waiting >= 0 && !rendered) {
            if (++waiting > 400) throw new IllegalStateException("Showcase camera lost " + SCENES.get(index));
            return;
        }
        waiting = -1;
        var scene = SCENES.get(index);
        int step = ++elapsed;
        if (step <= LEAD + scene.duration() + TAIL) {
            onServer(client, player -> drive(current, scene, step));
        } else {
            writeFrames();
            next(client);
        }
    }

    private static void open(Minecraft client) {
        opening = true;
        try { Files.writeString(FRAMES, "scene\twall_ms\ttick\tmatching_clip\tmedium_ok\tsample\tclip\n"); }
        catch (IOException ex) { throw new UncheckedIOException(ex); }
        MinemonRenderer.validationInput = entity -> {
            if (!isSubject(entity) || phase() != 1) return;
            var state = SCENES.get(index).state();
            if (state.speed > 0) {
                // Keep the input used by the clip selector precise between velocity packets.
                var delta = entity.getDeltaMovement();
                entity.setDeltaMovement(state.speed, delta.y, 0);
            }
        };
        MinemonRenderer.validationObserver = (entity, model) -> {
            if (!isSubject(entity)) return;
            rendered = true;
            observedClip = entity.getSelectedAnimationForValidation();
            expected = SCENES.get(index).clip().equals(observedClip);
        };
        ValidationWorld.open(client, false);
    }

    private static boolean isSubject(MinemonCreature mob) {
        var current = subject;
        return !done && index >= 0 && current != null && current.index() == index
                && current.mob().getUUID().equals(mob.getUUID());
    }

    private static int phase() {
        if (elapsed <= LEAD) return 0;
        return elapsed <= LEAD + SCENES.get(index).duration() ? 1 : 2;
    }

    private static void next(Minecraft client) {
        if (++index == SCENES.size()) {
            done = true;
            System.out.println("PASS SHOWCASE CAPTURE: " + SCENES.size() + " scenes rendered");
            if (!ShowcaseFrameRecorder.ACTIVE) client.stop();
            return;
        }
        elapsed = waiting = 0;
        lastSample = -1;
        rendered = expected = false;
        int number = index;
        var scene = SCENES.get(number);
        onServer(client, player -> { subject = stage(player, number, scene); });
    }

    private static Subject stage(ServerPlayer player, int number, Scene scene) {
        var level = player.level();
        if (subject != null) subject.mob().discard();
        if (number == 0) {
            if (ShowcaseFrameRecorder.ACTIVE) {
                float rate = Float.parseFloat(System.getenv().getOrDefault("MINEMON_SHOWCASE_TICK_RATE", "3"));
                level.getServer().tickRateManager().setTickRate(rate);
            }
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false));
            for (var p : BlockPos.betweenClosed(-18, FLOOR - 1, -16, 18, FLOOR - 1, WATER_Z + 8)) {
                level.setBlock(p, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            }
            for (var p : BlockPos.betweenClosed(-11, FLOOR, WATER_Z - 3, 11, FLOOR + 3, WATER_Z + 7)) {
                boolean wall = Math.abs(p.getX()) == 11 || p.getZ() == WATER_Z - 3 || p.getZ() == WATER_Z + 7;
                level.setBlock(p, (wall ? Blocks.GLASS : Blocks.WATER).defaultBlockState(), 2);
            }
        }
        level.setDayTime(SpeciesBehaviorProfiles.isNocturnal(scene.slug()) ? 18000 : 6000);
        var definition = SpeciesDefinitions.get(scene.slug());
        if (definition.nationalPokedexNumber() != scene.dex()) throw new IllegalStateException("Dex mismatch " + scene);
        var mob = ModEntities.SPECIES.get(scene.slug()).get().create(level, EntitySpawnReason.TRIGGERED);
        if (mob == null) throw new IllegalStateException("Cannot spawn " + scene.slug());
        if (scene.medium() == Medium.AIR && !mob.isFlyingSpecies()) {
            var data = new net.minecraft.nbt.CompoundTag();
            FixtureData.save(mob, data);
            data.putString("NaturalBehaviorPhase", "AIR");
            FixtureData.load(mob, data);
        }
        mob.goalSelector.removeAllGoals(goal -> true);
        mob.targetSelector.removeAllGoals(goal -> true);
        mob.setPersistenceRequired();
        double size = Math.max(definition.width(), definition.height());
        double y = FLOOR + switch (scene.medium()) {
            case GROUND -> 0;
            case AIR -> Math.max(1.1, definition.height() * .35);
            case WATER -> .28;
        };
        double z = scene.medium() == Medium.WATER ? WATER_Z : 0;
        var center = new Vec3(0, y, z);
        mob.snapTo(0, y, z, 148, 0);
        mob.setNoGravity(scene.medium() != Medium.GROUND);
        level.addFreshEntity(mob);
        double radius = scene.state().speed > 0 ? Math.min(1.6, Math.max(.70, size * .42)) : 0;
        double distance = Math.max(1.45, size * 1.58 + radius * 1.4);
        if (scene.medium() == Medium.WATER) distance = Math.max(distance, 3.75);
        double eye = y + Math.max(.26, definition.height() * .56) + Math.min(.6, size * .16);
        double cameraZ = z - distance;
        double cameraY = eye - player.getEyeHeight();
        var support = BlockPos.containing(0, Math.floor(cameraY) - 1, cameraZ);
        if (level.getBlockState(support).isAir() && cameraY >= FLOOR) {
            level.setBlock(support, Blocks.BARRIER.defaultBlockState(), 2);
        }
        // Keep the camera's eye at the intended height even for very small rigs.
        player.setNoGravity(true);
        player.teleportTo(level, 0, cameraY, cameraZ, Set.of(), 0, 0, false);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0, y + definition.height() * .49, z));
        return new Subject(number, mob, center, radius);
    }

    private static void drive(Subject current, Scene scene, int step) {
        var mob = current.mob();
        var state = step > LEAD && step <= LEAD + scene.duration() ? scene.state() : State.IDLE;
        if (step == LEAD + 1) {
            if (state == State.SIT) mob.setOrderedToSit(true);
            if (state == State.SLEEP) mob.setSleeping(true);
            if (state == State.FAST && scene.medium() == Medium.GROUND) {
                var data = new net.minecraft.nbt.CompoundTag();
                FixtureData.save(mob, data);
                data.putBoolean("NaturalGaitWalking", true);
                data.putInt("NaturalGaitTicks", scene.duration() + 20);
                FixtureData.load(mob, data);
            }
        }
        if (step == LEAD + scene.duration() + 1) {
            if (scene.state() == State.SIT) mob.setOrderedToSit(false);
            if (scene.state() == State.SLEEP) mob.setSleeping(false);
        }
        mob.getNavigation().stop();
        mob.setSpontaneousRunForValidation(state == State.FAST);
        Vec3 center = current.center();
        Vec3 pos = mob.position();
        double vertical = scene.medium() == Medium.GROUND ? mob.getDeltaMovement().y : (center.y - pos.y) * .4;
        double x = (center.x - pos.x) * .14, z = (center.z - pos.z) * .14;
        if (state.speed > 0) {
            double turn = (step - LEAD) * state.speed / current.radius();
            x += Math.cos(turn) * state.speed;
            z += Math.sin(turn) * state.speed;
            float yaw = (float)Math.toDegrees(Math.atan2(-x, z));
            mob.setYRot(yaw);
            mob.yBodyRot = yaw;
            mob.yHeadRot = yaw;
        }
        mob.setDeltaMovement(x, vertical, z);
        mob.needsSync = true;
    }

    static void captureFrame() {
        if (done || index < 0 || elapsed < 1 || !rendered) return;
        var current = subject;
        var client = Minecraft.getInstance();
        if (client.level == null || current == null || current.index() != index) return;
        var e = client.level.getEntity(current.mob().getUUID());
        if (!(e instanceof MinemonCreature mob)) return;
        int sample = elapsed * 3 + Math.clamp((int) (client.getDeltaTracker().getGameTimeDeltaPartialTick(false) * 3), 0, 2);
        if (ShowcaseFrameRecorder.ACTIVE) {
            if (sample <= lastSample) {
                rendered = false;
                return;
            }
            ShowcaseFrameRecorder.capture(client);
            lastSample = sample;
        }
        boolean mediumOk = switch (SCENES.get(index).medium()) {
            case GROUND -> !mob.isInWater() && !mob.isFlyingSpecies();
            case AIR -> mob.isFlyingSpecies();
            case WATER -> mob.isInWater();
        };
        timeline.append(index).append('\t').append(System.currentTimeMillis()).append('\t').append(elapsed)
                .append('\t').append(expected ? 1 : 0).append('\t').append(mediumOk ? 1 : 0)
                .append('\t').append(sample).append('\t').append(observedClip).append('\n');
        rendered = false;
    }

    private static void writeFrames() {
        try { Files.writeString(FRAMES, timeline, StandardOpenOption.APPEND); }
        catch (IOException ex) { throw new UncheckedIOException(ex); }
        timeline.setLength(0);
    }

    private static void onServer(Minecraft client, Consumer<ServerPlayer> operation) {
        var server = client.getSingleplayerServer();
        var player = client.player.getUUID();
        server.execute(() -> {
            try { operation.accept(server.getPlayerList().getPlayer(player)); }
            catch (RuntimeException ex) { serverFailure = ex; }
        });
    }
}
