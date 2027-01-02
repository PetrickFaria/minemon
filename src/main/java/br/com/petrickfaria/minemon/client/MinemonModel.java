package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.entity.SpeciesAssetIndex;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.BoneSnapshots;
import software.bernie.geckolib.animation.state.BoneSnapshot;

public class MinemonModel extends GeoModel<MinemonCreature> {
    private static final java.util.Set<java.util.UUID> GHOST_EYES_CLOSED_FOR_VALIDATION=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<java.util.UUID> GASTLY_TONGUE_HIDDEN_FOR_VALIDATION=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<java.util.UUID> GENGAR_TEETH_MOUTH_FOR_VALIDATION=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Map<java.util.UUID,Float> GENGAR_SLEEP_BOB_FOR_VALIDATION=new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean ghostEyesClosedForValidation(MinemonCreature entity){return GHOST_EYES_CLOSED_FOR_VALIDATION.contains(entity.getUUID());}
    public static boolean gastlyTongueHiddenForValidation(MinemonCreature entity){return GASTLY_TONGUE_HIDDEN_FOR_VALIDATION.contains(entity.getUUID());}
    public static boolean gengarTeethMouthForValidation(MinemonCreature entity){return GENGAR_TEETH_MOUTH_FOR_VALIDATION.contains(entity.getUUID());}
    public static float gengarSleepBobForValidation(MinemonCreature entity){return GENGAR_SLEEP_BOB_FOR_VALIDATION.getOrDefault(entity.getUUID(),Float.NaN);}

    private static final java.util.Map<MinemonCreature, Boolean> DEWGONG_SLEEPING =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private BoneSnapshots snapshots;

    public BoneSnapshot bone(String name) {
        return snapshots.get(name).orElse(null);
    }

    @Override public BakedGeoModel getBakedModel(Identifier location) {
        var skeleton = super.getBakedModel(location);
        return location.getPath().contains("_pokecube_mobs/") ? MinemonMeshModel.bake(location, skeleton) : skeleton;
    }

    @Override public Identifier getModelResource(GeoRenderState state) {
        return getModelResource(((MinemonRenderer.State)state).entity);
    }

    @Override public Identifier getTextureResource(GeoRenderState state) {
        return getTextureResource(((MinemonRenderer.State)state).entity);
    }

    public Identifier getModelResource(MinemonCreature entity) {
        return location(entity, "models", "geo/" + entity.getSpeciesSlug() + "/" + entity.getSpeciesSlug() + ".geo.json");
    }

    public Identifier getTextureResource(MinemonCreature entity) {
        var definition = entity.appearance();
        var form = definition.textureForms().get(entity.textureForm());
        if (form != null) {
            String path = entity.isShiny() ? form.shiny() : form.texture();
            return Identifier.fromNamespaceAndPath(Minemon.MOD_ID, path.substring("assets/minemon/".length()));
        }
        var sequence = entity.isShiny() && definition.shinyTexture() != null
                ? definition.shinyTextureSequence() : definition.textureSequence();
        if (sequence != null) {
            String path = sequence.frameAt(entity.tickCount).substring("assets/minemon/".length());
            return Identifier.fromNamespaceAndPath(Minemon.MOD_ID, path);
        }
        String normal = location(entity, "textures", "textures/pokemon/" + entity.getSpeciesSlug() + "/" + entity.getSpeciesSlug() + ".png").getPath();
        return entity.isShiny() ? location(entity, "shiny", normal) : Identifier.fromNamespaceAndPath(Minemon.MOD_ID, normal);
    }

    @Override
    public Identifier getAnimationResource(MinemonCreature entity) {
        return location(entity, "animations", "animations/" + entity.getSpeciesSlug() + "/" + entity.getSpeciesSlug() + ".animation.json");
    }

    void adjust(MinemonRenderer.State state, BoneSnapshots bones) {
        this.snapshots = bones;
        try {
            applyPose(state.entity, state);
            if (MinemonRenderer.validationObserver != null)
                MinemonRenderer.validationObserver.accept(state.entity, this);
        } finally {
            this.snapshots = null;
        }
    }

