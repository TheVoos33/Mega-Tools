package com.thevoos.megatools.client;

import com.thevoos.megatools.MegaTools;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;
/**
 * The built-in "Mega Tools Flat Textures" resource pack, off by default, which replaces the 3D tool models
 * with flat 16x16 items. It can also be toggled with the Tool look setting of the tool menu.
 */
public final class FlatTextures
{
    private static final String PACK_FOLDER = "resourcepacks/flat_textures";
    /** The pack id as stored in options.txt. */
    public static final String PACK_ID = "mod/" + MegaTools.MODID + ":" + PACK_FOLDER;

    private FlatTextures() {}

    /** Offers the pack in the resource pack screen. */
    public static void onAddPackFinders(AddPackFindersEvent event)
    {
        event.addPackFinders(MegaTools.id(PACK_FOLDER), PackType.CLIENT_RESOURCES,
                Component.translatable("pack.megatools.flat_textures"), PackSource.BUILT_IN, false, Pack.Position.TOP);
    }

    /** Returns whether the pack is enabled. */
    public static boolean isOn()
    {
        return Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains(PACK_ID);
    }

    /** Enables or disables the pack as the resource pack screen does: saves options.txt and reloads resources. */
    public static void setOn(boolean on)
    {
        Minecraft minecraft = Minecraft.getInstance();
        PackRepository repository = minecraft.getResourcePackRepository();
        boolean changed = on ? repository.addPack(PACK_ID) : repository.removePack(PACK_ID);
        if (changed)
            minecraft.options.updateResourcePacks(repository);
    }
}
