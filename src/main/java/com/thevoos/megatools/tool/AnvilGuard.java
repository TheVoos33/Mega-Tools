package com.thevoos.megatools.tool;

import com.thevoos.megatools.items.MultiToolItem;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

/** Stops the anvil from merging two tools, which would destroy the contents of the consumed one. */
public final class AnvilGuard
{
    private AnvilGuard() {}

    public static void onAnvilUpdate(AnvilUpdateEvent event)
    {
        if (event.getRight().getItem() instanceof MultiToolItem)
            event.setCanceled(true);
    }
}
