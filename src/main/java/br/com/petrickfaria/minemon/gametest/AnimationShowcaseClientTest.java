package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.client.MinemonRenderer;
import br.com.petrickfaria.minemon.entity.ModelMetrics;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles;
import br.com.petrickfaria.minemon.entity.SpeciesDefinitions;
import br.com.petrickfaria.minemon.registry.ModEntities;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Records production animation selection and frame times in an integrated client world. */
final class AnimationShowcaseClientTest {
    private static final List<String> BIRD_JOINTS = List.of("body", "neck", "head", "tail", "tail_base", "tail6", "tail12",
            "wing_open_left", "wing_open_left3", "wing_open_right", "wing_open_right3",
            "wing_closed_left", "jaw", "head_fire2", "tail_fire_puff2");

    private static List<String> comparisonJoints(String slug) {
        return switch (slug) {
            case "scyther" -> List.of("thorax", "neck", "head", "abdomen", "left_arm", "right_scythe",
                    "left_wing", "right_wing", "left_lower_wing");
            case "yanma" -> List.of("head", "body", "tail1", "tail2", "tail3", "tail_end",
                    "wing_left1", "wing_left2", "wing_right1", "wing_right2", "atenna_left");
            case "beautifly" -> List.of("head", "body", "wings_left", "wings_right", "wing_top_left",
                    "wing_bottom_left", "wing_bottom_string_left3", "antenna_left", "arm_left");
            case "gliscor" -> List.of("body", "head", "flying_membrane", "top_left_membrane",
                    "middle_left_membrane", "bottom_right_membrane", "left_upper_arm",
                    "tail_segment_1", "tail_segment_3", "tail_segment_end", "tail_left_stinger");
            default -> BIRD_JOINTS;
        };
    }

    private enum Medium { GROUND, AIR, WATER }
    private enum State {
        IDLE(0), TRAVEL(.10), FAST(.34), ATTACK(0), SIT(0), SLEEP(0);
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
    private record Framing(double distance, double centerY) {}

    private static final int FLOOR = 102;
    private static final int WATER_Z = 20;
    private static final int LEAD = 18;
    private static final int TAIL = 22;
    private static final Path FRAMES = Path.of("showcase-frames.tsv");
    private static final List<Scene> SCENES = readScenes();
    private static final JsonObject BOUNDS = readBounds();
    private static final StringBuilder timeline = new StringBuilder();
    private static volatile Subject subject;
    private static volatile RuntimeException serverFailure;
    private static boolean opening, done, rendered, expected;
    private static int index = -1, elapsed, waiting, lastSample;
    private static String observedClip = "";
    private static String joints = "";
    private static Marker camera;
    private static Framing framing;

