package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.entity.ElementalProjectile;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Billboard uses the vanilla fireball sprite tinted to the species' first type. */
public final class ElementalProjectileRenderer extends EntityRenderer<ElementalProjectile,ElementalProjectileRenderer.State> {
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("minecraft","textures/item/fire_charge.png");
    public ElementalProjectileRenderer(EntityRendererProvider.Context context){super(context);}
    static class State extends EntityRenderState { int color; }
    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(ElementalProjectile entity,State state,float partial){
        super.extractRenderState(entity,state,partial);
        state.color=entity.color();
    }
    @Override public void submit(State state,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera){
        pose.pushPose();pose.scale(.45F,.45F,.45F);pose.mulPose(camera.orientation);pose.mulPose(Axis.YP.rotationDegrees(180));
        nodes.submitCustomGeometry(pose,net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(TEXTURE),(matrix,out)->{
        int color=state.color,r=color>>16&255,g=color>>8&255,b=color&255;
        out.addVertex(matrix,-.5F,-.5F,0).setColor(r,g,b,255).setUv(0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(matrix,0,1,0);
        out.addVertex(matrix,.5F,-.5F,0).setColor(r,g,b,255).setUv(1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(matrix,0,1,0);
        out.addVertex(matrix,.5F,.5F,0).setColor(r,g,b,255).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(matrix,0,1,0);
        out.addVertex(matrix,-.5F,.5F,0).setColor(r,g,b,255).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(matrix,0,1,0);
        });
        pose.popPose();super.submit(state,pose,nodes,camera);
    }
}
