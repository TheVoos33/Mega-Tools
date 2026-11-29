package com.thevoos.megatools;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import com.thevoos.megatools.items.ToolTier;
import com.thevoos.megatools.mixin.RangedAttributeAccessor;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import com.mojang.logging.LogUtils;
import com.thevoos.megatools.block.ModBlocks;
import com.thevoos.megatools.event.CommonEvents;
import com.thevoos.megatools.items.ModCreativeModeTab;
import com.thevoos.megatools.items.ModItems;
import com.thevoos.megatools.menu.ModMenus;
import com.thevoos.megatools.network.ModNetworking;
import com.thevoos.megatools.recipe.ModRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

/** Common entry point: registers content, networking, game event listeners and configs. */
@Mod(MegaTools.MODID)
public class MegaTools
{
    // Must match modId in META-INF/mods.toml.
    public static final String MODID = "megatools";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MegaTools()
    {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // Tool stats are read while items are registered, before common configs load, so the startup config
        // must load first.
        StartupConfig.load();

        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModMenus.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModCreativeModeTab.register(modEventBus);

        ModNetworking.register();

        CommonEvents.register();

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        if (FMLEnvironment.dist == Dist.CLIENT)
            MegaToolsClient.init(modEventBus);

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
        if (Attributes.ATTACK_DAMAGE instanceof RangedAttribute attribute && needed > attribute.getMaxValue())
        {
            LOGGER.info("Raising the attack damage attribute limit from {} to {} (megatools-startup.toml)",
                    attribute.getMaxValue(), needed);
            ((RangedAttributeAccessor) attribute).megatools$setMaxValue(needed);
        }
    }

    /** Returns a resource location in the mod's namespace. */
    public static ResourceLocation id(String path)
    {
        return new ResourceLocation(MODID, path);
    }
}
