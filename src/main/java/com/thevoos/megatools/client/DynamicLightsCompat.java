package com.thevoos.megatools.client;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.tool.LightSources;
import com.thevoos.megatools.tool.ToolLightManager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

/**
 * Registers players holding a lit tool as light sources with an installed dynamic lights mod (Sodium
 * Dynamic Lights, LambDynamicLights, RyoamicLights), which then replaces the server's light blocks.
 *
 * <p>The mods share the API {@code DynamicLightHandlers.registerDynamicLightHandler(EntityType,
 * DynamicLightHandler)} in their own packages; it is called through reflection with a proxy handler. If a
 * mod is installed but can't be hooked, the light blocks stay on.
 */
public final class DynamicLightsCompat
{
    /** Mod id and package of its DynamicLightHandlers. */
    private static final String[][] MODS = {
            {"sodiumdynamiclights", "dev.lambdaurora.lambdynlights.api"},
            {"lambdynlights", "dev.lambdaurora.lambdynlights.api"},
            {"ryoamiclights", "org.thinkingstudio.ryoamiclights.api"},
    };

    private static boolean active;

    private DynamicLightsCompat() {}

    /** Returns whether a dynamic lights mod lights the held tool. */
    public static boolean isActive()
    {
        return active;
    }

    /** Hooks into an installed dynamic lights mod; called once during client setup. */
    public static void init()
    {
        for (String[] mod : MODS)
        {
            if (!ModList.get().isLoaded(mod[0]))
                continue;
            try
            {
                register(mod[1]);
                active = true;
                MegaTools.LOGGER.info("{} found: it lights held tools, Mega Tools places no light blocks for this player", mod[0]);
            }
            catch (ReflectiveOperationException | LinkageError | RuntimeException e)
            {
                MegaTools.LOGGER.warn("{} is installed but its light API could not be used; keeping Mega Tools' own held light", mod[0], e);
            }
        }
    }

    private static void register(String apiPackage) throws ReflectiveOperationException
    {
        Class<?> handlers = Class.forName(apiPackage + ".DynamicLightHandlers");
        Class<?> handler = Class.forName(apiPackage + ".DynamicLightHandler");

        InvocationHandler logic = (proxy, method, args) -> switch (method.getName())
        {
            case "getLuminance" -> args != null && args.length == 1 && args[0] instanceof Player player
                    && LightSources.isHoldingLight(player) ? ToolLightManager.LIGHT_LEVEL : 0;
            case "isWaterSensitive" -> false; // torches in a tool don't go out under water
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "MegaToolsHeldLight";
            // Methods a newer mod version adds: their default, else a neutral value. Throwing would crash rendering.
            default -> method.isDefault() ? InvocationHandler.invokeDefault(proxy, method, args) : neutral(method.getReturnType());
        };
        Object playerLight = Proxy.newProxyInstance(handler.getClassLoader(), new Class<?>[]{handler}, logic);
        // Existing player handlers are kept; the mods use the brightest.
        handlers.getMethod("registerDynamicLightHandler", EntityType.class, handler).invoke(null, EntityType.PLAYER, playerLight);
    }

    /** Returns false, 0 or null for an unknown method's return type. */
    private static Object neutral(Class<?> type)
    {
        if (type == boolean.class)
            return false;
        if (type == char.class)
            return (char) 0;
        if (type == byte.class)
            return (byte) 0;
        if (type == short.class)
            return (short) 0;
        if (type == int.class)
            return 0;
        if (type == long.class)
            return 0L;
        if (type == float.class)
            return 0f;
        if (type == double.class)
            return 0d;
        return null;
    }
}
