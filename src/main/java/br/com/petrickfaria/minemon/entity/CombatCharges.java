package br.com.petrickfaria.minemon.entity;
import net.minecraft.nbt.CompoundTag;
/** Sequential, effective-tick recharge; unloading and defeat do not advance it. */
public final class CombatCharges {
 public static final int CAPACITY=3,RECHARGE_TICKS=180;
 private int charges=CAPACITY,elapsed;
 public int charges(){return charges;} public int elapsed(){return elapsed;}
 public boolean consume(){if(charges==0)return false;charges--;return true;}
 public void tick(boolean active){if(!active||charges==CAPACITY)return;if(++elapsed==RECHARGE_TICKS){charges++;elapsed=0;}}
 public void save(net.minecraft.world.level.storage.ValueOutput n){n.putInt("MinemonRangedCharges",charges);n.putInt("MinemonRangedRecharge",elapsed);}
 public void load(net.minecraft.world.level.storage.ValueInput n){charges=n.keySet().contains("MinemonRangedCharges")?Math.max(0,Math.min(CAPACITY,n.getIntOr("MinemonRangedCharges", 0))):CAPACITY;elapsed=charges==CAPACITY?0:Math.max(0,Math.min(RECHARGE_TICKS-1,n.getIntOr("MinemonRangedRecharge", 0)));}
}
