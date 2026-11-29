package com.thevoos.megatools.network;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

/** Wrapper around Forge's {@code NetworkEvent.Context}. */
public record PayloadContext(NetworkEvent.Context context)
{
    /** Runs the task on the main thread of the receiving side. */
    public void enqueueWork(Runnable task)
    {
        context.enqueueWork(task);
    }

    /** Returns the sender on the server, or the local player on the client. */
    public @Nullable Player player()
    {
        if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT)
            return ClientPayloadAccess.player();
        return context.getSender();
    }
}
