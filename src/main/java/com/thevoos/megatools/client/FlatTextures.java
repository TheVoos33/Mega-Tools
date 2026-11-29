package com.thevoos.megatools.client;

import com.thevoos.megatools.MegaTools;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;

import java.nio.file.Path;

/**
 * The built-in "Mega Tools Flat Textures" resource pack, off by default, which replaces the 3D tool models
 * with flat 16x16 items. It can also be toggled with the Tool look setting of the tool menu.
 */
public final class FlatTextures
{
    public static final String PACK_ID = "megatools_flat_textures";

    private FlatTextures() {}

    /** Offers the pack in the resource pack screen. */
    public static void onAddPackFinders(AddPackFindersEvent event)
    {
        if (event.getPackType() != PackType.CLIENT_RESOURCES)
            return;
        Path root = ModList.get().getModFileById(MegaTools.MODID).getFile().findResource("resourcepacks", "flat_textures");
        Pack pack = Pack.readMetaAndCreate(PACK_ID, Component.translatable("pack.megatools.flat_textures"), false,
                id -> new PathPackResources(id, root, true), PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN);
        if (pack == null)
        {
            MegaTools.LOGGER.warn("The built-in flat textures resource pack could not be read");
            return;
        }
        event.addRepositorySource(consumer -> consumer.accept(pack));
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
