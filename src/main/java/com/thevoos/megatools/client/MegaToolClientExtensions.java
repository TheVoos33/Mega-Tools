package com.thevoos.megatools.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thevoos.megatools.Config;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.tool.MegaToolMining;
import com.thevoos.megatools.tool.MegaToolPoke;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * Renders the Mega Tool poke animation in first person and supplies the third-person pose, both from
 * {@code MegaToolPoke} state. While left click is held the tool tilts forward and jabs on every break;
 * right-click abilities play vanilla's tool swing instead. Disabled by the {@code megaToolAnimation} option.
 *
 * <p>Vanilla's equip animation also dips on every click, so the tool slides in on its own timer when
 * selected, and follows vanilla's {@code equipProcess} only when switching away.
 */
public final class MegaToolClientExtensions
{
    /** Forward tilt angle, in degrees. */
    private static final float TILT_DEGREES = 90.0F;
    /** Inward turn toward the crosshair while tilted, in degrees. */
    private static final float AIM_IN_DEGREES = 8.0F;
    /** Height of the grip pivot relative to the item's centre. */
    private static final float GRIP_Y = -0.25F;
    /** Jab distance, in blocks. */
    private static final float THRUST_DISTANCE = 0.35F;
    /** Lift while tilted, so the tips sit near the crosshair. */
    private static final float LIFT = 0.12F;

    /** Duration of the equip slide, in milliseconds. */
    private static final long EQUIP_MS = 300;
    /** How far below its resting place an unequipped item sits (vanilla's value). */
    private static final float EQUIP_DROP = 0.6F;
    /** The tool only slides in if it was selected this recently. */
    private static final long EQUIP_WINDOW_MS = 1000;
    /** A gap in first-person drawing longer than this counts as the tool being shown anew. */
    private static final long SHOWN_GAP_MS = 250;
    private static final long NEVER = Long.MIN_VALUE / 4;

    // when the Mega Tool became the selected main-hand item
    private static long selectedAtMs = NEVER;
    private static int trackedSlot = -1;
    private static boolean trackedMega;
    // hotbar slot of the drawn Mega Tool
    private static int shownSlot = -1;
    private static long lastShownMs = NEVER;
    private static long equipStartMs = NEVER;

    private MegaToolClientExtensions() {}

