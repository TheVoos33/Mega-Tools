package com.thevoos.megatools.items;

import com.thevoos.megatools.KeyNames;
import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.StoredTorches;
import com.thevoos.megatools.component.ToolSettings;
import com.thevoos.megatools.tool.Ignitables;
import com.thevoos.megatools.tool.LightSources;
import com.thevoos.megatools.tool.MegaToolPoke;
import com.thevoos.megatools.tool.ToolData;
import com.thevoos.megatools.tool.ToolLightManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.core.Holder;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import java.util.function.Consumer;

/**
 * Item class of every paxel and Mega Tool tier; behaviour differences come from {@link ToolTier}.
 *
 * <p>Mining uses a {@link Tool} component covering pickaxe, axe, shovel and hoe blocks, cobwebs and, with
 * a Support Tool, shears blocks. Right-click abilities delegate to the vanilla axe, shovel, hoe, shears,
 * brush and flint and steel items using this stack, and {@link #canPerformAction} enforces the toggles.
 * Shear, Brush and Ignite need a Support Tool in the Support Tool slot.
 */
public class MultiToolItem extends Item
{
    private final ToolTier tier;
    /** Mining rules without the shears speeds, used while the shears ability is inactive. */
    private final Tool toolWithoutShears;

    public MultiToolItem(ToolTier tier, Item.Properties properties)
    {
        super(applyTier(tier, properties));
        this.tier = tier;
        this.toolWithoutShears = createToolComponent(tier, false);
    }

    public ToolTier getTier()
    {
        return tier;
    }

    /**
     * Returns whether the tool is at its last point of durability. A broken tool can't mine, attack or use
     * abilities, but its menu, storage and plates still work.
     */
    public static boolean isBroken(ItemStack stack)
    {
        return stack.getItem() instanceof MultiToolItem
                && stack.isDamageableItem()
                && stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    /** Limits damage so the tool keeps at least 1 durability and is never destroyed. */
    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<Item> onBroken)
    {
        if (amount <= 0 || !stack.isDamageableItem())
            return amount; // repairs and unbreakable tools are unaffected
        int usableLeft = stack.getMaxDamage() - 1 - stack.getDamageValue();
        return Math.max(0, Math.min(amount, usableLeft));
    }

    /** Keeps directly set damage from going past 1 durability. */
    @Override
    public void setDamage(ItemStack stack, int damage)
    {
        int max = stack.getMaxDamage();
        super.setDamage(stack, max > 0 ? Math.min(damage, max - 1) : damage);
    }

    /** Returns whether the stack is a Mega Tool of any tier. */
    public static boolean isMegaTool(ItemStack stack)
    {
        return stack.getItem() instanceof MultiToolItem tool && tool.getTier().isMega();
    }

    /** Shows the broken tool message on the client. */
    public static void showBrokenMessage(Player player)
    {
        if (player.level().isClientSide())
            player.sendOverlayMessage(Component.translatable("message.megatools.tool_broken").withStyle(ChatFormatting.RED));
    }

    private static Item.Properties applyTier(ToolTier tier, Item.Properties properties)
    {
        properties.component(DataComponents.TOOL, createToolComponent(tier, tier.supportTools()))
                  // Loses 1 durability per hit, like a sword.
                  .component(DataComponents.WEAPON, new Weapon(1))
                  .attributes(createAttributes(tier))
                  .setNoCombineRepair();
        tier.applyRepairItem(properties); // anvil repair material; the Mega Tools have none

        if (tier.durability() > 0)
            properties.durability(tier.durability());   // also limits the stack size to 1
        else
            properties.stacksTo(1);

        if (tier.isMega())
            properties.fireResistant().rarity(Rarity.EPIC);
        else if (tier == ToolTier.NETHERITE)
            properties.fireResistant();

        return properties;
    }

    /**
     * Builds the mining rules. The first matching rule sets the speed; the first rule with a drop flag decides drops.
     */
    private static Tool createToolComponent(ToolTier tier, boolean withShears)
    {
        // Bind the tags like vanilla's tool materials do.
        HolderGetter<Block> blocks = BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
        List<Tool.Rule> rules = new ArrayList<>();
        // Blocks this tier is too weak for mine without dropping.
        if (!tier.isMega())
            rules.add(Tool.Rule.deniesDrops(blocks.getOrThrow(tier.incorrectBlocksForDrops())));
        rules.add(Tool.Rule.minesAndDrops(HolderSet.direct(Block::builtInRegistryHolder, Blocks.COBWEB), 15.0F));
        // Shears speeds; only used while the shears ability is active (see getDestroySpeed).
        if (withShears)
        {
            rules.add(Tool.Rule.overrideSpeed(blocks.getOrThrow(BlockTags.LEAVES), 15.0F));
            rules.add(Tool.Rule.overrideSpeed(blocks.getOrThrow(BlockTags.WOOL), 5.0F));
            rules.add(Tool.Rule.overrideSpeed(HolderSet.direct(Block::builtInRegistryHolder, Blocks.VINE, Blocks.GLOW_LICHEN), 2.0F));
        }
        rules.add(Tool.Rule.minesAndDrops(blocks.getOrThrow(ModTags.MINEABLE_WITH_PAXEL), tier.miningSpeed()));
        // The Mega Tool takes no damage from mining. Like other tools, it breaks blocks in creative.
        return new Tool(rules, 1.0F, tier.isMega() ? 0 : 1, true);
    }

