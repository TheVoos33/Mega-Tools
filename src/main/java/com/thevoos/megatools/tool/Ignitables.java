package com.thevoos.megatools.tool;

import com.thevoos.megatools.MegaTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Detects TNT-like blocks, which only react to the real flint and steel item. A block counts if it is a
 * {@code TntBlock} or overrides {@code IBlockExtension#onCaughtFire}, the hook fire uses to set off explosives.
 */
public final class Ignitables
{
    /** Per block class: whether it overrides onCaughtFire. */
    private static final Map<Class<?>, Boolean> CACHE = new ConcurrentHashMap<>();

    private Ignitables() {}

    public static boolean isTnt(BlockState state)
    {
        Block block = state.getBlock();
        return block instanceof TntBlock || CACHE.computeIfAbsent(block.getClass(), Ignitables::overridesOnCaughtFire);
    }

    private static boolean overridesOnCaughtFire(Class<?> blockClass)
    {
        try
        {
            Class<?> declaring = blockClass.getMethod("onCaughtFire", BlockState.class, Level.class, BlockPos.class,
                    Direction.class, LivingEntity.class).getDeclaringClass();
            // The default is in the interface; any class declaring the method overrides it.
            return !declaring.isInterface();
        }
        catch (NoSuchMethodException | SecurityException e)
        {
            MegaTools.LOGGER.debug("Could not check {} for onCaughtFire", blockClass.getName(), e);
            return false;
        }
    }
}
