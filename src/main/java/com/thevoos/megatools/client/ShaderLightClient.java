package com.thevoos.megatools.client;

import com.thevoos.megatools.network.ModNetworking;
import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.network.ShaderLightPayload;
import net.minecraft.client.Minecraft;
import com.thevoos.megatools.network.ModPackets;

import java.lang.reflect.Method;

/**
 * Tells the server whether a shader pack (through the optional Iris API) or a dynamic lights mod lights the
 * held tool, so it stops placing light blocks. Checked once a second and sent on change.
 */
public final class ShaderLightClient
{
    private static final int CHECK_TICKS = 20;

    private static boolean irisLookedUp;
    private static Object irisApi;
    private static Method isShaderPackInUse;

    private static Boolean lastSent; // null until sent on this connection
    private static int cooldown;

    private ShaderLightClient() {}

    /** Sends the state again on the next check; called on a new connection. */
    public static void reset()
    {
        lastSent = null;
        cooldown = 0;
    }

    /** Checks the state; called every client tick. */
    public static void tick(Minecraft mc)
    {
        if (mc.player == null || mc.getConnection() == null || --cooldown > 0)
            return;
        cooldown = CHECK_TICKS;

        boolean active = DynamicLightsCompat.isActive() || isShaderPackActive();
        if ((lastSent == null || lastSent != active) && ModNetworking.CHANNEL.isRemotePresent(mc.getConnection().getConnection()))
        {
            lastSent = active;
            ModPackets.sendToServer(new ShaderLightPayload(active));
        }
    }

    private static boolean isShaderPackActive()
    {
        if (!irisLookedUp)
        {
            irisLookedUp = true;
            try
            {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                irisApi = api.getMethod("getInstance").invoke(null);
                isShaderPackInUse = api.getMethod("isShaderPackInUse");
            }
            catch (ClassNotFoundException e)
            {
                irisApi = null; // Iris isn't installed
            }
            catch (Throwable e)
            {
                irisApi = null;
                MegaTools.LOGGER.warn("Couldn't access the Iris API; shader handheld light detection is off", e);
            }
        }
        if (irisApi == null)
            return false;
        try
        {
            return (Boolean) isShaderPackInUse.invoke(irisApi);
        }
        catch (Throwable e)
        {
            irisApi = null;
            return false;
        }
    }
}