    /** Attack modifiers; the values are totals, so the player's base damage (1) and speed (4) are subtracted. */
    private static ItemAttributeModifiers createAttributes(ToolTier tier)
    {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, tier.attackDamage() - 1.0D, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, tier.attackSpeed() - 4.0D, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /**
     * Plays the equip animation only on a real switch. The default re-equips whenever the stack is replaced,
     * which happens on every data change of these tools.
     */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged)
    {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    /**
     * Light level for shader handheld lighting. Matches Iris's {@code IrisItemLightProvider} method, which
     * Iris adds to every item, so it is used when Iris is installed without a dependency on it.
     */
    public int getLightEmission(Player player, ItemStack stack)
    {
        return LightSources.givesLight(stack) ? ToolLightManager.LIGHT_LEVEL : 0;
    }

    /**
     * Lets the first-person renderer tell an ability swing from a mining swing; the vanilla swing always runs.
     */
    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand)
    {
        if (tier.isMega() && hand == InteractionHand.MAIN_HAND && entity instanceof Player player && player.isLocalPlayer())
            MegaToolPoke.onLocalSwing();
        return false;
    }

    /** Uses the shears speeds only while the shears ability is active. */
    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state)
    {
        if (tier.isMega() && state.is(ModTags.NOT_MINEABLE))
            return 1.0F; // not the correct tool: hand speed
        if (tier.supportTools() && !ToolData.supportAbility(stack, ToolSettings.SHEAR))
            return toolWithoutShears.getMiningSpeed(state);
        return super.getDestroySpeed(stack, state);
    }

    /**
     * The Mega Tools are the correct tool for every block except {@code #megatools:not_mineable} and ores
     * their tier is too weak for.
     */
    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state)
    {
        if (isBroken(stack))
            return false;
        if (tier.isMega())
            return !state.is(ModTags.NOT_MINEABLE) && !tier.tooWeakFor(state);
        return super.isCorrectToolForDrops(stack, state);
    }

    /** Returns the item abilities the tool has; the right-click abilities follow their toggles. */
    @Override
    public boolean canPerformAction(ItemInstance instance, ItemAbility ability)
    {
        // Also asked for item templates such as recipe results; read those as a stack.
        ItemStack stack = instance instanceof ItemStack itemStack ? itemStack
                : instance instanceof ItemStackTemplate template ? template.create() : ItemStack.EMPTY;
        if (stack.isEmpty() || isBroken(stack))
            return false;
        ToolSettings settings = ToolData.getSettings(stack);

        if (ability == ItemAbilities.AXE_STRIP || ability == ItemAbilities.AXE_SCRAPE || ability == ItemAbilities.AXE_WAX_OFF)
            return settings.has(ToolSettings.STRIP);
        if (ability == ItemAbilities.SHOVEL_FLATTEN)
            return settings.has(ToolSettings.PATH);
        if (ability == ItemAbilities.HOE_TILL)
            return settings.has(ToolSettings.TILL);
        // Other mods' blocks and loot tables also query these abilities.
        if (ItemAbilities.DEFAULT_SHEARS_ACTIONS.contains(ability))
            return ToolData.supportAbility(stack, ToolSettings.SHEAR);
        if (ItemAbilities.DEFAULT_BRUSH_ACTIONS.contains(ability))
            return ToolData.supportAbility(stack, ToolSettings.BRUSH);
        if (ItemAbilities.DEFAULT_FLINT_ACTIONS.contains(ability))
            return ToolData.supportAbility(stack, ToolSettings.IGNITE);

        return ItemAbilities.DEFAULT_AXE_ACTIONS.contains(ability)
                || ItemAbilities.DEFAULT_SHOVEL_ACTIONS.contains(ability)
                || ItemAbilities.DEFAULT_HOE_ACTIONS.contains(ability)
                || ability == ItemAbilities.SWORD_SWEEP;
    }

    // Right click on a block, in priority order: brush, TNT, torch, strip, path/till, trim, ignite.

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        ItemStack stack = context.getItemInHand();
        if (isBroken(stack))
        {
            if (context.getPlayer() != null)
                showBrokenMessage(context.getPlayer());
            return InteractionResult.PASS;
        }
        ToolSettings settings = ToolData.getSettings(stack);
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();

        boolean support = ToolData.hasSupportTool(stack);

        if (support && settings.has(ToolSettings.BRUSH) && player != null && isBrushable(level, pos))
        {
            player.startUsingItem(context.getHand());
            return InteractionResult.CONSUME;
        }

        // TNT only reacts to the real flint and steel item, so it is lit directly.
        if (support && settings.has(ToolSettings.IGNITE))
        {
            InteractionResult tnt = tryIgniteTnt(context, stack);
            if (tnt.consumesAction()) return tnt;
        }

        // Before strip, path and till, which would otherwise always win on logs, grass and dirt.
        if (settings.has(ToolSettings.PLACE_TORCH))
        {
            InteractionResult torch = tryPlaceTorch(context, stack);
            if (torch.consumesAction()) return torch;
        }

        if (settings.has(ToolSettings.STRIP))
        {
            InteractionResult result = Items.IRON_AXE.useOn(context);
            if (result.consumesAction()) return result;
        }

        // Path and till both work on grass and dirt; sneaking tries till first.
        boolean sneaking = player != null && player.isSecondaryUseActive();
        Item first = sneaking ? Items.IRON_HOE : Items.IRON_SHOVEL;
        Item second = sneaking ? Items.IRON_SHOVEL : Items.IRON_HOE;
        InteractionResult result = tryDigAction(first, settings, context);
        if (result.consumesAction()) return result;
        result = tryDigAction(second, settings, context);
        if (result.consumesAction()) return result;

        // Trims growing plants so they stop growing.
        if (support && settings.has(ToolSettings.SHEAR))
        {
            InteractionResult trim = Items.SHEARS.useOn(context);
            if (trim.consumesAction()) return trim;
        }

        if (support && settings.has(ToolSettings.IGNITE))
        {
            InteractionResult ignite = Items.FLINT_AND_STEEL.useOn(context);
            if (ignite.consumesAction()) return ignite;
        }
        return InteractionResult.PASS;
    }

    /** Ignites TNT-like blocks (see {@link Ignitables}) the way flint and steel does. */
    private static InteractionResult tryIgniteTnt(UseOnContext context, ItemStack tool)
    {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!Ignitables.isTnt(state))
            return InteractionResult.PASS;

        Player player = context.getPlayer();
        if (!level.isClientSide())
        {
            // not primed, e.g. TNT explosions disabled by a game rule: the block stays
            if (!state.onCaughtFire(level, pos, context.getClickedFace(), player))
                return InteractionResult.FAIL;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
            if (player != null)
            {
                tool.hurtAndBreak(1, player, context.getHand().asEquipmentSlot());
                player.awardStat(Stats.ITEM_USED.get(Items.FLINT_AND_STEEL));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Places one torch from the torch slot like the torch item would. The stored count is only reduced on the
     * server and not in creative.
     */
    private static InteractionResult tryPlaceTorch(UseOnContext context, ItemStack tool)
    {
        ItemStack torches = ToolData.getTorches(tool);
        if (torches.isEmpty() || !(torches.getItem() instanceof BlockItem blockItem))
            return InteractionResult.PASS;

        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(),
                context.getClickedPos(), context.isInside());
        BlockPlaceContext place = new BlockPlaceContext(context.getLevel(), context.getPlayer(),
                context.getHand(), torches.copyWithCount(1), hit);
        InteractionResult result = blockItem.place(place);

        Player player = context.getPlayer();
        if (result.consumesAction() && !context.getLevel().isClientSide()
                && (player == null || !player.getAbilities().instabuild))
            ToolData.setTorches(tool, torches.copyWithCount(torches.getCount() - 1));
        return result;
    }

    /** Migrates the legacy light slot: a torch moves to the torch slot, anything else goes to the player. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot)
    {
        if (!stack.has(ModDataComponents.TOOL_LIGHT.get()))
            return;
        ItemStack legacy = ToolData.getLegacyLight(stack);
        stack.remove(ModDataComponents.TOOL_LIGHT.get());
        if (legacy.isEmpty())
            return;

        ItemStack current = ToolData.getTorches(stack);
        boolean fits = LightSources.isTorch(legacy)
                && (current.isEmpty() || ItemStack.isSameItemSameComponents(current, legacy))
                && current.getCount() + legacy.getCount() <= StoredTorches.MAX;
        if (fits)
            ToolData.setTorches(stack, legacy.copyWithCount(current.getCount() + legacy.getCount()));
        else if (entity instanceof Player player && !player.getInventory().add(legacy))
            player.drop(legacy, false);
    }

    private static InteractionResult tryDigAction(Item vanillaTool, ToolSettings settings, UseOnContext context)
    {
        if (vanillaTool == Items.IRON_SHOVEL && !settings.has(ToolSettings.PATH)) return InteractionResult.PASS;
        if (vanillaTool == Items.IRON_HOE && !settings.has(ToolSettings.TILL)) return InteractionResult.PASS;
        return vanillaTool.useOn(context);
    }

    /**
     * Returns whether right click starts brushing this block: a {@code BrushableBlock}, a block with a
     * {@code BrushableBlockEntity}, or a block in {@code #megatools:brushable}.
     */
    private static boolean isBrushable(Level level, BlockPos pos)
    {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof BrushableBlock
                || state.is(ModTags.BRUSHABLE)
                || level.getBlockEntity(pos) instanceof BrushableBlockEntity;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity)
    {
        return ToolData.hasSupportTool(stack) ? 200 : 0; // same as the vanilla brush
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack)
    {
        return ToolData.hasSupportTool(stack) ? ItemUseAnimation.BRUSH : ItemUseAnimation.NONE;
    }

    /** Forwards each use tick to the vanilla brush. */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration)
    {
        if (ToolData.supportAbility(stack, ToolSettings.BRUSH) && !isBroken(stack))
            Items.BRUSH.onUseTick(level, entity, stack, remainingUseDuration);
        else
            entity.releaseUsingItem();
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand)
    {
        if (!ToolData.supportAbility(stack, ToolSettings.SHEAR))
            return InteractionResult.PASS;
        if (isBroken(stack))
        {
            showBrokenMessage(player);
            return InteractionResult.PASS;
        }
        // Works for every IShearable mob.
        return Items.SHEARS.interactLivingEntity(stack, player, target, hand);
    }

    /*
     * The tools are never enchanted directly: their enchantments come from the loaded Enchantment Plate.
     * They are kept out of the vanilla tool item tags so vanilla enchanting doesn't apply to them.
     */

    // The enchanting table never accepts the tool: it has no enchantable component.

    /** Blocks enchanting the tool in an anvil or with /enchant; plates are used instead. */
    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment)
    {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag)
    {
        if (isBroken(stack))
        {
            Item material = switch (tier)
            {
                case STONE -> Items.COBBLESTONE;
                case IRON -> Items.IRON_INGOT;
                case DIAMOND -> Items.DIAMOND;
                case NETHERITE -> Items.NETHERITE_INGOT;
                default -> null; // Mega Tools have no repair recipe
            };
            tooltip.accept(Component.translatable("tooltip.megatools.broken").withStyle(ChatFormatting.RED));
            if (material != null)
                tooltip.accept(Component.translatable("tooltip.megatools.repair_hint", new ItemStack(material).getHoverName())
                        .withStyle(ChatFormatting.RED));
        }
        tooltip.accept(Component.translatable("tooltip.megatools.open_gui", Component.keybind(KeyNames.OPEN_GUI)).withStyle(ChatFormatting.GRAY));

        if (tier.storageSlots() > 0)
        {
            int used = ToolData.countStoredItems(stack);
            tooltip.accept(Component.translatable("tooltip.megatools.storage", used, tier.storageSlots())
                    .withStyle(ChatFormatting.GRAY));
        }
        if (tier.isMega())  // the Mega Tool can be given durability in megatools-startup.toml
            tooltip.accept(Component.translatable(stack.isDamageableItem() ? "tooltip.megatools.mega_breakable" : "tooltip.megatools.mega")
                    .withStyle(ChatFormatting.GOLD));
        // With Allthemodium: which blocks this tier is the wrong tool for.
        if (ModItems.ALLTHEMODIUM && tier == ToolTier.MEGA)
            tooltip.accept(Component.translatable("tooltip.megatools.mega_tier.mega").withStyle(ChatFormatting.DARK_GRAY));
        else if (ModItems.ALLTHEMODIUM && tier == ToolTier.MEGA_ALLTHEMODIUM)
            tooltip.accept(Component.translatable("tooltip.megatools.mega_tier.allthemodium").withStyle(ChatFormatting.DARK_GRAY));
        else if (tier == ToolTier.MEGA_VIBRANIUM)
            tooltip.accept(Component.translatable("tooltip.megatools.mega_tier.vibranium").withStyle(ChatFormatting.DARK_GRAY));
        else if (tier == ToolTier.MEGA_UNOBTAINIUM)
            tooltip.accept(Component.translatable("tooltip.megatools.mega_tier.all").withStyle(ChatFormatting.DARK_GRAY));
    }
}
