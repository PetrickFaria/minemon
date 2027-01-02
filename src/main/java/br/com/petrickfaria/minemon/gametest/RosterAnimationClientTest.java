package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.client.MinemonModel;
import br.com.petrickfaria.minemon.client.MinemonRenderer;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.entity.ModelMetrics;
import br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles;
import br.com.petrickfaria.minemon.entity.SpeciesDefinitions;
import br.com.petrickfaria.minemon.registry.ModEntities;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

final class RosterAnimationClientTest {
    private enum Medium { GROUND, AIR, WATER }
    private enum Phase {
        IDLE(40, 0), TRAVEL(26, .095), FAST(26, .32), ATTACK(26, 0), SIT(40, 0), SLEEP(36, 0), WAKE(22, 0);
        final int duration;
        final double speed;
        Phase(int duration, double speed) { this.duration = duration; this.speed = speed; }
        int reviewDuration() {
            return switch (this) {
                case IDLE, SIT, SLEEP -> 86;
                case TRAVEL, FAST -> 64;
                case ATTACK -> 48;
                case WAKE -> 35;
            };
        }
    }
    private record Subject(SpeciesDefinitions.Definition base, SpeciesDefinitions.Definition definition,
                           String form, Medium medium) {
        String slug() { return base.slug(); }
    }
    private record Tracked(MinemonCreature entity, Subject subject, Vec3 anchor) {}
    private static final Path REPORT = Path.of("client-validation-animation-roster.tsv");
    private static final Path FRAMES = Path.of("screenshots", "animation-roster");
    private static final int GROUP_SIZE = Integer.getInteger("minemon.animationAuditGroupSize", 6);
    private static final int FLOOR = 102;
    private static final int WATER_Z = 26;
    private static final boolean QUALITY_REVIEW = Boolean.getBoolean("minemon.animationQualityReview");
    private static final List<Phase> PHASES = QUALITY_REVIEW ? List.of(Phase.values())
            : List.of(Phase.IDLE, Phase.TRAVEL, Phase.FAST, Phase.ATTACK, Phase.SLEEP, Phase.WAKE);
    private static final boolean SCREENSHOTS = Boolean.getBoolean("minemon.animationAuditScreenshots");
    private static final List<List<Subject>> GROUPS = groups();
    private static final Map<String, List<String>> BONES = new HashMap<>();
    private static final Map<UUID, Samples> SAMPLES = new HashMap<>();
    private static volatile List<Tracked> tracked = List.of();
    private static volatile int serverGroup = -1;
    private static volatile RuntimeException serverFailure;
    private static boolean opening, done;
    private static int group = -1, phaseIndex, tick, waiting;
    private static String pendingCapture;
    private static Marker camera;

    private static List<List<Subject>> groups() {
        String selection = System.getProperty("minemon.clientSmokeSpecies", "");
        Set<String> tokens = Set.copyOf(Arrays.asList(selection.split(",")));
        String media = System.getProperty("minemon.animationAuditMedia", "");
        var result = new ArrayList<List<Subject>>();
        for (Medium medium : Medium.values()) {
            if (!media.isEmpty() && !media.contains(medium.name())) continue;
            var subjects = new ArrayList<Subject>();
            for (var d : SpeciesDefinitions.ALL.values()) {
                if (!selection.isBlank() && !tokens.contains(d.slug())
                        && !tokens.contains(Integer.toString(d.nationalPokedexNumber()))) continue;
                addIfApplicable(subjects, d, d, "", medium);
                d.modelForms().forEach((form, appearance) -> addIfApplicable(subjects, d, appearance, form, medium));
            }
            subjects.sort(Comparator.comparingDouble(s -> QUALITY_REVIEW ? visibleSize(s)
                    : Math.max(s.definition().width(), s.definition().height())));
            // Daytime rest is a real behaviour for nocturnal species. Use
            // separate groups so a travel scene runs in each animal's active hours.
            for (boolean nocturnal : new boolean[]{false, true}) {
                var active = subjects.stream()
                        .filter(subject -> SpeciesBehaviorProfiles.isNocturnal(subject.slug()) == nocturnal).toList();
                for (int start = 0; start < active.size();) {
                    int end = Math.min(active.size(), start + GROUP_SIZE);
                    if (QUALITY_REVIEW) {
                        double size = visibleSize(active.get(start));
                        int comparable = start + 1;
                        while (comparable < end && visibleSize(active.get(comparable)) <= Math.min(4.6, size * 1.7)) {
                            comparable++;
                        }
                        end = comparable;
                    }
                    result.add(List.copyOf(active.subList(start, end)));
                    start = end;
                }
            }
        }
        if (result.isEmpty()) throw new IllegalArgumentException("Animation audit selected no species or forms");
        return List.copyOf(result);
    }

