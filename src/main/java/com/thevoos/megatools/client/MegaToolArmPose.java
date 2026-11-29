package com.thevoos.megatools.client;

import com.thevoos.megatools.tool.MegaToolPoke;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * Third-person arm pose of the Mega Tool: each block break or hit plays a jab forward. While a poke is
 * active, vanilla's arm swing is suppressed. Added to the {@code ArmPose} enum through
 * {@code META-INF/enumextensions.json}; {@code POKE_PARAMS} holds the constructor arguments.
 */
public final class MegaToolArmPose
{
    /** Forward arm offset at the peak of a jab, in model pixels. */
    private static final float THRUST_PIXELS = 3.0F;
    /** Forward arm rotation at the peak of a jab, in radians. */
    private static final float REACH_RADIANS = 0.5F;

    public static final EnumProxy<HumanoidModel.ArmPose> POKE_PARAMS = new EnumProxy<>(
            HumanoidModel.ArmPose.class, false, (IArmPoseTransformer) MegaToolArmPose::applyTransform);

    private MegaToolArmPose() {}

    public static HumanoidModel.ArmPose poke()
    {
        return POKE_PARAMS.getValue();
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
