package br.com.petrickfaria.minemon.entity;

import br.com.petrickfaria.minemon.config.MinemonConfig;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.AgeableMob;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import br.com.petrickfaria.minemon.item.PokemonTreatItem;
import br.com.petrickfaria.minemon.item.PokeballItem;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.item.PokemonBallLedger;
import br.com.petrickfaria.minemon.pokec.ActivePokemonData;
import br.com.petrickfaria.minemon.pokec.PokemonTreatTypes;
import br.com.petrickfaria.minemon.pokec.PokemonBreeding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import java.util.UUID;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.object.PlayState;
import software.bernie.geckolib.animation.state.AnimationTest;
import software.bernie.geckolib.util.GeckoLibUtil;


/** Shared wolf-like companion behavior. This first registered species is the integration fixture. */
public class MinemonCreature extends TamableAnimal implements GeoEntity {
    private static final EntityDataAccessor<Boolean> DEFEATED = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WILD_ENCOUNTER = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WILD_ENCOUNTER_DOWNED = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> WILD_ENCOUNTER_OWNER = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.STRING);
    private boolean aiBeforeDefeat;
    private final DefeatedRest defeatedRest=new DefeatedRest(this);
    private boolean defeatTargetsCleared;
    private int successfulMeleeAttacks;
    private static final EntityDataAccessor<Integer> RANGED_CHARGES=SynchedEntityData.defineId(MinemonCreature.class,EntityDataSerializers.INT);
    private final CombatCharges rangedCharges=new CombatCharges();
    public int getRangedCharges(){return entityData.get(RANGED_CHARGES);}
    public CombatCharges rangedCharges(){return rangedCharges;}
    private long nextCombatTick;
    private int nearbyThreatScanTicks;
    private static final EntityDataAccessor<Boolean> SLEEPING = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ORDERED_SIT = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SIT_COMBAT_POSE = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FREE_MODE = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> NATURAL_FLIGHT = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> NATURAL_PHASE = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> NATURAL_SURFACE = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> NATURAL_LANDING = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> NIGHT_REST = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private net.minecraft.world.entity.ai.navigation.PathNavigation dryNavigation;
    private net.minecraft.world.entity.ai.navigation.PathNavigation escapeNavigation;
    private int nightCombatTicks,nightUnreachableTicks;
    private int wakeGraceTicks;
    private boolean nightRoutine;
    private BehaviorCycle naturalCycle;
    private int naturalStartDelay;
    private int smokeParticles;
    private net.minecraft.core.BlockPos surfaceColumn;
    private int surfaceTick;
    private double cachedSurface;
    private static final EntityDataAccessor<Boolean> FOLLOWING = SynchedEntityData.defineId(MinemonCreature.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FOLLOWING_RUN = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPONTANEOUS_RUN = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SHINY = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> TEXTURE_FORM = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> ROCKET_SPECIAL = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> POKEMON_LEVEL = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POKEMON_XP = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POKEMON_XP_TO_NEXT = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> POKEMON_RARITY = SynchedEntityData.defineId(MinemonCreature.class, EntityDataSerializers.STRING);
    private static final Identifier SPONTANEOUS_RUN_SPEED_ID = Identifier.fromNamespaceAndPath("minemon_gen1","spontaneous_run");
    private static final AttributeModifier SPONTANEOUS_RUN_SPEED = new AttributeModifier(
            SPONTANEOUS_RUN_SPEED_ID, 0.55D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final int WILD_AGGRESSION_DURATION_TICKS = 20 * 20;
    private static final int WILD_MAX_CHASE_DISTANCE = 24;
    private static final int WILD_UNREACHABLE_LIMIT_TICKS = 20 * 5;
    private final AnimatableInstanceCache animationFactory = GeckoLibUtil.createInstanceCache(this);
    private int wildAggressionTicks;
    private static final java.util.Set<String> NON_BREEDABLE_SPECIES = java.util.Set.of("articuno", "zapdos", "moltres", "mewtwo", "mew", "lugia", "hooh", "raikou", "entei", "suicune", "celebi");
    private int wildUnreachableTicks;
    private int blinkCooldownTicks;
    private boolean blinkPending;
    private int blinkTicksRemaining;
    private int blinkEventsForValidation;
    private int lastBlinkIntervalForValidation;
    private int attackAnimationTicks;
    private int chanseyCooldownTicks;
    private int chanseyScanDelay;
    private int attackSequence;
    private int playedAttackSequence;
    private boolean loadingPokemonData;
    private double sitAnchorX = Double.NaN;
    private double sitAnchorY = Double.NaN;
    private double sitAnchorZ = Double.NaN;
    private int naturalHealTicks = 1200;
    private UUID playerFocusTarget;
    private int focusOutsidePerceptionTicks;
    private boolean resumeSleepingAfterFocus;
    private boolean resumeNightRestAfterFocus;
    private boolean resumeSitAfterFocus;
    private double aquaticSleepY=Double.NaN;
    public double aquaticSleepY() { return aquaticSleepY; }
    private int spontaneousRunTicks;
    private int spontaneousRunCooldown = 50 + this.getRandom().nextInt(100);
    private int spontaneousRunCount;
    private int customSoundTicks;
    private boolean customSoundDayActive;
    private boolean checkRestAfterFirstTick;
    private final RandomSource customSoundRandom = RandomSource.create();
    // Client-only diagnostic sample used by the automated locomotion smoke test.
    private String selectedAnimationForValidation;
    private boolean pokecPreview;
    private String selectedTailFlameAnimationForValidation;

    public MinemonCreature(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        if(!this.isAquaticSpecies())this.lookControl=new net.minecraft.world.entity.ai.control.LookControl(this){
            @Override public void tick(){float pitch=MinemonCreature.this.getXRot();super.tick();if(MinemonCreature.this.isInWater()&&!MinemonCreature.this.getNavigation().isDone())MinemonCreature.this.setXRot(pitch);}
            @Override protected boolean resetXRotOnTick(){return !MinemonCreature.this.isInWater()||MinemonCreature.this.getNavigation().isDone();}
        };
        this.naturalCycle = new BehaviorCycle(SpeciesBehaviorProfiles.profile(this.getSpeciesSlug()), this.getSpeciesSlug(),
                new java.util.Random(this.getRandom().nextLong()));
        this.naturalStartDelay=this.getRandom().nextInt(30);
        this.entityData.set(POKEMON_RARITY, br.com.petrickfaria.minemon.pokec.PokecEconomy.get().rarity(this.getSpeciesSlug()));
        this.refreshPokemonXpThreshold();
        this.refreshPokemonAttributes(0); this.setHealth(this.getMaxHealth());
        if(!this.isAquaticSpecies()&&!this.canUseFlightNavigation()){
            this.moveControl=new WaterAwareMoveControl(this);
            this.dryNavigation=this.navigation;this.escapeNavigation=new EscapeNavigation(this,level);
        }

        this.blinkCooldownTicks = GhostLineAnimationRules.nextBlinkInterval(this.getSpeciesSlug(),this.getRandom());
    }

    @Override public void travel(net.minecraft.world.phys.Vec3 input){
        if(!this.level().isClientSide()&&!this.isAquaticSpecies()&&!this.canUseFlightNavigation())
            this.setNoGravity(this.isInWater());
        if (isDefeated() || this.isOrderedToSit() && !(isNightResting()&&getSpeciesSlug().equals("gyarados"))) {
            input=net.minecraft.world.phys.Vec3.ZERO;
            this.setSpeed(0); this.setXxa(0); this.setYya(0); this.setZza(0); this.setJumping(false);
        }
        super.travel(input);
    }

    public String getSpeciesSlug() {
        net.minecraft.resources.Identifier key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(this.getType());
        return key == null ? "bulbasaur" : key.getPath();
    }

    /**
     * Evolution implementations must call this on the old, owned entity after creating
     * its next stage. PokéC verifies ownership and the declared species edge on the server.
     */
    public void notifyPokecEvolution(String evolvedSpeciesSlug) {
        br.com.petrickfaria.minemon.pokec.PokecTransactions.onOwnedEvolution(this,evolvedSpeciesSlug);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, PokemonProgression.healthForRarity("common",1))
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, PokemonProgression.damageForRarity("common",1))
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    public static AttributeSupplier.Builder createAttributes(SpeciesDefinitions.Definition d) {
        return createAttributes().add(Attributes.FOLLOW_RANGE,SpeciesBehaviorProfiles.waterCapable(d.slug())?128.0D:24.0D).add(Attributes.MAX_HEALTH,PokemonProgression.healthForRarity(br.com.petrickfaria.minemon.pokec.PokecEconomy.get().rarity(d.slug()),1)).add(Attributes.ATTACK_DAMAGE,PokemonProgression.damageForRarity(br.com.petrickfaria.minemon.pokec.PokecEconomy.get().rarity(d.slug()),1)).add(Attributes.MOVEMENT_SPEED,d.speed()).add(Attributes.FLYING_SPEED,0.4D);
    }

    @Override public void tame(Player player){
        super.tame(player);
        AttributeInstance followRange=getAttribute(Attributes.FOLLOW_RANGE);
        if(followRange!=null)followRange.setBaseValue(perceptionRange());
        if (!level().isClientSide()) br.com.petrickfaria.minemon.pokec.ActivePokemonData.register(this);
    }
    private boolean canUseFlightNavigation() {
        return SpeciesBehaviorProfiles.canFly(getSpeciesSlug()) || SpeciesDefinitions.get(getSpeciesSlug()).hasFlyingForm();
    }
    private boolean isFlyingForm() {
        var base = SpeciesDefinitions.get(getSpeciesSlug());
        var form = base.modelForms().get(textureForm());
        return form != null && form.mode().equals("air");
    }
    private boolean landsForNightRest() {
        return isFlyingForm() || SpeciesBehaviorProfiles.landsForNightRest(getSpeciesSlug());
    }
    private SpeciesBehaviorProfiles.Profile locomotionProfile() {
        return isFlyingForm() ? SpeciesBehaviorProfiles.Profile.FLYER : SpeciesBehaviorProfiles.profile(getSpeciesSlug());
    }
    public boolean isFlyingSpecies() { return (isFlyingForm() || SpeciesBehaviorProfiles.isAirborne(this.getSpeciesSlug()))
            &&!(this.isNightResting()&&landsForNightRest())
            ||this.entityData.get(NATURAL_FLIGHT)&&!this.wantsNaturalLanding(); }
    public boolean isAquaticSpecies() { return SpeciesBehaviorProfiles.waterCapable(this.getSpeciesSlug()); }
    public boolean isFollowingOwner(){return entityData.get(FOLLOWING);}
    void setFollowingOwner(boolean value){entityData.set(FOLLOWING,value);}
    public double followAltitude(){return new BehaviorCycle(locomotionProfile(),getSpeciesSlug()).minimumAltitude();}
    public double flightMinimum(){return isFollowingOwner()?followAltitude():naturalCycle.minimumAltitude();}
    public double flightMaximum(){return isFollowingOwner()?followAltitude():naturalCycle.maximumAltitude();}
    public double combatFlightHeight(){
        double naturalHeight=Math.max(0.0D,this.followAltitude());
        // Low floaters retain their approved natural position. Other flying
        // species hold a 1.5-block combat band above the supporting surface.
        return naturalHeight<=1.0D?naturalHeight:1.5D;
    }
    void setFollowingRun(boolean value) { this.entityData.set(FOLLOWING_RUN, value); }
    public boolean isFollowingRun() { return this.entityData.get(FOLLOWING_RUN); }
    public boolean isSpontaneouslyRunning() { return this.entityData.get(SPONTANEOUS_RUN); }
    public void setSpontaneousRunForValidation(boolean running) {
        if (Boolean.getBoolean("minemon.clientSmokeTest") && !this.level().isClientSide()
                && (!this.isFlyingSpecies() || this.getSpeciesSlug().equals("geodude")) && !SpeciesBehaviorProfiles.isAquatic(this.getSpeciesSlug())) {
            this.entityData.set(SPONTANEOUS_RUN, running);
            this.spontaneousRunTicks = running ? 100 : 0;
        }
    }

    @Override public boolean isOrderedToSit() { return this.entityData.get(ORDERED_SIT); }
    public boolean isFreeMode() { return this.entityData.get(FREE_MODE); }
    /** Existing ten-block natural-activity band around the trainer. */
    static final double NATURAL_OWNER_DISTANCE_SQR = 100.0D;
    static final double FREE_RETURN_RELEASE_DISTANCE_SQR = 81.0D;
    /** A submerged companion shares the trainer's shore region, not their air height. */
    public double freeOwnerDistanceSqr(LivingEntity owner) {
        return isAquaticSpecies() && isInWater()
                ? horizontalDistanceToSqr(owner.getX(),owner.getZ()) : distanceToSqr(owner);
    }
    public double navigationRange() {
        return !isTame() || isFreeMode()
                ? (isAquaticSpecies() ? 128.0D : 24.0D) : perceptionRange();
    }
    void wakeForFreeReturn() {
        if (!isFreeMode()) return;
        nightRoutine=false;
        entityData.set(NIGHT_REST,false);
        setSleeping(false);
        syncNaturalState();
    }
    boolean needsFreeReturn() {
        LivingEntity owner=getOwner();
        return isFreeMode()&&owner!=null&&owner.isAlive()&&!owner.isSpectator()&&owner.level()==level()
                &&freeOwnerDistanceSqr(owner)>NATURAL_OWNER_DISTANCE_SQR&&!isDefeated()&&!isOrderedToSit()
                &&!isPassenger()&&getTarget()==null;
    }
    /** Configured Pokémon damage before target-side Minecraft mitigation. */
    public double pokemonAttackDamage() {
        return PokemonProgression.damageForRarity(this.getPokemonRarity(), this.getPokemonLevel());
    }
    public void setFreeMode(boolean free) {
        if (free == isFreeMode()) return;
        if (free && isOrderedToSit()) setOrderedToSit(false);
        entityData.set(FREE_MODE, free);
        if (free) {
            setFollowingOwner(false);
            playerFocusTarget = null;
            setTarget(null);
            getNavigation().stop();
            setSleeping(false);
            entityData.set(NIGHT_REST, false);
        }
        if (!level().isClientSide() && !loadingPokemonData) br.com.petrickfaria.minemon.pokec.ActivePokemonData.updateSnapshot(this);
    }
    /** Applies a server-authorized team manager command and persists through ordinary entity NBT. */
    public void applyManagedBehavior(String behavior) {
        if (level().isClientSide() || !isTame() || isDefeated()) return;
        switch (behavior) {
            case "sit" -> setOrderedToSit(true);
            case "free" -> {
                // Reapplying a persisted command must not stop a route or wake a sleeper.
                if (!isFreeMode()) { setOrderedToSit(false); setFreeMode(true); }
            }
            case "follow" -> {
                setOrderedToSit(false); setFreeMode(false); setFollowingOwner(true);
                nightRoutine=false; entityData.set(NIGHT_REST,false);
                if(isSleeping())setSleeping(false);
                syncNaturalState();
                getNavigation().stop();
                if(!loadingPokemonData)br.com.petrickfaria.minemon.pokec.ActivePokemonData.updateSnapshot(this);
            }
            default -> { }
        }
    }
    @Override public void setOrderedToSit(boolean orderedToSit) {
        boolean wasOrderedToSit=isOrderedToSit();
        // Chunk registration and team-menu refreshes may repeat this command.
        // They must not wake or lift an already seated night sleeper.
        if(orderedToSit&&wasOrderedToSit)return;
        super.setOrderedToSit(orderedToSit);
        this.entityData.set(ORDERED_SIT, orderedToSit);
        if (orderedToSit) {
            this.entityData.set(FREE_MODE, false);
            setFollowingOwner(false);
        }
        if (orderedToSit) {
            sitAnchorX = getX(); sitAnchorY = getY(); sitAnchorZ = getZ();
            if(isFlyingSpecies()){
                double hoverY=naturalSurface()+Math.min(1.0D,Math.max(0.0D,naturalCycle.minimumAltitude()));
                var destination=getBoundingBox().move(0.0D,hoverY-getY(),0.0D);
                if(level().noCollision(this,destination)){sitAnchorY=hoverY;setPos(getX(),hoverY,getZ());}
                setNoGravity(true);
            }
            this.setSleeping(false); this.entityData.set(NIGHT_REST, false); this.nightRoutine=false;
            this.getNavigation().stop(); this.stopSpontaneousRun(); this.setFollowingRun(false);
            this.getMoveControl().setWantedPosition(this.getX(),this.getY(),this.getZ(),0);
            this.setSpeed(0); this.setXxa(0); this.setYya(0); this.setZza(0); this.setJumping(false);
            this.setDeltaMovement(0,0,0);
        } else {
            sitAnchorX = sitAnchorY = sitAnchorZ = Double.NaN;
            if(wasOrderedToSit&&isTame()){
                setFollowingOwner(true);
                playerFocusTarget=null;
                resumeSitAfterFocus=false;resumeSleepingAfterFocus=false;resumeNightRestAfterFocus=false;
                setTarget(null);
            }
            if(isSleeping()||isNightResting()){
                nightRoutine=false;entityData.set(NIGHT_REST,false);setSleeping(false);
                setTarget(null);getNavigation().stop();
            }
        }
        if (!level().isClientSide() && !loadingPokemonData) br.com.petrickfaria.minemon.pokec.ActivePokemonData.updateSnapshot(this);
    }

    @Override public void snapTo(double x, double y, double z, float yaw, float pitch) {
        super.snapTo(x, y, z, yaw, pitch);
        if (isOrderedToSit() && !loadingPokemonData) {
            // Teleports, including a Pokéball release, establish the new stay point.
            sitAnchorX = x; sitAnchorY = y; sitAnchorZ = z;
        }
    }

    public boolean isSleeping() { return this.entityData.get(SLEEPING); }
    public boolean isAttackAnimationActive() { return this.attackAnimationTicks > 0; }
    public int blinkEventsForValidation() { return blinkEventsForValidation; }
    public boolean isBlinkingForRender() { return blinkTicksRemaining>0; }
    public int lastBlinkIntervalForValidation() { return lastBlinkIntervalForValidation; }
    public void setSleeping(boolean sleeping) {
        if(isDefeated())sleeping=true;
        if (!sleeping) this.aquaticSleepY=Double.NaN;
        this.entityData.set(SLEEPING, sleeping);
        if (sleeping) {
            this.getNavigation().stop(); this.setTarget(null); this.stopSpontaneousRun();
            if (this instanceof MinemonFlyingCreature) this.setNoGravity(isFlyingForm() || SpeciesBehaviorProfiles.isAirborne(this.getSpeciesSlug()));
        } else if (this instanceof MinemonFlyingCreature) {
            this.setNoGravity(true);
        }
    }

    public boolean isShiny() { return this.entityData.get(SHINY); }
    public void setShiny(boolean shiny) { this.entityData.set(SHINY, shiny); }
    public String textureForm() { return entityData.get(TEXTURE_FORM); }
    public SpeciesDefinitions.Definition appearance() {
        return SpeciesDefinitions.appearance(getSpeciesSlug(), textureForm());
    }
    public void setTextureForm(String form) {
        var definition = SpeciesDefinitions.get(getSpeciesSlug());
        boolean supported = definition.textureForms().containsKey(form) || definition.modelForms().containsKey(form);
        entityData.set(TEXTURE_FORM, supported ? form : "");
    }

    /** The server changes the form in place, so ownership and the active slot stay attached to this UUID. */
    public boolean cycleOwnedModelForm(ServerPlayer owner) {
        if (level().isClientSide() || !isOwnedBy(owner) || !isAlive() || isDefeated() || isPassenger() || isVehicle())
            return false;
        var base = SpeciesDefinitions.get(getSpeciesSlug());
        if (base.modelForms().isEmpty()) return false;
        String next = base.nextModelForm(textureForm());
        var form = base.modelForms().getOrDefault(next, base);
        var bounds = formDimensions(form).scale(getScale()).makeBoundingBox(position());
        if (!level().noCollision(this, bounds)) {
            owner.displayClientMessage(net.minecraft.network.chat.Component.translatableWithFallback(
                    "message.minemon.form_no_space", "Não há espaço para esta forma."), true);
            return false;
        }
        getNavigation().stop();
        setTextureForm(next);
        br.com.petrickfaria.minemon.pokec.ActivePokemonData.updateSnapshot(this);
        return true;
    }

    @Override protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        var base = SpeciesDefinitions.get(getSpeciesSlug());
        var form = base.modelForms().get(textureForm());
        return form == null ? super.getDefaultDimensions(pose) : formDimensions(form);
    }

    private net.minecraft.world.entity.EntityDimensions formDimensions(SpeciesDefinitions.Definition form) {
        return net.minecraft.world.entity.EntityDimensions.scalable(form.width(), form.height()).scale(getAgeScale());
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (SLEEPING.equals(accessor) && this instanceof MinemonAquaticCreature aquatic) {
            // The flag can arrive between client ticks, before the ordinary
            // sleeping update clears the last swim waypoint's pitch.
            aquatic.alignSwimmingSleepPitch();
        }
        if (!TEXTURE_FORM.equals(accessor)) return;
        var base = SpeciesDefinitions.get(getSpeciesSlug());
        if (!base.modelForms().isEmpty()) refreshDimensions();
        if (this.naturalCycle != null && base.hasFlyingForm()) {
            this.naturalCycle = new BehaviorCycle(locomotionProfile(), getSpeciesSlug(),
                    new java.util.Random(getRandom().nextLong()));
            if (!level().isClientSide()) syncNaturalState();
        }
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RANGED_CHARGES,3);
        builder.define(DEFEATED, false);
        builder.define(WILD_ENCOUNTER, false);
        builder.define(WILD_ENCOUNTER_DOWNED, false);
        builder.define(WILD_ENCOUNTER_OWNER, "");
        builder.define(NIGHT_REST, false);
        builder.define(NATURAL_LANDING, false);
        builder.define(NATURAL_FLIGHT, false);
        builder.define(NATURAL_PHASE, -1);
        builder.define(NATURAL_SURFACE, SpeciesBehaviorProfiles.profile(this.getSpeciesSlug())==SpeciesBehaviorProfiles.Profile.AQUATIC_SURFACE);
        builder.define(SLEEPING, false);
        builder.define(ORDERED_SIT, false);
        builder.define(SIT_COMBAT_POSE, false);
        builder.define(FREE_MODE, false);
        builder.define(SPONTANEOUS_RUN, false);
        builder.define(FOLLOWING_RUN, false);
        builder.define(FOLLOWING,false);
        builder.define(ROCKET_SPECIAL, false);
        builder.define(SHINY, false);
        builder.define(TEXTURE_FORM, "");
        builder.define(POKEMON_LEVEL, 1);
        builder.define(POKEMON_XP, 0);
        builder.define(POKEMON_XP_TO_NEXT, 5);
        builder.define(POKEMON_RARITY, "common");
    }

    @Override public void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("MinemonDefeated",isDefeated());
        if (isShiny()) tag.putBoolean("MinemonShiny", true);
        if (!textureForm().isEmpty()) tag.putString("MinemonTextureForm", textureForm());
        tag.putBoolean("MinemonAiBeforeDefeat",aiBeforeDefeat);
        rangedCharges.save(tag);
        tag.putInt("MinemonMeleeSequence",successfulMeleeAttacks);
        tag.putInt("MinemonCombatCooldown",(int)Math.max(0,nextCombatTick-level().getGameTime()));
        tag.putInt("MinemonPokemonLevel", this.getPokemonLevel());
        tag.putInt("MinemonPokemonExperience", this.getPokemonExperience()); // Legacy whole-XP value for older builds.
        tag.putInt("MinemonPokemonExperienceHalfUnits", this.getPokemonExperienceHalfUnits());
        if (isOrderedToSit()) {
            tag.putDouble("MinemonSitAnchorX", Double.isFinite(sitAnchorX) ? sitAnchorX : getX());
            tag.putDouble("MinemonSitAnchorY", Double.isFinite(sitAnchorY) ? sitAnchorY : getY());
            tag.putDouble("MinemonSitAnchorZ", Double.isFinite(sitAnchorZ) ? sitAnchorZ : getZ());
        }
        tag.putInt("MinemonNaturalHealTicks", naturalHealTicks);
        tag.putInt("MinemonChanseyCooldownTicks", this.chanseyCooldownTicks);
        tag.putBoolean("MinemonRocketSpecial", this.isRocketSpecial());
        if (this.getPersistentData().read("RocketVillager", net.minecraft.core.UUIDUtil.CODEC).isPresent())
            tag.store("MinemonRocketVillager", net.minecraft.core.UUIDUtil.CODEC, this.getPersistentData().read("RocketVillager", net.minecraft.core.UUIDUtil.CODEC).orElse(null));
        tag.putBoolean("MinemonSleeping", this.isSleeping());
        tag.putBoolean("MinemonFreeMode", this.isFreeMode());
        tag.putBoolean("NightRoutine",this.nightRoutine);
        if(Double.isFinite(this.aquaticSleepY))tag.putDouble("AquaticSleepAnchorY",this.aquaticSleepY);
        tag.putInt("WakeGraceTicks",this.wakeGraceTicks);
        tag.putInt("NaturalBehaviorStartDelay",this.naturalStartDelay);
        this.naturalCycle.save(tag);
        tag.putInt("MinemonCustomSoundTicks", this.customSoundTicks);
        tag.putBoolean("MinemonCustomSoundDayActive", this.customSoundDayActive);
    }

    @Override public void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput tag) {
        super.readAdditionalSaveData(tag);
        // Only bridge Minemon's own persistent fields on the first Forge load.
        // Modern saves deliberately omit ForgeData, including after a reset.
        tag.read("ForgeData", CompoundTag.CODEC).ifPresent(legacy -> {
            CompoundTag current = getPersistentData();
            for (String key : legacy.keySet()) {
                if ((key.startsWith("Minemon") || key.equals("RocketVillager")) && !current.contains(key))
                    current.put(key, legacy.get(key).copy());
            }
        });
        this.entityData.set(ORDERED_SIT, super.isOrderedToSit());
        this.setShiny(tag.getBooleanOr("MinemonShiny", false));
        setTextureForm(tag.getStringOr("MinemonTextureForm", ""));
        this.entityData.set(FREE_MODE, tag.getBooleanOr("MinemonFreeMode", false));
        this.loadingPokemonData=true;
        this.entityData.set(DEFEATED,tag.getBooleanOr("MinemonDefeated", false));
        this.entityData.set(WILD_ENCOUNTER, this.getPersistentData().getBooleanOr("MinemonWildEncounter", false));
        this.entityData.set(WILD_ENCOUNTER_DOWNED, this.getPersistentData().getStringOr("MinemonEncounterState", "").equals("downed"));
        this.entityData.set(WILD_ENCOUNTER_OWNER, this.getPersistentData().read("MinemonEncounterOwner", net.minecraft.core.UUIDUtil.CODEC).isPresent()                ? this.getPersistentData().read("MinemonEncounterOwner", net.minecraft.core.UUIDUtil.CODEC).orElse(null).toString() : "");
        this.aiBeforeDefeat=tag.getBooleanOr("MinemonAiBeforeDefeat", false);
        rangedCharges.load(tag);entityData.set(RANGED_CHARGES,rangedCharges.charges());
        this.successfulMeleeAttacks=Math.max(0,Math.min(4,tag.getIntOr("MinemonMeleeSequence", 0)));
        this.nextCombatTick=level().getGameTime()+Math.max(0,tag.getIntOr("MinemonCombatCooldown", 0));
        this.setRocketSpecial(tag.getBooleanOr("MinemonRocketSpecial", false));
        int savedHalfUnits = tag.keySet().contains("MinemonPokemonExperienceHalfUnits")
                ? Math.max(0, tag.getIntOr("MinemonPokemonExperienceHalfUnits", 0))
                : (int)Math.min(Integer.MAX_VALUE, (long)Math.max(0, tag.getIntOr("MinemonPokemonExperience", 0)) * 2L);
        this.setPokemonProgressHalfUnits(tag.keySet().contains("MinemonPokemonLevel") ? tag.getIntOr("MinemonPokemonLevel", 0) : 1,
                savedHalfUnits);
        this.entityData.set(POKEMON_RARITY, br.com.petrickfaria.minemon.pokec.PokecEconomy.get().rarity(this.getSpeciesSlug()));
        this.refreshPokemonXpThreshold();
        this.chanseyCooldownTicks = Math.max(0, tag.getIntOr("MinemonChanseyCooldownTicks", 0));
        this.naturalHealTicks = tag.keySet().contains("MinemonNaturalHealTicks")
                ? Math.max(1, Math.min(1200, tag.getIntOr("MinemonNaturalHealTicks", 0))) : 1200;
        this.setRocketSpecial(tag.getBooleanOr("MinemonRocketSpecial", false));
        if (tag.read("MinemonRocketVillager", net.minecraft.core.UUIDUtil.CODEC).isPresent()) this.getPersistentData().store("RocketVillager", net.minecraft.core.UUIDUtil.CODEC, tag.read("MinemonRocketVillager", net.minecraft.core.UUIDUtil.CODEC).orElse(null));
        this.setSleeping(tag.getBooleanOr("MinemonSleeping", false));
        this.nightRoutine=tag.getBooleanOr("NightRoutine", false);
        // On a fresh load isInWater has not been populated yet. Do not treat
        // the empty first-tick fluid cache as a reason to wake a submerged mob.
        checkRestAfterFirstTick = this.isSleeping() && this.nightRoutine && isAquaticSpecies();
        if (checkRestAfterFirstTick) this.entityData.set(NIGHT_REST, true);
        this.wakeGraceTicks=tag.getIntOr("WakeGraceTicks", 0);
        if(tag.keySet().contains("NaturalBehaviorStartDelay"))this.naturalStartDelay=Math.max(0,Math.min(29,tag.getIntOr("NaturalBehaviorStartDelay", 0)));
        this.naturalCycle.restore(tag);
        if (tag.keySet().contains("MinemonCustomSoundTicks")) {
            this.customSoundTicks = Math.max(0, Math.min(6000, tag.getIntOr("MinemonCustomSoundTicks", 0)));
            // Saves from before the day-only scheduler had a valid five-minute timer.
            this.customSoundDayActive = tag.keySet().contains("MinemonCustomSoundDayActive")
                    ? tag.getBooleanOr("MinemonCustomSoundDayActive", false) : this.customSoundTicks > 0;
        }
        this.aquaticSleepY=tag.keySet().contains("AquaticSleepAnchorY")?tag.getDoubleOr("AquaticSleepAnchorY", 0D):Double.NaN;
        if (isOrderedToSit()) {
            // A stored Pokémon may be released somewhere else; the old anchor
            // belongs to the previous world position and must not pull it back.
            sitAnchorX = getX(); sitAnchorY = getY(); sitAnchorZ = getZ();
        }
        this.refreshPokemonAttributes(0);
        if(tag.keySet().contains("Health"))this.setHealth(Math.min(this.getMaxHealth(),tag.getFloatOr("Health", 0F)));
        if(isDefeated()){setNoAi(true);setTarget(null);setSleeping(true);}
        this.loadingPokemonData=false;
        this.syncNaturalState();
    }

    public int getPokemonLevel() { return Math.max(1, this.entityData.get(POKEMON_LEVEL)); }
    /** Whole-XP compatibility accessor; use getPokemonExperienceHalfUnits for fractional precision. */
    public int getPokemonExperience() { return getPokemonExperienceHalfUnits() / 2; }
    public int getPokemonExperienceHalfUnits() { return Math.max(0, this.entityData.get(POKEMON_XP)); }
    public double getPokemonExperienceExact() { return getPokemonExperienceHalfUnits() / 2.0D; }
    public String getPokemonExperienceText() {
        int units = getPokemonExperienceHalfUnits();
        return (units % 2 == 0 ? Integer.toString(units / 2) : (units / 2) + ",5");
    }
    public String getPokemonRarity() { return this.entityData.get(POKEMON_RARITY); }
    public int getPokemonXpToNextLevel() { return Math.max(0, this.entityData.get(POKEMON_XP_TO_NEXT)); }
    public void setPokemonLevel(int level) { setPokemonProgress(level, 0); }
    public void setPokemonProgress(int level, int experience) {
        setPokemonProgressHalfUnits(level, (int)Math.min(Integer.MAX_VALUE, (long)Math.max(0, experience) * 2L));
    }
    public void setPokemonProgressHalfUnits(int level, int experienceHalfUnits) {
        int oldLevel=this.getPokemonLevel();
        int boundedLevel = Math.max(1, Math.min(PokemonProgression.maxLevel(), level));
        this.entityData.set(POKEMON_LEVEL, boundedLevel);
        int needed = PokemonProgression.xpForNextLevel(boundedLevel, this.getSpeciesSlug());
        int nextLevelUnits = needed <= 0 ? 0 : needed * 2;
        this.entityData.set(POKEMON_XP, needed <= 0 ? 0 : Math.max(0, loadingPokemonData
                ? experienceHalfUnits : Math.min(nextLevelUnits - 1, experienceHalfUnits)));
        this.refreshPokemonXpThreshold();
        this.refreshPokemonAttributes(loadingPokemonData?0:Math.max(0,boundedLevel-oldLevel));
        if (!loadingPokemonData) br.com.petrickfaria.minemon.pokec.ActivePokemonData.updateSnapshot(this);
    }
    public int awardPokemonExperience(int amount) {
        if (amount <= 0) return 0;
        return awardPokemonExperienceHalfUnits((int)Math.min(Integer.MAX_VALUE, (long)amount * 2L)) / 2;
    }
    public int awardPokemonExperienceHalfUnits(int amountHalfUnits) {
        if (this.isDefeated() || amountHalfUnits <= 0 || !this.isTame() || this.level().isClientSide()) return 0;
        int oldLevel=this.getPokemonLevel();
        long pending = Math.min((long) amountHalfUnits, Integer.MAX_VALUE);
        while (pending > 0 && this.getPokemonLevel() < PokemonProgression.maxLevel()) {
            int need = PokemonProgression.xpForNextLevel(this.getPokemonLevel(), this.getSpeciesSlug()) * 2;
            int room = Math.max(0,need - this.getPokemonExperienceHalfUnits());
            int add = (int) Math.min(pending, room);
            this.entityData.set(POKEMON_XP, this.getPokemonExperienceHalfUnits() + add);
            pending -= add;
            if (this.getPokemonExperienceHalfUnits() >= need) {
                this.entityData.set(POKEMON_XP, this.getPokemonExperienceHalfUnits()-need);
                this.entityData.set(POKEMON_LEVEL, this.getPokemonLevel() + 1);
            }
        }
        this.refreshPokemonXpThreshold();
        this.refreshPokemonAttributes(Math.max(0,this.getPokemonLevel()-oldLevel));
        br.com.petrickfaria.minemon.pokec.ActivePokemonData.updateSnapshot(this);
        return amountHalfUnits - (int)pending;
    }
    private void refreshPokemonAttributes(int gainedLevels) {
        if(this.level().isClientSide())return;
        String rarity=br.com.petrickfaria.minemon.pokec.PokecEconomy.get().rarity(this.getSpeciesSlug());
        this.entityData.set(POKEMON_RARITY,rarity);
        float health=this.getHealth();
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(PokemonProgression.healthForRarity(rarity,this.getPokemonLevel()));
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(PokemonProgression.damageForRarity(rarity,this.getPokemonLevel()));
        AttributeInstance followRange=this.getAttribute(Attributes.FOLLOW_RANGE);
        if(followRange!=null)followRange.setBaseValue(navigationRange());
        this.setHealth(Math.min(this.getMaxHealth(),health));
    }
    private void refreshPokemonXpThreshold() {
        if (this.entityData == null) return;
        this.entityData.set(POKEMON_XP_TO_NEXT,
                PokemonProgression.xpForNextLevelForRarity(this.getPokemonLevel(), this.getPokemonRarity()));
    }
    public int chanseyCooldownTicksForValidation() { return this.chanseyCooldownTicks; }
    public void tryChanseyHealForValidation() { this.tickChanseyHealing(); }
    private void tickChanseyHealing() {
        if (this.level().isClientSide() || !"chansey".equals(this.getSpeciesSlug()) || !this.isTame()) return;
        if (this.chanseyCooldownTicks > 0) { this.chanseyCooldownTicks--; return; }
        if (this.chanseyScanDelay > 0) { this.chanseyScanDelay--; return; }
        this.chanseyScanDelay = 20;
        MinemonCreature target = this.level().getEntitiesOfClass(MinemonCreature.class,
                        this.getBoundingBox().inflate(10.0D), candidate -> candidate != this
                                && candidate.isAlive() && !candidate.isDefeated() && candidate.isTame()
                                && candidate.getHealth() < candidate.getMaxHealth()
                                && this.distanceToSqr(candidate) <= 100.0D)
                .stream().min(java.util.Comparator.comparingDouble(candidate ->
                        candidate.getHealth() / Math.max(1.0F, candidate.getMaxHealth()))).orElse(null);
        if (target == null) return;
        var current = target.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
        if (current != null && (current.getAmplifier() > 0 || current.getDuration() >= 200)) return;
        boolean applied = target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.REGENERATION, 200, 0), this);
        if (!applied) return;
        this.chanseyCooldownTicks = PokemonProgression.chanseyCooldownTicks(this.getPokemonLevel());
        if (this.level() instanceof ServerLevel serverLevel)
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
                    target.getX(), target.getY() + target.getBbHeight() + 0.25D, target.getZ(), 5,
                    0.25D, 0.2D, 0.25D, 0.0D);
    }
    public boolean isRocketSpecial() { return this.entityData.get(ROCKET_SPECIAL); }
    public void setRocketSpecial(boolean special) { this.entityData.set(ROCKET_SPECIAL, special); }
    public void setRocketVillager(UUID villager) { this.getPersistentData().store("RocketVillager", net.minecraft.core.UUIDUtil.CODEC, villager); }

    /** Combat, movement, rest, and animation state must never make an owned companion un-storable. */
    public UUID getOwnerUUID() {
        var owner = getOwnerReference();
        return owner == null ? null : owner.getUUID();
    }

    public void setOwnerUUID(UUID id) {
        setOwnerReference(id == null ? null : net.minecraft.world.entity.EntityReference.of(id));
    }

    public boolean canBeStoredInPokeball() {
        return (!this.isDeadOrDying() || this.isDefeated()) && !this.isPassenger();
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        if (!(partner instanceof MinemonCreature other)
                || !this.isTame() || !other.isTame()
                || this.getOwnerUUID() == null || !this.getOwnerUUID().equals(other.getOwnerUUID())
                || !isBreedingPermitted(this.getSpeciesSlug()) || !isBreedingPermitted(other.getSpeciesSlug())) return null;
        String initialForm = PokemonBreeding.chooseInitialForm(
                this.getSpeciesSlug(), other.getSpeciesSlug(), this.getRandom()::nextDouble);
        var babyType = br.com.petrickfaria.minemon.registry.ModEntities.SPECIES.get(initialForm);
        if (babyType == null) return null;
        MinemonCreature child = babyType.get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if (child != null) {
            child.setOwnerUUID(this.getOwnerUUID());
            child.setTame(true,true);
        }
        return child;
    }

    @Override
    public boolean canMate(Animal partner) {
        if (!(partner instanceof MinemonCreature other) || other == this) return false;
        UUID owner = this.getOwnerUUID();
        if (owner == null || !owner.equals(other.getOwnerUUID())) return false;
        if (!this.isTame() || !other.isTame()) return false;
        if (!isBreedingPermitted(this.getSpeciesSlug()) || !isBreedingPermitted(other.getSpeciesSlug())) return false;
        if (isBreedingBusy() || other.isBreedingBusy()) return false;
        if (!hasSafeBabyPosition((ServerLevel)this.level(), this) || !hasSafeBabyPosition((ServerLevel)other.level(), other)) return false;
        // Animal.canMate requires identical Java classes; aquatic Minemon use a subclass,
        // so reproduce its remaining age/love rules without excluding cross-class species.
        return !this.isBaby() && !other.isBaby()
                && this.getAge() == 0 && other.getAge() == 0
                && this.isInLove() && other.isInLove();
    }

    private boolean isBreedingBusy() {
        return this.isDefeated() || this.isSleeping() || this.isNightResting() || this.isOrderedToSit() || this.getTarget() != null || this.attackAnimationTicks > 0;
    }

    private static boolean isBreedingPermitted(String species) {
        return MinemonConfig.TREAT_BREEDING_ENABLED.get()
                && !NON_BREEDABLE_SPECIES.contains(species)
                && !MinemonConfig.TREAT_DISABLED_BREEDING_SPECIES.get().contains(species);
    }

    static boolean isUnsafeBabyBlock(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.LAVA)
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE);
    }

    private static boolean hasSafeBabyPosition(ServerLevel level, MinemonCreature parent) {
        double width = Math.max(0.2D, parent.getBbWidth() * 0.5D);
        double height = Math.max(0.2D, parent.getBbHeight() * 0.5D);
        BlockPos origin = parent.blockPosition();
        int[][] offsets = {{0,0},{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
        for (int[] offset : offsets) {
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos feet = origin.offset(offset[0], dy, offset[1]);
                BlockPos floor = feet.below();
                if (level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) continue;
                if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.above()).isEmpty()) continue;
                if (isUnsafeBabyBlock(level, floor) || isUnsafeBabyBlock(level, feet) || isUnsafeBabyBlock(level, feet.above())) continue;
                double x = feet.getX() + 0.5D, y = feet.getY(), z = feet.getZ() + 0.5D;
                AABB box = new AABB(x - width/2, y, z - width/2, x + width/2, y + height, z + width/2);
                if (level.getWorldBorder().isWithinBounds(box) && level.noCollision(box)) return true;
            }
        }
        return false;
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal partner) {
        if (!canMate(partner)) return;
        var event = new net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent(
                this, partner, getBreedOffspring(level, partner));
        if (net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event).isCanceled()) {
            setAge(6000);
            partner.setAge(6000);
            resetLove();
            partner.resetLove();
            return;
        }
        if (!(event.getChild() instanceof MinemonCreature child)) return;
        var owner = level.getPlayerByUUID(getOwnerUUID());
        if (BreedingEggBlockEntity.placeEgg(level, blockPosition(), child.getSpeciesSlug(), getOwnerUUID(),
                owner instanceof ServerPlayer trainer ? trainer : null) == null) return;
        child.setBaby(true);
        finalizeSpawnChildFromBreeding(level, partner, child);
        int cooldown = MinemonConfig.TREAT_BREEDING_COOLDOWN_TICKS.get();
        setAge(cooldown);
        partner.setAge(cooldown);
    }

    private void breedWithStoredPokemon(ServerPlayer trainer, ServerLevel level, ItemStack treat,
                                        PokemonTreatItem food, ItemStack ball) {
        UUID owner = trainer.getUUID();
        var roster = ActivePokemonData.get(level);
        if (trainer.isSpectator() || !isOwnedBy(trainer) || level.getEntity(getUUID()) != this
                || !roster.canActivate(owner, getUUID())) {
            breedingMessage(trainer, "active");
            return;
        }
        if (!isInLove() || !canPrepareForBreeding()) {
            breedingMessage(trainer, "prepare");
            return;
        }

        PokeballItem.countLegacyInventory(trainer);
        var stored = PokeballItem.readStoredEntity(ball);
        var ledger = PokemonBallLedger.get(level);
        if (ball.getCount() != 1 || stored == null || stored.identity() == null || !owner.equals(stored.owner())
                || getUUID().equals(stored.identity()) || ledger.isReleasing(stored.identity())) {
            breedingMessage(trainer, "partner");
            return;
        }
        var body = ledger.body(stored.identity(), stored.token(), level.getGameTime());
        if (body == null || body.read("Owner", net.minecraft.core.UUIDUtil.CODEC).filter(owner::equals).isEmpty()) {
            breedingMessage(trainer, "partner");
            return;
        }
        var id = Identifier.tryParse(body.getStringOr("id", ""));
        if (id == null || !id.getNamespace().equals(br.com.petrickfaria.minemon.Minemon.MOD_ID)
                || !ModEntities.SPECIES.containsKey(id.getPath()) || !isBreedingPermitted(id.getPath())) {
            breedingMessage(trainer, "partner");
            return;
        }
        String partner = id.getPath();
        float maxHealth = (float) PokemonProgression.healthForRarity(
                br.com.petrickfaria.minemon.pokec.PokecEconomy.get().rarity(partner),
                body.getIntOr("MinemonPokemonLevel", 1));
        if (body.getIntOr("Age", 0) != 0 || body.getBooleanOr("MinemonDefeated", false)
                || !(body.getFloatOr("Health", 0) >= maxHealth)) {
            breedingMessage(trainer, "partner_unready");
            return;
        }
        if (!PokemonTreatTypes.accepts(partner, food.getTreatType().pokemonType())) {
            breedingMessage(trainer, "treat");
            return;
        }
        if (!ActivePokemonData.hasCapacity(trainer)) {
            trainer.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.minemon.capture_capacity"), true);
            return;
        }

        String species = PokemonBreeding.chooseInitialForm(getSpeciesSlug(), partner, getRandom()::nextDouble);
        var egg = BreedingEggBlockEntity.placeEgg(level, blockPosition(), species, owner, trainer);
        if (egg == null) {
            breedingMessage(trainer, "space");
            return;
        }
        int cooldown = MinemonConfig.TREAT_BREEDING_COOLDOWN_TICKS.get();
        if (!ledger.setBreedingCooldown(stored.identity(), stored.token(), level.getGameTime() + cooldown)) {
            if (level.getBlockEntity(egg.getBlockPos()) == egg) level.removeBlock(egg.getBlockPos(), false);
            breedingMessage(trainer, "partner");
            return;
        }
        resetLove();
        setAge(cooldown);
        consumeTreat(trainer, treat);
        trainer.awardStat(net.minecraft.stats.Stats.ANIMALS_BRED);
        level.broadcastEntityEvent(this, (byte) 18);
        if (level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_DROPS))
            level.addFreshEntity(new net.minecraft.world.entity.ExperienceOrb(level, getX(), getY(), getZ(), getRandom().nextInt(7) + 1));
        breedingMessage(trainer, "egg");
    }

    private boolean canPrepareForBreeding() {
        return isAlive() && getHealth() >= getMaxHealth() && !isBaby() && getAge() == 0
                && !isBreedingBusy() && isBreedingPermitted(getSpeciesSlug());
    }

    private static void breedingMessage(ServerPlayer player, String result) {
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.minemon.breeding." + result), true);
    }

    @Override
    protected void registerGoals() {
        if (!this.isAquaticSpecies()) this.goalSelector.addGoal(0, new WaterEscapeGoal(this));
        this.goalSelector.addGoal(0,new NightRestGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this) {
            @Override public boolean canUse(){return super.canUse();}
            @Override public java.util.EnumSet<Flag> getFlags(){return java.util.EnumSet.noneOf(Flag.class);}
        });
        this.goalSelector.addGoal(1, new BreedGoal(this, 1.0D));
        this.goalSelector.addGoal(2, new ElementalCombatGoal(this));
        this.goalSelector.addGoal(3, new NaturalFollowOwnerGoal(this));
        this.goalSelector.addGoal(6, new NaturalSeparationGoal(this));
        if (canUseFlightNavigation()) {
            this.goalSelector.addGoal(0, new NaturalMovementGoals.SleepLanding(this));
            this.goalSelector.addGoal(4, new NaturalMovementGoals.AirPatrol(this));
            this.goalSelector.addGoal(5, new NaturalMovementGoals.GroundWander(this));
        } else if (this.isAquaticSpecies()) {
            this.getNavigation().setCanFloat(true);
            this.setPathfindingMalus(PathType.WATER, 0.0F);
            this.goalSelector.addGoal(4, new WaterMovementGoal(this));
            this.goalSelector.addGoal(5, new NaturalMovementGoals.AquaticLandWander(this));
        } else {
            this.goalSelector.addGoal(4, new NaturalMovementGoals.GroundWander(this));
        }
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        // Wild creatures only acquire a target after being hurt. Tamed creatures also protect
        // their owner and assist against the owner's current target.
        // A companion joins a fight when its owner directly attacks or is attacked.
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this) {
            @Override public boolean canUse() {
                if (!super.canUse()) return false;
                Entity owner = MinemonCreature.this.getOwner();
                return owner instanceof LivingEntity living && MinemonCreature.this.canPerceive(living.getLastHurtByMob());
            }
        });
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this) {
            @Override public boolean canUse() {
                if (!super.canUse()) return false;
                Entity owner = MinemonCreature.this.getOwner();
                return owner instanceof LivingEntity living && MinemonCreature.this.canPerceive(living.getLastHurtMob());
            }
        });
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.Mob.class,
                10, true, false, (target, server) -> MinemonCreature.this.isTame()
                && !(target instanceof MinemonCreature)
                && MinemonCreature.this.canPerceive(target)
                && MinemonCreature.this.isBlackListTarget((net.minecraft.world.entity.Mob) target)));
        this.targetSelector.addGoal(4, new HurtByTargetGoal(this) {
            @Override public boolean canUse() {
                return (MinemonCreature.this.isTame() || MinemonCreature.this.wildAggressionTicks > 0) && super.canUse();
            }
            @Override public boolean canContinueToUse() {
                return (MinemonCreature.this.isTame() || MinemonCreature.this.wildAggressionTicks > 0) && super.canContinueToUse();
            }
        });
    }

    private static void consumeTreat(Player player, ItemStack stack) {
        if (!player.getAbilities().instabuild) stack.shrink(1);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (isDefeated() || target == null || target == this || this.isOwnerEntity(target)) return false;
        if (this.isTame() && playerFocusTarget == null) {
            Entity owner=this.getOwner();
            boolean ownerTarget=owner instanceof LivingEntity living
                    && (living.getLastHurtMob()==target || living.getLastHurtByMob()==target);
            boolean selectedHostile = target instanceof net.minecraft.world.entity.Mob mob
                    && !(target instanceof MinemonCreature) && isBlackListTarget(mob);
            if (!ownerTarget && this.getLastHurtByMob()!=target && !selectedHostile) return false;
        }
        if (playerFocusTarget != null && (target.level() != this.level() || !playerFocusTarget.equals(target.getUUID()))) return false;
        // Perception and projectile reach are separate: an authorized target can remain
        // focused while the companion navigates into its actual firing range.
        if (target instanceof MinemonCreature other) {
            if(other.isDefeated())return false;
            UUID ownerId = this.getOwnerUUID();
            UUID otherOwnerId = other.getOwnerUUID();
            if (ownerId != null && ownerId.equals(otherOwnerId)) return false;
        }
        return super.canAttack(target);
    }

    private boolean isOwnerEntity(LivingEntity target) {
        UUID ownerId = this.getOwnerUUID();
        return ownerId != null && ownerId.equals(target.getUUID());
    }

    /** Target acquisition radius is level-based for companions and unchanged for wild Pokémon. */
    public double perceptionRange() {
        return isTame() && getPokemonLevel() >= 6 ? 25.0D : isTame() ? 15.0D : 24.0D;
    }
    public boolean canPerceive(LivingEntity target) {
        return target != null && target.isAlive() && target.level() == level()
                && CombatGeometry.distanceSquared(this, target) <= perceptionRange() * perceptionRange();
    }

    /** Maximum projectile reach: tame levels 1..10 scale 5..23, wild is 10. */
    public double attackRange() {
        if (!isTame()) return 10.0D;
        int level=Math.max(1,Math.min(10,getPokemonLevel()));
        return 5.0D+(level-1)*2.0D;
    }
    /** Compatibility name retained for existing combat callers. */
    public double combatRange() { return attackRange(); }

    private static final String BLACK_LIST_KEY = "MinemonBlackList";
    public boolean isBlackListTarget(net.minecraft.world.entity.Mob target) {
        if (target == null || target == this || target instanceof MinemonCreature pokemonTarget && pokemonTarget.isDefeated() || target.isInvulnerable() || !target.isAlive()
                || this.isOwnerEntity(target)) return false;
        if (playerFocusTarget != null && !playerFocusTarget.equals(target.getUUID())) return false;
        if (this.isTame() && target instanceof MinemonCreature encounter
                && br.com.petrickfaria.minemon.pokec.WildEncounterManager.isEncounter(encounter)
                && this.getOwnerUUID() != null && this.getOwnerUUID().equals(
                br.com.petrickfaria.minemon.pokec.WildEncounterManager.owner(encounter))) return true;
        if (target instanceof MinemonCreature pokemon && pokemon.isTame()
                && this.getOwnerUUID() != null && this.getOwnerUUID().equals(pokemon.getOwnerUUID())) return false;
        Identifier id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        if (id == null) return false;
        CompoundTag overrides = this.getPersistentData().getCompoundOrEmpty(BLACK_LIST_KEY);
        return overrides.contains(id.toString()) ? overrides.getBooleanOr(id.toString(),false)
                : MobTargetCategories.defaultSelected(target.getType());
    }
    public Map<String, Boolean> getBlackListOverrides() {
        CompoundTag stored = this.getPersistentData().getCompoundOrEmpty(BLACK_LIST_KEY);
        Map<String, Boolean> result = new TreeMap<>();
        for (String id : stored.keySet()) result.put(id, stored.getBooleanOr(id,false));
        return result;
    }
    public void setBlackListOverride(Identifier type, boolean selected) {
        CompoundTag stored = this.getPersistentData().getCompoundOrEmpty(BLACK_LIST_KEY);
        stored.putBoolean(type.toString(), selected);
        this.getPersistentData().put(BLACK_LIST_KEY, stored);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (br.com.petrickfaria.minemon.pokec.WildEncounterManager.isEncounter(this)) {
            // Let the Pokébola's item interaction run; consuming the entity
            // interaction here prevents its capture transaction from starting.
            if (held.getItem() instanceof br.com.petrickfaria.minemon.item.PokeballItem)
                return InteractionResult.PASS;
            if (!br.com.petrickfaria.minemon.pokec.WildEncounterManager.isDowned(this))
                return InteractionResult.SUCCESS;
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
            if (held.getItem() instanceof PokemonTreatItem) {
                if (this.level().isClientSide()) return InteractionResult.SUCCESS;
                return br.com.petrickfaria.minemon.pokec.WildEncounterManager.offerTreat(this, serverPlayer, hand) ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
            }
            if (player.isCrouching() && held.isEmpty() && !this.level().isClientSide())
                return br.com.petrickfaria.minemon.pokec.WildEncounterManager.loot(this, serverPlayer) ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
            return InteractionResult.SUCCESS;
        }
        // A Pokébola in either hand owns this entity interaction. Route it before
        // sit, info-screen, or other Pokémon interactions can consume the click.
        for (InteractionHand ballHand : new InteractionHand[]{hand,
                hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND}) {
            ItemStack ball = player.getItemInHand(ballHand);
            if (!br.com.petrickfaria.minemon.item.PokeballItem.isOccupied(ball)
                    && ball.getItem() instanceof br.com.petrickfaria.minemon.item.PokeballItem pokeball) {
                InteractionResult result = pokeball.interactLivingEntity(ball, player, this, ballHand);
                return result == InteractionResult.PASS || result == InteractionResult.FAIL
                        ? InteractionResult.CONSUME : result;
            }
        }
        if (held.getItem() instanceof PokemonTreatItem treat) {
            ItemStack partnerBall = player.getOffhandItem();
            if (hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown() && PokeballItem.isOccupied(partnerBall)) {
                if (player instanceof ServerPlayer trainer)
                    breedWithStoredPokemon(trainer, trainer.level(), held, treat, partnerBall);
                return InteractionResult.SUCCESS;
            }
            boolean compatible = PokemonTreatTypes.accepts(this.getSpeciesSlug(), treat.getTreatType().pokemonType());
            if (this.level().isClientSide()) return compatible ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
            if (!compatible || this.getTarget() != null || this.attackAnimationTicks > 0)
                return InteractionResult.SUCCESS_SERVER;
            if (!this.isTame()) {
                if (player instanceof ServerPlayer owner)
                    br.com.petrickfaria.minemon.item.PokeballItem.countLegacyInventory(owner);
                if (player instanceof ServerPlayer owner
                        && (!br.com.petrickfaria.minemon.pokec.ActivePokemonData.hasCapacity(owner)
                        || !br.com.petrickfaria.minemon.pokec.ActivePokemonData.get(owner.level()).canActivate(owner.getUUID(), this.getUUID()))) {
                    owner.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                            br.com.petrickfaria.minemon.pokec.ActivePokemonData.hasCapacity(owner)
                                    ? "message.minemon.active_pokemon" : "message.minemon.capture_capacity"), true);
                    return InteractionResult.SUCCESS_SERVER;
                }
                if (!player.getAbilities().instabuild) held.shrink(1);
                int chance = MinemonConfig.TAME_CHANCE_PERCENT.get();
                if (this.getRandom().nextInt(100) < chance) {
                    this.tame(player);
                    if (player instanceof ServerPlayer owner)
                        br.com.petrickfaria.minemon.pokec.ActivePokemonData.register(this);
                    this.setOrderedToSit(true);
                    this.setTarget(null);
                    this.getNavigation().stop();
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
                return InteractionResult.SUCCESS_SERVER;
            }
            if (!this.isOwnedBy(player)) return InteractionResult.SUCCESS_SERVER;
            float maximum = this.getMaxHealth();
            if (this.getHealth() < maximum) {
                float amount = Math.min((float)MinemonConfig.TREAT_HEAL_AMOUNT.get(), maximum - this.getHealth());
                if (amount <= 0.0F) return InteractionResult.SUCCESS_SERVER;
                boolean recoveringFromDefeat = isDefeated();
                this.setHealth(this.getHealth() + amount);
                if(isDefeated() && this.getHealth()>=this.getMaxHealth()){
                    this.entityData.set(DEFEATED,false);this.defeatTargetsCleared=false;this.setNoAi(aiBeforeDefeat);this.setSleeping(false);
                }
                consumeTreat(player, held);
                if (recoveringFromDefeat && !isDefeated()) resetCustomSoundTimerAndPlay();
                return InteractionResult.SUCCESS_SERVER;
            }
            if (!this.isInLove() && canPrepareForBreeding() && hasSafeBabyPosition((ServerLevel)this.level(), this)) {
                this.setInLove(player);
                consumeTreat(player, held);
                resetCustomSoundTimerAndPlay();
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        // TamableAnimal has vanilla bone taming; handle it here without mutation.
        if (held.is(Items.BONE)) {
            return InteractionResult.SUCCESS;
        }

        if (this.isTame() && this.isOwnedBy(player) && !this.isFood(held)) {
            if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer)
                br.com.petrickfaria.minemon.menu.PokemonMenus.openInfo(serverPlayer, this);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
        if (isDefeated()) {
            if (!level().isClientSide() && source.getEntity() instanceof ServerPlayer player
                    && source.getDirectEntity() == player
                    && br.com.petrickfaria.minemon.pokec.WildEncounterManager.isDowned(this))
                br.com.petrickfaria.minemon.pokec.WildEncounterManager.loot(this, player);
            return false;
        }
        boolean directPlayerMelee=source.getEntity() instanceof Player player&&source.getDirectEntity()==player;
        if (!isRocketSpecial() && isTame() && directPlayerMelee) return false;
        if(directPlayerMelee&&!isTame()&&!isRocketSpecial())amount=1.0F;
        if (br.com.petrickfaria.minemon.pokec.WildEncounterManager.isEncounter(this)) {
            if (br.com.petrickfaria.minemon.pokec.WildEncounterManager.isDowned(this)) return false;
            if (!directPlayerMelee&&!br.com.petrickfaria.minemon.pokec.WildEncounterManager.canDamage(this, source)) return false;
            if(directPlayerMelee)amount=Math.min(amount,Math.max(0.0F,this.getHealth()-1.0F));
            // When every defeated slot is occupied, attacks can reduce an encounter
            // to one health point, but the entity cannot die or grant a reward.
            if (!directPlayerMelee&&this.getHealth() - amount <= 0.0F
                    && !br.com.petrickfaria.minemon.pokec.WildEncounterManager.hasDefeatedCapacity(this))
                amount = Math.max(0.0F, this.getHealth() - 1.0F);
        }
        boolean wokeFromRest=this.isSleeping()||this.isNightResting();
        boolean hurt = super.hurtServer(serverLevel, source, amount);
        if(hurt&&!this.level().isClientSide()){
            this.setSleeping(false);this.entityData.set(NIGHT_REST,false);this.wakeGraceTicks=100;this.syncNaturalState();
        }
        if (hurt && !directPlayerMelee && !this.level().isClientSide() && source.getEntity() instanceof LivingEntity attacker
                && this.canAttack(attacker)) {
            this.setTarget(attacker);
            if(wokeFromRest){this.nightCombatTicks=WILD_AGGRESSION_DURATION_TICKS;this.nightUnreachableTicks=0;}
            if (!this.isTame()) {
                this.wildAggressionTicks = WILD_AGGRESSION_DURATION_TICKS;
                this.wildUnreachableTicks = 0;
            }
        }
        return hurt;
    }

    @Override
    public void tick() {
        br.com.petrickfaria.minemon.pokec.WildEncounterManager.tickEncounter(this);
        if(this.escapeNavigation!=null){
            var desired=this.isInWater()?this.escapeNavigation:this.dryNavigation;
            if(this.navigation!=desired){this.navigation.stop();this.navigation=desired;}
        }
        boolean evaluateRest = !level().isClientSide() && !isDefeated()
                && !(Boolean.getBoolean("minemon.clientSmokeTest") && getTags().contains("minemon-locomotion-fixture"));
        if (evaluateRest && !checkRestAfterFirstTick) tickNightRest();
        super.tick();
        if (checkRestAfterFirstTick) {
            checkRestAfterFirstTick = false;
            if (evaluateRest) tickNightRest();
        }
        if(!level().isClientSide()&&isTame()){
            AttributeInstance followRange=getAttribute(Attributes.FOLLOW_RANGE);
            if(followRange!=null&&Math.abs(followRange.getBaseValue()-navigationRange())>1.0E-4D)
                followRange.setBaseValue(navigationRange());
        }
        if (isOrderedToSit() && !isNightResting() && !isSleeping()
                && Double.isFinite(sitAnchorX) && Double.isFinite(sitAnchorZ)) {
            getNavigation().stop();
            if (horizontalDistanceToSqr(sitAnchorX, sitAnchorZ) > 0.25D) {
                sitAnchorX = getX(); sitAnchorZ = getZ();
            }
            if (isFlyingSpecies()) {
                // Sitting is a position lock even when combat has a selected
                // target. setOrderedToSit establishes a safe one-block hover;
                // combat must not pull the seated Pokémon down to its combat
                // flight band or otherwise move it from that anchor.
                double anchorY=sitAnchorY;
                if (horizontalDistanceToSqr(sitAnchorX, sitAnchorZ) > 1.0E-8D
                        || Math.abs(getY() - anchorY) > 1.0E-8D){
                    if(landsForNightRest())
                        move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(
                                sitAnchorX-getX(),net.minecraft.util.Mth.clamp(anchorY-getY(),-.1D,.1D),sitAnchorZ-getZ()));
                    else setPos(sitAnchorX, anchorY, sitAnchorZ);
                }
                setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            } else {
                if (horizontalDistanceToSqr(sitAnchorX, sitAnchorZ) > 1.0E-8D)
                    setPos(sitAnchorX, getY(), sitAnchorZ);
                setDeltaMovement(0.0D, getDeltaMovement().y, 0.0D);
            }
            setSpeed(0); setXxa(0); setYya(0); setZza(0); setJumping(false);
        }
        if (!level().isClientSide() && isTame() && !isDefeated()) tickNaturalHealing();
        if(!level().isClientSide() && isTame()){rangedCharges.tick(!isDefeated());entityData.set(RANGED_CHARGES,rangedCharges.charges());}
        if(isDefeated()){
            this.getNavigation().stop();this.setTarget(null);this.setJumping(false);
            this.setSpeed(0);this.setXxa(0);this.setYya(0);this.setZza(0);
            if(!level().isClientSide()){
                if(!defeatTargetsCleared){DefeatedTargetProtection.clear(this);defeatTargetsCleared=true;}
                defeatedRest.tick();
            }else this.setDeltaMovement(0,0,0);
            if(!level().isClientSide() && tickCount%12==0)((ServerLevel)level()).sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    getX(),getY()+getBbHeight()*.5,getZ(),1,getBbWidth()*.2,getBbHeight()*.15,getBbWidth()*.2,.005);
            return;
        }
        if(!level().isClientSide())ShoreTraversal.tick(this);
        if(this.getTarget()!=null && !canAttack(this.getTarget())){this.setTarget(null);this.getNavigation().stop();}
        if (!level().isClientSide()) {
            LivingEntity target = getTarget();
            entityData.set(SIT_COMBAT_POSE, isOrderedToSit() && target != null && canAttack(target) && !isDefeated());
        }
        // A target acquired by autonomous combat remains replaceable when a closer valid
        // threat arrives. Explicit trainer commands still use playerFocusTarget below.
        if (!level().isClientSide() && isTame() && playerFocusTarget == null
                && --nearbyThreatScanTicks <= 0) {
            net.minecraft.world.entity.Mob current=getTarget() instanceof net.minecraft.world.entity.Mob mobTarget
                    &&isBlackListTarget(mobTarget)?mobTarget:null;
            nearbyThreatScanTicks = current==null?10:5;
            double currentDistance=current==null?Double.POSITIVE_INFINITY:CombatGeometry.distanceSquared(this,current);
            var nearest = level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                            getBoundingBox().inflate(perceptionRange()+4.0D), candidate -> candidate != current
                                    && isBlackListTarget(candidate) && canPerceive(candidate)
                                    && canSeeHitbox(candidate)).stream()
                    .min(java.util.Comparator.comparingDouble(candidate -> CombatGeometry.distanceSquared(this, candidate)))
                    .orElse(null);
            if (nearest != null && (current==null||CombatGeometry.distanceSquared(this,nearest)+9.0D<currentDistance)) {
                setTarget(nearest);
                getNavigation().stop();
            }
        } else if (nearbyThreatScanTicks > 0) nearbyThreatScanTicks--;
        if (!level().isClientSide() && playerFocusTarget != null) {
            Entity focused = level() instanceof ServerLevel serverLevel ? serverLevel.getEntity(playerFocusTarget) : null;
            if (!(focused instanceof LivingEntity living) || !living.isAlive()
                    || focused.level() != level() || !canAttack(living)) {
                clearPlayerFocus();
            } else {
                if (CombatGeometry.distanceSquared(this, living) > perceptionRange() * perceptionRange())
                    focusOutsidePerceptionTicks++;
                else focusOutsidePerceptionTicks = 0;
                if (focusOutsidePerceptionTicks >= 20 * 15) clearPlayerFocus();
                else if (getTarget() != living) setTarget(living);
            }
        }
        if (!this.level().isClientSide()) {
            this.tickNaturalCycle();
            this.tickChanseyHealing();
            this.tickCustomSoundTimer();
            // Keep the challenge entity in the Rocket workstation's loaded area so an
            // unloaded chunk cannot look like a vanished Rattata and spawn a duplicate.
            if (this.isRocketSpecial() && this.getPersistentData().read("RocketVillager", net.minecraft.core.UUIDUtil.CODEC).isPresent()
                    && this.level() instanceof ServerLevel serverLevel) {
                var linked = serverLevel.getEntity(this.getPersistentData().read("RocketVillager", net.minecraft.core.UUIDUtil.CODEC).orElse(null));
                if (linked instanceof net.minecraft.world.entity.npc.villager.Villager villager
                        && this.distanceToSqr(villager) > 36.0D * 36.0D) {
                    this.snapTo(villager.getX() + 1.5D, villager.getY(), villager.getZ() + 0.5D,
                            this.getYRot(), this.getXRot());
                    this.setTarget(null);
                    this.getNavigation().stop();
                }
            }
        }
        if (this.level().isClientSide()) {
            if (this.isRocketSpecial() && !this.isDeadOrDying() && this.tickCount % 4 == Math.floorMod(this.getId(), 4)) {
                double radius = Math.max(0.12D, this.getBbWidth() * 0.46D);
                for (int i = 0; i < 2; i++) {
                    double angle = this.random.nextDouble() * Math.PI * 2.0D;
                    double spread = radius * (0.82D + this.random.nextDouble() * 0.36D);
                    this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,
                            this.getX() + Math.cos(angle) * spread,
                            this.getY() + this.getBbHeight() * (0.28D + this.random.nextDouble() * 0.48D),
                            this.getZ() + Math.sin(angle) * spread,
                            (this.random.nextDouble() - 0.5D) * 0.008D,
                            0.012D + this.random.nextDouble() * 0.018D,
                            (this.random.nextDouble() - 0.5D) * 0.008D);
                    this.smokeParticles++;
                }
            }
            if ((this.getSpeciesSlug().equals("koffing") || this.getSpeciesSlug().equals("weezing"))
                    && !this.isRocketSpecial() && !this.isDeadOrDying()
                    && this.tickCount % 5 == Math.floorMod(this.getId(), 5)) {
                double radius = this.getBbWidth() * 0.35D;
                for (int i = 0; i < 2; i++) {
                    double angle = this.random.nextDouble() * Math.PI * 2.0D;
                    double spread = radius * (0.5D + this.random.nextDouble() * 0.8D);
                    this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,
                            this.getX() + Math.cos(angle) * spread,
                            this.getY() + this.getBbHeight() * (0.30D + this.random.nextDouble() * 0.42D),
                            this.getZ() + Math.sin(angle) * spread,
                            0.0D, 0.015D + this.random.nextDouble() * 0.02D, 0.0D);
                    this.smokeParticles++;
                }
            }
            if (this.attackAnimationTicks > 0) this.attackAnimationTicks--;
            boolean ghostBlinker=this.getSpeciesSlug().equals("haunter")||this.getSpeciesSlug().equals("gengar");
            if(this.blinkTicksRemaining>0)this.blinkTicksRemaining--;
            boolean ghostBlinkEligible=!this.isSleeping()&&!this.isOrderedToSit()&&!this.isDeadOrDying()
                    &&this.attackAnimationTicks<=0;
            if(!ghostBlinker||ghostBlinkEligible) {
                if (this.blinkCooldownTicks > 0) this.blinkCooldownTicks--;
                if (this.blinkCooldownTicks == 0) {
                    this.blinkPending = true;
                    if(ghostBlinker){
                        this.blinkTicksRemaining=GhostLineAnimationRules.GHOST_BLINK_DURATION_TICKS;
                        this.blinkEventsForValidation++;
                    }
                    this.blinkCooldownTicks = GhostLineAnimationRules.nextBlinkInterval(this.getSpeciesSlug(),this.getRandom());
                    if(ghostBlinker)this.lastBlinkIntervalForValidation = this.blinkCooldownTicks;
                }
            }
        } else {
            if (!this.level().isClientSide()) this.tickSpontaneousRun();
            this.tickWildAggression();
            this.tickNightCombat();
        }
    }

    private void tickNaturalHealing() {
        if (getHealth() >= getMaxHealth()) { naturalHealTicks = 1200; return; }
        if (isDefeated()) return;
        if (--naturalHealTicks <= 0) {
            setHealth(Math.min(getMaxHealth(), getHealth() + 1.0F));
            naturalHealTicks = 1200;
        }
    }

    public void focusPlayerTarget(LivingEntity target) {
        if (level().isClientSide() || !isTame() || isDefeated() || getOwnerUUID() == null
                || target == null || !target.isAlive() || target.level() != level() || !canPerceive(target)) return;
        UUID previousFocus = playerFocusTarget;
        playerFocusTarget = target.getUUID();
        focusOutsidePerceptionTicks = 0;
        boolean validTarget = canAttack(target);
        playerFocusTarget = previousFocus;
        if (!validTarget) return;
        if (playerFocusTarget == null) {
            resumeSleepingAfterFocus = isSleeping();
            resumeNightRestAfterFocus = isNightResting();
            resumeSitAfterFocus = isOrderedToSit();
        }
        playerFocusTarget = target.getUUID();
        if (isSleeping()) setSleeping(false);
        entityData.set(NIGHT_REST, false);
        setTarget(target);
        // The ranged combat goal owns both approach and retreat. A direct
        // path to the target would override its safe firing-position path.
        getNavigation().stop();
    }

    /** Accepts a target delivered by the trainer's incoming damage event. */
    public void focusTrainerDefenseTarget(LivingEntity target) {
        if (level().isClientSide() || !isTame() || isDefeated() || getOwnerUUID() == null
                || target == null || !target.isAlive() || target.level() != level() || !canPerceive(target)
                || target instanceof MinemonCreature pokemon && pokemon.isTame()) return;
        UUID previousFocus = playerFocusTarget;
        playerFocusTarget = target.getUUID();
        boolean validTarget = canAttack(target);
        playerFocusTarget = previousFocus;
        if (!validTarget) return;
        beginPlayerFocus(target);
    }

    private void beginPlayerFocus(LivingEntity target) {
        if (playerFocusTarget == null) {
            resumeSleepingAfterFocus = isSleeping();
            resumeNightRestAfterFocus = isNightResting();
            resumeSitAfterFocus = isOrderedToSit();
        }
        playerFocusTarget = target.getUUID();
        focusOutsidePerceptionTicks = 0;
        if (isSleeping()) setSleeping(false);
        entityData.set(NIGHT_REST, false);
        setTarget(target);
        // Let ElementalCombatGoal choose a firing position immediately;
        // never seed combat with an unsafe path straight through the target.
        getNavigation().stop();
    }

    private double horizontalDistanceToSqr(double x, double z) {
        double dx = getX() - x, dz = getZ() - z;
        return dx * dx + dz * dz;
    }

    /** Sitting changes the idle pose while retaining the stay command. */
    public boolean isCombatPose() {
        return isOrderedToSit() && this.entityData.get(SIT_COMBAT_POSE);
    }

    private void clearPlayerFocus() {
        playerFocusTarget = null;
        focusOutsidePerceptionTicks = 0;
        if (getTarget() != null) setTarget(null);
        getNavigation().stop();
        if (resumeSitAfterFocus) setOrderedToSit(true);
        else if (isTame() && !isDefeated()) {
            if (resumeSleepingAfterFocus) setSleeping(true);
            if (resumeNightRestAfterFocus) { entityData.set(NIGHT_REST, true); nightRoutine = true; }
        }
        resumeSleepingAfterFocus = false;
        resumeNightRestAfterFocus = false;
        resumeSitAfterFocus = false;
    }

    /** Independent, persisted world-time counter. Unloaded chunks do not advance it. */
    private void tickCustomSoundTimer() {
        if (!this.isAlive() || this.isRemoved()) return;
        if (!this.isCustomSoundDaytime()) {
            this.customSoundDayActive = false;
            this.customSoundTicks = 0;
            return;
        }
        if (!this.customSoundDayActive) {
            this.customSoundDayActive = true;
            this.customSoundTicks = 20 + this.getRandom().nextInt(181);
            return;
        }
        if (this.customSoundTicks > 0) this.customSoundTicks--;
        if (this.customSoundTicks == 0) {
            br.com.petrickfaria.minemon.network.MinemonNetwork.playForTracking(this);
            this.customSoundTicks = this.nextCustomSoundInterval();
        }
    }

    public void resetCustomSoundTimerAndPlay() {
        if (!this.isCustomSoundDaytime()) return;
        this.customSoundDayActive = true;
        this.customSoundTicks = this.nextCustomSoundInterval();
        br.com.petrickfaria.minemon.network.MinemonNetwork.playForTracking(this);
    }

    /** Returns an independent 1–5 minute interval, inclusive, for this entity. */
    private int nextCustomSoundInterval() {
        return 1200 + this.customSoundRandom.nextInt(4801);
    }

    /** Uses this world's daylight state, never the host computer clock. Dimensions without a day/night cycle stay eligible. */
    public boolean isCustomSoundDaytime() {
        return !this.level().dimensionType().hasSkyLight() || !this.level().isDarkOutside();
    }

    public int customSoundTicksForValidation() { return this.customSoundTicks; }
    public int wakeGraceTicksForValidation() { return this.wakeGraceTicks; }
    public int nightCombatTicksForValidation() { return this.nightCombatTicks; }
    public boolean nightRoutineForValidation() { return this.nightRoutine; }
    public void setCustomSoundTicksForValidation(int ticks) {
        this.customSoundTicks = Math.max(0, Math.min(6000, ticks));
        this.customSoundDayActive = ticks > 0;
    }
    public boolean customSoundDayActiveForValidation() { return this.customSoundDayActive; }

    private void tickNightRest(){
        if(this.wakeGraceTicks>0)this.wakeGraceTicks--;
        // An explicit follow order outranks every species' natural bedtime,
        // including sleep state restored from a previously saved entity.
        if(this.isFollowingOwner()&&(this.isSleeping()||this.isNightResting())){
            this.nightRoutine=false;this.aquaticSleepY=Double.NaN;
            this.entityData.set(NIGHT_REST,false);this.setSleeping(false);this.syncNaturalState();
        }
        LivingEntity target=this.getTarget();
        if(target!=null&&(!target.isAlive()||target.isRemoved())){
            this.setTarget(null);
            // HurtByTargetGoal can otherwise reacquire the discarded attacker
            // from LivingEntity's remembered damage source on its next tick.
            if(this.getLastHurtByMob()==target)this.setLastHurtByMob(null);
            target=null;
        }
        boolean night=this.level().dimensionType().hasSkyLight()
                &&SpeciesBehaviorProfiles.shouldSleep(this.getSpeciesSlug(), this.level().getDayTime());
        boolean waterRest=SpeciesBehaviorProfiles.waterCapable(this.getSpeciesSlug())&&this.isInWater();
        boolean flyer = isFlyingForm() || SpeciesBehaviorProfiles.canFly(getSpeciesSlug());
        boolean restingEnvironment=flyer||waterRest||!SpeciesBehaviorProfiles.isAquatic(this.getSpeciesSlug())&&!this.isInWater();
        boolean allowSittingFlyerToRest=this.isOrderedToSit()&&flyer;
        boolean allowSittingGyaradosToRest=this.isOrderedToSit()&&waterRest&&getSpeciesSlug().equals("gyarados");
        boolean eligible=restingEnvironment&&(!this.isOrderedToSit()||allowSittingFlyerToRest||allowSittingGyaradosToRest)
            &&!this.isFollowingOwner()&&!this.isNoAi()
            &&!this.isPassenger()&&!this.isDeadOrDying()
            &&target==null&&this.wakeGraceTicks==0;
        if(night&&eligible){
            if(!this.nightRoutine){
                this.nightRoutine=true;this.getNavigation().stop();this.stopSpontaneousRun();
            }
            this.entityData.set(NIGHT_REST,true);
            if(waterRest&&SpeciesBehaviorProfiles.usesSwimmingSleepAnimation(this.getSpeciesSlug())
                    &&!Double.isFinite(this.aquaticSleepY)){
                double surface=WaterMovementGoal.restSurfaceAt(this,this.blockPosition());
                // Keep the existing anchor when already two or more blocks
                // below the surface; only move a shallow sleeper down when the
                // full collision box can fit in water at that depth.
                double sleepAnchor=WaterMovementGoal.shallowAquaticSleepY(this.getY(),surface);
                this.aquaticSleepY=sleepAnchor<this.getY()&&WaterMovementGoal.safeWaterRestAt(this,sleepAnchor)
                        ?sleepAnchor:this.getY();
            }
            boolean hover=SpeciesBehaviorProfiles.hoversDuringNightRest(this.getSpeciesSlug());
            double restHeight=SpeciesBehaviorProfiles.nightRestHoverHeight(this.getSpeciesSlug());
            double waterRestY=waterRest?WaterMovementGoal.waterRestY(this):Double.NaN;
            // Position-locked fish finish the precise depth approach. Visitors
            // retain their approved bottom-rest tolerance after combat.
            double waterTolerance=SpeciesBehaviorProfiles.locksPositionDuringWaterSleep(this.getSpeciesSlug())?.01D:.18D;
            boolean settled=waterRest?Math.abs(this.getY()-waterRestY)<waterTolerance
                :hover?Math.abs(this.getY()-this.naturalSurface()-restHeight)<0.18D
                :this.onGround()&&WaterMovementGoal.safeDryRestingSupport(this,this.blockPosition());
            if(settled&&!this.isSleeping()&&waterRest&&getSpeciesSlug().equals("gyarados"))
                settled=WaterMovementGoal.gyaradosRestPositionClear(this,new net.minecraft.world.phys.Vec3(getX(),waterRestY,getZ()));
            if(settled&&!this.isSleeping()){
                if(waterRest&&SpeciesBehaviorProfiles.locksPositionDuringWaterSleep(this.getSpeciesSlug())
                        &&Double.isFinite(waterRestY)){
                    // Enter sleep exactly at the chosen safe anchor, so the
                    // two-block minimum is not lost to the final eased swim step.
                    this.move(net.minecraft.world.entity.MoverType.SELF,
                            new net.minecraft.world.phys.Vec3(0,waterRestY-this.getY(),0));
                    this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                }
                this.setSleeping(true);
            }
        }else{
            this.entityData.set(NIGHT_REST,false);
            if(this.nightRoutine){this.nightRoutine=false;this.aquaticSleepY=Double.NaN;this.setSleeping(false);this.getNavigation().stop();}
        }
        this.syncNaturalState();
    }

    @Override public void moveRelative(float acceleration,net.minecraft.world.phys.Vec3 input){
        // Vanilla water travel uses 0.02 acceleration and 0.8 horizontal drag.
        // SmoothSwimmingMoveControl supplies an attribute-scaled input (<1),
        // which previously multiplied this down a second time. Match the
        // player's full forward input (including LivingEntity's 0.98 damping).
        if(this.isInWater()&&!this.level().isClientSide()&&!this.isSleeping()
                &&this.getMoveControl().hasWanted()&&input.lengthSqr()>1.0E-8){
            input=input.normalize().scale(0.98D);
            if(!this.isAquaticSpecies())acceleration*=1.25F;
        }
        super.moveRelative(acceleration,input);
    }

    private void tickNightCombat(){
        if(this.nightCombatTicks<=0)return;
        var target=this.getTarget();
        if(target!=null&&target.isAlive()&&target.distanceToSqr(this)<=WILD_MAX_CHASE_DISTANCE*WILD_MAX_CHASE_DISTANCE){
            if(this.getNavigation().isDone()&&target.distanceToSqr(this)>16)this.nightUnreachableTicks++;
            else this.nightUnreachableTicks=0;
            if(--this.nightCombatTicks>0&&this.nightUnreachableTicks<WILD_UNREACHABLE_LIMIT_TICKS)return;
        }
        this.nightCombatTicks=0;this.nightUnreachableTicks=0;
        this.setTarget(null);this.getNavigation().stop();
        // Do not reacquire the same expired personal attacker while returning to rest.
        this.setLastHurtByMob(null);
    }

    private void tickWildAggression() {
        if (this.isTame()) {
            this.wildAggressionTicks = 0;
            this.wildUnreachableTicks = 0;
            return;
        }
        if (this.getTarget() == null && this.getLastHurtByMob() instanceof MinemonCreature companion
                && companion.isTame() && companion.isAlive() && !companion.isDefeated()) {
            this.setTarget(companion);
            this.wildAggressionTicks = WILD_AGGRESSION_DURATION_TICKS;
            this.wildUnreachableTicks = 0;
        }
        if (this.wildAggressionTicks <= 0) {
            // Target selection runs inside super.tick() before this timer is reconciled.
            // Never leave a wild target active after the aggression window has ended.
            if (this.getTarget() != null) this.endWildAggression();
            return;
        }

        LivingEntity target = this.getTarget();
        boolean pursuingCompanion = target instanceof MinemonCreature && ((MinemonCreature) target).isTame();
        if (target == null || !target.isAlive() || target.isRemoved()
                || target instanceof MinemonCreature && ((MinemonCreature) target).isDefeated()
                || (!pursuingCompanion && target.distanceToSqr(this) > (double) WILD_MAX_CHASE_DISTANCE * WILD_MAX_CHASE_DISTANCE)) {
            this.endWildAggression();
            return;
        }

        if (pursuingCompanion) {
            this.wildAggressionTicks = WILD_AGGRESSION_DURATION_TICKS;
            this.wildUnreachableTicks = 0;
            return;
        }

        this.wildAggressionTicks--;
        boolean stillCreatingRangedSpace = CombatGeometry.horizontalCenterDistanceSquared(this, target) < 49.0D;
        if (this.getNavigation().isDone() && target.distanceToSqr(this) > 16.0D && !stillCreatingRangedSpace) {
            this.wildUnreachableTicks++;
        } else {
            this.wildUnreachableTicks = 0;
        }
        if (this.wildAggressionTicks <= 0 || this.wildUnreachableTicks >= WILD_UNREACHABLE_LIMIT_TICKS) {
            this.endWildAggression();
        }
    }

    private void endWildAggression() {
        this.wildAggressionTicks = 0;
        this.wildUnreachableTicks = 0;
        this.setTarget(null);
        this.getNavigation().stop();
    }

    /** Physical contact never deals Minemon combat damage; all combat uses projectiles. */
    @Override public boolean doHurtTarget(ServerLevel server, net.minecraft.world.entity.Entity target) { return false; }
    public boolean projectileReady(){return !isDefeated();}
    /** Returns a reachable, unobstructed point inside the target's real hitbox. */
    public net.minecraft.world.phys.Vec3 attackAimPoint(LivingEntity target){
        return target==null||!target.isAlive()||target.level()!=level()?null:visibleHitboxPoint(target,attackRange());
    }
    /** Tests visibility to the real target volume instead of only its eye point. */
    public boolean canSeeHitbox(LivingEntity target){
        return target!=null&&target.isAlive()&&target.level()==level()
                &&visibleHitboxPoint(target,Double.POSITIVE_INFINITY)!=null;
    }
    private net.minecraft.world.phys.Vec3 visibleHitboxPoint(LivingEntity target,double maxRange){
        if(target==null||!target.isAlive()||target.level()!=level())return null;
        var start=new net.minecraft.world.phys.Vec3(getX(),getEyeY()-.1D,getZ());
        var box=target.getBoundingBox();
        // From above the closest point is often the top front edge. A ray
        // grazing that edge can miss after projectile velocity rounding.
        // Aim inside the box when possible, retaining edge range and cover.
        var center=box.getCenter();
        if(start.distanceToSqr(center)<=maxRange*maxRange&&clearShot(start,center))return center;
        var nearest=CombatGeometry.closestPoint(start,box);
        if(start.distanceToSqr(nearest)<=maxRange*maxRange&&clearShot(start,nearest))return nearest;
        // Vanilla sensing typically tests one eye-to-eye ray. A fence can cover
        // that point while leaving another part of a baby or adult hitbox open.
        // Sample the target volume and accept only rays that pass the actual
        // collider shapes; solid walls still block every candidate.
        double[] fractions={0.12D,0.35D,0.58D,0.82D};
        for(double fy:fractions)for(double fz:new double[]{0.2D,0.5D,0.8D})for(double fx:new double[]{0.2D,0.5D,0.8D}){
            var point=new net.minecraft.world.phys.Vec3(
                    box.minX+(box.maxX-box.minX)*fx,
                    box.minY+(box.maxY-box.minY)*fy,
                    box.minZ+(box.maxZ-box.minZ)*fz);
            double travel=CombatGeometry.rayDistanceToBox(start,point.subtract(start),box);
            if(travel<=maxRange&&clearShot(start,point))return point;
        }
        return null;
    }
    boolean clearShot(net.minecraft.world.phys.Vec3 start,net.minecraft.world.phys.Vec3 point){
        return level().clip(new net.minecraft.world.level.ClipContext(start,point,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,this)).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
    }
    public boolean canFireAt(LivingEntity target){
        return canAttack(target)&&target!=null&&target.isAlive()&&attackAimPoint(target)!=null;
    }
    public boolean combatReady(){return !isDefeated() && !isSleeping() && level().getGameTime()>=nextCombatTick;}
    public boolean fireElementalProjectile(LivingEntity target){
        if(level().isClientSide() || !projectileReady() || !combatReady() || !canAttack(target)
                || !canFireAt(target))return false;
        ElementalProjectile shot=new ElementalProjectile(this,target);
        if(!level().addFreshEntity(shot))return false;
        nextCombatTick=level().getGameTime()+60L;
        level().broadcastEntityEvent(this,(byte)61);return true;
    }
    public boolean isDefeated(){return entityData.get(DEFEATED);}
    public boolean isWildEncounter(){return entityData.get(WILD_ENCOUNTER);}
    public boolean isWildEncounterDowned(){return entityData.get(WILD_ENCOUNTER_DOWNED);}
    public String wildEncounterOwner(){return entityData.get(WILD_ENCOUNTER_OWNER);}
    public void setWildEncounter(boolean encounter){entityData.set(WILD_ENCOUNTER,encounter);}
    public void setWildEncounterDowned(boolean downed){entityData.set(WILD_ENCOUNTER_DOWNED,downed);}
    public void setWildEncounterOwner(UUID owner){entityData.set(WILD_ENCOUNTER_OWNER,owner==null?"":owner.toString());}
    /** Called only by the wild encounter manager; domestic defeat remains unchanged. */
    public void setEncounterDowned(boolean downed) {
        if (downed) {
            entityData.set(WILD_ENCOUNTER_DOWNED, true);
            entityData.set(DEFEATED, true); aiBeforeDefeat = isNoAi(); setNoAi(true);
            setHealth(1.0F); setTarget(null); getNavigation().stop(); resetLove();
            attackAnimationTicks=0; stopSpontaneousRun(); setFollowingRun(false); setFollowingOwner(false);
            setSleeping(true); setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); fallDistance=0;
        } else {
            entityData.set(WILD_ENCOUNTER_DOWNED, false);
            entityData.set(DEFEATED, false); setNoAi(aiBeforeDefeat); setSleeping(false);
        }
    }
    @Override public boolean isAttackable(){return !isDefeated() && super.isAttackable();}
    @Override public boolean canBeSeenAsEnemy(){return !isDefeated() && super.canBeSeenAsEnemy();}
    @Override public boolean isPushable(){return !isDefeated() && super.isPushable();}
    @Override public boolean isAlive(){return isDefeated()?!isRemoved():super.isAlive();}
    @Override public boolean isDeadOrDying(){return !isDefeated() && super.isDeadOrDying();}
    @Override public void tickDeath(){
        if(isDefeated()){
            // Defeat intentionally retains zero HP in saved data, but the
            // client must not run vanilla death removal for a storable Pokémon.
            this.deathTime=0;
            return;
        }
        super.tickDeath();
    }
    @Override public void heal(float amount){if(!isDefeated())super.heal(amount);}
    @Override public void die(DamageSource source){
        if (br.com.petrickfaria.minemon.pokec.WildEncounterManager.isEncounter(this)) {
            if (br.com.petrickfaria.minemon.pokec.WildEncounterManager.enterDowned(this, source)) return;
            setHealth(1.0F); return;
        }
        if(!isTame()){super.die(source);return;}
        if(isDefeated())return;
        entityData.set(DEFEATED,true);aiBeforeDefeat=isNoAi();setNoAi(true);
        setHealth(0);setTarget(null);getNavigation().stop();resetLove();
        attackAnimationTicks=0;stopSpontaneousRun();setFollowingRun(false);setFollowingOwner(false);
        setSleeping(true);setDeltaMovement(0,0,0);fallDistance=0;
        var owner=getOwner();
        if(owner instanceof ServerPlayer player)player.sendSystemMessage(net.minecraft.network.chat.Component.literal(getName().getString()+" foi derrotado."));
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 61 && this.attackAnimationTicks <= 0) { this.attackAnimationTicks=appearance().attackTicks(); this.attackSequence++; }
        else if (id == 61) { /* Let the current physical clip finish instead of restarting its first frames. */ }
        else if (id == 7) this.level().addParticle(net.minecraft.core.particles.ParticleTypes.HEART,
                this.getX(), this.getY() + 0.5D, this.getZ(), 0.0D, 0.1D, 0.0D);
        else if (id == 6) this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,
                this.getX(), this.getY() + 0.5D, this.getZ(), 0.0D, 0.1D, 0.0D);
        else super.handleEntityEvent(id);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        // A detached preview starts directly in its species idle; there is no
        // previous world pose to blend from. A four-tick startup transition can
        // keep its mesh-measurement gate waiting on the shared renderer clock.
        data.add(new AnimationController<MinemonCreature>("movement", pokecPreview ? 0 : 4, this::animationPredicate));
        data.add(new AnimationController<MinemonCreature>("blink", 0, this::blinkPredicate));
        data.add(new AnimationController<MinemonCreature>("tail_flame", 0, this::tailFlamePredicate));
    }

    private boolean pokecIdleReady;
    private boolean legendaryMovingForRender;
    private boolean authoredGaitMovingForRender;
    private boolean legendaryFastForRender;
    private boolean legendaryGroundAttack;
    private String legendaryClipForRender;
    public boolean isPokecPreview(){return pokecPreview;}
    public boolean isPokecIdleReady(){return pokecPreview&&pokecIdleReady;}
    private PlayState animationPredicate(AnimationTest<MinemonCreature> event) {
        AnimationController<?> controller = event.controller();
        String slug = this.getSpeciesSlug();
        String clip;
        boolean loop = true;
        var definition=appearance();
        boolean legendary = definition.clips().getOrDefault("physical_attack", "").contains(".minemon_legendary_");
        boolean authoredBird = slug.equals("articuno") || slug.equals("moltres");
        boolean expressiveFlight = legendary || authoredBird;
        boolean groundedPose = expressiveFlight && this.onGround() && !this.isInWater();
        boolean airbornePose = this.isFlyingSpecies() && !groundedPose;
        String visualRun = definition.clips().get("visual_ground_run");
        if (visualRun != null) {
            double exitOrEntrySpeed = authoredGaitMovingForRender ? .00053 : .00185;
            authoredGaitMovingForRender = animationHorizontalSpeedSquared() > exitOrEntrySpeed;
        }
        boolean moving = visualRun == null ? this.isMoving(event) : authoredGaitMovingForRender;
        if (expressiveFlight) {
            double speed = animationHorizontalSpeedSquared();
            legendaryMovingForRender = speed > (legendaryMovingForRender ? .00053 : .00185);
            legendaryFastForRender = this.isFollowingRun() || this.isSpontaneouslyRunning()
                    || speed > (legendaryFastForRender ? .053 : .079);
        }
        String attack=SpeciesAssetIndex.clip(definition,"physical_attack","physical");
        if (legendary && this.attackAnimationTicks > 0 && this.attackSequence != this.playedAttackSequence) {
            legendaryGroundAttack = groundedPose;
            this.playedAttackSequence = this.attackSequence;
        }
        if (legendary && legendaryGroundAttack) attack=definition.clips().getOrDefault("attack_ground",attack);
        if(attack==null) attack=SpeciesAssetIndex.clip(definition,"attack","attack");
        if (this.pokecPreview) {
            // Keep the selector on this species' own idle clip even though its
            // detached preview entity does not participate in normal world AI.
            clip=expressiveFlight ? definition.clips().getOrDefault("ground_idle",definition.idle()) : definition.idle();
            // The preview smoke test verifies the selected idle clip directly.
            // GeckoLib can report Stopped between render updates even while
            // that loop is selected, so controller state is not a reliable
            // readiness gate for measuring the rendered mesh.
            this.pokecIdleReady=clip!=null;
        } else if (this.isDefeated()) {
            clip = SpeciesAssetIndex.clip(definition,"night_sleep","ground_idle");
        } else if (this.isDeadOrDying()) {
            clip = SpeciesAssetIndex.clip(definition, "faint", "ground_idle");
            loop = false;
        } else if (this.hurtTime > 0 && !this.isSleeping() && definition.clips().containsKey("recoil")
                && (legendary || this.attackAnimationTicks <= 0 || attack == null)) {
            // A hit interrupts these longer visual recoveries. The shot has already
            // left the entity, and the server's attack cooldown is independent.
            if (legendary) this.attackAnimationTicks = 0;
            clip = definition.clips().get("recoil");
            loop = false;
        } else if (this.attackAnimationTicks>0 && attack!=null) {
            clip=attack;loop=false;
            if(!legendary && this.playedAttackSequence!=this.attackSequence){controller.reset();this.playedAttackSequence=this.attackSequence;}
        } else if (this.isSleeping() && SpeciesBehaviorProfiles.usesSwimmingSleepAnimation(slug)
                && this.isInWater()) {
            // These species have native sleep clips in the imported rigs. Keep
            // their authored closed-eye/rest poses instead of substituting swim.
            if(slug.equals("shellder")||slug.equals("cloyster")) {
                clip=firstClip(definition,"sleep","water_sleep","night_sleep","ground_sleep");
            } else if(Set.of("seadra","tentacool","tentacruel").contains(slug)) {
                clip=firstClip(definition,"water_sleep","water_idle","water_swim","surface_water_swim","surfacewater_swim","water_surface_swim");
            } else if(Set.of("magikarp","goldeen","seaking").contains(slug)) {                clip=firstClip(definition,"water_sleep","water_swim","surface_water_swim","surfacewater_swim","water_surface_swim","water_idle");
            } else if (definition.nationalPokedexNumber() > 151) {
                clip = firstClip(definition, "water_sleep", "water_idle");
            } else {
                // Unmentioned aquatic species retain the approved 1.64 clip.
                clip=firstClip(definition,"water_swim","surface_water_swim","surfacewater_swim","water_surface_swim");
            }
            if(clip==null)clip=SpeciesAssetIndex.clip(definition,"water_idle",definition.idle());
        } else if (this.isSleeping()) {
            String restKey=slug.equals("vaporeon")
                    ? (this.isInWater()?"night_sleep_water":"night_sleep_land") : "night_sleep";
            clip = SpeciesAssetIndex.clip(definition, restKey, "night_sleep");
        } else if (slug.equals("alakazam") && this.naturalPhaseForRender()==BehaviorCycle.Phase.AIR) {
            clip=SpeciesAssetIndex.clip(definition,"meditate","ground_idle");
        } else if ((this.isNightResting() || this.commandLanding()) && this.wantsNaturalLanding() && !this.onGround()) {
            // Keep a real air pose while descending. A ground gait during the
            // landing path looks like Spearow/Fearow are walking in mid-air.
            clip = firstClip(definition, "air_idle", "air_fly");
        } else if (this.isOrderedToSit() && !this.isCombatPose()) {
            clip = SpeciesAssetIndex.clip(definition, slug.equals("vaporeon") && this.isInWater() ? "awake_rest_water" : "awake_rest", "night_sleep");
        } else if (slug.equals("gengar") && this.onGround()) {
            clip = this.isMoving(event)
                    ? firstClip(definition, this.isSpontaneouslyRunning() || this.isFollowingRun() ? "ground_run" : "ground_walk",
                            "ground_walk", "ground_idle")
                    : firstClip(definition, "ground_idle", "air_idle");
        } else if (this.isAquaticSpecies() && this.isInWater()) {
            String swim = this.isNaturalSurface() ? firstClip(definition,"surface_water_swim","surfacewater_swim","water_surface_swim","water_swim")
                    : firstClip(definition,"water_swim","water_surface_swim","surface_water_swim","surfacewater_swim");
            String waterIdle = this.isNaturalSurface() ? firstClip(definition,"surface_water_idle","surfacewater_idle","water_surface_idle","water_idle")
                    : firstClip(definition,"water_idle","water_surface_idle","surface_water_idle","surfacewater_idle");
            String fast = definition.clips().get("water_fast");
            if (fast != null && usesFastTravelClip()) swim = fast;
            clip = moving ? (swim!=null?swim:definition.walk()) : (waterIdle != null ? waterIdle : definition.idle());
        } else if (slug.equals("geodude") && this.isFlyingSpecies()) {
            // Both source ground gaits rotate the torso through 360 degrees.
            // The source idle is the hovering pose, also during ordinary travel.
            String key=GeodudeLocomotion.clipKey(this.isMoving(event),
                    this.isSpontaneouslyRunning() || this.isFollowingRun());
            clip=SpeciesAssetIndex.clip(definition,key,key);
        } else if (expressiveFlight ? legendaryMovingForRender : moving) {
            if (airbornePose) {
                String fly = (expressiveFlight ? legendaryFastForRender : usesFastTravelClip()) ? definition.clips().get("air_fast") : null;
                if (fly == null) fly = firstClip(definition, "air_fly", "air_glide", "air_idle");
                clip = fly != null ? fly : definition.walk();
            } else {
                clip = groundedPose ? definition.clips().getOrDefault("ground_walk",
                        definition.clips().getOrDefault("ground_idle",definition.idle())) : definition.walk();
                String run=SpeciesAssetIndex.clip(definition,"ground_run","run");
                if((groundedPose ? legendaryFastForRender || animationHorizontalSpeedSquared() > .026
                        : this.isSpontaneouslyRunning() || this.isFollowingRun()) && run!=null) clip=run;
                // React to an already fast travel state. The visual fallback is
                // deliberately separate from the ground_run used by wild AI.
                if (visualRun != null && usesFastTravelClip()) clip = visualRun;
            }
        } else {
            String airIdle = airbornePose ? SpeciesAssetIndex.clip(definition, "air_idle", "air_idle") : null;
            clip = airIdle != null ? airIdle : groundedPose
                    ? definition.clips().getOrDefault("ground_idle",definition.idle()) : definition.idle();
        }
        if (expressiveFlight && !java.util.Objects.equals(legendaryClipForRender, clip)) {
            boolean sleepBlend = this.isSleeping() || legendaryClipForRender != null
                    && legendaryClipForRender.endsWith(".minemon_night_sleep");
            controller.setTransitionTicks(pokecPreview ? 0 : !loop ? (authoredBird ? 1 : 2) : sleepBlend ? 7 : 5);
            legendaryClipForRender = clip;
        }
        if (clip != null) controller.setAnimation(loop ? RawAnimation.begin().thenLoop(clip) : RawAnimation.begin().thenPlay(clip));
        if (Boolean.getBoolean("minemon.clientSmokeTest")) this.selectedAnimationForValidation = clip;
        return PlayState.CONTINUE;
    }

    private static String firstClip(SpeciesDefinitions.Definition definition, String... keys) {
        for (String key : keys) {
            String clip = SpeciesAssetIndex.clip(definition, key, key);
            if (clip != null) return clip;
        }
        return null;
    }

    private void tickSpontaneousRun() {
        if (this.isSpontaneouslyRunning()) {
            this.spontaneousRunTicks--;
            if (this.spontaneousRunTicks <= 0 || !this.canSpontaneouslyRun()) {
                this.stopSpontaneousRun();
                this.spontaneousRunCooldown = 180 + this.getRandom().nextInt(520);
            }
            return;
        }
        if (this.spontaneousRunCooldown > 0) this.spontaneousRunCooldown--;
        if (this.spontaneousRunCooldown == 0 && this.canSpontaneouslyRun()
                && this.getNavigation().getPath() != null && !this.getNavigation().isDone()
                && this.getDeltaMovement().horizontalDistanceSqr() > 0.0004D
                && this.getRandom().nextInt(80) == 0) {
            this.entityData.set(SPONTANEOUS_RUN, true);
            this.spontaneousRunTicks = 40 + this.getRandom().nextInt(51);
            this.spontaneousRunCount++;
            AttributeInstance movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
            if (movement != null && movement.getModifier(SPONTANEOUS_RUN_SPEED_ID) == null) movement.addTransientModifier(SPONTANEOUS_RUN_SPEED);
        }
    }

    private boolean canSpontaneouslyRun() {
        return this.onGround() && !this.isFlyingSpecies() && !SpeciesBehaviorProfiles.isAquatic(this.getSpeciesSlug()) && !this.isSleeping() && !this.isOrderedToSit()
                && !this.isInWater() && !this.isDeadOrDying() && this.getTarget() == null && this.naturalCycle.walking()
                && this.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.isRunning() && goal.getGoal() instanceof NaturalFollowOwnerGoal)
                && SpeciesAssetIndex.clip(appearance(), "ground_run", "run") != null;
    }

    void stopSpontaneousRun() {
        if (this.entityData.get(SPONTANEOUS_RUN)) this.entityData.set(SPONTANEOUS_RUN, false);
        this.spontaneousRunTicks = 0;
        AttributeInstance movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) movement.removeModifier(SPONTANEOUS_RUN_SPEED_ID);
    }

    @Override public boolean canBreatheUnderwater() { return this.isAquaticSpecies() || super.canBreatheUnderwater(); }

    public BehaviorCycle naturalCycle(){return this.naturalCycle;}
    /** Server-authored phase for Alakazam's client render; all other species use their local cycle state. */
    public BehaviorCycle.Phase naturalPhaseForRender(){
        if(this.getSpeciesSlug().equals("alakazam")&&this.level().isClientSide()){
            int ordinal=this.entityData.get(NATURAL_PHASE);
            if(ordinal>=0&&ordinal<BehaviorCycle.Phase.values().length)return BehaviorCycle.Phase.values()[ordinal];
        }
        return this.naturalCycle.phase();
    }
    public boolean isNaturalSurface(){return this.entityData.get(NATURAL_SURFACE);}
    public void chooseNaturalWaterDepth(boolean surface){
        if(SpeciesBehaviorProfiles.isVisitor(this.getSpeciesSlug()))
            this.naturalCycle.chooseWaterDepth(surface);
        this.syncNaturalState();
    }
    public boolean isNightResting(){return this.entityData.get(NIGHT_REST);}
    public boolean commandLanding(){return this.isOrderedToSit() && landsForNightRest()
            && (this.isNightResting() || this.isSleeping());}
    public boolean wantsNaturalLanding(){return this.commandLanding() || (landsForNightRest()
            ||!SpeciesBehaviorProfiles.hoversDuringNightRest(this.getSpeciesSlug()))&&(this.isSleeping()||this.isNightResting())
            ||this.entityData.get(NATURAL_LANDING); }
    public int getSmokeParticleCountForValidation(){return this.smokeParticles;}
    public boolean naturalBehaviorActive(){
        return this.naturalStartDelay==0&&(!this.isInWater()||this.isAquaticSpecies())&&!this.isNightResting()&&!this.isSleeping()&&!this.isOrderedToSit()&&!this.isPassenger()&&!this.isNoAi()
            &&!this.isDeadOrDying()&&this.getTarget()==null&&this.attackAnimationTicks<=0
            &&(this.getOwner()==null||this.isFreeMode()||this.distanceToSqr(this.getOwner())<NATURAL_OWNER_DISTANCE_SQR)
            &&this.goalSelector.getAvailableGoals().stream().noneMatch(goal->goal.isRunning()
                &&goal.getGoal() instanceof NaturalFollowOwnerGoal);
    }
    public double naturalSurface(){
        var column=this.blockPosition();
        if(this.surfaceColumn==null||!column.equals(this.surfaceColumn)||this.tickCount-this.surfaceTick>=10){
            this.cachedSurface=NaturalMovementGoals.surfaceBelow(this.level(),this.getX(),this.getY(),this.getZ());
            this.surfaceColumn=column;this.surfaceTick=this.tickCount;
        }
        return this.cachedSurface;
    }
    private void syncNaturalState(){
        this.entityData.set(NATURAL_LANDING,this.naturalCycle.landing());
        this.entityData.set(NATURAL_FLIGHT, this.naturalCycle.flying() && !this.isNightResting());
        this.entityData.set(NATURAL_PHASE,this.getSpeciesSlug().equals("alakazam")?this.naturalCycle.phase().ordinal():-1);
        this.entityData.set(NATURAL_SURFACE,SpeciesBehaviorProfiles.profile(this.getSpeciesSlug())==SpeciesBehaviorProfiles.Profile.AQUATIC_SURFACE
            ||SpeciesBehaviorProfiles.profile(this.getSpeciesSlug())==SpeciesBehaviorProfiles.Profile.AQUATIC_NEAR_SURFACE
            ||SpeciesBehaviorProfiles.isVisitor(this.getSpeciesSlug())&&(this.naturalCycle.phase()==BehaviorCycle.Phase.SURFACE||this.naturalCycle.phase()==BehaviorCycle.Phase.EXIT_WATER)
            ||SpeciesBehaviorProfiles.profile(this.getSpeciesSlug())==SpeciesBehaviorProfiles.Profile.AQUATIC_CYCLE
                &&this.naturalCycle.phase()==BehaviorCycle.Phase.SURFACE);
    }
    private void tickNaturalCycle(){
        if(this.naturalStartDelay>0&&!this.isNightResting()&&!this.isSleeping()&&!this.isOrderedToSit()&&!this.isPassenger()&&!this.isNoAi()
                &&!this.isDeadOrDying()&&this.getTarget()==null)this.naturalStartDelay--;
        boolean wet=this.isInWater();
        boolean flying=this.isFlyingSpecies();
        double altitude=flying?this.getY()-this.naturalSurface():0.0D;
        if (flying && this.getTarget() != null && canAttack(this.getTarget())) {
            double allowedAltitude = combatFlightHeight();
            double excess = altitude - allowedAltitude;
            if (excess > 0.01D) {
                double step = Math.min(0.08D, excess);
                this.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(0.0D, -step, 0.0D));
                altitude = this.getY() - this.naturalSurface();
            }
        }
        boolean band=flying&&altitude>=this.naturalCycle.minimumAltitude()&&altitude<=this.naturalCycle.maximumAltitude();
        boolean submerged=wet&&this.level().getFluidState(net.minecraft.core.BlockPos.containing(this.getX(),this.getY()+this.getBbHeight()+0.1D,this.getZ())).is(net.minecraft.tags.FluidTags.WATER);
        double waterTop=wet&&this instanceof MinemonAquaticCreature water?water.waterSurface():this.getY();
        boolean surface=wet&&Math.abs(this.getY()-WaterMovementGoal.surfaceSwimY(this,waterTop))<0.3D;
        boolean canDive=wet&&(this.naturalCycle.phase()==BehaviorCycle.Phase.SEEK_WATER
                ||this.naturalCycle.phase()==BehaviorCycle.Phase.SUBMERGED
                ||this.naturalCycle.phase()==BehaviorCycle.Phase.SURFACE)
                &&WaterMovementGoal.canDive(this,this.blockPosition());
        var previousPhase=this.naturalCycle.phase();int previousStage=this.naturalCycle.stage();
        // Alakazam's approved meditation cycle controls its vertical position
        // without gravity. At the landing anchor the collision resolver cannot
        // set vanilla onGround, so report safe support to the cycle explicitly.
        boolean alakazamSupportedLanding=this.getSpeciesSlug().equals("alakazam")
            &&this.naturalCycle.phase()==BehaviorCycle.Phase.LANDING
            &&Math.abs(this.getY()-this.naturalSurface())<0.15D
            &&WaterMovementGoal.safeLandingBelow(this);
        boolean dryGround=(this.onGround()||alakazamSupportedLanding)&&!wet;
        this.naturalCycle.tick(new BehaviorCycle.Observation(this.naturalBehaviorActive(),
            dryGround,
            band,wet,submerged,surface,dryGround,canDive));
        if(previousPhase!=this.naturalCycle.phase()||previousStage!=this.naturalCycle.stage()){
            this.getNavigation().stop();
            // Alakazam's natural AIR phase is a stationary meditation hover.
            // Remove residual ground-wander momentum when takeoff completes;
            // keep its vertical lift untouched.
            if(this.getSpeciesSlug().equals("alakazam")
                    &&this.naturalCycle.phase()==BehaviorCycle.Phase.AIR
                    &&previousPhase!=BehaviorCycle.Phase.AIR){
                var velocity=this.getDeltaMovement();
                this.setDeltaMovement(0.0D,velocity.y,0.0D);
            }
        }
        this.syncNaturalState();
    }

    public String getSelectedAnimationForValidation() { return this.selectedAnimationForValidation; }
    /** Enables a PokéC-only preview state without changing world entities. */
    public void setPokecPreview(boolean preview) {
        this.pokecPreview=preview;
        this.pokecIdleReady=false;
        if(preview){
            setNoAi(true);setNoGravity(true);setDeltaMovement(0.0D,0.0D,0.0D);
            setSleeping(false);setOrderedToSit(false);
        }
    }
    public int getSpontaneousRunCountForValidation() { return this.spontaneousRunCount; }

    public String getSelectedTailFlameAnimationForValidation() { return this.selectedTailFlameAnimationForValidation; }

    private PlayState tailFlamePredicate(AnimationTest<MinemonCreature> event) {
        String clip=SpeciesAssetIndex.clip(this.getSpeciesSlug(), "tail_flame", "tail_flame");
        if (clip == null) return PlayState.STOP;
        event.controller().setAnimation(RawAnimation.begin().thenLoop(clip));
        if (Boolean.getBoolean("minemon.clientSmokeTest")) this.selectedTailFlameAnimationForValidation=clip;
        return PlayState.CONTINUE;
    }

    private boolean usesFastTravelClip() {
        return this.isFollowingRun() || this.isSpontaneouslyRunning() || animationHorizontalSpeedSquared() > 0.073D;
    }

    private double animationHorizontalSpeedSquared() {
        double dx = getX() - xo;
        double dz = getZ() - zo;
        return Math.max(this.getDeltaMovement().horizontalDistanceSqr(), dx*dx + dz*dz);
    }

    private boolean isMoving(AnimationTest<?> event) {
        return !this.isOrderedToSit() && (event.isMoving() || this.getDeltaMovement().horizontalDistanceSqr() > 0.0004D || (this.getX()-this.xo)*(this.getX()-this.xo)+(this.getZ()-this.zo)*(this.getZ()-this.zo)>0.0001D);
    }

    private PlayState blinkPredicate(AnimationTest<MinemonCreature> event) {
        AnimationController<?> controller = event.controller();
        String slug=this.getSpeciesSlug();
        boolean ghostBlinker=slug.equals("haunter")||slug.equals("gengar");
        if (this.isSleeping() || this.isOrderedToSit() || this.isDeadOrDying()
                || (!ghostBlinker&&this.isMoving(event)) || this.attackAnimationTicks > 0) return PlayState.STOP;

        String blink = SpeciesAssetIndex.clip(slug, "blink", "blink");
        if (this.blinkPending && blink != null && (controller.getCurrentRawAnimation()==null || controller.hasAnimationFinished())) {
            controller.reset();
            controller.setAnimation(RawAnimation.begin().thenPlay(blink));
            this.blinkPending = false;
        }
        return PlayState.CONTINUE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationFactory;
    }
}
