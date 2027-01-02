package br.com.petrickfaria.minemon.entity;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.pathfinder.Path;

/** Small, path-navigation based goals for non-combat natural movement. */
public final class NaturalMovementGoals {
    private NaturalMovementGoals() {}

    static boolean nightWaterSetbackRequired(MinemonCreature mob) {
        if (!SpeciesBehaviorProfiles.canFly(mob.getSpeciesSlug()) || !mob.isNightResting()
                || !SpeciesBehaviorProfiles.landsForNightRest(mob.getSpeciesSlug())) return false;
        double surface=mob.naturalSurface();
        BlockPos under=BlockPos.containing(mob.getX(),Mth.floor(surface-1.0E-6D),mob.getZ());
        boolean overWater=mob.isInWater()||mob.level().hasChunkAt(under)
                &&mob.level().getFluidState(under).is(FluidTags.WATER);
        return overWater || mob.isFlyingSpecies() && !hasThreeBlockWaterClearance(mob,mob.getBoundingBox());
    }

    private static boolean hasThreeBlockWaterClearance(MinemonCreature mob, net.minecraft.world.phys.AABB box) {
        int minX = Mth.floor(box.minX - 3.0D), maxX = Mth.floor(box.maxX + 3.0D);
        int minZ = Mth.floor(box.minZ - 3.0D), maxZ = Mth.floor(box.maxZ + 3.0D);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            boolean close=NightShoreLandingRules.waterIsTooClose(box,x,z,3.0D);
            if (!close) continue;
            BlockPos column = BlockPos.containing(x, Mth.floor(box.minY), z);
            boolean loaded=mob.level().hasChunkAt(column);
            if (!loaded) continue;
            int surface = mob.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x,z);
            for (int depth = 1; depth <= 4 && surface - depth >= mob.level().getMinY(); depth++)
                if (mob.level().getFluidState(BlockPos.containing(x,surface-depth,z)).is(FluidTags.WATER)) return false;
        }
        return true;
    }

    private static boolean hasThreeBlockWaterClearanceAtSurface(MinemonCreature mob,net.minecraft.world.phys.AABB box,double waterTop) {
        if(!Double.isFinite(waterTop))return true;
        int waterY=Mth.floor(waterTop-1.0E-6D);
        int minX=Mth.floor(box.minX-3.0D),maxX=Mth.floor(box.maxX+3.0D);
        int minZ=Mth.floor(box.minZ-3.0D),maxZ=Mth.floor(box.maxZ+3.0D);
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            if(!NightShoreLandingRules.waterIsTooClose(box,x,z,3.0D))continue;
            BlockPos water=BlockPos.containing(x,waterY,z);
            if(mob.level().hasChunkAt(water)&&mob.level().getFluidState(water).is(FluidTags.WATER))return false;
        }
        return true;
    }

    /** Finds the nearest real support surface beneath an entity, ignoring roofs above it. */
    public static double surfaceBelow(Level level, double x, double feetY, double z) {
        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);
        for (int y = Mth.floor(feetY - 0.001D); y >= level.getMinY(); y--) {
            BlockPos pos = BlockPos.containing(blockX, y, blockZ);
            if (!level.hasChunkAt(pos)) return level.getMinY();
            // Open water is a navigable surface too. Measuring from the seabed
            // would otherwise pull flyers underwater above deep lakes/oceans.
            double top=level.getFluidState(pos).is(FluidTags.WATER)
                    ? level.getFluidState(pos).getHeight(level, pos) : Double.NEGATIVE_INFINITY;
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                double localX=x-blockX, localZ=z-blockZ;
                // Use the actual support under this column. A bottom slab has
                // no sturdy block-boundary UP face, but its half-height top is
                // still walkable; narrow fence shapes must not fill the column.
                for (net.minecraft.world.phys.AABB box : shape.toAabbs()) {
                    if (localX>=box.minX&&localX<=box.maxX&&localZ>=box.minZ&&localZ<=box.maxZ)
                        top=Math.max(top,box.maxY);
                }
            }
            if (top>0.0D) return y+top;
        }
        return level.getMinY();
    }

    /** Sleep has priority over patrol, following and combat, but descent still uses a real path. */
    static final class SleepLanding extends Goal {
        private static final int SHORE_HORIZONTAL_RADIUS = 25;
        private static final int SHORE_VERTICAL_RADIUS = 25;
        private final MinemonCreature mob;
        private Path landingPath;
        private int retryDelay;
        private int pathTicks;
        private BlockPos approachSite;
        private BlockPos cachedLandingFeet;
        private long cachedLandingUntil;
        private int hoverMoveDelay;
        private int hoverDirection;
        private boolean shoreRoute;
        private boolean directShoreRoute;
        private int shoreStallTicks;
        private net.minecraft.world.phys.Vec3 lastShorePosition;
        private final Map<BlockPos, Long> rejectedShoreLandings = new HashMap<>();

        SleepLanding(MinemonCreature mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override public boolean canUse() {
            if (this.mob.needsFreeReturn()) return false;
            if (!this.mob.wantsNaturalLanding() || (!this.mob.commandLanding()&&!this.mob.isSleeping()&&!this.mob.isNightResting()&&!this.mob.naturalBehaviorActive()) || this.mob.onGround() && !this.mob.isInWater() || this.mob.isPassenger()) return false;
            if (this.retryDelay > 0) {
                this.retryDelay--;
                if (NaturalMovementGoals.nightWaterSetbackRequired(this.mob)) keepFlyingWhileSearching();
                return false;
            }
            this.shoreRoute = NaturalMovementGoals.nightWaterSetbackRequired(this.mob);
            this.landingPath = findLandingPath();
            if (this.landingPath == null) {
                this.retryDelay = 40;
                if (this.shoreRoute) keepFlyingWhileSearching();
            }
            return this.landingPath != null;
        }

        @Override public boolean canContinueToUse() {
            if (this.mob.needsFreeReturn()) return false;
            return this.mob.wantsNaturalLanding() && (this.mob.commandLanding()||this.mob.isSleeping()||this.mob.isNightResting()||this.mob.naturalBehaviorActive()) && (!this.mob.onGround() || this.mob.isInWater())
                    && this.pathTicks < 200;
        }

        @Override public void start() {
            this.pathTicks=0;

            this.shoreStallTicks=0;
            this.lastShorePosition=this.mob.position();
            // 1.0 is a moderate 1.43× increase over the usual 0.7 landing speed, only for shore escapes.
            if (this.directShoreRoute) {
                this.mob.getNavigation().stop();
                moveDirectlyToApproach();
            } else this.mob.getNavigation().moveTo(this.landingPath, this.shoreRoute ? 1.0D : 0.7D);
        }
        @Override public void tick() {
            this.pathTicks++;

            if (this.shoreRoute && !this.directShoreRoute && !this.mob.getNavigation().isDone()) {
                if (this.lastShorePosition != null && this.mob.position().distanceToSqr(this.lastShorePosition) < 0.0025D)
                    this.shoreStallTicks++;
                else this.shoreStallTicks=0;
                this.lastShorePosition=this.mob.position();
                if (this.shoreStallTicks >= 20 && this.approachSite != null) {
                    var target=this.mob.getBoundingBox().move(this.approachSite.getX()+.5D-this.mob.getX(),
                            this.approachSite.getY()-this.mob.getY(),this.approachSite.getZ()+.5D-this.mob.getZ());
                    if (directLineClear(target)) {
                        this.directShoreRoute=true;
                        this.mob.getNavigation().stop();
                    } else {
                        rejectCachedShoreLanding();
                        this.pathTicks=200;
                        this.mob.getNavigation().stop();
                    }
                }
            }
            if (this.directShoreRoute && this.approachSite != null) {
                moveDirectlyToApproach();
                return;
            }
            // Native air paths stop within a width-dependent radius. Complete
            // the final short approach with the same collision-respecting move
            // control before allowing gravity to lower a wide body into water.
            var feet=BlockPos.containing(this.mob.getX(),this.mob.naturalSurface(),this.mob.getZ());
            if(this.mob.getNavigation().isDone() && this.approachSite!=null
                    && (!WaterMovementGoal.safeLandingBelow(this.mob)
                        || NaturalMovementGoals.nightWaterSetbackRequired(this.mob)))
            {
                double x=this.approachSite.getX()+.5D,y=this.approachSite.getY(),z=this.approachSite.getZ()+.5D;
                var offset=new net.minecraft.world.phys.Vec3(x-this.mob.getX(),y-this.mob.getY(),z-this.mob.getZ());
                double distance=offset.length();
                if(distance<=Math.max(3.0D,this.mob.getBbWidth()*2.5D)){
                    if(distance<=.25D)return;
                    var step=offset.scale(Math.min(.2D,distance)/distance);
                    if(this.mob.level().noCollision(this.mob,this.mob.getBoundingBox().move(step)))
                        this.mob.move(net.minecraft.world.entity.MoverType.SELF,step);
                    else {rejectCachedShoreLanding();this.pathTicks=200;this.mob.getNavigation().stop();}
                    return;
                }
                this.mob.getMoveControl().setWantedPosition(x,y,z,this.shoreRoute?1.0D:.7D);
            }
        }
        @Override public void stop() {
            this.mob.getNavigation().stop(); this.landingPath = null; this.retryDelay=20; this.shoreRoute=false; this.directShoreRoute=false; this.shoreStallTicks=0; this.lastShorePosition=null; }

        private Path findLandingPath() {
            if (this.shoreRoute) return findShoreLandingPath();
            BlockPos origin = this.mob.blockPosition();
            double waterTop=WaterMovementGoal.restSurfaceAt(this.mob,origin);
            double searchHeight=Double.isFinite(waterTop)?Math.max(this.mob.getY(),waterTop+2):this.mob.getY();
            // Prefer the closest safe dry surface, and expand only if obstructed.
            for (int radius = 0; radius <= 25; radius++) {
                for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    double x = origin.getX() + dx + 0.5D, z = origin.getZ() + dz + 0.5D;
                    double surface = surfaceBelow(this.mob.level(), x, searchHeight, z);
                    BlockPos floor = BlockPos.containing(x, surface - 0.001D, z);
                    if (!this.mob.level().hasChunkAt(floor) || !this.mob.level().getFluidState(floor).isEmpty()) continue;
                    BlockState state = this.mob.level().getBlockState(floor);
                    if (state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                            || state.is(net.minecraft.world.level.block.Blocks.CACTUS)
                            || state.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
                            || state.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)) continue;
                    BlockPos feet = BlockPos.containing(x, Math.ceil(surface), z);
                    if (!WaterMovementGoal.safeLanding(this.mob,feet) || !this.mob.level().getFluidState(feet).isEmpty()
                            || !this.mob.level().getBlockState(feet).isAir()
                            || !this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().move(
                                    x - this.mob.getX(), surface - this.mob.getY(), z - this.mob.getZ()))) continue;
                    var landingBox = this.mob.getBoundingBox().move(x - this.mob.getX(),
                            surface - this.mob.getY(), z - this.mob.getZ());
                    if (this.mob.isFlyingSpecies() && this.mob.isNightResting()
                            && SpeciesBehaviorProfiles.landsForNightRest(this.mob.getSpeciesSlug())
                            && !hasThreeBlockWaterClearance(this.mob, landingBox)) continue;
                    // Cross a shoreline above its collision lip before descending.
                    // A diagonal path straight to ground can wedge a wide
                    // flying hitbox against the bank while its center is wet.
                    double currentSurface=this.mob.naturalSurface();
                    BlockPos under=BlockPos.containing(this.mob.getX(),currentSurface-0.001D,this.mob.getZ());
                    boolean overFluid=!this.mob.level().getFluidState(under).isEmpty();
                    double approachY=Math.max(feet.getY()+2,Math.max(this.mob.getY(),Double.isFinite(waterTop)?waterTop+1:this.mob.getY()));
                    BlockPos approach=overFluid?BlockPos.containing(x,Math.ceil(approachY),z):feet;
                    if(!this.mob.level().noCollision(this.mob,this.mob.getBoundingBox().move(
                            x-this.mob.getX(),approach.getY()-this.mob.getY(),z-this.mob.getZ())))continue;
                    Path path = this.mob.getNavigation().createPath(approach, 0);
                    if (path != null && path.canReach()) { this.approachSite=approach; return path; }
                }
            }
            return null;
        }

        /** Searches a bounded 50×50×50 volume without querying unloaded chunks. */
        private Path findShoreLandingPath() {
            this.directShoreRoute = false;
            BlockPos origin = this.mob.blockPosition();
            double waterTop = WaterMovementGoal.restSurfaceAt(this.mob, origin);
            if (this.cachedLandingFeet != null && this.mob.tickCount < this.cachedLandingUntil
                    && this.mob.level().hasChunkAt(this.cachedLandingFeet)
                    && WaterMovementGoal.safeLanding(this.mob, this.cachedLandingFeet)) {
                Path cached = createShorePath(this.cachedLandingFeet, waterTop);
                if (cached != null) return cached;
            }
            this.cachedLandingFeet = null;
            this.rejectedShoreLandings.entrySet().removeIf(entry -> entry.getValue() < this.mob.tickCount);
            int originX = origin.getX(), originZ = origin.getZ(), originY = origin.getY();
            int lowY = Math.max(this.mob.level().getMinY() + 1, originY - SHORE_VERTICAL_RADIUS - 1);
            int highY = Math.min(this.mob.level().getMaxY()+1 - 2, originY + SHORE_VERTICAL_RADIUS - 2);
            for (int radius = 0; radius <= SHORE_HORIZONTAL_RADIUS; radius++) {
                for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius || !NightShoreLandingRules.insideSearchVolume(dx, 0, dz)) continue;
                    int x = originX + dx, z = originZ + dz;
                    if (!this.mob.level().hasChunkAt(BlockPos.containing(x, originY, z))) continue;
                    for (int y = highY; y >= lowY; y--) {
                        if (!NightShoreLandingRules.insideSearchVolume(dx, y - originY, dz)) continue;
                        BlockPos support = BlockPos.containing(x, y, z);
                        var state = this.mob.level().getBlockState(support);
                        if (!this.mob.level().getFluidState(support).isEmpty()
                                || state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                                || state.is(net.minecraft.world.level.block.Blocks.CACTUS)
                                || state.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
                                || state.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)) continue;
                        var shape = state.getCollisionShape(this.mob.level(), support);
                        if (shape.isEmpty()) continue;
                        double top = Double.NEGATIVE_INFINITY;
                        for (var part : shape.toAabbs())
                            if (0.5D >= part.minX && 0.5D <= part.maxX && 0.5D >= part.minZ && 0.5D <= part.maxZ)
                                top = Math.max(top, part.maxY);
                        if (!Double.isFinite(top)) continue;
                        double surface = y + top;
                        BlockPos feet = BlockPos.containing(x, Mth.ceil(surface - 1.0E-6D), z);
                        if (!NightShoreLandingRules.insideSearchVolume(dx, feet.getY() - originY, dz)) continue;
                        if (this.rejectedShoreLandings.getOrDefault(feet, 0L) >= this.mob.tickCount) continue;
                        if (!WaterMovementGoal.safeLanding(this.mob, feet)) continue;
                        Path path = createShorePath(feet, waterTop);
                        if (path != null) return path;
                    }
                }
            }
            return null;
        }

        private Path createShorePath(BlockPos feet, double waterTop) {
            double surface = feet.getY();
            var landingBox = this.mob.getBoundingBox().move(feet.getX() + 0.5D - this.mob.getX(),
                    surface - this.mob.getY(), feet.getZ() + 0.5D - this.mob.getZ());
            boolean clearance=hasThreeBlockWaterClearance(this.mob,landingBox);
            if (!loadedBox(landingBox) || !clearance
                    || !hasThreeBlockWaterClearanceAtSurface(this.mob,landingBox,waterTop)) return null;
            double approachY = Math.max(feet.getY() + 2.0D,
                    Math.max(this.mob.getY(), Double.isFinite(waterTop) ? waterTop + 1.0D : this.mob.getY()));
            BlockPos approach = BlockPos.containing(feet.getX(), Mth.ceil(approachY), feet.getZ());
            var approachBox = this.mob.getBoundingBox().move(feet.getX() + 0.5D - this.mob.getX(),
                    approach.getY() - this.mob.getY(), feet.getZ() + 0.5D - this.mob.getZ());
            if (!loadedBox(approachBox) || !this.mob.level().noCollision(this.mob, approachBox)) return null;
            Path path = this.mob.getNavigation().createPath(approach, 0);
            boolean directClear = directLineClear(approachBox);
            if (directClear) this.directShoreRoute = true;
            else if (path == null || !path.canReach()) return null;
            if (path == null) {
                if (!directClear) return null;
                path = new Path(java.util.List.of(), approach, true);
            }
            this.approachSite = approach;
            this.cachedLandingFeet = feet.immutable();
            this.cachedLandingUntil = this.mob.tickCount + 200L;
            return path;
        }

        private boolean loadedBox(net.minecraft.world.phys.AABB box) {
            int minChunkX = Mth.floor(box.minX) >> 4, maxChunkX = Mth.floor(box.maxX) >> 4;
            int minChunkZ = Mth.floor(box.minZ) >> 4, maxChunkZ = Mth.floor(box.maxZ) >> 4;
            for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++)
                for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++)
                    if (!this.mob.level().hasChunkAt(BlockPos.containing(chunkX << 4, Mth.floor(box.minY), chunkZ << 4))) return false;
            return true;
        }

        private void moveDirectlyToApproach() {
            double x = this.approachSite.getX() + 0.5D;
            double y = this.approachSite.getY();
            double z = this.approachSite.getZ() + 0.5D;
            var offset = new net.minecraft.world.phys.Vec3(x - this.mob.getX(),
                    y - this.mob.getY(), z - this.mob.getZ());
            double distance = offset.length();
            if (distance <= 0.25D) {
                if (this.cachedLandingFeet != null && !this.approachSite.equals(this.cachedLandingFeet)) {
                    this.approachSite = this.cachedLandingFeet.immutable();
                    return;
                }
                this.directShoreRoute = false;
                this.mob.getNavigation().stop();
                return;
            }
            var targetBox = this.mob.getBoundingBox().move(x - this.mob.getX(), y - this.mob.getY(), z - this.mob.getZ());
            if (!directLineClear(targetBox)) {
                this.directShoreRoute = false;
                rejectCachedShoreLanding();
                this.pathTicks=200;
                this.mob.getNavigation().stop();
                return;
            }
            // Flight control slows to a crawl near a landing target. A verified
            // clear corridor can use short collision-checked steps all the way in.
            var step = offset.scale(Math.min(0.2D, distance) / distance);
            if (this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().move(step))) {
                this.mob.move(net.minecraft.world.entity.MoverType.SELF, step);
            } else {
                this.directShoreRoute = false;
                rejectCachedShoreLanding();
                this.pathTicks=200;
                this.mob.getNavigation().stop();
            }
        }

        private void rejectCachedShoreLanding() {
            if (this.cachedLandingFeet != null)
                this.rejectedShoreLandings.put(this.cachedLandingFeet.immutable(), this.mob.tickCount + 200L);
            this.cachedLandingFeet = null;
        }

        /** Fallback for unobstructed air corridors where native pathfinding cannot connect the nodes. */
        private boolean directLineClear(net.minecraft.world.phys.AABB targetBox) {
            var start = this.mob.getBoundingBox();
            double dx = targetBox.minX - start.minX, dy = targetBox.minY - start.minY, dz = targetBox.minZ - start.minZ;
            int steps = Math.max(1, Mth.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) * 2.0D));
            for (int step = 1; step <= steps; step++) {
                double fraction = step / (double) steps;
                var probe = start.move(dx * fraction, dy * fraction, dz * fraction);
                if (!loadedBox(probe) || !this.mob.level().noCollision(this.mob, probe)) return false;
            }
            return true;
        }

        private void keepFlyingWhileSearching() {
            if (this.hoverMoveDelay-- > 0 && this.mob.getMoveControl().hasWanted()) return;
            this.hoverMoveDelay = 20;
            this.mob.getNavigation().stop();
            double waterTop = WaterMovementGoal.restSurfaceAt(this.mob, this.mob.blockPosition());
            double y = Math.max(this.mob.getY(), Double.isFinite(waterTop) ? waterTop + 2.0D : this.mob.getY() + 1.0D);
            for (int attempt = 0; attempt < 8; attempt++) {
                double angle = Math.toRadians(this.mob.getYRot()) + (this.hoverDirection++ & 7) * (Math.PI / 4.0D);
                double x = this.mob.getX() - Math.sin(angle) * 5.0D;
                double z = this.mob.getZ() + Math.cos(angle) * 5.0D;
                BlockPos target = BlockPos.containing(x, y, z);
                if (!this.mob.level().hasChunkAt(target)) continue;
                var targetBox = this.mob.getBoundingBox().move(x - this.mob.getX(), y - this.mob.getY(), z - this.mob.getZ());
                if (!this.mob.level().noCollision(this.mob, targetBox)) continue;
                this.mob.getMoveControl().setWantedPosition(x, y, z, 0.6D);
                return;
            }
        }
    }

    static final class AirPatrol extends Goal {
        private final MinemonCreature mob;
        private int nextPatrolTick;
        private Path selectedPath;
        private net.minecraft.world.phys.Vec3 progressPosition;
        private int lastProgressTick;

        AirPatrol(MinemonCreature mob) {
            this.mob = mob;
            this.nextPatrolTick = fluidFloater()?0:20 + mob.getRandom().nextInt(40);
            this.setFlags(this.mob.getSpeciesSlug().equals("haunter")
                    ? EnumSet.of(Goal.Flag.MOVE,Goal.Flag.LOOK) : EnumSet.of(Goal.Flag.MOVE));
        }

        private boolean fluidFloater(){return this.mob.getSpeciesSlug().equals("haunter")||this.mob.getSpeciesSlug().equals("gengar");}

        @Override public boolean canUse() {
            // Goal selection runs less often than entity ticks. Keep delays in
            // game ticks so failed searches do not consume the entire flight phase.
            if (this.mob.tickCount < this.nextPatrolTick) return false;
            if (!eligible() || this.mob.getTarget() != null || !this.mob.getNavigation().isDone()
                    || !fluidFloater()&&this.mob.getRandom().nextInt(4) != 0) return false;
            if (chooseDestination()) return true;
            this.nextPatrolTick = this.mob.tickCount + 40;
            return false;
        }

        @Override public boolean canContinueToUse() {
            return eligible() && this.mob.getTarget() == null && !this.mob.getNavigation().isDone();
        }

        @Override public void start() {
            this.progressPosition=this.mob.position();this.lastProgressTick=this.mob.tickCount;
            this.mob.getNavigation().moveTo(this.selectedPath,0.82D);
        }

        @Override public void tick() {
            if(!this.mob.getSpeciesSlug().equals("haunter"))return;
            if(this.progressPosition==null||this.mob.position().distanceToSqr(this.progressPosition)>.0625D){
                this.progressPosition=this.mob.position();this.lastProgressTick=this.mob.tickCount;
            }else if(this.mob.tickCount-this.lastProgressTick>=80){
                this.mob.getNavigation().stop();return;
            }
            var path=this.mob.getNavigation().getPath();
            if(path!=null&&!path.isDone()){
                var next=path.getNextEntityPos(this.mob);
                this.mob.getLookControl().setLookAt(next.x,next.y+this.mob.getEyeHeight(),next.z,10.0F,10.0F);
            }
        }

        @Override public void stop() {
            if(this.mob.getSpeciesSlug().equals("haunter"))this.mob.getNavigation().stop();
            this.selectedPath=null;
            boolean progressed = progressPosition != null && mob.position().distanceToSqr(progressPosition) > .0625D;
            this.nextPatrolTick = mob.tickCount + (fluidFloater() ? 1+mob.getRandom().nextInt(5)
                    : progressed ? 70+mob.getRandom().nextInt(150) : 20);
        }

        private boolean eligible() {
            if (this.mob.getSpeciesSlug().equals("alakazam")) return false;
            var profile=SpeciesBehaviorProfiles.profile(this.mob.getSpeciesSlug());
            boolean fixedHeight=profile==SpeciesBehaviorProfiles.Profile.FLOAT_HALF
                    ||profile==SpeciesBehaviorProfiles.Profile.FLOAT_LOW;
            return this.mob.isFlyingSpecies()&&!fixedHeight&&!this.mob.wantsNaturalLanding()
                    &&this.mob.naturalBehaviorActive();
        }

        private boolean chooseDestination() {
            BlockPos origin = this.mob.blockPosition();
            var navigation = this.mob.getNavigation();
            if (!(navigation instanceof FlyingPathNavigation)) {
                for (int attempt = 0; attempt < 12; attempt++) {
                    var candidate = sampleDestination(origin, attempt);
                    if (candidate != null && selectPath(navigation.createPath(candidate, 0))) return true;
                }
                return false;
            }
            var first = sampleDestination(origin, 0);
            if (first != null && selectPath(navigation.createPath(first, 0))) return true;

            // Prefer the original wide patrol (or forward pass for ghosts).
            // One search can explore all its remaining destinations together.
            int fallback = fluidFloater() ? 6 : 8;
            return findPath(destinations(origin, 1, fallback))
                    || findPath(destinations(origin, fallback, 12));
        }

        private Set<BlockPos> destinations(BlockPos origin, int start, int end) {
            Set<BlockPos> candidates = new LinkedHashSet<>();
            for (int attempt = start; attempt < end; attempt++) {
                var candidate = sampleDestination(origin, attempt);
                if (candidate != null) candidates.add(candidate);
            }
            return candidates;
        }

        private boolean findPath(Set<BlockPos> candidates) {
            return !candidates.isEmpty() && selectPath(this.mob.getNavigation().createPath(candidates, 0));
        }

        private boolean selectPath(Path path) {
            if (path == null || path.isDone() || !path.canReach()) return false;
            this.selectedPath = path;
            return true;
        }

        private BlockPos sampleDestination(BlockPos origin, int attempt) {
            int x0 = origin.getX();
            int z0 = origin.getZ();
            int x, z;
            if (fluidFloater()) {
                double offset = this.mob.getSpeciesSlug().equals("haunter") && attempt >= 6
                        ? this.mob.getRandom().nextInt(360) - 180 : this.mob.getRandom().nextInt(61) - 30;
                double yaw = Math.toRadians(this.mob.getYRot() + offset);
                int distance = 8 + this.mob.getRandom().nextInt(9);
                x = x0 + (int) Math.round(-Math.sin(yaw) * distance);
                z = z0 + (int) Math.round(Math.cos(yaw) * distance);
            } else {
                int radius = attempt < 8 ? 12 : 4;
                x = x0 + this.mob.getRandom().nextInt(radius * 2 + 1) - radius;
                z = z0 + this.mob.getRandom().nextInt(radius * 2 + 1) - radius;
                if (Math.abs(x - x0) + Math.abs(z - z0) < 2) return null;
            }
            if (!this.mob.level().hasChunkAt(new BlockPos(x, origin.getY(), z))) return null;
            int surfaceY = this.mob.level().getHeight(
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int low = (int) this.mob.naturalCycle().minimumAltitude();
            int high = (int) this.mob.naturalCycle().maximumAltitude();
            int altitude = low + this.mob.getRandom().nextInt(high - low + 1);
            int y = Math.min(this.mob.level().getMaxY() - 1, surfaceY + altitude);
            BlockPos candidate = new BlockPos(x, y, z);
            return this.mob.level().noCollision(this.mob, this.mob.getBoundingBox().move(
                    x + 0.5D - this.mob.getX(), y - this.mob.getY(), z + 0.5D - this.mob.getZ())) ? candidate : null;
        }
    }

    static final class GroundWander extends RandomStrollGoal {
        private final MinemonCreature mob;
        GroundWander(MinemonCreature mob){super(mob,0.8D,1);this.mob=mob;}
        private boolean eligible(){return (!this.mob.isFlyingSpecies()||this.mob.getSpeciesSlug().equals("alakazam")
                &&this.mob.naturalCycle().phase()==BehaviorCycle.Phase.LAND)&&!this.mob.isInWater()
                &&this.mob.naturalBehaviorActive()&&this.mob.naturalCycle().walking();}
        @Override public boolean canUse(){return eligible()&&super.canUse();}
        @Override public boolean canContinueToUse(){return eligible()&&super.canContinueToUse();}
    }
    static final class AquaticLandWander extends RandomStrollGoal {
        private final MinemonCreature mob;
        AquaticLandWander(MinemonCreature mob) { super(mob, 0.65D, 1, false); this.mob = mob; }
        private int retryAt;
        @Override protected net.minecraft.world.phys.Vec3 getPosition(){
            if (mob.tickCount < retryAt) return null;
            var candidate=net.minecraft.world.entity.ai.util.LandRandomPos.getPos(mob,10,7);
            if (candidate != null && dryRoute(BlockPos.containing(candidate))) return candidate;
            // Enclosed banks often have no valid point in the wide random
            // sample. Try a short dry walk without crossing wet path nodes.
            int start = mob.getRandom().nextInt(8);
            for (int i=0; i<8; i++) {
                double angle = (start + i) * Math.PI / 4;
                var feet = mob.blockPosition().offset((int)Math.round(3*Math.cos(angle)), 0, (int)Math.round(3*Math.sin(angle)));
                if (!WaterMovementGoal.safeDry(mob, feet)) continue;
                if (dryRoute(feet)) return net.minecraft.world.phys.Vec3.atBottomCenterOf(feet);
                break;
            }
            retryAt = mob.tickCount + 12;
            return null;
        }
        private boolean dryRoute(BlockPos feet) {
            var path=mob.getNavigation().createPath(feet,0);
            if(path==null||!path.canReach()||path.getNodeCount()<2)return false;
            for(int i=0;i<path.getNodeCount();i++){
                var node=path.getNode(i);
                if(!mob.level().getFluidState(new BlockPos(node.x,node.y,node.z)).isEmpty())return false;
            }
            return true;
        }
        @Override public boolean canUse() {
            return SpeciesBehaviorProfiles.isVisitor(this.mob.getSpeciesSlug())&&!this.mob.isInWater()
                    &&this.mob.naturalBehaviorActive()&&this.mob.naturalCycle().walking()&&super.canUse();
        }
        @Override public boolean canContinueToUse() {
            return SpeciesBehaviorProfiles.isVisitor(this.mob.getSpeciesSlug())&&!this.mob.isInWater()
                    &&this.mob.naturalBehaviorActive()&&this.mob.naturalCycle().walking()&&super.canContinueToUse();
        }
    }
}
