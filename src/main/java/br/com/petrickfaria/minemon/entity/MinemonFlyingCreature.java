package br.com.petrickfaria.minemon.entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.damagesource.DamageSource;
public final class MinemonFlyingCreature extends MinemonCreature {
 private final PathNavigation airNavigation;
 private final PathNavigation groundNavigation;
 private final PathNavigation escapeNavigation;
 private final net.minecraft.world.entity.ai.control.MoveControl airControl;
 private final net.minecraft.world.entity.ai.control.MoveControl groundControl;
 private int flightRecoveryAttempts;
 private int flightRecoveryMoves;
 private int recoveryTickSamples;
 private int recoveryAirPhaseSamples;
 private int recoveryNaturalActiveSamples;
 private int recoveryAwakeSamples;
 private int recoveryTargetFreeSamples;
 private int recoveryNotLandingSamples;
 private int recoveryBelowMinimumSamples;
 private boolean defensiveTravel;
 private boolean defensiveAirRetreat;
 private float defensiveAcceleration;
 private double defensiveAirSpeedLimit;
 @Override public void moveRelative(float acceleration,net.minecraft.world.phys.Vec3 input){
  super.moveRelative(defensiveTravel?defensiveAcceleration:acceleration,input);
 }
 @Override public void move(net.minecraft.world.entity.MoverType type,net.minecraft.world.phys.Vec3 movement){
  if(defensiveAirRetreat&&type==net.minecraft.world.entity.MoverType.SELF){
   // FlyingMoveControl can carry a stale path velocity into a retreat and
   // produce a one-tick displacement far beyond the species' normal pace.
   // Use the entity's configured movement speed as the physical upper bound;
   // this preserves per-species balance and does not impose a test-only value.
   double speed=Math.max(0.0D,Math.min(this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED),defensiveAirSpeedLimit));
   double horizontal=Math.sqrt(movement.x*movement.x+movement.z*movement.z);
   if(horizontal>speed&&horizontal>1.0E-8D){
    double scale=speed/horizontal;
    movement=new net.minecraft.world.phys.Vec3(movement.x*scale,movement.y,movement.z*scale);
   }
  }
  super.move(type,movement);
  if(defensiveAirRetreat&&type==net.minecraft.world.entity.MoverType.SELF){
   var velocity=this.getDeltaMovement();
   double speed=Math.max(0.0D,Math.min(this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED),defensiveAirSpeedLimit));
   double horizontal=Math.sqrt(velocity.x*velocity.x+velocity.z*velocity.z);
   if(horizontal>speed&&horizontal>1.0E-8D){
    double scale=speed/horizontal;
    this.setDeltaMovement(velocity.x*scale,velocity.y,velocity.z*scale);
   }
  }
 }
 private boolean fixedFloater(){
  return java.util.Set.of("abra","porygon","kakuna","metapod","geodude").contains(this.getSpeciesSlug());
 }
 private boolean followingObstacle(){
  if(!isFollowingOwner())return false;var path=getNavigation().getPath();if(path==null||path.isDone())return false;
  var next=path.getNextEntityPos(this);var toward=next.subtract(position());
  return next.y>naturalSurface()+followAltitude()+.2 && (horizontalCollision || !level().noCollision(this,getBoundingBox().move(toward.normalize().multiply(.7,0,.7))));
 }
 private boolean shouldRecoverNaturalFlight(){
  return !this.fixedFloater()&&!this.level().isClientSide()&&this.isFlyingSpecies()&&!this.isSleeping()&&!this.isNightResting()
      &&!this.naturalCycle().landing()&&!this.isOrderedToSit()&&!this.isPassenger()&&!this.isNoAi()
      &&!this.isDeadOrDying()&&this.getTarget()==null;
 }
 public MinemonFlyingCreature(EntityType<? extends TamableAnimal> type,Level level){
  super(type,level);this.airNavigation=this.navigation;
  this.groundNavigation=new net.minecraft.world.entity.ai.navigation.GroundPathNavigation(this,level);
  this.escapeNavigation=new EscapeNavigation(this,level);
  this.airControl=new FlyingMoveControl(this,20,true);
  this.groundControl=new WaterAwareMoveControl(this);
  this.updateLocomotion();
 }
 private void updateLocomotion(){
  boolean landing=this.wantsNaturalLanding() && (this.commandLanding() || this.isNightResting() || this.isSleeping());
  var feet=BlockPos.containing(this.getX(),this.naturalSurface(),this.getZ());
  boolean dry=WaterMovementGoal.safeLandingBelow(this)&&!NaturalMovementGoals.nightWaterSetbackRequired(this);
  boolean alakazamCycle=this.getSpeciesSlug().equals("alakazam")
      &&(this.naturalCycle().phase()==BehaviorCycle.Phase.TAKEOFF||this.naturalCycle().phase()==BehaviorCycle.Phase.AIR
      ||this.naturalCycle().phase()==BehaviorCycle.Phase.LANDING)&&this.naturalBehaviorActive();
  boolean alakazamGround=this.getSpeciesSlug().equals("alakazam")&&this.naturalCycle().phase()==BehaviorCycle.Phase.LAND;
  boolean flying=alakazamCycle||(landing?!dry:this.isFlyingSpecies()&&!this.isInWater()&&!alakazamGround);
  PathNavigation desired=flying?this.airNavigation:this.isInWater()&&!landing?this.escapeNavigation:this.groundNavigation;
  if(this.navigation!=desired){this.navigation.stop();this.navigation=desired;}
  this.moveControl=flying?this.airControl:this.groundControl;
  if(!this.level().isClientSide()||!this.wantsNaturalLanding())this.setNoGravity(flying||this.isInWater());
 }
 @Override protected PathNavigation createNavigation(Level level){FlyingPathNavigation n=new FlyingPathNavigation(this,level);n.setCanOpenDoors(false);n.setCanFloat(true);n.getNodeEvaluator().setCanPassDoors(true);return n;}
 @Override public void travel(net.minecraft.world.phys.Vec3 input){
  var opponent=this.getTarget();
  boolean combatFlight=!this.level().isClientSide()&&this.isFlyingSpecies()&&!this.isOrderedToSit()
      &&!this.isSleeping()&&!this.isNightResting()&&!this.isDefeated()
      &&opponent!=null&&opponent.isAlive()&&this.canAttack(opponent);
  boolean alakazamCycle=this.getSpeciesSlug().equals("alakazam")&&this.naturalBehaviorActive()
      &&(this.naturalCycle().phase()==BehaviorCycle.Phase.TAKEOFF||this.naturalCycle().phase()==BehaviorCycle.Phase.AIR
      ||this.naturalCycle().phase()==BehaviorCycle.Phase.LANDING);
  if(alakazamCycle&&!combatFlight){
   double anchorX=this.getX(),anchorZ=this.getZ();
   this.getNavigation().stop();this.setNoGravity(true);this.setDeltaMovement(0.0D,0.0D,0.0D);
   input=net.minecraft.world.phys.Vec3.ZERO;
   super.travel(input);
   double floor=this.naturalSurface();
   double target=this.naturalCycle().phase()==BehaviorCycle.Phase.LANDING?floor:floor+1.0D;
   double difference=target-this.getY();
   double step=BehaviorCycle.naturalLandingStep(this.naturalCycle().phase(),difference,this.onGround());
   if(step!=0.0D)this.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(0.0D,step,0.0D));
   // The flight controller can retain a horizontal destination while the
   // natural Alakazam cycle is active; keep takeoff, hover, and landing fixed.
   this.setPos(anchorX,this.getY(),anchorZ);
   this.setDeltaMovement(0.0D,0.0D,0.0D);this.fallDistance=0.0F;
   return;
  }
  if(!combatFlight&&!this.fixedFloater()&&this.isFlyingSpecies()&&!this.level().isClientSide()&&!this.wantsNaturalLanding()
      &&!this.isSleeping()&&!this.isNightResting()&&!this.isOrderedToSit()&&!this.isDefeated()){
   double support=this.naturalSurface();
   double clearance=this.getY()-support;
   boolean combat=this.getTarget()!=null&&this.getTarget().isAlive();
   if(!combat&&this.shouldRecoverNaturalFlight()
       &&(this.naturalCycle().phase()==BehaviorCycle.Phase.AIR||this.naturalCycle().phase()==BehaviorCycle.Phase.TAKEOFF)){
    // Patrol paths can end on the minimum-altitude block while the waking
    // creature is still below the band. Let the recovery lift own movement
    // until the full flight band is reached instead of letting the path
    // controller keep steering toward that low endpoint.
    if(clearance<this.flightMinimum())this.getNavigation().stop();
   }
   double floor=combat?0.15D:Math.max(0.15D,this.flightMinimum());
   double allowedDrop=Math.max(0.0D,clearance-floor);
   double vertical;
   if(combat&&allowedDrop>0.0D){
    // Flyers have no gravity. Clamp alone never makes a stationary flyer
    // descend, so actively ease toward the combat floor without crossing it.
    double descent=Math.min(0.12D,allowedDrop);
    vertical=net.minecraft.util.Mth.clamp(this.getDeltaMovement().y,-allowedDrop,-descent);
   }else{
    vertical=Math.max(this.getDeltaMovement().y,-allowedDrop);
    if(clearance<floor)vertical=Math.max(vertical,0.06D);
   }
   this.setDeltaMovement(this.getDeltaMovement().x,vertical,this.getDeltaMovement().z);
  }
  boolean fixed=this.fixedFloater()&&!this.wantsNaturalLanding()&&!this.isSleeping()
      &&!this.isOrderedToSit()&&this.getTarget()==null&&!this.isInWater()&&!this.followingObstacle();
  if(fixed){
   double error=this.naturalSurface()+this.flightMinimum()-this.getY();
   this.setYya(0);input=new net.minecraft.world.phys.Vec3(input.x,0,input.z);
   this.setDeltaMovement(this.getDeltaMovement().x,net.minecraft.util.Mth.clamp(error*.25D,-.08D,.08D),this.getDeltaMovement().z);
  }
  if(combatFlight){
   // Keep the combat band independent of a path's old natural-flight Y.
   double error=this.naturalSurface()+this.combatFlightHeight()-this.getY();
   this.setYya(0);input=new net.minecraft.world.phys.Vec3(input.x,0,input.z);
   this.setDeltaMovement(this.getDeltaMovement().x,net.minecraft.util.Mth.clamp(error*.25D,-.12D,.12D),this.getDeltaMovement().z);
  }
  double safeDistance=Math.max(1.0D,Math.min(7.0D,this.attackRange()-1.0D));
  boolean retreat=combatFlight&&CombatGeometry.horizontalCenterDistanceSquared(this,opponent)<safeDistance*safeDistance;
  float groundFriction=.6F;
  if(retreat){
   var support=BlockPos.containing(this.getX(),this.naturalSurface()-.01D,this.getZ());
   groundFriction=this.level().getBlockState(support).getBlock().getFriction();
   // Vanilla walking uses speed as both movement input and ground acceleration.
   // Copy the Spider's 0.30 reference and the support friction, rather than multiplying
   // a flying-speed attribute through air's much smaller 0.02 acceleration.
   defensiveAcceleration=.30F*(.21600002F/(groundFriction*groundFriction*groundFriction));
   // The same vanilla ground speed and support friction used to derive the
   // Spider-matched retreat acceleration also define the airborne step bound.
   // This prevents air control from turning that ground-calibrated input into
   // a faster flight pace; retain a lower species attribute when configured.
   defensiveAirSpeedLimit=Math.min(this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED),
       defensiveAcceleration*groundFriction);
   var horizontal=new net.minecraft.world.phys.Vec3(input.x,0,input.z);
   // Keep this as a direction vector. defensiveAcceleration already supplies
   // the Spider's 0.30 movement speed; scaling the vector by 0.30 as well
   // applies that speed twice and cuts the measured retreat distance roughly
   // in half.
   if(horizontal.lengthSqr()>1.0E-8D)input=horizontal.normalize();
  }
  defensiveTravel=retreat;
  defensiveAirRetreat=retreat&&this.isFlyingSpecies();
  try{super.travel(input);}finally{defensiveTravel=false;defensiveAirRetreat=false;defensiveAirSpeedLimit=0.0D;}
  // FlyingMoveControl can replace the pre-travel lift with a downward input
  // while an entity is waking from a landed sleep pose. Reassert the active
  // cycle's floor after travel so the entity actually resumes its flight band.
  if(this.shouldRecoverNaturalFlight()&&(this.naturalCycle().phase()==BehaviorCycle.Phase.AIR
          ||this.naturalCycle().phase()==BehaviorCycle.Phase.TAKEOFF)){
   double minimum=this.flightMinimum();
   double altitude=this.getY()-this.naturalSurface();
   if(altitude<minimum){
    double lift=net.minecraft.util.Mth.clamp((minimum-altitude)*0.1D,0.04D,0.12D);
    // Cancel a stale ground-level FlyingMoveControl destination left behind
    // by SleepLanding. The controller otherwise keeps steering back down and
    // wins against a small upward velocity on every tick.
    this.getMoveControl().setWantedPosition(this.getX(),this.naturalSurface()+minimum+0.25D,
        this.getZ(),0.5D);
    // Move through the normal collision resolver in small steps. A navigation
    // goal can keep writing a ground-level vertical input while waking, so a
    // velocity-only correction gets overwritten before it changes position.
    this.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(0.0D,lift,0.0D));
   }
  }
 }
 @Override public void tick(){
  super.tick();
  if(isDefeated()){this.setNoGravity(true);return;}
  // The superclass has restored the awake sitting anchor. Night landing
  // must not re-enable gravity or add descent after that position lock.
  if(this.isOrderedToSit()&&!this.isSleeping()&&!this.isNightResting()&&this.isFlyingSpecies()){
   this.setNoGravity(true);this.setDeltaMovement(0,0,0);this.fallDistance=0;return;
  }
  this.updateLocomotion();
  if(!this.isFlyingSpecies() && !this.wantsNaturalLanding()){return;}
  if(!this.level().isClientSide()){
   this.recoveryTickSamples++;
   if(this.naturalCycle().phase()==BehaviorCycle.Phase.AIR||this.naturalCycle().phase()==BehaviorCycle.Phase.TAKEOFF)this.recoveryAirPhaseSamples++;
   if(this.naturalBehaviorActive())this.recoveryNaturalActiveSamples++;
   if(!this.isSleeping()&&!this.isNightResting())this.recoveryAwakeSamples++;
   if(this.getTarget()==null)this.recoveryTargetFreeSamples++;
   if(!this.naturalCycle().landing())this.recoveryNotLandingSamples++;
   if(this.getY()-this.naturalSurface()<this.flightMinimum())this.recoveryBelowMinimumSamples++;
  }
  boolean alakazamCycle=this.getSpeciesSlug().equals("alakazam")&&this.naturalBehaviorActive()
      &&(this.naturalCycle().phase()==BehaviorCycle.Phase.TAKEOFF||this.naturalCycle().phase()==BehaviorCycle.Phase.AIR
      ||this.naturalCycle().phase()==BehaviorCycle.Phase.LANDING);
  if(alakazamCycle){this.setNoGravity(true);this.fallDistance=0;return;}
  if(this.getSpeciesSlug().equals("alakazam")&&this.naturalCycle().phase()==BehaviorCycle.Phase.LAND
      &&this.naturalBehaviorActive()){
   // The generic flyer tick below reasserts no-gravity after locomotion has
   // selected the ground controller. Keep the landed natural-cycle phase
   // grounded so GroundWander can run and the next three-minute timer starts.
   this.setNoGravity(false);this.fallDistance=0;return;
  }
  boolean sleeping=this.commandLanding()||this.isSleeping()||this.isNightResting()||this.naturalCycle().landing();
  // Hover safely until a dry landing path is available; follow that path
  // instead of dropping blindly into water, lava, or an obstructed column.
  if(sleeping){
  // Gravity is synchronized by the server. The client has no active landing
  // navigation and must not override that decision during interpolation.
  if(this.level().isClientSide()){this.fallDistance=0;return;}
  double support=this.naturalSurface();
  net.minecraft.core.BlockPos feet=net.minecraft.core.BlockPos.containing(this.getX(),support,this.getZ());
  boolean safe=WaterMovementGoal.safeLandingBelow(this)&&!NaturalMovementGoals.nightWaterSetbackRequired(this);
  // Keep hovering while the column is unsafe, even if the entity touched the
  // bottom of water. The rest goal can then move it toward a dry landing.
  // Gravity starts the gradual descent only inside a collision-safe column.
  this.setNoGravity(!safe);
  if(!safe && this.getNavigation().isDone())
   this.setDeltaMovement(this.getDeltaMovement().x*.6D,0,this.getDeltaMovement().z*.6D);
  // Ground navigation can finish while a small fixed-height floater is still
  // fractionally above its support. Keep the sleep landing state authoritative
  // and carry it through the final descent instead of letting the move control
  // hold it at the edge of its altitude band.
  if(safe&&this.wantsNaturalLanding()&&!this.onGround())
   this.setDeltaMovement(this.getDeltaMovement().x,Math.min(this.getDeltaMovement().y,-0.08D),this.getDeltaMovement().z);
  this.fallDistance=0;return;
  }
  this.setNoGravity(true);
  if(!this.level().isClientSide()){
   double surface=this.naturalSurface();
   double altitude=this.getY()-surface;
   // Correct only excursions outside the natural band; normal navigation remains
   // responsible for smooth altitude changes and collision avoidance.
   boolean combat=this.getTarget()!=null&&this.getTarget().isAlive();
   if(combat&&altitude<combatFlightHeight()){
    // Combat altitude takes precedence over the species' patrol altitude;
    // low floaters keep their approved height instead of being raised.
    double lift=net.minecraft.util.Mth.clamp((combatFlightHeight()-altitude)*0.1D,0.02D,0.10D);
    this.setDeltaMovement(this.getDeltaMovement().x,Math.max(this.getDeltaMovement().y,lift),this.getDeltaMovement().z);
   }else if(!this.fixedFloater()&&!combat&&!this.followingObstacle()
       &&(this.naturalBehaviorActive()||this.isFollowingOwner())
       &&(this.isFollowingOwner()?altitude>this.followAltitude()+0.08D
           ||altitude<this.followAltitude()-0.08D:altitude<this.flightMinimum()||altitude>this.flightMaximum())){
    // Companions stay at their species' lowest natural follow height. Free
    // flyers still use the midpoint of their normal patrol band.
    double desired=surface+(this.isFollowingOwner()?this.followAltitude()
        :(this.flightMinimum()+this.flightMaximum())*0.5D);
    double correction=net.minecraft.util.Mth.clamp((desired-this.getY())*0.025D-this.getDeltaMovement().y*0.15D,-0.08D,0.08D);
    this.setDeltaMovement(this.getDeltaMovement().x,
        net.minecraft.util.Mth.clamp(this.getDeltaMovement().y+correction,-0.12D,0.12D),this.getDeltaMovement().z);
   }
   if(!combat&&this.shouldRecoverNaturalFlight()
       &&(this.naturalCycle().phase()==BehaviorCycle.Phase.AIR||this.naturalCycle().phase()==BehaviorCycle.Phase.TAKEOFF)
       &&altitude<this.flightMinimum()){
    double lift=net.minecraft.util.Mth.clamp((this.flightMinimum()-altitude)*0.1D,0.04D,0.12D);
    // Apply the small takeoff correction after all goals have ticked. Keep it
    // collision checked and capped at 0.12 blocks per tick so it stays smooth.
    this.flightRecoveryAttempts++;
    var liftedBox=this.getBoundingBox().move(0.0D,lift,0.0D);
    if(this.level().noCollision(this,liftedBox)){
     this.setPos(this.getX(),this.getY()+lift,this.getZ());
     this.flightRecoveryMoves++;
    }
   }

  }
  this.fallDistance=0;
 }
 public int flightRecoveryAttemptsForValidation(){return this.flightRecoveryAttempts;}
 public int flightRecoveryMovesForValidation(){return this.flightRecoveryMoves;}
 public String flightRecoverySamplesForValidation(){return this.recoveryTickSamples+"/"+this.recoveryAirPhaseSamples+"/"+this.recoveryNaturalActiveSamples+"/"+this.recoveryAwakeSamples+"/"+this.recoveryTargetFreeSamples+"/"+this.recoveryNotLandingSamples+"/"+this.recoveryBelowMinimumSamples;}
 @Override public boolean causeFallDamage(double distance,float multiplier,DamageSource source){return this.isFlyingSpecies()||this.wantsNaturalLanding()?false:super.causeFallDamage(distance,multiplier,source);}
}
