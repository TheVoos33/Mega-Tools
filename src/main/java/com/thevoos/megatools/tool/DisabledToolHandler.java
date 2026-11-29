package com.thevoos.megatools.tool;

import com.thevoos.megatools.component.ToolSettings;
import com.thevoos.megatools.items.MultiToolItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Stops broken tools from mining and attacking, and applies the Break and Attack toggles. Break off still
 * allows blocks an empty hand breaks instantly; Attack off only protects living entities other than armor
 * stands. Also refuses Mega Tool breaks of ores the tier is too weak for. Right-click abilities, the menu
 * and storage are unaffected.
 */
public final class DisabledToolHandler
{
    private DisabledToolHandler() {}

    /** Stops the block from starting to break. */
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event)
    {
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (MultiToolItem.isBroken(held))
        {
            event.setCanceled(true);
            MultiToolItem.showBrokenMessage(player);
        }
        else if (isSwitchedOff(held, ToolSettings.BREAK_OFF)
                && !breaksInstantlyByHand(event.getLevel(), event.getPos(), event.getLevel().getBlockState(event.getPos())))
        {
            // Outside creative only the mining is skipped, so the block still receives the click (drawers, AE2
            // parts). Creative breaks on the click itself, so the click is cancelled.
            if (player.getAbilities().instabuild)
                event.setCanceled(true);
            else
                event.setUseItem(TriState.FALSE);
            showMessage(player, "message.megatools.break_disabled");
        }
    }

    /** Refuses the break on the server, also for breaks that don't start with a left click. */
    public static void onBlockBroken(BlockEvent.BreakEvent event)
    {
        Player player = event.getPlayer();
        if (player == null)
            return;
        ItemStack held = player.getMainHandItem();
        if (MultiToolItem.isBroken(held))
            event.setCanceled(true);
        else if (isSwitchedOff(held, ToolSettings.BREAK_OFF) && !breaksInstantlyByHand(event.getLevel(), event.getPos(), event.getState()))
            event.setCanceled(true);
        else if (held.getItem() instanceof MultiToolItem tool && !player.getAbilities().instabuild
                && tool.getTier().tooWeakFor(event.getState()))
            event.setCanceled(true);
    }

    /** Returns whether an empty hand breaks the block in one hit (zero hardness). */
    public static boolean breaksInstantlyByHand(BlockGetter level, BlockPos pos, BlockState state)
    {
        return state.getDestroySpeed(level, pos) == 0.0F;
    }

    /** Cancels the hit entirely: no damage, knockback, sweep or durability loss. */
    public static void onAttackEntity(AttackEntityEvent event)
    {
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (MultiToolItem.isBroken(held))
        {
            event.setCanceled(true);
            MultiToolItem.showBrokenMessage(player);
        }
        else if (isSwitchedOff(held, ToolSettings.ATTACK_OFF) && isAttackable(event.getTarget()))
        {
            event.setCanceled(true);
            showMessage(player, "message.megatools.attack_disabled");
        }
    }

    /** Returns whether the Attack toggle protects this entity: living entities except armor stands. */
    private static boolean isAttackable(Entity target)
    {
        return target instanceof LivingEntity && !(target instanceof ArmorStand);
    }

    private static boolean isSwitchedOff(ItemStack stack, int flag)
    {
        return stack.getItem() instanceof MultiToolItem && ToolData.hasFlag(stack, flag);
    }

    /** Shows an action bar message on the client. */
    private static void showMessage(Player player, String key)
    {
        if (player.level().isClientSide())
            player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW), true);
    }
}