    private void applyPose(MinemonCreature entity, MinemonRenderer.State input) {
        applyDewgongEyeVisibility(entity);
        applyAquaticSleepEyeVisibility(entity);
        applyPidgeWingVisibility(entity);
        applyGastlyTongueVisibility(entity);
        applyHaunterEyeVisibility(entity);
        applyGengarEyeVisibility(entity);
        applyGengarMouthExpression(entity);
        applyHaunterIdleLag(entity);
        applyNaturalBodyMotion(entity);
        applyAquaticSleepFallbackMotion(entity);
        applyAquaticSleepPosture(entity);
        if(entity.isSleeping()||entity.isOrderedToSit())return;
        String slug=entity.getSpeciesSlug();
        boolean headLook=slug.equals("spearow")||slug.equals("fearow")||slug.equals("abra")
            ||slug.equals("kadabra")||slug.equals("alakazam")||slug.equals("bellsprout")
            ||slug.equals("geodude")||slug.equals("golem")||slug.equals("slowpoke")||slug.equals("slowbro")||slug.equals("mewtwo")||slug.equals("mew");
        boolean alakazamFloating=slug.equals("alakazam")
            &&entity.naturalPhaseForRender()==br.com.petrickfaria.minemon.entity.BehaviorCycle.Phase.AIR;
        boolean bodyPitch=slug.equals("mewtwo")||slug.equals("mew");
        boolean expressiveMewtwo=slug.equals("mewtwo")&&entity.appearance().clips().containsKey("attack_ground");
        if((!headLook&&!bodyPitch)||!getModelResource(entity).getPath().contains("_cobblemon_1_8_2/"))return;
        // Source posers declare q.look on a real head bone. Mew uses the native
        // asymmetric yaw/pitch limits from q.look(head, 1, 1, 20, -90, 60, -37).
        var head=headLook?bone("head"):null;
        if(head!=null) {
            float basePitch=slug.equals("fearow")?(entity.isFlyingSpecies()?5.0F:-10.0F):0.0F;
            float minPitch=slug.equals("mew")?-37.0F:(slug.equals("geodude")?-15.0F:-25.0F);
            float maxPitch=slug.equals("fearow")&&entity.isFlyingSpecies()?10.0F:slug.equals("mew")?60.0F:(slug.equals("geodude")?15.0F:25.0F);
            float minYaw=slug.equals("mew")?-90.0F:(slug.equals("geodude")?-15.0F:-60.0F);
            float maxYaw=slug.equals("mew")?20.0F:(slug.equals("geodude")?15.0F:60.0F);
            if(slug.equals("fearow"))
                head.setRotX(head.getRotX()+net.minecraft.util.Mth.clamp((-input.xRot),-10.0F,10.0F)*(float)Math.PI/180.0F);
            else if(alakazamFloating || expressiveMewtwo)
                // Keep the ground-walk head track over the sleeping torso pose;
                // the old q.look assignment replaced that track with a neutral
                // angle and made the head pitch down with the folded torso.
                head.setRotX(head.getRotX()+net.minecraft.util.Mth.clamp((-input.xRot),minPitch,maxPitch)*(float)Math.PI/180.0F);
            else head.setRotX((basePitch+net.minecraft.util.Mth.clamp((-input.xRot),minPitch,maxPitch))*(float)Math.PI/180.0F);
            if(alakazamFloating || expressiveMewtwo)
                head.setRotY(head.getRotY()+net.minecraft.util.Mth.clamp((-input.yRot),minYaw,maxYaw)*(float)Math.PI/180.0F);
            else head.setRotY(net.minecraft.util.Mth.clamp((-input.yRot),minYaw,maxYaw)*(float)Math.PI/180.0F);
        }
        if(bodyPitch) {
            var body=bone("body");
            if(body!=null) {
                float pitch = expressiveMewtwo ? net.minecraft.util.Mth.clamp(-input.xRot,-15F,15F) : -input.xRot;
                body.setRotX(body.getRotX()+pitch*(float)Math.PI/180.0F);
            }
        }
    }

