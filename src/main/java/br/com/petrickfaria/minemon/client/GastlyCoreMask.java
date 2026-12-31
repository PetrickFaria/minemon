package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.entity.ModelMetrics;
import br.com.petrickfaria.minemon.entity.SpeciesDefinitions;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

/** Project each billboard behind the opaque core along its original camera
 * ray. Scaling its size by the same ratio preserves its apparent diameter.
 * Depth testing clips smoke at the actual model, without a global stencil. */
final class GastlyCoreMask {
    static double depthRatio(Entity owner, Camera camera, Vec3 relative, float partial) {
        float scale = SpeciesDefinitions.get("gastly").scale();
        var center = owner.getPosition(partial).subtract(camera.position())
                .add(0, ModelMetrics.bodyCenterY("gastly") * scale, 0);
        var forward = camera.forwardVector();
        double depth = relative.dot(new Vec3(forward));
        if (depth <= .01) return 1;
        return Math.max(1, (center.dot(new Vec3(forward)) + ModelMetrics.bodyWidth("gastly") * scale * .55) / depth);
    }
}
