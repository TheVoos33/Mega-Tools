package com.thevoos.megatools.block;

import com.mojang.serialization.MapCodec;
import com.thevoos.megatools.tool.ToolLightManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Invisible, untargetable light block placed near players holding a lit tool (see {@code ToolLightManager}).
 * It can be waterlogged, gives way to flowing fluids and removes itself once no player's light uses it.
 */
public class ToolLightBlock extends Block implements SimpleWaterloggedBlock
{
    public static final MapCodec<ToolLightBlock> CODEC = simpleCodec(ToolLightBlock::new);
    public static final IntegerProperty LEVEL = BlockStateProperties.LEVEL;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final int CHECK_TICKS = 40;

    public ToolLightBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 14).setValue(WATERLOGGED, false));
    }

    @Override
    public MapCodec<? extends Block> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LEVEL, WATERLOGGED);
    }

    @Override
    public RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state)
    {
        return state.getFluidState().isEmpty();
    }

    /** Accepts any fluid: water sources waterlog the block, other fluids replace it. */
    @Override
    public boolean canPlaceLiquid(@Nullable LivingEntity user, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid)
    {
        return !state.getValue(WATERLOGGED);
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState)
    {
        if (state.getValue(WATERLOGGED))
            return false;
        if (fluidState.getType() == Fluids.WATER)
            return SimpleWaterloggedBlock.super.placeLiquid(level, pos, state, fluidState);
        // Flowing water, lava and modded fluids replace the block like air.
        if (!level.isClientSide())
            level.setBlock(pos, fluidState.createLegacyBlock(), Block.UPDATE_ALL);
        return true;
    }

    @Override
    public FluidState getFluidState(BlockState state)
    {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                  Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random)
    {
        if (state.getValue(WATERLOGGED))
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        if (!level.isClientSide())
            level.scheduleTick(pos, this, CHECK_TICKS);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (ToolLightManager.isActiveLight(level, pos))
            level.scheduleTick(pos, this, CHECK_TICKS);
        else
        {
            level.setBlock(pos, emptyState(state), ToolLightManager.SET_FLAGS);
            ToolLightManager.noteLightChange(level, pos); // the client may have missed the change in a freshly loaded chunk
        }
    }

    /** Returns the state this block reverts to: water if waterlogged, otherwise air. */
    public static BlockState emptyState(BlockState lightState)
    {
        return lightState.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }
}