    private void applyDewgongEyeVisibility(MinemonCreature entity) {
        if (!entity.getSpeciesSlug().equals("dewgong")) return;
        boolean sleeping = entity.isSleeping() || entity.isDefeated();
        boolean wasSleeping = DEWGONG_SLEEPING.getOrDefault(entity, true);
        for (String side : java.util.List.of("left", "right")) {
            // The eyelid is parented below the eye bone in the approved source rig.
            // Keep that parent rendered so the closed-lid mesh remains visible over it.
            var eye = bone("eye_" + side);
            if (eye != null) eye.skipRender(false).skipChildrenRender(false);
            for (String overlay : java.util.List.of("eye_highlight_", "eye_angry_", "eye_sad_", "eye_happy_", "eye_hurt_")) {
                var expression = bone(overlay + side);
                if (expression != null) expression.skipRender(sleeping).skipChildrenRender(true);
            }
            var lid = bone("eyelid_" + side);
            if (lid != null) {
                lid.skipRender(false).skipChildrenRender(false);
                // Keep both lids closed while asleep, but write the open position
                // only when waking so the source blink animation can move them.
                if (sleeping || wasSleeping) lid.setTranslateZ(sleeping ? 0.0F : -0.1F);
            }
        }
        DEWGONG_SLEEPING.put(entity, sleeping);
    }

    /** Uses each imported aquatic rig's existing eyelid/closed-eye bones. */
    private void applyAquaticSleepEyeVisibility(MinemonCreature entity) {
        String slug=entity.getSpeciesSlug();
        // Dewgong's imported rig nests each lid under its eye bone; its dedicated
        // visibility handler must keep that parent visible while the lid covers it.
        if(slug.equals("dewgong")||(!br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles.usesSwimmingSleepAnimation(slug)&&!slug.equals("seel")))return;
        boolean sleeping=entity.isSleeping();
        boolean foundRig=false;
        for(String side:java.util.List.of("left","right")){
            for(String name:java.util.List.of("eye_"+side,side+"_eye",side+"eye")){
                var bone=bone(name);
                if(bone!=null){bone.skipRender(sleeping).skipChildrenRender(false);foundRig=true;}
            }
            for(String name:java.util.List.of("pupil_"+side,"eye_highlight_"+side,"eye_angry_"+side,
                    "eye_sad_"+side,"eye_happy_"+side,"eye_hurt_"+side)){
                var bone=bone(name);
                if(bone!=null)bone.skipRender(sleeping).skipChildrenRender(sleeping);
            }
            // Cobblemon Goldeen nests its open eye and three eyelid meshes below
            // eye_left/eye_right. Hide the open eye cube and select the full lid.
            for(String name:java.util.List.of("eyelid_full_"+side,"eyelid_half_"+side,
                    "eyelid_three_quarters_"+side)){
                var lid=bone(name);
                if(lid!=null)lid.skipRender(!sleeping||!name.startsWith("eyelid_full_")).skipChildrenRender(false);
            }
            for(String name:java.util.List.of("eyelid_"+side,"closed_eyelid_"+side,
                    side+"_eye_closed", "eye_"+side+"_closed",side+"eyelid")){
                var bone=bone(name);
                if(bone!=null){bone.skipRender(!sleeping).skipChildrenRender(!sleeping);foundRig=true;}
            }
        }
        // Goldeen's source rig groups both painted eyes on one bone and has no
        // separate eyelid meshes. Flattening that plate produces its closed
        // resting eye line while keeping the source texture untouched.
        var eyes=bone("eyes");
        if(eyes!=null&&(!foundRig||slug.equals("seaking"))){
            eyes.setScaleY(1F*(sleeping?0.08F:1.0F));
        }
        var singleEye=bone("eye");
        var closedEye=bone("eye_closed");
        if(singleEye!=null)singleEye.skipRender(sleeping).skipChildrenRender(false);
        if(closedEye!=null)closedEye.skipRender(!sleeping).skipChildrenRender(!sleeping);
    }

