package br.com.petrickfaria.minemon.pokec;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import br.com.petrickfaria.minemon.registry.ModEntities;
import java.util.*;

/** Per-player durable PokéC state lives in Forge's player persistent data compound. */
public final class PokecPlayerData {
    private static final String KEY="minemon_gen1_pokec";
    private static final Map<ServerPlayer, Availability> AVAILABILITY = new WeakHashMap<>();

    private record Availability(CompoundTag data, PokecEconomy economy, List<PokecSpecies.Entry> spawnCandidates) {}

    private static CompoundTag data(ServerPlayer p) {
        return availability(p).data();
    }

    private static CompoundTag storedData(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        return root.getCompound(KEY).orElseGet(() -> {
            var data = new CompoundTag();
            root.put(KEY, data);
            return data;
        });
    }

    private static Availability availability(ServerPlayer p) {
        CompoundTag d = storedData(p);
        var economy = PokecEconomy.get();
        var previous = AVAILABILITY.get(p);
        if (previous != null && previous.data() == d && previous.economy() == economy) return previous;

        CompoundTag unlocked=d.getCompoundOrEmpty("unlocked");
        String chosenStarter=d.getStringOr("chosenStarter", "");
        if(d.getBooleanOr("starterChosen", false)&&PokecSpecies.get(chosenStarter)!=null)unlocked.putBoolean(chosenStarter,true);
        CompoundTag deposits=d.getCompoundOrEmpty("deposits");
        for(var species:PokecSpecies.ordered()){
            if(!species.isEvolution()&&deposits.getIntOr(species.slug(), 0)>=economy.souls(species.slug()))unlocked.putBoolean(species.slug(),true);
        }
        for(String starter:PokecEconomy.STARTERS){
            if(!d.getBooleanOr("starterChosen", false)||!starter.equals(chosenStarter))
                if(deposits.getIntOr(starter, 0)<economy.souls(starter))unlocked.remove(starter);
        }
        d.put("unlocked", unlocked);
        CompoundTag disabled = d.getCompoundOrEmpty("disabledSpawn");
        var candidates = PokecSpecies.ordered().stream()
                .filter(species -> unlocked.getBooleanOr(species.slug(), false))
                .filter(species -> ModEntities.SPECIES.containsKey(species.slug()))
                .filter(species -> !disabled.getBooleanOr(species.slug(), false))
                .toList();
        var current = new Availability(d, economy, candidates);
        AVAILABILITY.put(p, current);
        return current;
    }

