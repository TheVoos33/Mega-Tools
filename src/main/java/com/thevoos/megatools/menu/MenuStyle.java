package com.thevoos.megatools.menu;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

import java.util.Locale;

/** Which tool menu layout a player uses. Client only; both layouts have the same slots and buttons. */
public enum MenuStyle implements TranslatableEnum
{
    /** Not chosen yet; the player is asked the next time a menu opens. */
    ASK,
    /** Wide menu with text buttons. */
    CLASSIC,
    /** Chest-sized menu with icon buttons. */
    ICONS;

    @Override
    public Component getTranslatedName()
    {
        return Component.translatable("megatools.menu_style." + name().toLowerCase(Locale.ROOT));
    }
}