    /** Freeze only the requested aquatic sleepers' main posture after GeckoLib applies their native clips. */
    private void applyAquaticSleepPosture(MinemonCreature entity) {
        if(!entity.isSleeping())return;
        String slug=entity.getSpeciesSlug();
        if(!java.util.Set.of("seadra","tentacool","tentacruel","magikarp","goldeen","seaking").contains(slug))return;
        freezeBone("body");
        freezeBone("torso");
        if(slug.equals("seadra")){
            freezeBone("neck");
            freezeBone("head");
            return;
        }
        if(slug.equals("tentacool")||slug.equals("tentacruel"))return;
        java.util.List<String> still=new java.util.ArrayList<>(java.util.List.of(
                "head","mouth","upper_lip","lower_lip","horn","torso_end"));
        for(String bone:still)freezeBone(bone);
    }

    private void freezeBone(String name) {
        var bone=bone(name);
        if(bone==null)return;
        bone.setTranslateX(0F);
        bone.setTranslateY(0F);
        bone.setTranslateZ(0F);
        bone.setRotX(0F);
        bone.setRotY(0F);
        bone.setRotZ(0F);
    }

    /** Shellder and Cloyster have no imported water-swim clip; keep their shell rigs gently moving. */
    private void applyAquaticSleepFallbackMotion(MinemonCreature entity) {
        if(!entity.isSleeping())return;
        String slug=entity.getSpeciesSlug();
        if(!slug.equals("shellder")&&!slug.equals("cloyster"))return;
        double phase=(entity.tickCount+entity.getId()*0.37D)*0.14D;
        float sway=(float)Math.sin(phase)*0.035F;
        var body=bone("body");
        if(body!=null)body.setRotZ(body.getRotZ()+sway);
        if(slug.equals("shellder")){
            var shell=bone("topshell");
            if(shell!=null)shell.setRotZ(shell.getRotZ()-sway*1.5F);
        }else{
            var left=bone("leftshell");
            var right=bone("rightshell");
            if(left!=null)left.setRotZ(left.getRotZ()+sway);
            if(right!=null)right.setRotZ(right.getRotZ()-sway);
        }
    }

    /** Haunter's idle hands follow the torso with the approved 50-tick (2.5 second) phase lag. */
    private void applyHaunterIdleLag(MinemonCreature entity) {
        if(!entity.getSpeciesSlug().equals("haunter") || entity.isSleeping()
                || entity.isOrderedToSit() || entity.isDeadOrDying()
                || entity.isAttackAnimationActive()
                || entity.getDeltaMovement().horizontalDistanceSqr()>0.0025D)return;
        double ticks=entity.tickCount+entity.getId()*0.37D;
        float bodySway=(float)Math.sin(ticks*0.075D)*0.045F;
        var torso=bone("torso");
        if(torso!=null)torso.setRotX(torso.getRotX()+bodySway);
        float delayed=(float)Math.sin((ticks-br.com.petrickfaria.minemon.entity.GhostLineAnimationRules.HAUNTER_HAND_LAG_TICKS)*0.075D)*0.055F;
        for(String hand:java.util.List.of("hand_left1","hand_right1")) {
            var bone=bone(hand);
            if(bone!=null)bone.setRotZ(bone.getRotZ()+delayed);
        }
    }

