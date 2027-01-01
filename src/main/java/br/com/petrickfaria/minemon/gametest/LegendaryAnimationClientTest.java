package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.client.MinemonRenderer;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

final class LegendaryAnimationClientTest {
    private static final boolean BASELINE = Boolean.getBoolean("minemon.clientSmokeLegendaryBaseline");
    private static final int DURATION = 54;
    private static final double FLOOR = 101;
    private static final Path FRAMES = Path.of("screenshots", "legendary");
    private record Scene(String species, String state, boolean ground, double speed) {
        boolean sleeping() { return state.equals("night_sleep"); }
        boolean resting() { return state.equals("awake_rest"); }
        boolean attacking() { return state.equals("physical_attack"); }
    }
    private static final List<Scene> SCENES = List.of(
            new Scene("ceruledge", "ground_idle", true, 0),
            new Scene("ceruledge", "ground_walk", true, .09),
            new Scene("ceruledge", "physical_attack", true, 0),
            new Scene("zapdos", "air_idle", false, 0),
            new Scene("zapdos", "air_fly", false, .14),
            new Scene("zapdos", "air_fast", false, .33),
            new Scene("zapdos", "physical_attack", false, 0),
            new Scene("zapdos", "awake_rest", true, 0),
            new Scene("zapdos", "night_sleep", true, 0),
            new Scene("zapdos", "air_idle", false, 0),
            new Scene("mewtwo", "ground_idle", true, 0),
            new Scene("mewtwo", "ground_walk", true, .09),
            new Scene("mewtwo", "ground_run", true, .20),
            new Scene("mewtwo", "air_idle", false, 0),
            new Scene("mewtwo", "air_fly", false, .14),
            new Scene("mewtwo", "air_fast", false, .33),
            new Scene("mewtwo", "physical_attack", false, 0),
            new Scene("mewtwo", "night_sleep", false, 0),
            new Scene("mewtwo", "air_idle", false, 0));
    private static final Set<String> simultaneous = new HashSet<>();
    private static final Set<String> selectedClips = new HashSet<>();
    private static final List<String> results = new ArrayList<>();
    private static boolean opening, done;
    private static int scene = -1, ticks, rendered;
    private static int relevantFrames;
    private static float min, max;
    private static double minX, maxX;
    private static MinemonCreature serverMob;
    private static Zombie target;
    private static volatile UUID subject;
    private static volatile int configured = -1;
    private static volatile int shots;
    private static volatile RuntimeException serverFailure;
    private static String lastClip;
    private static String pendingCapture;
    private static Vec3 cameraSubject;

    static void tick() {
        if (done) return;
        if (serverFailure != null) throw serverFailure;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            if (!opening && mc.screen instanceof TitleScreen && mc.getOverlay() == null) open(mc);
            return;
        }
        if (scene == -1) setup(mc);
        if (mc.screen != null) return;
        if (configured != scene) {
            if (++ticks > 180) throw new IllegalStateException("Timed out setting up animation scene " + scene);
            return;
        }
        if (scene == SCENES.size()) {
            capture("20-grupo", ticks);
            if (++ticks > 24) {
                check(simultaneous.containsAll(List.of("zapdos", "mewtwo", "ceruledge")), "Missing species in group shot");
                check(shots == 3, "Expected one real projectile from each species. Fired " + shots);
                finish(mc);
            }
            return;
        }

