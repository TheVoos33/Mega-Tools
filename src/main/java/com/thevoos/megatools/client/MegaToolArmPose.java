package com.thevoos.megatools.client;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.items.ModItems;
import com.thevoos.megatools.tool.MegaToolPoke;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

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
            HumanoidModel.ArmPose.class, false, false, (IArmPoseTransformer) MegaToolArmPose::applyTransform);

    /**
     * The poke state of the player being drawn. Models only see a render state, so the state is stored in it
     * when it is filled and read back here.
     */
    private static final ContextKey<MegaToolPoke.State> POKE_STATE = new ContextKey<>(MegaTools.id("poke_state"));

    private MegaToolArmPose() {}

    public static HumanoidModel.ArmPose poke()
    {
        return POKE_PARAMS.getValue();
    }

    /** Stores the poke state in the render state of every player holding a Mega Tool. */
    public static void onRegisterRenderStateModifiers(RegisterRenderStateModifiersEvent event)
    {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier()
        {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState renderState)
            {
                MegaToolPoke.State state = null;
                if (avatar.getMainHandItem().is(ModItems.MEGA_TOOL.get()) || avatar.getOffhandItem().is(ModItems.MEGA_TOOL.get()))
                    state = avatar == Minecraft.getInstance().player
                            ? MegaToolPoke.updateLocal(MegaToolClientExtensions.localWantsTilt())
                            : MegaToolPoke.updateRemote(avatar.getId());
                renderState.setRenderData(POKE_STATE, state); // null clears the last frame's state
            }
        });
    }

    private static void applyTransform(HumanoidModel<?> model, HumanoidRenderState renderState, HumanoidArm arm)
    {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;

        MegaToolPoke.State state = renderState.getRenderData(POKE_STATE);
        float thrust = state == null ? 0.0F : state.thrust();
        boolean poking = state != null && (state.tilt() > 0.0F || thrust > 0.0F);

        // Vanilla's ArmPose.ITEM plus the jab.
        part.xRot = part.xRot * 0.5F - (float) Math.PI / 10.0F - REACH_RADIANS * thrust;
        part.yRot = 0.0F;
        part.z -= THRUST_PIXELS * thrust; // model -Z is forward

        if (poking)
            renderState.attackTime = 0.0F; // no vanilla swing on top of the jab; it is applied after the arm poses
    }
}