    /** Keep the authored teeth mesh selected in every Gengar pose. */
    private void applyGengarMouthExpression(MinemonCreature entity) {
        if(!entity.getSpeciesSlug().equals("gengar"))return;
        boolean teethSelected=false;
        for(String name:java.util.List.of("mouth_closed","mouth_ajar","mouth_open","O_mouth",
                "sad_mouth_closed","sad_mouth_ajar","sad_mouth_open")) {
            var bone=bone(name);
            if(bone==null)continue;
            boolean visible=br.com.petrickfaria.minemon.entity.GhostLineAnimationRules.isGengarTeethMouthBoneVisible(name);
            bone.skipRender(!visible).skipChildrenRender(false);
            if(name.equals("mouth_closed")&&visible)teethSelected=true;
        }
        if (!MinemonRenderer.VALIDATING) return;
        if(teethSelected)GENGAR_TEETH_MOUTH_FOR_VALIDATION.add(entity.getUUID());
        else GENGAR_TEETH_MOUTH_FOR_VALIDATION.remove(entity.getUUID());
    }

    /** Small additive body motion keeps hovering visually distinct from the wing-driven flight clips. */
    private void applyNaturalBodyMotion(MinemonCreature entity) {
        if(entity.isOrderedToSit()||entity.isDefeated())return;
        String slug=entity.getSpeciesSlug();
        if (slug.equals("articuno") || slug.equals("moltres")) return;
        boolean alakazamHover=slug.equals("alakazam")
                &&entity.naturalPhaseForRender()==br.com.petrickfaria.minemon.entity.BehaviorCycle.Phase.AIR;
        boolean hoveringRest=entity.isSleeping()
                &&br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles.hoversDuringNightRest(slug);
        boolean gengarSleep=slug.equals("gengar")&&entity.isSleeping();
        boolean floating=br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles.isFloating(slug)
                &&(entity.isFlyingSpecies()||hoveringRest);
        boolean flying=!floating&&entity.isFlyingSpecies()&&!entity.wantsNaturalLanding();
        if(!floating&&!flying&&!gengarSleep||entity.isSleeping()&&!hoveringRest&&!gengarSleep)return;
        var body=bone("body");
        if(body==null)return;
        double time=entity.tickCount+entity.getId()*0.37D;
        float bob, pitch, roll;
        if(gengarSleep){
            bob=(float)Math.sin(time*0.11D)*0.70F;
            pitch=0.0F;
            roll=0.0F;
            if(MinemonRenderer.VALIDATING)GENGAR_SLEEP_BOB_FOR_VALIDATION.put(entity.getUUID(),bob);
        }else if(alakazamHover){
            // Keep the approved fixed hover height in world physics. This tiny
            // model-space bob matches Abra's subtle float without moving the
            // entity or rotating the meditation pose.
            bob=(float)Math.sin(time*0.105D)*0.34F;
            pitch=0.0F;
            roll=0.0F;
        }else if(floating){
            bob=(float)Math.sin(time*0.105D)*0.34F;
            pitch=(float)Math.sin(time*0.071D)*0.018F;
            roll=(float)Math.cos(time*0.083D)*0.022F;
        }else{
            bob=(float)Math.sin(time*0.082D)*0.22F;
            pitch=(float)Math.sin(time*0.061D)*0.014F;
            roll=(float)Math.cos(time*0.073D)*0.012F;
        }
        if (alakazamHover) {
            // The meditation clip does not key the body bone. Set the bob from
            // its bind snapshot so repeated render frames and repeated hover
            // cycles cannot accumulate a vertical offset.
            body.setTranslateY(0F + bob);
            body.setRotX(0F + pitch);
            body.setRotZ(0F + roll);
        } else {
            body.setTranslateY(body.getTranslateY()+bob);
            body.setRotX(body.getRotX()+pitch);
            body.setRotZ(body.getRotZ()+roll);
        }
    }

    private void applyGastlyTongueVisibility(MinemonCreature entity) {
        if(!entity.getSpeciesSlug().equals("gastly"))return;
        // GeckoLib clamps the source clip's zero tongue scale to a visible sliver.
        // Hide only the unused tongue-open expression; keep the closed mouth and aura untouched.
        var tongueMouth=bone("mouth_tongue_full_open");
        if(tongueMouth!=null)tongueMouth.skipRender(true).skipChildrenRender(true);
        if (!MinemonRenderer.VALIDATING) return;
        if(tongueMouth!=null)GASTLY_TONGUE_HIDDEN_FOR_VALIDATION.add(entity.getUUID());
        else GASTLY_TONGUE_HIDDEN_FOR_VALIDATION.remove(entity.getUUID());
    }