    private static JsonObject readBounds() {
        try (var body = new InputStreamReader(AnimationShowcaseClientTest.class.getResourceAsStream(
                "/data/minemon_gen1/model_metrics.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(body).getAsJsonObject();
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
    }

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
        try { Files.writeString(FRAMES, "scene\twall_ms\ttick\tmatching_clip\tmedium_ok\tsample\tclip\tgrounded\tjoints\n"); }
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
            if (System.getenv("MINEMON_COMPARE_ARTICULATION") != null) {
                var values = new StringBuilder();
                for (String name : comparisonJoints(entity.getSpeciesSlug())) {
                    var bone = model.bone(name);
                    if (bone != null && !bone.isHidden()) values.append(name).append(':')
                            .append(bone.getRotX()).append(',').append(bone.getRotY()).append(',').append(bone.getRotZ())
                            .append(',').append(bone.getTranslateY()).append(';');
                }
                joints = values.toString();
            }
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
        framing = framing(scene.slug());
        onServer(client, player -> { subject = stage(player, number, scene); });
    }

    private static Framing framing(String slug) {
        var definition = SpeciesDefinitions.get(slug);
        var row = BOUNDS.getAsJsonObject(slug).getAsJsonArray("core_bounds");
        double radiusX = Math.max(Math.abs(row.get(0).getAsDouble()), Math.abs(row.get(3).getAsDouble()));
        double radiusZ = Math.max(Math.abs(row.get(2).getAsDouble()), Math.abs(row.get(5).getAsDouble()));
        double halfHeight = (row.get(4).getAsDouble() - row.get(1).getAsDouble()) * .5;
        double radius = Math.hypot(radiusX, radiusZ) * definition.scale();
        double distance = Math.max(1.25, Math.max(radius * 1.95, halfHeight * definition.scale() * 3.2));
        // Bind bounds can include unused bones or miss the reach of animated wings and tails.
        distance = switch (slug) {
            case "ninetales" -> 6.3;
            case "golbat" -> 4.75;
            case "scyther" -> 4.25;
            case "beautifly", "yanma" -> 3.0;
            case "gliscor" -> 6.0;
            case "seviper" -> 5.8;
            case "whiscash" -> 5.4;
            case "articuno" -> 7.8;
            case "moltres" -> 7.4;
            default -> distance;
        };
        double center = Math.max(ModelMetrics.bodyCenterY(slug) * definition.scale(), definition.height() * .35);
        center += ModelMetrics.floatOffset(slug, definition.scale());
        if (slug.equals("golbat")) center = .65;
        return new Framing(distance, center);
    }

    static void prepareCamera() {
        var current = subject;
        if (done || current == null || current.index() != index) return;
        var client = Minecraft.getInstance();
        if (client.level == null || !(client.level.getEntity(current.mob().getUUID()) instanceof MinemonCreature mob)) return;
        if (camera == null || camera.level() != client.level) camera = new Marker(EntityType.MARKER, client.level);
        var center = mob.getPosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(false)).add(0, framing.centerY(), 0);
        boolean submerged = SCENES.get(index).medium() == Medium.WATER;
        double distance = framing.distance();
        double lift = submerged ? Math.min(.55, distance * .15) : distance * .20;
        double azimuth = Math.toRadians(24);
        if (System.getenv("MINEMON_COMPARE_ARTICULATION") != null) {
            // Sweep between two oblique views so the beak and the full span are visible.
            azimuth += Math.sin(elapsed * .026) * .38;
        }
        var eye = center.add(distance * Math.sin(azimuth), lift, -distance * Math.cos(azimuth));
        var direction = center.subtract(eye);
        float yaw = (float)Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float)-Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
        camera.snapTo(eye.x, eye.y, eye.z, yaw, pitch);
        camera.setOldPosAndRot();
        if (client.getCameraEntity() != camera) client.setCameraEntity(camera);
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
            for (var p : BlockPos.betweenClosed(-12, FLOOR, WATER_Z - 11, 12, FLOOR + 4, WATER_Z + 9)) {
                boolean wall = Math.abs(p.getX()) == 12 || p.getZ() == WATER_Z - 11 || p.getZ() == WATER_Z + 9;
                level.setBlock(p, (wall ? Blocks.CYAN_CONCRETE : Blocks.WATER).defaultBlockState(), 2);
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
        float yaw = Set.of("ninetales", "golbat", "seviper", "whiscash").contains(scene.slug()) ? -32 : 148;
        mob.snapTo(0, y, z, yaw, 0);
        if (scene.slug().equals("golbat")) {
            level.setBlock(BlockPos.containing(-2, FLOOR + 2, 1), Blocks.LIGHT.defaultBlockState(), 2);
        }
        mob.setNoGravity(scene.medium() != Medium.GROUND);
        level.addFreshEntity(mob);
        double radius = scene.state().speed > 0 ? Math.min(1.6, Math.max(.70, size * .42)) : 0;
        player.setNoGravity(true);
        player.teleportTo(level, 0, y + 1.5, z - 3.5, Set.of(), 0, 0, false);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, center.add(0, definition.height() * .5, 0));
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
        if (state == State.ATTACK && (step - LEAD - 3) % 28 == 0) {
            ownerAttackEvent(mob);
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
        var scene = SCENES.get(index);
        boolean mediumOk = switch (scene.medium()) {
            case GROUND -> !mob.isInWater() && !mob.isFlyingSpecies();
            case AIR -> mob.isFlyingSpecies();
            case WATER -> mob.isInWater();
        };
        if (scene.state() == State.SIT && phase() == 1) mediumOk = mob.isOrderedToSit();
        if (scene.state() == State.SLEEP && phase() == 1) mediumOk = mob.isSleeping();
        timeline.append(index).append('\t').append(System.currentTimeMillis()).append('\t').append(elapsed)
                .append('\t').append(expected ? 1 : 0).append('\t').append(mediumOk ? 1 : 0)
                .append('\t').append(sample).append('\t').append(observedClip).append('\t')
                .append(mob.onGround() ? 1 : 0).append('\t').append(joints).append('\n');
        rendered = false;
    }

    private static void ownerAttackEvent(MinemonCreature mob) {
        ((net.minecraft.server.level.ServerLevel) mob.level()).broadcastEntityEvent(mob, (byte) 61);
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
