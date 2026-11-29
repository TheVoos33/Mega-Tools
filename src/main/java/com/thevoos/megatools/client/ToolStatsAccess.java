package com.thevoos.megatools.client;

import net.minecraft.client.Minecraft;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/**
 * Decides when the tool stats (startup config) can be edited in the config screen: only in a world the
 * player hosts, with cheats or operator permission. Never on a remote server, whose own file decides; the
 * client's file would only disagree with it. The file's {@code configVersion} is hidden from the screen.
 */
public final class ToolStatsAccess
{
    private ToolStatsAccess() {}

    /** Section screen factory for the config screen. */
    public static Screen section(ConfigurationScreen parent, ModConfig.Type type, ModConfig config, Component title)
    {
        Component reason = type == ModConfig.Type.STARTUP ? lockReason(Minecraft.getInstance()) : null;
        if (reason != null)
            return new AlertScreen(() -> Minecraft.getInstance().setScreen(parent),
                    Component.translatable("gui.megatools.tool_stats_locked.title"), reason);
        // configVersion is used by StartupConfig#update and isn't meant to be edited.
        return new ConfigurationScreen.ConfigurationSectionScreen(parent, type, config, title,
                (context, key, element) -> "configVersion".equals(key) ? null : element);
    }

    /** Returns why the tool stats can't be edited now, or null if they can. */
    private static Component lockReason(Minecraft mc)
    {
        if (mc.level == null || mc.player == null)
            return Component.translatable("gui.megatools.tool_stats_locked.no_world");
        if (!mc.hasSingleplayerServer())
            return Component.translatable("gui.megatools.tool_stats_locked.server");
        if (!mc.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
            return Component.translatable("gui.megatools.tool_stats_locked.no_permission");
        return null;
    }
}