    static List<PokecSpecies.Entry> spawnCandidates(ServerPlayer player) {
        return availability(player).spawnCandidates();
    }
    public static int coins(ServerPlayer p){return Math.max(0,data(p).getIntOr("coins", 0));}
    public static void setCoins(ServerPlayer p,int amount){data(p).putInt("coins",Math.max(0,amount));}
    public static int trainerLevel(ServerPlayer p){return Math.max(1,Math.min(TrainerProgression.MAX_LEVEL,data(p).getIntOr("trainerLevel", 0) == 0 ? 1 : data(p).getIntOr("trainerLevel", 0)));}
    public static double trainerXp(ServerPlayer p){double value=data(p).getDoubleOr("trainerXp", 0D);return Double.isFinite(value)?Math.max(0.0D,value):0.0D;}
    public static TrainerProgression.Progress addTrainerXp(ServerPlayer p,double amount){
        CompoundTag d=data(p);
        TrainerProgression.Progress next=TrainerProgression.add(new TrainerProgression.Progress(trainerLevel(p),trainerXp(p)),amount);
        d.putInt("trainerLevel",next.level());d.putDouble("trainerXp",next.xpTowardNext());
        br.com.petrickfaria.minemon.network.MinemonNetwork.syncTrainer(p);
        return next;
    }
    public static boolean isUnlocked(ServerPlayer p,String slug){return data(p).getCompoundOrEmpty("unlocked").getBooleanOr(slug, false);}
    public static void unlock(ServerPlayer p, String slug) {
        if (PokecSpecies.get(slug) == null) return;
        var data = storedData(p);
        var unlocked = data.getCompoundOrEmpty("unlocked");
        if (unlocked.getBooleanOr(slug, false)) return;
        unlocked.putBoolean(slug, true);
        data.put("unlocked", unlocked);
        AVAILABILITY.remove(p);
    }
    public static Set<String> unlocked(ServerPlayer p){CompoundTag tag=data(p).getCompoundOrEmpty("unlocked");Set<String> out=new HashSet<>();for(String s:PokecSpecies.ALL.keySet())if(tag.getBooleanOr(s, false))out.add(s);return out;}
    public static int deposited(ServerPlayer p,String slug){return data(p).getCompoundOrEmpty("deposits").getIntOr(slug, 0);}
    public static Map<String,Integer> catalogDeposits(ServerPlayer player) {
        var saved = data(player).getCompoundOrEmpty("deposits");
        var result = new LinkedHashMap<String,Integer>();
        for (var species : PokecSpecies.ordered())
            result.put(species.slug(), Math.max(0, saved.getIntOr(species.slug(), 0)));
        return result;
    }
    public static int addDeposit(ServerPlayer p, String slug) {
        CompoundTag d = storedData(p);
        CompoundTag deposits = d.getCompoundOrEmpty("deposits");
        int amount = deposits.getIntOr(slug, 0) + 1;
        deposits.putInt(slug, amount);
        d.put("deposits", deposits);
        AVAILABILITY.remove(p);
        return amount;
    }
    public static boolean spawnEnabled(ServerPlayer p,String slug){return !data(p).getCompoundOrEmpty("disabledSpawn").getBooleanOr(slug, false);}
    public static void toggleSpawn(ServerPlayer p, String slug) {
        CompoundTag d = storedData(p);
        CompoundTag disabled = d.getCompoundOrEmpty("disabledSpawn");
        disabled.putBoolean(slug, !disabled.getBooleanOr(slug, false));
        d.put("disabledSpawn", disabled);
        AVAILABILITY.remove(p);
    }
    public static boolean usedFreePurchase(ServerPlayer p){return data(p).getBooleanOr("freePurchaseUsed", false);}
    public static void setFreePurchaseUsed(ServerPlayer p){data(p).putBoolean("freePurchaseUsed",true);}
    public static boolean starterChosen(ServerPlayer p){return data(p).getBooleanOr("starterChosen", false);}
    public static String chosenStarter(ServerPlayer p){return data(p).getStringOr("chosenStarter", "");}
    public static boolean starterEggPending(ServerPlayer p){return data(p).getBooleanOr("starterEggPending", false);}
    public static String pendingStarterEgg(ServerPlayer p){return starterEggPending(p)?data(p).getStringOr("chosenStarter", ""):"";}
    public static boolean claimStarter(ServerPlayer p,String slug){
        if(starterChosen(p)||!java.util.Set.of(PokecEconomy.STARTERS).contains(slug)||PokecSpecies.get(slug)==null)return false;
        CompoundTag d=data(p);d.putBoolean("starterChosen",true);d.putString("chosenStarter",slug);d.putBoolean("starterEggPending",true);
        d.getCompoundOrEmpty("unlocked").putBoolean(slug,true);
        AVAILABILITY.remove(p);
        return true;
    }
    public static void finishStarterEgg(ServerPlayer p){data(p).putBoolean("starterEggPending",false);}
    public static int stagedCoins(ServerPlayer p){return Math.max(0,data(p).getIntOr("stagedCoins", 0));}
    public static int stagedSouls(ServerPlayer p){return Math.max(0,data(p).getIntOr("stagedSouls", 0));}
    public static String stagedSoulType(ServerPlayer p){return data(p).getStringOr("stagedSoulType", "");}
    public static void setStagedCoins(ServerPlayer p,int value){data(p).putInt("stagedCoins",Math.max(0,value));}
    public static void setStagedSouls(ServerPlayer p,int value,String type){CompoundTag d=data(p);d.putInt("stagedSouls",Math.max(0,value));d.putString("stagedSoulType",value>0?type:"");}
    public static ItemStack conversionBall(ServerPlayer p){CompoundTag d=data(p);return d.read("conversionBall",ItemStack.CODEC,p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE)).orElse(ItemStack.EMPTY);}
    public static ItemStack conversionOutput(ServerPlayer p){CompoundTag d=data(p);return d.read("conversionOutput",ItemStack.CODEC,p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE)).orElse(ItemStack.EMPTY);}
    public static int conversionResult(ServerPlayer p){return data(p).getIntOr("conversionResult", 0);}
    public static void setConversion(ServerPlayer p,ItemStack ball,ItemStack output,int result){
        CompoundTag d=data(p);
        if(ball.isEmpty())d.remove("conversionBall");else d.store("conversionBall",ItemStack.CODEC,p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),ball);
        if(output.isEmpty())d.remove("conversionOutput");else d.store("conversionOutput",ItemStack.CODEC,p.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),output);
        d.putInt("conversionResult",Math.max(-1,result));
    }
    public static void clearStaged(ServerPlayer p){CompoundTag d=data(p);d.putInt("stagedCoins",0);d.putInt("stagedSouls",0);d.putString("stagedSoulType","");d.remove("conversionBall");d.remove("conversionOutput");d.putInt("conversionResult",-1);}
    public static void copyOnRespawn(net.minecraft.world.entity.player.Player oldPlayer,net.minecraft.world.entity.player.Player newPlayer){
        if(oldPlayer.getPersistentData().contains("MinemonPokecSlots"))newPlayer.getPersistentData().put("MinemonPokecSlots",oldPlayer.getPersistentData().getCompoundOrEmpty("MinemonPokecSlots").copy());
        if(oldPlayer.getPersistentData().contains(KEY))newPlayer.getPersistentData().put(KEY,oldPlayer.getPersistentData().getCompoundOrEmpty(KEY).copy());
    }
    private PokecPlayerData(){}
}
