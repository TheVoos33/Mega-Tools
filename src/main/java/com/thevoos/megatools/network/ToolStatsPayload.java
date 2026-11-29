package com.thevoos.megatools.network;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.StartupConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Server to client on login: the server's tool stats. Startup configs aren't synced, so the client
 * compares them with its own and warns the player about a mismatch.
 */
public record ToolStatsPayload(List<Double> stats) implements CustomPacketPayload
{
    public static final CustomPacketPayload.Type<ToolStatsPayload> TYPE = new CustomPacketPayload.Type<>(MegaTools.id("tool_stats"));
    public static final StreamCodec<ByteBuf, ToolStatsPayload> STREAM_CODEC =
            ByteBufCodecs.DOUBLE.apply(ByteBufCodecs.list()).map(ToolStatsPayload::new, ToolStatsPayload::stats);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }

    /** Returns this side's stats in {@link StartupConfig#ALL} order. */
    public static ToolStatsPayload local()
    {
        List<Double> stats = new ArrayList<>();
        for (StartupConfig.ToolValues tool : StartupConfig.ALL)
        {
            stats.add(tool.attackDamage.get());
            stats.add(tool.attackSpeed.get());
            stats.add((double) tool.durability.get());
            stats.add(tool.miningSpeedMultiplier != null ? tool.miningSpeedMultiplier.get() : -1.0);
        }
        return new ToolStatsPayload(stats);
    }

    /** Sends the server's stats to a joining player. */
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
            PacketDistributor.sendToPlayer(player, local());
    }

    /** Warns the player if the server's stats differ from the client's. */
    public static void handle(ToolStatsPayload server, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            List<Double> mine = local().stats();
            boolean same = mine.size() == server.stats().size();
            for (int i = 0; same && i < mine.size(); i++)
                same = Math.abs(mine.get(i) - server.stats().get(i)) < 1.0E-6;
            if (!same)
                context.player().displayClientMessage(
                        Component.translatable("message.megatools.tool_stats_mismatch").withStyle(ChatFormatting.YELLOW), false);
        });
    }
}
