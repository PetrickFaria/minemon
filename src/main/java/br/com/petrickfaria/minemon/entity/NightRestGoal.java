package br.com.petrickfaria.minemon.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.util.Mth;

/** Holds terrestrial sleep or a collision-respecting hover one block above support. */
final class NightRestGoal extends Goal {
 private final MinemonCreature mob;
 private int unsafeLandingSearchDelay;
 private net.minecraft.core.BlockPos dryRestingFloor;
 private net.minecraft.core.BlockPos gyaradosBottomTarget;
 private int gyaradosBottomSearchDelay,gyaradosEntityCheckDelay;
 private net.minecraft.core.BlockPos shellBottomTarget;
 private int shellBottomSearchDelay;
 NightRestGoal(MinemonCreature mob){this.mob=mob;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));}
 @Override public boolean canUse(){
  if(mob.needsFreeReturn())return false;
  boolean resting=mob.isSleeping()||mob.isNightResting();
  boolean waterRest=SpeciesBehaviorProfiles.waterCapable(mob.getSpeciesSlug())&&mob.isInWater();
  // Let SleepLanding own MOVE while a land-resting flyer is still airborne.
  // A resting airborne species that never lands remains eligible to hover.
  return resting&&mob.getTarget()==null&&(waterRest||mob.onGround() && !mob.isInWater()||!mob.wantsNaturalLanding()
          ||dryRestingFloor!=null||needsDryLedgeStep());
 }
 @Override public boolean canContinueToUse(){return canUse()&&mob.getTarget()==null;}
 @Override public void start(){dryRestingFloor=null;mob.getNavigation().stop();mob.getMoveControl().setWantedPosition(mob.getX(),mob.getY(),mob.getZ(),0);gyaradosBottomTarget=null;gyaradosBottomSearchDelay=0;gyaradosEntityCheckDelay=0;shellBottomTarget=null;shellBottomSearchDelay=0;}
 @Override public void stop(){dryRestingFloor=null;mob.getNavigation().stop();gyaradosBottomTarget=null;gyaradosBottomSearchDelay=0;gyaradosEntityCheckDelay=0;shellBottomTarget=null;shellBottomSearchDelay=0;}
 @Override public void tick(){
  if(mob.isInWater()&&SpeciesBehaviorProfiles.waterCapable(mob.getSpeciesSlug())){
   if(mob.isSleeping()&&java.util.Set.of("seadra","tentacool","tentacruel","magikarp","goldeen","seaking").contains(mob.getSpeciesSlug())){
    // Clear the residual swimming pitch while the renderer separately holds
    // each model's body and trunk bones at their authored upright pose.
    mob.setXRot(0.0F);mob.xRotO=0.0F;
   }
   if(mob.getSpeciesSlug().equals("gyarados")&&!mob.isSleeping()){
    if(guideGyaradosToBottom())return;
   }
   if((mob.getSpeciesSlug().equals("shellder")||mob.getSpeciesSlug().equals("cloyster"))&&!mob.isSleeping()){
    if(guideShellLineToBottom())return;
   }
   holdWaterRest();return;
  }
  if (dryRestingFloor != null && !mob.isSleeping() && stepOffDryLedge()) return;
  if(!SpeciesBehaviorProfiles.hoversDuringNightRest(mob.getSpeciesSlug())&&!mob.isSleeping()
      &&!WaterMovementGoal.safeDry(mob,mob.blockPosition())){
   if(!mob.getNavigation().isDone())return;
   if (unsafeLandingSearchDelay <= 0 && stepOffDryLedge()) return;
   if(unsafeLandingSearchDelay>0){unsafeLandingSearchDelay--;return;}
   unsafeLandingSearchDelay=40;
   var landings=new java.util.LinkedHashSet<net.minecraft.core.BlockPos>();
   var origin=net.minecraft.core.BlockPos.containing(mob.getX(),mob.naturalSurface(),mob.getZ());
   for(int radius=1;radius<=8;radius++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
    if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
    var feet=origin.offset(dx,0,dz);
    for(int dy=0;dy>=-2;dy--){
     var p=feet.offset(0,dy,0);if(!WaterMovementGoal.safeDry(mob,p))continue;
     landings.add(p);
    }
   }
   if(!landings.isEmpty()){
    var path=mob.getNavigation().createPath(landings,0);
    if(path!=null&&path.canReach())mob.getNavigation().moveTo(path,.7);
   }
   return;
  }
  unsafeLandingSearchDelay=0;
  mob.getNavigation().stop();mob.setJumping(false);mob.setSpeed(0);mob.setXxa(0);mob.setYya(0);mob.setZza(0);
  boolean hover=SpeciesBehaviorProfiles.hoversDuringNightRest(mob.getSpeciesSlug());
  double restHeight=SpeciesBehaviorProfiles.nightRestHoverHeight(mob.getSpeciesSlug());
  double vertical=hover?Mth.clamp((mob.naturalSurface()+restHeight-mob.getY())*0.12D,-0.10D,0.10D):Math.min(0,mob.getDeltaMovement().y);
  mob.setDeltaMovement(0,vertical,0);
  if(hover){mob.setNoGravity(true);mob.fallDistance=0;}
 }
 private boolean needsDryLedgeStep() {
  if (mob.getBbWidth() <= 1 || mob.isInWater() || mob.isSleeping()
      || SpeciesBehaviorProfiles.hoversDuringNightRest(mob.getSpeciesSlug())
      || !mob.level().isEmptyBlock(mob.blockPosition().below())) return false;
  return mob.onGround() || mob.level().getBlockCollisions(mob,
      mob.getBoundingBox().move(0, -.025, 0)).iterator().hasNext();
 }

 /** Walk or glide off the edge and finish the descent through collision resolution. */
 private boolean stepOffDryLedge() {
  if (dryRestingFloor == null && !needsDryLedgeStep()) return false;
  if (dryRestingFloor == null || !clearStepTo(dryRestingFloor)) {
   dryRestingFloor = null;
   var start = mob.blockPosition().below();
   int radius = (int)Math.ceil(mob.getBbWidth()) + 1;
   search:
   for (int distance = 1; distance <= radius; distance++) {
    for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
     var candidate = start.relative(direction, distance);
     if (clearStepTo(candidate)) {
      dryRestingFloor = candidate;
      break search;
     }
    }
   }
  }
  if (dryRestingFloor == null) return false;
  var step = new net.minecraft.world.phys.Vec3(dryRestingFloor.getX()+.5-mob.getX(), 0,
      dryRestingFloor.getZ()+.5-mob.getZ());
  double drop=mob.getY()-dryRestingFloor.getY();
  if (drop < .002 && step.lengthSqr() < .01) {
   dryRestingFloor=null;
   return false;
  }
  var horizontal=step.lengthSqr() < .0001?net.minecraft.world.phys.Vec3.ZERO:
      step.normalize().scale(Math.min(.08, step.length()));
  mob.move(net.minecraft.world.entity.MoverType.SELF,
      horizontal.add(0, -Math.min(.06, Math.max(0,drop)), 0));
  mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
  return true;
 }

 private boolean clearStepTo(net.minecraft.core.BlockPos feet) {
  if (!mob.level().hasChunkAt(feet) || !WaterMovementGoal.safeLanding(mob, feet)) return false;
  double dx = feet.getX()+.5-mob.getX(), dz = feet.getZ()+.5-mob.getZ();
  return mob.level().noCollision(mob, mob.getBoundingBox().expandTowards(dx, 0, dz));
 }

 /** Owns Gyarados' nighttime route until it reaches a safe submerged floor point. */
 private boolean guideGyaradosToBottom(){
  if(gyaradosBottomTarget==null){
   double direct=WaterMovementGoal.shallowRestBelow(mob);
   if(Double.isFinite(direct)){
    mob.getNavigation().stop();
    double remaining=mob.getY()-direct;
    if(remaining<=.008)return false;
    mob.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(0,-Math.min(.08,remaining),0));
    mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
    return true;
   }
   if(gyaradosBottomSearchDelay>0){gyaradosBottomSearchDelay--;return true;}
   gyaradosBottomSearchDelay=20;
   gyaradosBottomTarget=WaterMovementGoal.bottomRestDestination(mob);
   if(gyaradosBottomTarget==null)return true;
  }
  var target=gyaradosBottomTarget;
  double dx=target.getX()+.5D-mob.getX(),dz=target.getZ()+.5D-mob.getZ();
  double restY=WaterMovementGoal.bottomRestYAt(mob,target);
  // Living bodies are absent from vanilla path costs. A sleeping fish must
  // not keep a large swimmer pressing against the same occupied water node.
  if(!WaterMovementGoal.gyaradosRestDestinationClear(mob,target)){
   mob.getNavigation().stop();gyaradosBottomTarget=null;gyaradosBottomSearchDelay=0;return true;
  }
  // Wide swimmers arrive at a width-offset node, not its block centre.
  // Navigation accepts a square around that node. A fixed 1.5-block
  // radius can strand the swimmer indefinitely after a diagonal approach.
  double nodeOffset=(int)(mob.getBbWidth()+1.0F)*.5D-.5D;
  double tolerance=mob.getBbWidth()*.5D;
  boolean reachedNode=mob.getNavigation().isDone()
      &&target.equals(mob.getNavigation().getTargetPos())
      &&Math.abs(dx+nodeOffset)<=tolerance&&Math.abs(dz+nodeOffset)<=tolerance
      &&Math.abs(mob.getY()-target.getY())<1.0D;
  boolean close=dx*dx+dz*dz<2.25D&&Math.abs(mob.getY()-restY)<1.0D;
  if(Double.isFinite(restY)&&(close||reachedNode)){
   mob.getNavigation().stop();
   var endpoint=new net.minecraft.world.phys.Vec3(target.getX()+.5D,restY,target.getZ()+.5D);
   if(!WaterMovementGoal.gyaradosRestApproachClear(mob,endpoint)){
    gyaradosBottomTarget=null;gyaradosBottomSearchDelay=0;return true;
   }
   var remaining=new net.minecraft.world.phys.Vec3(dx,restY-mob.getY(),dz);
   // Finish the fractional path endpoint through collision resolution, never
   // snap a large swimmer sideways/down through a floor or wall.
   if(remaining.length()>.008D){
    mob.move(net.minecraft.world.entity.MoverType.SELF,remaining.normalize().scale(Math.min(.08D,remaining.length())));
    mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);return true;
   }
   mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
   gyaradosBottomTarget=null;return false;
  }
  if(!mob.getNavigation().isDone()){
   if(--gyaradosEntityCheckDelay<=0){
    gyaradosEntityCheckDelay=10;
    if(!WaterMovementGoal.gyaradosRestPathClear(mob,mob.getNavigation().getPath(),target)){
     mob.getNavigation().stop();gyaradosBottomTarget=null;gyaradosBottomSearchDelay=0;
    }
   }
   return true;
  }
  var path=mob.getNavigation().createPath(target,0);
  if(path!=null&&path.canReach()&&WaterMovementGoal.gyaradosRestPathClear(mob,path,target)){
   mob.getNavigation().moveTo(path,.65D);gyaradosEntityCheckDelay=10;
  }else gyaradosBottomTarget=null;
  return true;
 }
 /** Shellder and Cloyster descend to a reachable safe floor point before sleeping. */
 private boolean guideShellLineToBottom(){
  if(shellBottomTarget==null){
   if(shellBottomSearchDelay>0){shellBottomSearchDelay--;return true;}
   shellBottomSearchDelay=20;
   shellBottomTarget=WaterMovementGoal.bottomRestDestination(mob);
   if(shellBottomTarget==null)return true;
  }
  var target=shellBottomTarget;
  double dx=target.getX()+.5D-mob.getX(),dz=target.getZ()+.5D-mob.getZ();
  double restY=WaterMovementGoal.bottomRestYAt(mob,target);
  if(dx*dx+dz*dz<2.25D&&Double.isFinite(restY)&&Math.abs(mob.getY()-restY)<1.0D){
   mob.getNavigation().stop();
   mob.setPos(target.getX()+.5D,restY,target.getZ()+.5D);
   mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
   shellBottomTarget=null;return false;
  }
  if(!mob.getNavigation().isDone())return true;
  var path=mob.getNavigation().createPath(target,0);
  if(path!=null&&path.canReach())mob.getNavigation().moveTo(path,.55D);
  else shellBottomTarget=null;
  return true;
 }
 private void holdWaterRest(){
  mob.getNavigation().stop();mob.setJumping(false);mob.setSpeed(0);mob.setXxa(0);mob.setYya(0);mob.setZza(0);
  if(mob.isSleeping()){
   // Once the rest position is reached, keep the entity at that exact point.
   // The client animation controller continues independently of this motion.
   mob.setNoGravity(true);mob.fallDistance=0;mob.setDeltaMovement(0,0,0);return;
  }
  double target=WaterMovementGoal.waterRestY(mob);
  if(mob.isSleeping()&&Double.isFinite(target)&&Math.abs(target-mob.getY())<=0.18D
      &&mob.level().noCollision(mob,mob.getBoundingBox().move(0,target-mob.getY(),0))){
   mob.setPos(mob.getX(),target,mob.getZ());
   mob.setNoGravity(true);mob.fallDistance=0;mob.setDeltaMovement(0,0,0);return;
  }
  double vertical=Double.isFinite(target)
      ?net.minecraft.util.Mth.clamp((target-mob.getY())*0.12D,-0.08D,0.08D):0.0D;
  if(Math.abs(vertical)>1.0E-5D
      &&!mob.level().noCollision(mob,mob.getBoundingBox().move(0,vertical,0)))vertical=0.0D;
  mob.setNoGravity(true);mob.fallDistance=0;mob.setDeltaMovement(0,vertical,0);
 }
}
