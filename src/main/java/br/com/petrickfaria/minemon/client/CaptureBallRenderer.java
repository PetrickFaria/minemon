package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.CaptureBallProjectile;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.math.Axis;
public final class CaptureBallRenderer extends EntityRenderer<CaptureBallProjectile,CaptureBallRenderer.State> {
    static class State extends ThrownItemRenderState {
        float tilt, scale;
    }
    private final net.minecraft.client.renderer.item.ItemModelResolver itemRenderer;
    public CaptureBallRenderer(EntityRendererProvider.Context context) {
        super(context);
        itemRenderer = context.getItemModelResolver();
        shadowRadius = .12F;
    }

    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(CaptureBallProjectile ball, State state, float partial){
        super.extractRenderState(ball, state, partial);
        state.tilt = ball.getXRot();
        state.scale = ball.tickCount >= 12 && ball.tickCount <= 15 ? 1.12F : .78F;
        itemRenderer.updateForNonLiving(state.item, ball.renderStack(), net.minecraft.world.item.ItemDisplayContext.GROUND, ball);
    }
    @Override public void submit(State state, com.mojang.blaze3d.vertex.PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera){
        pose.pushPose();
        try {
            pose.translate(0.0D, .12D, 0.0D);
            pose.mulPose(Axis.YP.rotationDegrees(state.ageInTicks * 24.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(state.tilt));
            pose.scale(state.scale,state.scale,state.scale);
            state.item.submit(pose,nodes,state.lightCoords,OverlayTexture.NO_OVERLAY,state.outlineColor);
        } finally { pose.popPose(); }
        super.submit(state,pose,nodes,camera);
    }
}
