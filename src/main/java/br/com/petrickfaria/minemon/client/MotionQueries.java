package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.entity.MinemonCreature;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import software.bernie.geckolib.loading.math.MolangQueries;

/** Bedrock query.r functions take a sample delay in ticks. Keep a short
 * history only for rendered creatures, shared by all their animated bones. */
final class MotionQueries {
    private static final String[] CHANNELS = {"yaw_change","pitch_change","velocity_y",
            "velocity_forward","velocity_right","input_forward","input_right","input_up","dive","roll_change"};
    private static final WeakHashMap<MinemonCreature, MotionQueries> HISTORY = new WeakHashMap<>();
    private final float[][] frames = new float[32][CHANNELS.length];
    private int last = Integer.MIN_VALUE;

    static void register() {
        for (int channel=0; channel<CHANNELS.length; channel++) {
            for (int delay=0; delay<32; delay++) {
                int index=channel, ticks=delay;
                MolangQueries.<MinemonCreature>setActorVariable("query.minemon_"+CHANNELS[index]+"_"+ticks,
                        actor -> sample(actor.animatable(),index,ticks));
            }
        }
    }

    static void update(MinemonCreature entity) {
        var history = HISTORY.computeIfAbsent(entity, ignored -> new MotionQueries());
        int tick = entity.tickCount;
        if (history.last == tick) return;
        var velocity = entity.getDeltaMovement();
        double yaw = Math.toRadians(entity.getYRot());
        var frame = history.frames[tick & 31];
        frame[0] = Mth.wrapDegrees(entity.getYRot()-entity.yRotO);
        frame[1] = entity.getXRot()-entity.xRotO;
        frame[2] = (float)velocity.y;
        frame[3] = (float)(velocity.z*Math.cos(yaw)-velocity.x*Math.sin(yaw));
        frame[4] = (float)(-velocity.x*Math.cos(yaw)-velocity.z*Math.sin(yaw));
        frame[5] = entity.zza;
        frame[6] = -entity.xxa;
        frame[7] = entity.yya;
        frame[8] = Mth.clamp(entity.getXRot()/90F,0,1);
        frame[9] = Mth.wrapDegrees(entity.getYRot()-entity.yBodyRot)
                - Mth.wrapDegrees(entity.yRotO-entity.yBodyRotO);
        for(int i=1;i<32 && tick-i>history.last;i++)
            System.arraycopy(frame,0,history.frames[(tick-i)&31],0,frame.length);
        history.last=tick;
    }

    private static double sample(MinemonCreature entity,int channel,int delay){
        update(entity);
        return HISTORY.get(entity).frames[(entity.tickCount-delay)&31][channel];
    }
}
