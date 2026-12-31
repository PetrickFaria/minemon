package br.com.petrickfaria.minemon.entity;

import br.com.petrickfaria.minemon.registry.ModEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.*;
import net.minecraft.world.damagesource.DamageSource;

/** Direct, single-hit damage only: no fire, explosion, terrain edit or area damage. */
public final class ElementalProjectile extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> COLOR=SynchedEntityData.defineId(ElementalProjectile.class,EntityDataSerializers.INT);
    private float damage;
    private java.util.UUID targetId;
    private Vec3 launchPosition;
    private double maxTravelDistance;
    public ElementalProjectile(EntityType<? extends ElementalProjectile> type,Level level){super(type,level);}
    public ElementalProjectile(MinemonCreature attacker,LivingEntity target){
        this(ModEntities.ELEMENTAL_PROJECTILE.get(),attacker.level());
        setOwner(attacker);setPos(attacker.getX(),attacker.getEyeY()-.1,attacker.getZ());
        launchPosition=position();
        maxTravelDistance=attacker.attackRange();
        damage=(float)attacker.pokemonAttackDamage();
        targetId=target.getUUID();
        var types=br.com.petrickfaria.minemon.pokec.PokemonTreatTypes.forSpecies(attacker.getSpeciesSlug());
        entityData.set(COLOR,EggAppearance.color(types.isEmpty()?"normal":types.get(0)));
        Vec3 aim=attacker.attackAimPoint(target);
        Vec3 direction=(aim==null?target.getBoundingBox().getCenter():aim).subtract(position());
        shoot(direction.x,direction.y,direction.z,.65F,0);
    }
    public int color(){return entityData.get(COLOR);}
    /** Damage value attached to this specific server-side shot. */
    public float damageForValidation(){return damage;}
    public boolean getTargetIdForValidation(LivingEntity target){return targetId!=null&&target.getUUID().equals(targetId);}
    float configuredDamageForValidation(){return damage;}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(COLOR,0xFFFFFF);}
    @Override protected double getDefaultGravity(){return 0;}
    @Override protected boolean canHitEntity(net.minecraft.world.entity.Entity entity){
        // This shot is aimed at one authorized target. Creatures crossing its
        // path (including the attacker's allies) must not absorb and waste it.
        if(targetId!=null&&!targetId.equals(entity.getUUID()))return false;
        if(!super.canHitEntity(entity))return false;
        if(getOwner() instanceof MinemonCreature owner && entity instanceof LivingEntity living){
            if(owner.getOwnerUUID()!=null && owner.getOwnerUUID().equals(living.getUUID()))return false;
            if(living instanceof MinemonCreature pokemon && owner.getOwnerUUID()!=null
                    && owner.getOwnerUUID().equals(pokemon.getOwnerUUID()))return false;
        }
        return true;
    }
    @Override protected void onHitEntity(EntityHitResult result){
        if(level().isClientSide())return;
        try {
            if(getOwner() instanceof MinemonCreature owner && !owner.isDefeated()
                    && result.getEntity() instanceof LivingEntity target
                    && target.getUUID().equals(targetId) && owner.canAttack(target)) {
                // Keep the normal mob-projectile source and hurt/invulnerability
                // behavior, while allowing the configured elemental damage to be
                // independent of target armor.
                target.hurtServer((net.minecraft.server.level.ServerLevel) level(), damageSources().source(ELEMENTAL, this, owner), damage);
            }
        } finally {
            // One projectile represents one attack. A blocked hit cannot be retried later.
            discard();
        }
    }
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> ELEMENTAL =
        net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
            net.minecraft.resources.Identifier.fromNamespaceAndPath("minemon_gen1", "elemental"));
    @Override protected void onHitBlock(BlockHitResult result){if(!level().isClientSide())discard();}
    @Override public void tick(){
        // In 1.21.11 ProjectileUtil grows its hit margin each tick. The
        // projectile can start inside the expanded box after narrowly missing
        // its previous edge. The vanilla entry-only ray then skips the target.
        if (hitTargetAlreadyInsideMargin()) return;
        super.tick();
        // ThrowableProjectile applies 0.8 water drag after each movement. Restore
        // the normal 0.99 air retention so a straight shot keeps its intended range.
        if(isInWater())setDeltaMovement(getDeltaMovement().scale(0.99D/0.8D));
        if(!level().isClientSide() && launchPosition!=null && maxTravelDistance>0.0D){
            Vec3 traveled=position().subtract(launchPosition);
            if(traveled.lengthSqr()>maxTravelDistance*maxTravelDistance){
                setPos(launchPosition.add(traveled.normalize().scale(maxTravelDistance)));
                discard();
            }
        }
        // Level 10 companions reach 23 blocks without changing projectile speed;
        // keep the projectile alive long enough to cover that configured range.
        if(!level().isClientSide() && tickCount>60)discard();
    }
    private boolean hitTargetAlreadyInsideMargin() {
        if (!(level() instanceof net.minecraft.server.level.ServerLevel server) || targetId == null
                || !(server.getEntity(targetId) instanceof LivingEntity target) || !canHitEntity(target)) return false;
        Vec3 start = position();
        AABB body = target.getBoundingBox();
        float margin = net.minecraft.world.entity.projectile.ProjectileUtil.computeMargin(this);
        if (!body.inflate(margin).contains(start)) return false;
        Vec3 contact = CombatGeometry.closestPoint(start, body);
        if (launchPosition != null && launchPosition.distanceToSqr(contact) > maxTravelDistance * maxTravelDistance)
            return false;
        var blocked = server.clipIncludingBorder(new net.minecraft.world.level.ClipContext(start, contact,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        if (blocked.getType() != HitResult.Type.MISS) return false;
        var impact = new EntityHitResult(target, start);
        if (net.neoforged.neoforge.event.EventHooks.onProjectileImpact(this, impact)) return false;
        hitTargetOrDeflectSelf(impact);
        return true;
    }

    @Override protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput tag){
        super.addAdditionalSaveData(tag);tag.putInt("ElementColor",color());tag.putFloat("Damage",damage);
        if(targetId!=null)tag.store("Target", net.minecraft.core.UUIDUtil.CODEC,targetId);
        if(launchPosition!=null){tag.putDouble("LaunchX",launchPosition.x);tag.putDouble("LaunchY",launchPosition.y);tag.putDouble("LaunchZ",launchPosition.z);}
        tag.putDouble("MaxTravelDistance",maxTravelDistance);
    }
    @Override protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput tag){
        super.readAdditionalSaveData(tag);entityData.set(COLOR,tag.getIntOr("ElementColor", 0));damage=tag.getFloatOr("Damage", 0F);
        targetId=tag.read("Target", net.minecraft.core.UUIDUtil.CODEC).isPresent()?tag.read("Target", net.minecraft.core.UUIDUtil.CODEC).orElse(null):null;
        launchPosition=tag.keySet().contains("LaunchX")?new Vec3(tag.getDoubleOr("LaunchX", 0D),tag.getDoubleOr("LaunchY", 0D),tag.getDoubleOr("LaunchZ", 0D)):position();
        maxTravelDistance=tag.keySet().contains("MaxTravelDistance")?tag.getDoubleOr("MaxTravelDistance", 0D):40.0D;
    }
}
