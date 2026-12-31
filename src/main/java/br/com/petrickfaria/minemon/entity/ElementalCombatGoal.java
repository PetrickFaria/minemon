package br.com.petrickfaria.minemon.entity;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.Vec3;

/** Ranged-only combat with pathfinding to a safe firing position. */
final class ElementalCombatGoal extends Goal {
    private final MinemonCreature pokemon;
    private int repositionCooldown;
    private boolean retreating;
    private Vec3 lateralGoal;
    private int lateralTicks;

    ElementalCombatGoal(MinemonCreature pokemon) {
        this.pokemon = pokemon;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private LivingEntity target() {
        LivingEntity target = pokemon.getTarget();
        return target != null && target.isAlive() && pokemon.canAttack(target) ? target : null;
    }

    @Override public boolean canUse() { return !pokemon.isDefeated() && target() != null; }
    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() {
        repositionCooldown = 0;
        retreating = false;
        lateralGoal = null;
        // Clear a follow-owner route before combat chooses its own firing point.
        pokemon.getNavigation().stop();
    }

    @Override public void tick() {
        LivingEntity target = target();
        if (target == null) {
            pokemon.getNavigation().stop();
            pokemon.setTarget(null);
            return;
        }
        pokemon.getLookControl().setLookAt(target, 30.0F, 30.0F);

        // A sitting order is a hard position lock, including during combat.
        if (pokemon.isTame() && pokemon.isOrderedToSit()) {
            pokemon.getNavigation().stop();
            if (pokemon.combatReady() && pokemon.canFireAt(target)) pokemon.fireElementalProjectile(target);
            return;
        }

        double distance = Math.sqrt(CombatGeometry.horizontalBoxDistanceSquared(pokemon, target));
        double safeDistance = Math.max(1.0D, Math.min(7.0D, pokemon.attackRange() - 1.0D));
        Vec3 towardPokemon = new Vec3(pokemon.getX() - target.getX(), 0.0D, pokemon.getZ() - target.getZ());
        double closingSpeed = towardPokemon.lengthSqr() < 1.0E-6D ? 0.0D
                : Math.max(0.0D, target.getDeltaMovement().dot(towardPokemon.normalize()));
        // Start moving early enough to account for an advancing target while a
        // new retreat route is being calculated and followed. Static threats
        // retain the exact safe-distance threshold.
        double retreatTriggerDistance = safeDistance + Math.min(1.5D, closingSpeed * 20.0D);

        // Projectile eligibility is independent of the preferred defensive distance.
        // Never suppress a ready shot merely because the target entered the danger zone.
        if (pokemon.combatReady() && pokemon.canFireAt(target)) {
            pokemon.fireElementalProjectile(target);
        }

        if (lateralGoal != null) {
            if (pokemon.combatReady() && lateralTicks-- > 0 && pokemon.onGround()
                    && lateralGoal.distanceToSqr(pokemon.position()) > .16
                    && horizontalDistance(lateralGoal,target.position()) >= horizontalDistance(pokemon.position(),target.position())
                    && clearLane(lateralGoal)) {
                pokemon.getMoveControl().setWantedPosition(lateralGoal.x,lateralGoal.y,lateralGoal.z,1.0);
                return;
            }
            lateralGoal = null;
        }

        // Movement is independent of the attack cooldown. Retreat first even while
        // recharging, then resume normal positioning once the threat is far enough.
        if (distance < retreatTriggerDistance) {
            if (!retreating) repositionCooldown = 0;
            retreating = true;
            reposition(target, true);
            return;
        }
        retreating = false;

        if (distance <= pokemon.attackRange() && pokemon.canFireAt(target)) {
            // Once the target is outside the danger radius, hold position and
            // continue firing. Repositioning here made healthy companions circle
            // a safe enemy and could replace a retreat route immediately after a shot.
            pokemon.getNavigation().stop();
            Vec3 motion = pokemon.getDeltaMovement();
            pokemon.setDeltaMovement(0.0D, motion.y, 0.0D);
            repositionCooldown = 0;
        } else {
            reposition(target, false);
        }
    }

    private boolean endsAtSafeDistance(net.minecraft.world.level.pathfinder.Path path, LivingEntity target, double minimumDistance) {
        if (path == null || path.getNodeCount() == 0) return false;
        var last = path.getNode(path.getNodeCount() - 1);
        Vec3 destination = new Vec3(last.x + 0.5D, last.y, last.z + 0.5D);
        return horizontalDistance(destination, target.getBoundingBox().getCenter()) >= minimumDistance;
    }

    private void reposition(LivingEntity target, boolean retreat) {
        PathNavigation navigation = pokemon.getNavigation();
        double safeDistance = Math.max(1.0D, Math.min(7.0D, pokemon.attackRange() - 1.0D));
        // Keep a retreat route while it remains safe relative to the moving
        // target. When a route ends short of safety, replan on the next tick;
        // a fixed cooldown here let an advancing attacker land free hits.
        if (retreat && !navigation.isDone()) {
            // The route was checked against the target's position when it was
            // selected. Rechecking every tick against an advancing target made
            // it invalid almost immediately and repeatedly stopped the Pokémon.
            // Let it finish; the next tick after completion selects a fresh
            // escape route if the threat is still inside the safety radius.
            return;
        }
        // Keep approach route selection stable, and briefly throttle failed
        // escape searches when the terrain offers no valid path.
        if (!retreat && !navigation.isDone()) return;
        if (repositionCooldown-- > 0) return;
        repositionCooldown = retreat ? 2 : 10;
        Vec3 away = pokemon.position().subtract(target.position());
        away = new Vec3(away.x, 0.0D, away.z);
        if (away.lengthSqr() < 1.0E-6D) away = new Vec3(1.0D, 0.0D, 0.0D);
        away = away.normalize();

        // At a wall, a long retreat may lead to an unreachable node. When
        // cover also blocks fire, look for a lateral firing lane without
        // approaching the attacker or walking through the obstruction.
        if (retreat && pokemon.onGround() && pokemon.combatReady() && !pokemon.canFireAt(target)) {
            var lanes = new java.util.LinkedHashSet<BlockPos>();
            var aim = target.getBoundingBox().getCenter();
            double gap = horizontalDistance(pokemon.position(), target.position());
            for (int offset : new int[]{2,-2,4,-4,6,-6}) {
                var center = pokemon.position().add(-away.z*offset, 0, away.x*offset);
                var feet = BlockPos.containing(center);
                if (!pokemon.level().hasChunkAt(feet)) continue;
                var start = center.add(0,pokemon.getEyeHeight()-.1,0);
                if (horizontalDistance(center,target.position()) >= gap && start.distanceTo(aim) <= pokemon.attackRange()
                        && pokemon.clearShot(start,aim)) {
                    // A wide mob's navigation node can be offset into a wall.
                    // Steer directly through a checked, level corridor instead.
                    if (clearLane(center)) {
                        lateralGoal = center;
                        lateralTicks = 60;
                        pokemon.getMoveControl().setWantedPosition(center.x,center.y,center.z,1.0);
                        return;
                    }
                    if (WaterMovementGoal.safeLanding(pokemon,feet)) lanes.add(feet);
                }
            }
            if (!lanes.isEmpty()) {
                var path = navigation.createPath(lanes,0);
                if (path != null && path.canReach() && path.getNodeCount() > 1
                        && horizontalDistance(path.getEntityPosAtNode(pokemon,1),target.position()) >= gap) {
                    navigation.moveTo(path,1.0);
                    return;
                }
            }
        }
        double desired = retreat ? safeDistance + 1.0D : Math.min(pokemon.attackRange() - 1.0D, safeDistance + 1.5D);
        // Try every straight retreat radius first. At a wall, accept a
        // diagonal escape on the same side of the threat. Never choose a
        // point behind the attacker or begin a retreat by closing the gap.
        double[] angles = retreat ? new double[]{0, .65, -.65, 1.05, -1.05, 1.25, -1.25}
                // With unobstructed sight, close only the missing range. A
                // diagonal approach can drive the shooter into bystanders.
                : pokemon.getSensing().hasLineOfSight(target) && pokemon.distanceToSqr(target) > pokemon.attackRange() * pokemon.attackRange()
                    ? new double[]{0, .75, -.75, 1.3, -1.3, Math.PI}
                    : new double[]{.75, -.75, 1.3, -1.3, Math.PI};
        double nearestSafeRadius = retreat ? safeDistance : desired;
        var straight = new java.util.LinkedHashSet<BlockPos>();
        var alternatives = new java.util.LinkedHashSet<BlockPos>();
        for (double angle : angles) {
            for (double radius = desired; radius + 1.0E-6D >= nearestSafeRadius; radius -= 0.5D) {
                double cos = Math.cos(angle), sin = Math.sin(angle);
                double dx = away.x * cos - away.z * sin;
                double dz = away.x * sin + away.z * cos;
                // Treat desired as a target-centered firing radius. Adding it to
                // the Pokémon's current position overshoots by the current gap and
                // can push a retreat goal against the arena edge before it can fire.
                double destinationX = target.getX() + dx * radius;
                double destinationZ = target.getZ() + dz * radius;
                BlockPos destination = BlockPos.containing((int)Math.floor(destinationX),
                        (int)Math.floor(pokemon.getY()), (int)Math.floor(destinationZ));
                if (horizontalDistance(Vec3.atBottomCenterOf(destination), target.position()) < safeDistance) continue;
                // A solid cell cannot be a flight/swim node. Ground navigation
                // can step up and still needs its native destination adjustment.
                if ((pokemon instanceof MinemonFlyingCreature || pokemon.isInWater())
                        && pokemon.level().getBlockState(destination).isCollisionShapeFullBlock(pokemon.level(), destination)) continue;
                (angle == 0 ? straight : alternatives).add(destination);
            }
        }
        // Search the same graph once for a group of escape points. In confined
        // spaces an independent A* per angle and radius exhausted the server tick.
        // Try the furthest straight node first. The native navigator stops
        // just short of the node, so a route to the exact boundary may never
        // put the creature outside the attacker's safety radius.
        var groups = new java.util.ArrayList<java.util.Set<BlockPos>>();
        if (!straight.isEmpty()) groups.add(java.util.Set.of(straight.removeFirst()));
        groups.add(straight);
        groups.add(alternatives);
        for (var group : groups) {
            if (group.isEmpty()) continue;
            var path = group.size() == 1 ? navigation.createPath(group.iterator().next(), 0) : navigation.createPath(group, 0);
            if (path == null || !path.canReach() || !endsAtSafeDistance(path, target, safeDistance)) continue;
            if (retreat && group == alternatives && path.getNodeCount() > 1) {
                var first = path.getNode(1);
                if (horizontalDistance(new Vec3(first.x + .5, first.y, first.z + .5), target.position())
                        < horizontalDistance(pokemon.position(), target.position())) continue;
            }
            double actualSpeed = pokemon.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            double speedModifier = retreat ? 0.30D / Math.max(0.01D, actualSpeed) : 1.0D;
            navigation.moveTo(path, speedModifier);
            return;
        }
        // Only unsuccessful searches back off. Shooting continues every tick.
        if (retreat) repositionCooldown = 8 + (pokemon.getId() & 3);
        // Do not cancel an already valid retreat path just because a fresh
        // navigation candidate could not be computed on this tick.
        if (navigation.isDone()) navigation.stop();
    }

    private boolean clearLane(Vec3 end) {
        Vec3 delta = end.subtract(pokemon.position());
        if (Math.abs(delta.y) > .01 || !pokemon.level().noCollision(pokemon,pokemon.getBoundingBox().expandTowards(delta))) return false;
        int steps = (int)Math.ceil(delta.length());
        for (int i=1;i<=steps;i++) {
            var cell = BlockPos.containing(pokemon.position().add(delta.scale((double)i/steps)));
            if (!WaterMovementGoal.safeDryRestingSupport(pokemon,cell)) return false;
        }
        return true;
    }

    private static double horizontalDistance(Vec3 first, Vec3 second) {
        double dx = first.x - second.x;
        double dz = first.z - second.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