    private static void addIfApplicable(List<Subject> result, SpeciesDefinitions.Definition base,
                                        SpeciesDefinitions.Definition appearance, String form, Medium medium) {
        boolean air = form.isEmpty() ? SpeciesBehaviorProfiles.isAirborne(base.slug()) : appearance.mode().equals("air");
        boolean water = SpeciesBehaviorProfiles.isAquatic(base.slug());
        boolean applicable = switch (medium) {
            case GROUND -> !air && !water;
            case AIR -> air || (form.isEmpty() && SpeciesBehaviorProfiles.canFly(base.slug()));
            case WATER -> SpeciesBehaviorProfiles.waterCapable(base.slug());
        };
        if (applicable) result.add(new Subject(base, appearance, form, medium));
    }

    static void tick() {
        if (done) return;
        if (serverFailure != null) throw serverFailure;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            if (!opening && mc.screen instanceof TitleScreen && mc.getOverlay() == null) open(mc);
            return;
        }
        if (mc.screen != null) return;
        if (group == -1) {
            mc.options.hideGui = true;
            begin(mc, 0);
        }
        if (serverGroup != group || tracked.stream().anyMatch(t -> mc.level.getEntity(t.entity().getUUID()) == null)) {
            if (++waiting > 240) throw new IllegalStateException("Animation audit failed to track group " + group);
            return;
        }
        if (tick == 0 && phaseIndex == 0 && tracked.stream().anyMatch(item -> {
            Samples sample = SAMPLES.get(item.entity().getUUID());
            return sample == null || sample.renders < 4;
        })) {
            if (++waiting == 100) System.out.println("AUDIT framing group=" + group + " camera=" + mc.player.position()
                    + " anchors=" + tracked.stream().map(Tracked::anchor).toList());
            if (waiting > 400) throw new IllegalStateException("Animation audit camera did not render group " + group);
            return;
        }
        var phase = PHASES.get(phaseIndex);
        int frame = ++tick;
        if (frame == 1) System.out.printf(Locale.ROOT, "AUDIT start %s %s %d%n", group + 1, phase, System.currentTimeMillis());
        onServer(mc, owner -> drive(owner, phase, frame));
        if (SCREENSHOTS && (QUALITY_REVIEW ? reviewFrame(phase, frame) : frame == 10 || frame == 19)) {
            pendingCapture = String.format(Locale.ROOT, "%03d-%s-%02d.png", group + 1, phase.name().toLowerCase(Locale.ROOT), frame);
        }
        if (frame < (QUALITY_REVIEW ? phase.reviewDuration() : phase.duration)) return;
        writePhase(phase);
        tick = 0;
        if (++phaseIndex == PHASES.size()) {
            if (group + 1 < GROUPS.size()) begin(mc, group + 1);
            else {
                System.out.println("PASS ANIMATION ROSTER CAPTURE: " + GROUPS.size() + " groups completed");
                done = true;
                mc.stop();
            }
        }
    }

    private static boolean reviewFrame(Phase phase, int frame) {
        if (phase == Phase.ATTACK) return frame == 6 || frame == 10 || frame == 14 || frame == 32;
        if (phase == Phase.WAKE) return frame == 3 || frame == 9 || frame == 17 || frame == 29;
        return frame == 5 || frame == 17 || frame == 27 || frame == 41 || frame == 58;
    }

    private static void begin(Minecraft mc, int next) {
        group = next;
        phaseIndex = tick = waiting = 0;
        SAMPLES.clear();
        var batch = GROUPS.get(next);
        onServer(mc, owner -> {
            var level = owner.level();
            for (var item : tracked) item.entity().discard();
            if (next == 0) {
                owner.getAbilities().flying = true;
                owner.onUpdateAbilities();
                for (var pos : BlockPos.betweenClosed(-30, FLOOR-1, -9, 30, FLOOR-1, 38)) {
                    level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
                }
                if (QUALITY_REVIEW) owner.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false));
                int nearBank = WATER_Z - (QUALITY_REVIEW ? 17 : 6);
                for (var pos : BlockPos.betweenClosed(-30, FLOOR, nearBank, 30, FLOOR+2, WATER_Z+8)) {
                    boolean wall = Math.abs(pos.getX()) == 30 || pos.getZ() == nearBank || pos.getZ() == WATER_Z+8;
                    level.setBlock(pos, (wall ? Blocks.GLASS : Blocks.WATER).defaultBlockState(), 2);
                }
            }
            level.setDayTime(SpeciesBehaviorProfiles.isNocturnal(batch.getFirst().slug()) ? 18000 : 6000);
            var medium = batch.getFirst().medium();
            double size = batch.stream().mapToDouble(s -> QUALITY_REVIEW ? visibleSize(s)
                    : Math.max(s.definition().width(), s.definition().height())).max().orElse(1);
            double gap = Math.max(.61, size * (QUALITY_REVIEW ? 1.52 : 1.25));
            double width = (batch.size()-1) * gap;
            double x = -width/2;
            double y = FLOOR + (medium == Medium.AIR ? Math.max(1.4, size * .40) : medium == Medium.WATER ? .45 : 0);
            double z = medium == Medium.WATER ? WATER_Z : 0;
            var mobs = new ArrayList<Tracked>();
            for (var subject : batch) {
                var mob = ModEntities.SPECIES.get(subject.slug()).get().create(level, EntitySpawnReason.TRIGGERED);
                if (mob == null) throw new IllegalStateException("Cannot spawn " + subject.slug());
                mob.setTextureForm(subject.form());
                if (medium == Medium.AIR && !mob.isFlyingSpecies()) {
                    var saved = new net.minecraft.nbt.CompoundTag();
                    FixtureData.save(mob, saved);
                    saved.putString("NaturalBehaviorPhase", "AIR");
                    FixtureData.load(mob, saved);
                }
                mob.goalSelector.removeAllGoals(goal -> true);
                mob.targetSelector.removeAllGoals(goal -> true);
                var point = new Vec3(x, y, z);
                mob.snapTo(x, y, z, QUALITY_REVIEW ? -48 : 155, 0);
                mob.setNoGravity(medium != Medium.GROUND);
                level.addFreshEntity(mob);
                mobs.add(new Tracked(mob, subject, point));
                x += gap;
            }
            double distance = Math.max(3.5, width * .92 + size * 1.6);
            double cameraY = y + Math.max(.30, size*.30);
            // Keep the server player near the subjects for entity tracking.
            // The client marker can be much further away when a large rig
            // needs room for its wings, tails or fins.
            double cameraZ = z - (QUALITY_REVIEW ? 5.0 : distance);
            // A new camera position can fall outside the arena floor, especially
            // for large rigs. Support it before the client receives the teleport.
            var platform = BlockPos.containing(0, Math.floor(cameraY)-1, cameraZ);
            for (var pos : BlockPos.betweenClosed(platform.offset(-1,0,-1), platform.offset(1,0,1))) {
                if (level.getBlockState(pos).isAir()) level.setBlockAndUpdate(pos, Blocks.BARRIER.defaultBlockState());
            }
            owner.teleportTo(level, 0, cameraY, cameraZ, Set.of(), 0, 10, false);
            owner.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0, y+size*.47, z));
            tracked = List.copyOf(mobs);
            serverGroup = next;
        });
    }

    private static void drive(ServerPlayer owner, Phase phase, int frame) {
        for (var item : tracked) {
            var mob = item.entity();
            mob.getNavigation().stop();
            if (frame == 1 && phase == Phase.SIT) mob.setOrderedToSit(true);
            if (frame == 1 && phase == Phase.SLEEP && mob.isOrderedToSit()) mob.setOrderedToSit(false);
            if (frame == 1 && phase == Phase.WAKE) mob.setSleeping(false);
            if (phase == Phase.SLEEP) mob.setSleeping(true);
            double travel = phase.speed * Math.cos(frame*.21);
            var position = mob.position();
            double vertical = item.subject().medium() == Medium.GROUND ? mob.getDeltaMovement().y
                    : (item.anchor().y - position.y) * .45;
            mob.setDeltaMovement((item.anchor().x-position.x)*.4, vertical,
                    travel + (item.anchor().z-position.z)*.12);
            mob.needsSync = true;
            if (phase == Phase.TRAVEL || phase == Phase.FAST) {
                float yaw = (QUALITY_REVIEW ? -60 : 155) + (float)(Math.sin(frame * .16) * 22);
                mob.setYRot(yaw);
                mob.yBodyRot = yaw;
                mob.yHeadRot = yaw;
            }
            if (frame == 1 && phase == Phase.FAST && item.subject().medium() == Medium.GROUND) {
                var cycle = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(net.minecraft.util.ProblemReporter.DISCARDING);
                mob.naturalCycle().save(cycle);
                cycle.putBoolean("NaturalGaitWalking", true);
                cycle.putInt("NaturalGaitTicks", 140);
                mob.naturalCycle().restore(net.minecraft.world.level.storage.TagValueInput.create(
                        net.minecraft.util.ProblemReporter.DISCARDING, mob.registryAccess(), cycle.buildResult()));
            }
            mob.setSpontaneousRunForValidation(phase == Phase.FAST);
            if (phase == Phase.ATTACK && (frame == 4 || QUALITY_REVIEW && frame == 30)) {
                owner.level().broadcastEntityEvent(mob, (byte)61);
            }
        }
    }

    private static double visibleSize(Subject subject) {
        var definition = subject.definition();
        if (!subject.form().isEmpty()) return Math.max(definition.width(), definition.height());
        return Math.max(ModelMetrics.bodyWidth(subject.slug()), ModelMetrics.bodyHeight(subject.slug())) * definition.scale();
    }

    static void prepareCamera() {
        if (!QUALITY_REVIEW || done || group < 0 || serverGroup != group) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || tracked.isEmpty()) return;
        double halfWidth = 0, low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY, depth = 0;
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (var item : tracked) {
            if (!(mc.level.getEntity(item.entity().getUUID()) instanceof MinemonCreature mob)) return;
            var definition = item.subject().definition();
            var pos = mob.getPosition(partialTick);
            double size = visibleSize(item.subject());
            double center = pos.y + (item.subject().form().isEmpty()
                    ? ModelMetrics.bodyCenterY(item.subject().slug()) * definition.scale()
                        + ModelMetrics.floatOffset(item.subject().slug(), definition.scale())
                    : definition.height() * .50);
            low = Math.min(low, center - size * .51);
            high = Math.max(high, center + size * .51);
            halfWidth = Math.max(halfWidth, Math.abs(pos.x) + size * .75);
            depth = Math.max(depth, item.anchor().z - pos.z);
        }
        var medium = tracked.getFirst().subject().medium();
        double targetY = (low + high) * .5;
        double distance = Math.max(1.32, Math.max(halfWidth * 1.20, (high - low) * 1.46) + depth);
        double lift = medium == Medium.WATER ? 0 : Math.min(1.1, distance * .16);
        double centerZ = tracked.getFirst().anchor().z;
        if (medium == Medium.WATER) {
            distance = Math.min(16, distance);
            targetY = Math.clamp(targetY, FLOOR + .38, FLOOR + 2.80);
        }
        if (camera == null || camera.level() != mc.level) camera = new Marker(EntityType.MARKER, mc.level);
        camera.snapTo(0, targetY + lift, centerZ - distance, 0, (float)Math.toDegrees(Math.atan2(lift, distance)));
        camera.setOldPosAndRot();
        if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
    }

    private static void open(Minecraft mc) {
        opening = true;
        try {
            Files.writeString(REPORT, "group\tspecies\tform\tmedium\tphase\trenders\tclips\tsettled_joints\trotation_deg\ttranslation\tscale\tinvalid_values\tgrounded_samples\tairborne_samples\tsubmerged_samples"
                    + (QUALITY_REVIEW ? "\tsettled_clips\tattack_samples\tsleep_samples\tsit_samples\tjoint_rotations_deg" : "") + "\n");
            if (SCREENSHOTS) Files.createDirectories(FRAMES);
        } catch (IOException failure) { throw new UncheckedIOException(failure); }
        MinemonRenderer.validationInput = entity -> {
            if (done || group < 0 || serverGroup != group || tracked.stream().noneMatch(item -> item.entity().getUUID().equals(entity.getUUID()))) return;
            var phase = PHASES.get(phaseIndex);
            if (phase.speed > 0) {
                var delta = entity.getDeltaMovement();
                entity.setDeltaMovement(delta.x, delta.y, phase.speed);
            }
        };
        MinemonRenderer.validationObserver = RosterAnimationClientTest::observe;
        ValidationWorld.open(mc, false);
    }

    private static void observe(MinemonCreature entity, MinemonModel model) {
        if (done || group < 0 || serverGroup != group || tracked.stream().noneMatch(item -> item.entity().getUUID().equals(entity.getUUID()))) return;
        var sample = SAMPLES.computeIfAbsent(entity.getUUID(), ignored -> new Samples());
        sample.renders++;
        if (entity.onGround()) sample.grounded++;
        if (entity.isFlyingSpecies()) sample.airborne++;
        if (entity.isInWater()) sample.submerged++;
        String clip = entity.getSelectedAnimationForValidation();
        if (clip != null) sample.clips.merge(clip, 1, Integer::sum);
        Phase phase = PHASES.get(phaseIndex);
        if (tick < (phase == Phase.ATTACK ? 4 : 8)) return;
        if (QUALITY_REVIEW) {
            if (phase == Phase.ATTACK && !entity.isAttackAnimationActive()) return;
            if (clip != null) sample.settledClips.merge(clip, 1, Integer::sum);
            if (entity.isAttackAnimationActive()) sample.attack++;
            if (entity.isSleeping()) sample.sleep++;
            if (entity.isOrderedToSit()) sample.sit++;
        }
        var bones = BONES.computeIfAbsent(entity.appearance().model(), RosterAnimationClientTest::boneNames);
        for (var name : bones) {
            var bone = model.bone(name);
            if (bone == null || bone.isHidden()) continue;
            var range = sample.joints.computeIfAbsent(name, ignored -> new Range());
            float[] values = {bone.getRotX(), bone.getRotY(), bone.getRotZ(), bone.getTranslateX(),
                    bone.getTranslateY(), bone.getTranslateZ(), bone.getScaleX(), bone.getScaleY(), bone.getScaleZ()};
            for (int i = 0; i < values.length; i++) {
                if (!Float.isFinite(values[i])) {
                    sample.invalid++;
                    continue;
                }
                range.min[i] = Math.min(range.min[i], values[i]);
                range.max[i] = Math.max(range.max[i], values[i]);
            }
        }
    }

    private static List<String> boneNames(String model) {
        var path = model.replace("assets/minemon/geo/", "/assets/minemon_gen1/geckolib/models/");
        try (var file = new InputStreamReader(RosterAnimationClientTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            var names = new ArrayList<String>();
            for (var mesh : JsonParser.parseReader(file).getAsJsonObject().getAsJsonArray("minecraft:geometry"))
                for (var bone : mesh.getAsJsonObject().getAsJsonArray("bones"))
                    names.add(bone.getAsJsonObject().get("name").getAsString());
            return List.copyOf(names);
        } catch (IOException failure) { throw new UncheckedIOException(failure); }
    }

    private static void writePhase(Phase phase) {
        var rows = new StringBuilder();
        for (var item : tracked) {
            var sample = SAMPLES.getOrDefault(item.entity().getUUID(), new Samples());
            var subject = item.subject();
            double rotation = 0, translation = 0, scale = 0;
            var joints = new java.util.TreeSet<String>();
            var articulation = new StringBuilder();
            for (var entry : sample.joints.entrySet()) {
                var range = entry.getValue();
                double r = Math.toDegrees(range.largest(0));
                double p = range.largest(3);
                double s = range.largest(6);
                if (r >= 1.0 || p >= .1 || s >= .025) joints.add(entry.getKey());
                if (QUALITY_REVIEW && r >= .25) {
                    if (!articulation.isEmpty()) articulation.append(',');
                    articulation.append(entry.getKey()).append('=').append(Math.round(r*10.0)/10.0);
                }
                rotation = Math.max(rotation, r);
                translation = Math.max(translation, p);
                scale = Math.max(scale, s);
            }
            rows.append(String.format(Locale.ROOT, "%d\t%s\t%s\t%s\t%s\t%d\t%s\t%s\t%.3f\t%.3f\t%.3f\t%d\t%d\t%d\t%d",
                    group+1, subject.slug(), subject.form(), subject.medium(), phase, sample.renders,
                    sample.clips, String.join(",", joints), rotation, translation, scale, sample.invalid,
                    sample.grounded, sample.airborne, sample.submerged));
            if (QUALITY_REVIEW) rows.append('\t').append(sample.settledClips).append('\t').append(sample.attack)
                    .append('\t').append(sample.sleep).append('\t').append(sample.sit).append('\t').append(articulation);
            rows.append('\n');
        }
        try { Files.writeString(REPORT, rows, StandardOpenOption.APPEND); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
        System.out.printf(Locale.ROOT, "AUDIT end %s %s %d%n", group+1, phase, System.currentTimeMillis());
        SAMPLES.clear();
    }

    static void captureFrame() {
        if (pendingCapture == null) return;
        var path = FRAMES.resolve(pendingCapture);
        pendingCapture = null;
        Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget(), image -> {
            try { image.writeToFile(path); }
            catch (IOException failure) { throw new UncheckedIOException(failure); }
        });
    }

    private static void onServer(Minecraft mc, java.util.function.Consumer<ServerPlayer> operation) {
        var server = mc.getSingleplayerServer();
        var player = mc.player.getUUID();
        server.execute(() -> {
            try { operation.accept(server.getPlayerList().getPlayer(player)); }
            catch (RuntimeException failure) { serverFailure = failure; }
        });
    }

    private static final class Samples {
        int renders, invalid, grounded, airborne, submerged, attack, sleep, sit;
        final Map<String, Integer> clips = new TreeMap<>();
        final Map<String, Integer> settledClips = new TreeMap<>();
        final Map<String, Range> joints = new HashMap<>();
    }

    private static final class Range {
        final float[] min = new float[9];
        final float[] max = new float[9];
        Range() {
            Arrays.fill(min, Float.POSITIVE_INFINITY);
            Arrays.fill(max, Float.NEGATIVE_INFINITY);
        }
        double largest(int offset) {
            return Math.max(0, Math.max(max[offset]-min[offset],
                    Math.max(max[offset+1]-min[offset+1], max[offset+2]-min[offset+2])));
        }
    }
}