    /** Creates the Mega Tool's client extensions. */
    public static IClientItemExtensions create()
    {
        return new IClientItemExtensions()
        {
            @Override
            public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm,
                                                   ItemStack itemInHand, float partialTick,
                                                   float equipProcess, float swingProcess)
            {
                // Paxels share this item class but keep vanilla rendering.
                if (!MegaToolMining.isMegaTool(itemInHand))
                    return false;
                if (!Config.pokeAnimation())
                    return false;
                // keep vanilla's brush animation
                if (player.isUsingItem() && player.getUseItem() == itemInHand)
                    return false;

                int side = arm == HumanoidArm.RIGHT ? 1 : -1;

                // Vanilla's resting position, lowered only by the mod's own equip slide; equipProcess and swingProcess
                // are ignored so clicking doesn't move the tool.
                float down = equipDown(player, arm, itemInHand, equipProcess);
                poseStack.translate(side * 0.56F, -0.52F - EQUIP_DROP * down, -0.72F);

                // Right-click ability: vanilla's tool swing.
                if (swingProcess > 0.0F && arm == player.getMainArm() && MegaToolPoke.isUseSwing())
                    applyVanillaSwing(poseStack, side, swingProcess);

                MegaToolPoke.State state = MegaToolPoke.updateLocal(localWantsTilt());
                float tilt = ease(state.tilt());
                float thrust = state.thrust();
                if (tilt <= 0.0F && thrust <= 0.0F)
                    return true; // idle: upright and still

                // thrust is 0 until the tilt is complete
                poseStack.translate(0.0F, LIFT * tilt, -THRUST_DISTANCE * thrust);

                // Tilt around the grip, tips turned slightly toward the crosshair.
                poseStack.translate(0.0F, GRIP_Y, 0.0F);
                poseStack.mulPose(Axis.YP.rotationDegrees(side * AIM_IN_DEGREES * tilt));
                poseStack.mulPose(Axis.XP.rotationDegrees(-TILT_DEGREES * tilt)); // negative X moves the top forward
                poseStack.translate(0.0F, -GRIP_Y, 0.0F);
                return true;
            }

            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack itemStack)
            {
                if (!MegaToolMining.isMegaTool(itemStack))
                    return null; // paxels: vanilla pose
                if (!Config.pokeAnimation())
                    return null;
                if (entity.isUsingItem() && entity.getUseItem() == itemStack)
                    return null; // brushing: vanilla pose
                return MegaToolArmPose.poke();
            }
        };
    }

    /** Applies vanilla's first-person tool swing. */
    private static void applyVanillaSwing(PoseStack poseStack, int side, float swing)
    {
        float root = Mth.sqrt(swing);
        poseStack.translate(side * -0.4F * Mth.sin(root * Mth.PI),
                0.2F * Mth.sin(root * Mth.PI * 2.0F),
                -0.2F * Mth.sin(swing * Mth.PI));
        float f = Mth.sin(swing * swing * Mth.PI);
        float f1 = Mth.sin(root * Mth.PI);
        poseStack.mulPose(Axis.YP.rotationDegrees(side * (45.0F + f * -20.0F)));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * f1 * -20.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(f1 * -80.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(side * -45.0F));
    }

    /** Records when the Mega Tool becomes the selected main-hand item; called every client tick. */
    public static void tickEquip(Minecraft mc)
    {
        if (mc.player == null)
        {
            trackedMega = false;
            trackedSlot = -1;
            return;
        }
        boolean mega = MegaToolMining.isMegaTool(mc.player.getMainHandItem());
        int slot = mc.player.getInventory().selected;
        if (mega && (!trackedMega || slot != trackedSlot))
            selectedAtMs = Util.getMillis();
        trackedMega = mega;
        trackedSlot = slot;
    }

    /** Returns how far the main-hand tool is lowered, from 0 (in place) to 1 (fully below). */
    private static float equipDown(LocalPlayer player, HumanoidArm arm, ItemStack itemInHand, float equipProcess)
    {
        if (arm != player.getMainArm())
            return 0.0F;
        long now = Util.getMillis();
        ItemStack actual = player.getMainHandItem();
        int slot = player.getInventory().selected;

        // Switching away: follow vanilla's drop. A new stack of the same item in the same slot is only a data update.
        boolean leaving = itemInHand != actual && (!ItemStack.isSameItem(itemInHand, actual) || slot != shownSlot);
        if (leaving)
        {
            lastShownMs = now;
            return equipProcess;
        }

        // Slide in when newly drawn right after being selected.
        boolean newlyShown = slot != shownSlot || now - lastShownMs > SHOWN_GAP_MS;
        shownSlot = slot;
        lastShownMs = now;
        if (newlyShown && now - selectedAtMs <= EQUIP_WINDOW_MS)
            equipStartMs = now;

        float progress = (now - equipStartMs) / (float) EQUIP_MS;
        return progress >= 1.0F ? 0.0F : 1.0F - ease(Math.max(0.0F, progress));
    }

    /**
     * Returns whether the local player holds left click with a working Mega Tool and no screen open. This
     * ignores the crosshair target, which flickers while mining.
     */
    public static boolean localWantsTilt()
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !mc.options.keyAttack.isDown())
            return false;
        ItemStack held = mc.player.getMainHandItem();
        return MegaToolMining.isMegaTool(held) && !MultiToolItem.isBroken(held);
    }

    /** Smoothstep easing. */
    public static float ease(float x)
    {
        return x * x * (3.0F - 2.0F * x);
    }
}
