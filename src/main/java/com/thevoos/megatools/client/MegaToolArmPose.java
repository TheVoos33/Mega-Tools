package com.thevoos.megatools.client;

import com.thevoos.megatools.tool.MegaToolPoke;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.IArmPoseTransformer;

/**
 * Third-person arm pose of the Mega Tool: each block break or hit plays a jab forward. While a poke is
 * active, vanilla's arm swing is suppressed. Added to the {@code ArmPose} enum with {@code ArmPose.create}.
 */
public final class MegaToolArmPose
{
    /** Forward arm offset at the peak of a jab, in model pixels. */
    private static final float THRUST_PIXELS = 3.0F;
    /** Forward arm rotation at the peak of a jab, in radians. */
    private static final float REACH_RADIANS = 0.5F;

    private static HumanoidModel.ArmPose pose;

    private MegaToolArmPose() {}

    /**
     * Adds the pose to the enum. Must run during client mod construction: the arm pose lookup table is sized
     * when the first player model is drawn, and a pose added later crashes the game.
     */
    public static void init()
    {
        if (pose == null)
            pose = HumanoidModel.ArmPose.create("MEGATOOLS_POKE", false, (IArmPoseTransformer) MegaToolArmPose::applyTransform);
    }

    public static HumanoidModel.ArmPose poke()
    {
        return pose;
    }

    private static void applyTransform(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm)
    {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;

        MegaToolPoke.State state = entity == Minecraft.getInstance().player
                ? MegaToolPoke.updateLocal(MegaToolClientExtensions.localWantsTilt())
                : MegaToolPoke.updateRemote(entity.getId());
        float thrust = state == null ? 0.0F : state.thrust();
        boolean poking = state != null && (state.tilt() > 0.0F || thrust > 0.0F);

        // Vanilla's ArmPose.ITEM plus the jab.
        part.xRot = part.xRot * 0.5F - (float) Math.PI / 10.0F - REACH_RADIANS * thrust;
        part.yRot = 0.0F;
        part.z -= THRUST_PIXELS * thrust; // model -Z is forward

        if (poking)
            model.attackTime = 0.0F; // no vanilla swing on top of the jab
    }
}
