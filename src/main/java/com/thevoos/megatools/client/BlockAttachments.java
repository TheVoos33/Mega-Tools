package com.thevoos.megatools.client;

import com.thevoos.megatools.MegaTools;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Finds things other mods attach to a block, so their mod's tools are also auto-swap candidates:
 * <ul>
 *   <li>entities on the block whose types are listed under "attachments" in
 *       {@code megatools-tool-aliases.json}, such as Logistics Network nodes;</li>
 *   <li>Transfer Labels under the crosshair, read through reflection. This part disables itself, logging
 *       once, if the mod's classes change.</li>
 * </ul>
 * Neither mod is a dependency.
 */
public final class BlockAttachments
{
    private static final String TRANSFER_LABELS = "transfer_labels";

    // Transfer Labels methods, looked up once; null if not installed or the lookup failed.
    private static boolean labelsResolved;
    private static Method labelsGetStorage;
    private static Method labelsGetBlocksMap;
    private static Method labelsGetShape;     // null without a label

    private BlockAttachments() {}

    /** Returns the mod ids of entities attached to the targeted block and of a Transfer Label under the crosshair. */
    public static List<String> modsAt(ClientLevel level, Player player, BlockHitResult hit)
    {
        BlockPos pos = hit.getBlockPos();
        List<String> mods = List.of();

        Set<EntityType<?>> types = ToolAliases.attachmentEntities();
        if (!types.isEmpty())
        {
            // Attached entities can be larger than the block; search wider and keep those centred in it.
            for (Entity entity : level.getEntities((Entity) null, new AABB(pos).inflate(0.5D),
                    e -> types.contains(e.getType()) && BlockPos.containing(e.getBoundingBox().getCenter()).equals(pos)))
                mods = add(mods, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace());
        }

        if (isLookingAtTransferLabel(level, player, hit))
            mods = add(mods, TRANSFER_LABELS);
        return mods;
    }

    private static List<String> add(List<String> mods, String mod)
    {
        if (mods.contains(mod))
            return mods;
        if (mods.isEmpty())
            mods = new ArrayList<>(2);
        mods.add(mod);
        return mods;
    }

    /**
     * Returns whether the crosshair is on a Transfer Label, decided as the mod does: the line of sight meets a
     * label plate before the targeted block.
     */
    private static boolean isLookingAtTransferLabel(ClientLevel level, Player player, BlockHitResult hit)
    {
        if (!labelsResolved)
            resolveTransferLabels();
        if (labelsGetStorage == null)
            return false;
        try
        {
            Object storage = labelsGetStorage.invoke(null, level);
            if (storage == null || !(labelsGetBlocksMap.invoke(storage) instanceof Map<?, ?> blocks) || blocks.isEmpty())
                return false;

            // Use one ray for both distances: the hit result comes from the last rendered frame, which is off by more
            // than a plate's thickness while moving.
            BlockPos pos = hit.getBlockPos();
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.blockInteractionRange() + 1.0D));
            BlockHitResult onBlock = level.getBlockState(pos).getShape(level, pos).clip(eye, end, pos);
            double blockDistance = onBlock == null ? Double.MAX_VALUE : eye.distanceTo(onBlock.getLocation());

            // A plate in front of the hit face belongs to the targeted block or the block touching that face.
            if (labelHitBefore(blocks.get(pos), eye, end, blockDistance))
                return true;
            for (Direction direction : Direction.values())
                if (labelHitBefore(blocks.get(pos.relative(direction)), eye, end, blockDistance))
                    return true;
            return false;
        }
        catch (ReflectiveOperationException | RuntimeException e)
        {
            disableTransferLabels(e);
            return false;
        }
    }

    /** Returns whether the line of sight meets one of the block's label plates closer than {@code blockDistance}. */
    private static boolean labelHitBefore(Object labelBlock, Vec3 eye, Vec3 end, double blockDistance) throws ReflectiveOperationException
    {
        if (labelBlock == null)
            return false;
        for (Direction direction : Direction.values())
        {
            // the label's box on that face, or null
            if (labelsGetShape.invoke(labelBlock, direction) instanceof AABB plate)
            {
                Optional<Vec3> point = plate.clip(eye, end);
                if (point.isPresent() && eye.distanceTo(point.get()) < blockDistance)
                    return true;
            }
        }
        return false;
    }

    private static void resolveTransferLabels()
    {
        labelsResolved = true;
        if (!ModList.get().isLoaded(TRANSFER_LABELS))
            return;
        try
        {
            Class<?> clientStorage = Class.forName("com.buuz135.transfer_labels.storage.client.LabelClientStorage");
            Class<?> storage = Class.forName("com.buuz135.transfer_labels.storage.LabelStorage");
            Class<?> labelBlock = Class.forName("com.buuz135.transfer_labels.storage.LabelBlock");
            labelsGetBlocksMap = storage.getMethod("getLabelBlocksMap");
            labelsGetShape = labelBlock.getMethod("collectShapes", Direction.class);
            labelsGetStorage = clientStorage.getMethod("getStorage", ClientLevel.class); // set last: marks the lookup as complete
        }
        catch (ReflectiveOperationException | LinkageError e)
        {
            disableTransferLabels(e);
        }
    }

    private static void disableTransferLabels(Throwable cause)
    {
        labelsGetStorage = null;
        MegaTools.LOGGER.warn("Transfer Labels compatibility switched off: its label storage could not be read "
                + "(auto-swap will not pre-select tools for labels)", cause);
    }
}