    private void applyHaunterEyeVisibility(MinemonCreature entity) {
        if(!entity.getSpeciesSlug().equals("haunter"))return;
        boolean closed=br.com.petrickfaria.minemon.entity.GhostLineAnimationRules.shouldShowClosedGhostEyes(
                "haunter",entity.isSleeping(),entity.isBlinkingForRender());
        for(String side:java.util.List.of("left","right")) {
            for(String name:java.util.List.of("full_eye_","half_eye_","pupil_")) {
                var open=bone(name+side);
                if(open!=null)open.skipRender(closed).skipChildrenRender(false);
            }
            var lid=bone("closed_eyelid_"+side);
            if(lid!=null)lid.skipRender(!closed).skipChildrenRender(false);
        }
        if (!MinemonRenderer.VALIDATING) return;
        if(closed)GHOST_EYES_CLOSED_FOR_VALIDATION.add(entity.getUUID());
        else GHOST_EYES_CLOSED_FOR_VALIDATION.remove(entity.getUUID());
    }

    private void applyGengarEyeVisibility(MinemonCreature entity) {
        if(!entity.getSpeciesSlug().equals("gengar"))return;
        boolean closed=br.com.petrickfaria.minemon.entity.GhostLineAnimationRules.shouldShowClosedGhostEyes(
                "gengar",entity.isSleeping(),entity.isBlinkingForRender());
        for(String side:java.util.List.of("left","right")) {
            var eye=bone("eye_"+side);
            // Hide only the open-eye cube; the closed-lid descendant must render.
            if(eye!=null)eye.skipRender(closed).skipChildrenRender(false);
            for(String name:java.util.List.of("pupil_","eyelid_","half_eyelid_","sad_eyelid_","happy_eyelid_")) {
                var bone=bone(name+side);
                if(bone!=null)bone.skipRender(closed).skipChildrenRender(closed);
            }
            var closedLid=bone("closed_eyelid_"+side);
            if(closedLid!=null)closedLid.skipRender(!closed).skipChildrenRender(!closed);
        }
        if (!MinemonRenderer.VALIDATING) return;
        if(closed)GHOST_EYES_CLOSED_FOR_VALIDATION.add(entity.getUUID());
        else GHOST_EYES_CLOSED_FOR_VALIDATION.remove(entity.getUUID());
    }

    private void applyPidgeWingVisibility(MinemonCreature entity) {
        String slug=entity.getSpeciesSlug();
        if(!slug.equals("pidgeotto")&&!slug.equals("pidgeot")&&!slug.equals("spearow")&&!slug.equals("fearow")&&!slug.equals("articuno")&&!slug.equals("zapdos")&&!slug.equals("moltres"))return;
        var closed=bone("wings_closed");
        var open=bone("wings_open");
        if(closed==null||open==null)return;

        // GeckoLib 3.1.40 clamps animated zero scale to 0.01, which still
        // renders the alternate rig. Keep the source pose's larger scale as
        // the selected wing pair, and suppress the other hierarchy at render
        // time. This preserves all source wing joints and their keyframes.
        boolean openPairSelected=open.getScaleX()>=closed.getScaleX();
        closed.skipRender(openPairSelected).skipChildrenRender(openPairSelected);
        open.skipRender(!openPairSelected).skipChildrenRender(!openPairSelected);
    }

    private Identifier location(MinemonCreature entity, String category, String fallback) {
        String path = SpeciesAssetIndex.resource(entity.appearance(), category, fallback);
        if (category.equals("models")) path = path.substring("geo/".length()).replace(".geo.json", "");
        if (category.equals("animations")) path = path.substring("animations/".length()).replace(".animation.json", "");
        return Identifier.fromNamespaceAndPath(Minemon.MOD_ID, path);
    }
}
