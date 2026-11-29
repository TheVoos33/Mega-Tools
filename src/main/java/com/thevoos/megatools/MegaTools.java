package com.thevoos.megatools;

import com.thevoos.megatools.items.ToolTier;
import com.thevoos.megatools.mixin.RangedAttributeAccessor;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import com.mojang.logging.LogUtils;
import com.thevoos.megatools.block.ModBlocks;
import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.event.CommonEvents;
import com.thevoos.megatools.items.ModCreativeModeTab;
import com.thevoos.megatools.items.ModItems;
import com.thevoos.megatools.menu.ModMenus;
import com.thevoos.megatools.network.ModNetworking;
import com.thevoos.megatools.recipe.ModRecipes;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

/** Common entry point: registers content, networking, game event listeners and configs. */
@Mod(MegaTools.MODID)
public class MegaTools
{
    // Must match modId in META-INF/neoforge.mods.toml.
    public static final String MODID = "megatools";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MegaTools(IEventBus modEventBus, ModContainer modContainer)
    {
        // Tool stats are read while items are registered, so the startup config must load first.
        modContainer.registerConfig(ModConfig.Type.STARTUP, StartupConfig.SPEC);
        StartupConfig.update(); // raises outdated default values

        ModDataComponents.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModMenus.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModCreativeModeTab.register(modEventBus);

        modEventBus.addListener(ModNetworking::onRegisterPayloads);

        CommonEvents.register();

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(MegaTools::raiseAttackDamageLimit));
    }

    /**
     * Raises the attack damage attribute's upper limit (2048 in vanilla) if a tool is configured above it,
     * so the configured damage isn't silently capped.
     */
    private static void raiseAttackDamageLimit()
    {
        double needed = 0.0D;
        for (ToolTier tier : ToolTier.values())
            needed = Math.max(needed, tier.attackDamage());
        if (Attributes.ATTACK_DAMAGE.value() instanceof RangedAttribute attribute && needed > attribute.getMaxValue())
        {
            LOGGER.info("Raising the attack damage attribute limit from {} to {} (megatools-startup.toml)",
                    attribute.getMaxValue(), needed);
            ((RangedAttributeAccessor) attribute).megatools$setMaxValue(needed);
        }
    }

    /** Returns a resource location in the mod's namespace. */
    public static ResourceLocation id(String path)
    {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