        Scene current = SCENES.get(scene);
        if (cameraSubject == null && ticks == 0) {
            // Wait for the new entity to be tracked before starting its timeline.
            for (var entity : mc.level.entitiesForRendering()) {
                if (entity.getUUID().equals(subject)) {
                    cameraSubject = entity.position();
                    break;
                }
            }
            if (cameraSubject == null) return;
        }
        double y = cameraSubject == null ? height(current) + 1.1 :
                cameraSubject.y + (current.species().equals("zapdos") ? 1.45 : 1.1);
        double x = cameraSubject == null ? 0 : cameraSubject.x * .8;
        mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new Vec3(x, y, 0));
        int frame = ++ticks;
        onServer(mc, (owner) -> drive(owner, current, frame));
        if (frame % 3 == 0 || current.attacking() && frame >= 13 && frame <= 26)
            capture(String.format(Locale.ROOT, "%02d-%s-%s", scene+1,current.species(),current.state()), frame);
        if (frame < DURATION) return;
        boolean animated = max-min > (current.sleeping() || current.resting() ? .008F : .018F);
        results.add(String.format(Locale.ROOT, "%02d %s %s renders=%d selected=%d jointSpanDeg=%.2f last=%s observed=%s",
                scene+1, current.species(), current.state(), rendered, relevantFrames,
                Float.isFinite(max-min) ? Math.toDegrees(max-min) : 0.0, lastClip, selectedClips));
        System.out.println("[LEGENDARY] "+results.getLast());
        boolean reference = current.species().equals("ceruledge");
        if (!BASELINE && !reference) {
            check(relevantFrames >= 2, "Missing state " + results.getLast());
            check(animated, "Representative joint held a static pose " + results.getLast());
        }
        if (current.speed() > 0) check(maxX-minX > .12, "No world displacement for " + current);
        check(rendered >= 3, "No rendered frames for " + current);
        begin(mc, scene + 1);
    }

    private static void open(Minecraft mc) {
        opening = true;
        try { Files.createDirectories(FRAMES); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
        MinemonRenderer.validationInput = entity -> {
            int index = scene;
            if (!entity.getUUID().equals(subject) || index < 0 || index >= SCENES.size()) return;
            var state = SCENES.get(index);
            // A controlled contact scene shows the land clips without adding ground AI to Mewtwo.
            if (state.species().equals("mewtwo")) entity.setOnGround(state.ground());
            // Use the same speed input as the server scene on every sample,
            // independently of velocity-packet interpolation on the local client.
            if (state.speed() > 0) {
                var motion = entity.getDeltaMovement();
                entity.setDeltaMovement(state.speed(),motion.y,0);
            }
        };
        MinemonRenderer.validationObserver = (entity, model) -> {
            if (scene == SCENES.size()) {
                simultaneous.add(entity.getSpeciesSlug());
                return;
            }
            if (scene < 0 || configured != scene || !entity.getUUID().equals(subject)) return;
            cameraSubject = entity.position();
            rendered++;
            minX = Math.min(minX, entity.getX());
            maxX = Math.max(maxX, entity.getX());
            Scene current = SCENES.get(scene);
            String chosen = entity.getSelectedAnimationForValidation();
            if (chosen != null) selectedClips.add(chosen);
            String expected = entity.appearance().clips().get(current.state());
            if (expected == null || !expected.equals(chosen)) return;
            relevantFrames++;
            lastClip = chosen;
            String joint = current.species().equals("zapdos") ?
                    (current.ground() ? "neck" : "wing_open_left") :
                    current.state().equals("ground_walk") || current.state().equals("ground_run") ? "leg_left" :
                    current.attacking() ? "arm_left" : "tail3";
            var bone = model.bone(joint);
            if (bone != null) {
                float angle = current.species().equals("zapdos") && !current.ground() || current.attacking() ?
                        bone.getRotZ() : joint.startsWith("tail") ? bone.getRotY() : bone.getRotX();
                min = Math.min(min, angle);
                max = Math.max(max, angle);
            }
        };
        ValidationWorld.open(mc, false);
    }

    private static void setup(Minecraft mc) {
        mc.options.hideGui = true;
        onServer(mc, owner -> {
            var level = owner.level();
            for (var pos : BlockPos.betweenClosed(-17,100,-15,17,100,15)) {
                level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
            }
            owner.teleportTo(level, -4.8, 102, -7.2, Set.of(), -34, 4, false);
        });
        begin(mc, 0);
    }

    private static void begin(Minecraft mc, int next) {
        scene = next;
        ticks = rendered = relevantFrames = 0;
        cameraSubject = null;
        lastClip = "";
        selectedClips.clear();
        min = Float.POSITIVE_INFINITY;
        max = Float.NEGATIVE_INFINITY;
        minX = Double.POSITIVE_INFINITY;
        maxX = Double.NEGATIVE_INFINITY;
        onServer(mc, owner -> {
            if (target != null) {
                target.discard();
                target = null;
            }
            if (next == SCENES.size()) {
                serverMob.discard();
                owner.teleportTo(owner.level(), -1, 104, -10, Set.of(), -5, 15, false);
                spawn(owner, "zapdos", -3.8, 103.8);
                spawn(owner, "mewtwo", .1, 102.6);
                spawn(owner, "ceruledge", 3.8, FLOOR);
            } else {
                Scene state = SCENES.get(next);
                if (serverMob == null || !serverMob.getSpeciesSlug().equals(state.species())) {
                    if (serverMob != null) serverMob.discard();
                    serverMob = spawn(owner, state.species(), 0, height(state));
                }
                owner.level().setDayTime(6000);
                if (state.resting() && !serverMob.isTame()) serverMob.tame(owner);
                serverMob.setOrderedToSit(state.resting());
                // Releasing a tamed flyer from Sit reasserts Follow, which wakes sleepers.
                if (state.sleeping() && serverMob.isTame()) serverMob.setFreeMode(true);
                serverMob.snapTo(0, height(state), 0, 155, 0);
                serverMob.setDeltaMovement(Vec3.ZERO);
                serverMob.setSleeping(state.sleeping());
                subject = serverMob.getUUID();
            }
            configured = next;
        });
    }

    private static double height(Scene state) { return state.ground() ? FLOOR : state.sleeping() ? FLOOR+1 : FLOOR+2.10; }

    private static MinemonCreature spawn(ServerPlayer owner, String species, double x, double y) {
        var entity = ModEntities.SPECIES.get(species).get().create(owner.level(), EntitySpawnReason.TRIGGERED);
        entity.goalSelector.removeAllGoals(goal -> true);
        entity.targetSelector.removeAllGoals(goal -> true);
        entity.snapTo(x, y, 0, 155, 0);
        check(owner.level().addFreshEntity(entity), "Could not spawn " + species);
        return entity;
    }

    private static void drive(ServerPlayer owner, Scene state, int tick) {
        if (state.sleeping()) serverMob.setSleeping(true);
        if (state.ground() && state.species().equals("mewtwo"))
            serverMob.setPos(serverMob.getX(), FLOOR, serverMob.getZ());
        double speed = state.speed();
        double sign = Math.cos((tick+2)*.105);
        if (speed > 0) {
            var motion = serverMob.getDeltaMovement();
            serverMob.setDeltaMovement(sign * speed, state.ground() ? motion.y : 0, 0);
            serverMob.needsSync = true;
        }
        if (state.state().equals("air_fly") || state.state().equals("air_fast")) {
            float yaw = 155 + 25*(float)Math.sin(tick*.16);
            serverMob.setYRot(yaw);
            serverMob.yBodyRot = yaw;
            serverMob.yHeadRot = yaw;
        }
        if (state.attacking() && tick == 13) {
            target = EntityType.ZOMBIE.create(owner.level(), EntitySpawnReason.TRIGGERED);
            target.setNoAi(true);
            target.setNoGravity(true);
            target.snapTo(0, height(state), -4.5, 0, 0);
            owner.level().addFreshEntity(target);
            serverMob.getLookControl().setLookAt(target);
            check(serverMob.fireElementalProjectile(target), "Real projectile did not launch for " + state.species());
            shots++;
        }
    }

    private static void onServer(Minecraft mc, java.util.function.Consumer<ServerPlayer> operation) {
        var server = mc.getSingleplayerServer();
        var player = mc.player.getUUID();
        server.execute(() -> {
            try { operation.accept(server.getPlayerList().getPlayer(player)); }
            catch (RuntimeException failure) { serverFailure = failure; }
        });
    }

    private static void capture(String chapter, int frame) {
        pendingCapture = String.format(Locale.ROOT, "%s-%03d.png", chapter, frame);
    }

    static void captureFrame() {
        if (pendingCapture == null) return;
        String file = pendingCapture;
        pendingCapture = null;
        var mc = Minecraft.getInstance();
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try (image) { image.writeToFile(FRAMES.resolve(file)); }
            catch (IOException failure) { throw new UncheckedIOException(failure); }
        });
    }

    private static void finish(Minecraft mc) {
        try {
            results.add("PASS LEGENDARY ANIMATION: Minecraft rendered all scenes; real projectiles=" + shots
                    + "; group=" + simultaneous + "; baseline=" + BASELINE);
            Files.write(Path.of("client-validation-legendary.txt"), results);
        } catch (IOException failure) { throw new UncheckedIOException(failure); }
        System.out.println(results.getLast());
        done = true;
        mc.stop();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
