package com.thevoos.megatools.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.thevoos.megatools.Config;
import com.thevoos.megatools.MegaTools;
import net.minecraft.ChatFormatting;
import com.thevoos.megatools.component.ItemEnchantments;
import com.thevoos.megatools.items.EnchantmentPlateItem;
import com.thevoos.megatools.items.ModItems;
import com.thevoos.megatools.items.ModTags;
import com.thevoos.megatools.items.SupportToolItem;
import com.thevoos.megatools.menu.ToolMenu;
import com.thevoos.megatools.tool.LostToolTracker;
import com.thevoos.megatools.tool.LostTools;
import com.thevoos.megatools.tool.ToolData;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Server commands, operator only except {@code recover}:
 * <ul>
 *   <li>{@code /megatools recover}: gives the player their tools that were lost while swapped out because of a bug
 *   (see {@link LostToolTracker}). For every player.</li>
 *   <li>{@code /megatools kit}: gives the player a worn Stone Paxel and every Mega Tool, each with a Support
 *   Tool and torches, the Mega Tools with storable tools inside, and Silk Touch and Fortune Enchantment Plates.</li>
 *   <li>{@code /megatools held_light [true|false]}: shows or sets {@link Config#HELD_LIGHT} for the server.</li>
 * </ul>
 */
public final class MegaToolsCommand
{
    /** Tools the kit stores first, when their mod is installed and they are storable. */
    private static final List<String> KIT_STORED_TOOLS = List.of("sfm:labelgun", "ae2:certus_quartz_wrench", "pipez:wrench", "expatternprovider:wireless_tool", "create:wrench");
    /** Uses left on the stored shears. */
    private static final int KIT_SHEARS_USES = 2;
    /** How many random storable items the kit stores after those. */
    private static final int KIT_RANDOM_ITEMS = 3;
    /** Uses left on the Stone Paxel. */
    private static final int KIT_PAXEL_USES = 60;

    private MegaToolsCommand() {}

    public static void onRegisterCommands(RegisterCommandsEvent event)
    {
        event.getDispatcher().register(Commands.literal(MegaTools.MODID)
                .then(Commands.literal("recover")
                        .executes(ctx -> recover(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("kit")
                        .requires(source -> source.hasPermission(Commands.LEVEL_ADMINS))
                        .executes(MegaToolsCommand::giveKit))
                .then(Commands.literal("held_light")
                        .requires(source -> source.hasPermission(Commands.LEVEL_ADMINS))
                        .executes(MegaToolsCommand::showHeldLight)
                        .then(Commands.argument("on", BoolArgumentType.bool())
                                .executes(ctx ->
                                {
                                    Config.HELD_LIGHT.set(BoolArgumentType.getBool(ctx, "on"));
                                    Config.HELD_LIGHT.save();
                                    boolean on = Config.HELD_LIGHT.get();
                                    MegaTools.LOGGER.info("Held tool light switched {} by {}", on ? "on" : "off", ctx.getSource().getTextName());
                                    ctx.getSource().sendSuccess(() -> heldLightMessage(), true); // broadcast to other operators
                                    return Command.SINGLE_SUCCESS;
                                }))));
    }

    /**
     * Gives the player their lost tools, as many as fit in the inventory.
     *
     * @param player the player
     * @return the number of tools given
     */
    public static int recover(ServerPlayer player)
    {
        LostTools tools = LostTools.get(player.server);
        List<LostTools.Lost> lost = tools.of(player.getUUID());
        if (lost.isEmpty())
            player.sendSystemMessage(Component.translatable("command.megatools.recover.none"));
        int given = 0;
        for (LostTools.Lost entry : lost)
        {
            if (player.getInventory().getFreeSlot() < 0)
            {
                player.sendSystemMessage(Component.translatable("command.megatools.recover.full", lost.size() - given));
                break;
            }
            ItemStack tool = entry.origin().tool().copy();
            Component name = tool.getHoverName();
            tools.recover(entry.origin().id()); // first, so the old copy can't be used as well
            player.getInventory().add(tool);
            MegaTools.LOGGER.info("{} recovered the lost {} (swap {})", player.getGameProfile().getName(),
                    name.getString(), entry.origin().id());
            player.sendSystemMessage(Component.translatable("command.megatools.recover.success", name));
            given++;
        }
        return given;
    }

    private static int showHeldLight(CommandContext<CommandSourceStack> ctx)
    {
        ctx.getSource().sendSuccess(MegaToolsCommand::heldLightMessage, false);
        return Command.SINGLE_SUCCESS;
    }

    private static Component heldLightMessage()
    {
        boolean on = Config.HELD_LIGHT.get();
        return Component.translatable("command.megatools.held_light",
                Component.translatable(on ? "options.on" : "options.off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private static int giveKit(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException
    {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayerOrException();

        List<ItemStack> kit = buildKit(player);
        for (ItemStack stack : kit)
        {
            // add() shrinks the stack by what fit; drop the rest
            if (!player.getInventory().add(stack) && !stack.isEmpty())
                player.drop(stack, false);
        }

        MegaTools.LOGGER.info("Gave the Mega Tools kit to {}", player.getGameProfile().getName());
        source.sendSuccess(() -> Component.translatable("command.megatools.kit.success", player.getDisplayName()), true);
        return Command.SINGLE_SUCCESS;
    }

    private static List<ItemStack> buildKit(ServerPlayer player)
    {
        List<ItemStack> kit = new ArrayList<>();
        kit.add(withUsesLeft(equipped(ModItems.STONE_PAXEL.get(), List.of()), KIT_PAXEL_USES));
        List<ItemStack> storable = storableItems(player);
        for (Item megaTool : ModItems.megaTools()) // includes the Allthemodium tiers when installed
            kit.add(equipped(megaTool, storable));
        kit.add(plate(Enchantments.SILK_TOUCH, "Silk Touch"));
        kit.add(plate(Enchantments.BLOCK_FORTUNE, "Fortune"));
        return kit;
    }

    /** Returns the tool with a Support Tool, a stack of torches and copies of the items in its storage. */
    private static ItemStack equipped(Item item, List<ItemStack> storage)
    {
        ItemStack tool = new ItemStack(item);
        ToolData.setSupportTool(tool, new ItemStack(ModItems.SUPPORT_TOOL.get()));
        ToolData.setTorches(tool, new ItemStack(Items.TORCH, 64));
        if (!storage.isEmpty())
            ToolData.setStorage(tool, storage.stream().map(ItemStack::copy).toList());
        return tool;
    }

    /**
     * Returns the items each Mega Tool stores: the {@link #KIT_STORED_TOOLS} that are installed, shears with
     * {@link #KIT_SHEARS_USES} uses left and {@link #KIT_RANDOM_ITEMS} random other items, all storable.
     */
    private static List<ItemStack> storableItems(ServerPlayer player)
    {
        List<ItemStack> items = new ArrayList<>();
        for (String id : KIT_STORED_TOOLS)
            BuiltInRegistries.ITEM.getOptional(new ResourceLocation(id))
                    .map(ItemStack::new)
                    .filter(ToolMenu.StorageSlot::canStore)
                    .ifPresent(items::add);
        ItemStack shears = withUsesLeft(new ItemStack(Items.SHEARS), KIT_SHEARS_USES);
        if (ToolMenu.StorageSlot.canStore(shears))
            items.add(shears);

        List<ItemStack> others = new ArrayList<>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(ModTags.STORABLE_ITEM))
        {
            ItemStack stack = new ItemStack(holder.value());
            if (!(stack.getItem() instanceof SupportToolItem) && ToolMenu.StorageSlot.canStore(stack)
                    && items.stream().noneMatch(item -> item.is(stack.getItem())))
                others.add(stack);
        }
        Collections.shuffle(others, new Random(player.getRandom().nextLong()));
        items.addAll(others.subList(0, Math.min(KIT_RANDOM_ITEMS, others.size())));
        return items;
    }

    /** Damages the stack so it has {@code uses} uses left; unbreakable stacks are unchanged. */
    private static ItemStack withUsesLeft(ItemStack stack, int uses)
    {
        if (stack.isDamageableItem())
            stack.setDamageValue(Math.max(0, stack.getMaxDamage() - uses));
        return stack;
    }

    /** Returns a renamed Enchantment Plate holding the enchantment at its maximum level. */
    private static ItemStack plate(Enchantment enchantment, String name)
    {
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(enchantment, enchantment.getMaxLevel());
        ItemStack plate = new ItemStack(ModItems.ENCHANTMENT_PLATE.get());
        EnchantmentPlateItem.setStored(plate, enchantments.toImmutable());
        plate.setHoverName(Component.literal(name));
        return plate;
    }
}
