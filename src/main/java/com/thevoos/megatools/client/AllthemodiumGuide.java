package com.thevoos.megatools.client;

import com.thevoos.megatools.MegaTools;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.resource.JarContentsPackResources;

import java.util.Optional;

/**
 * Adds the built-in {@code allthemodium_guide} resource pack when Allthemodium is installed. It adds the
 * Allthemodium upgrade guide page and replaces {@code models_3d_2d.png} and {@code mega_tool.md} with
 * versions covering the Allthemodium tiers. Keep its {@code mega_tool.md} in sync with the main guide's copy.
 */
public final class AllthemodiumGuide
{
    private static final String PACK_FOLDER = "resourcepacks/allthemodium_guide";

    private AllthemodiumGuide() {}

    /** Adds the hidden, always-on pack when Allthemodium is installed. */
    public static void onAddPackFinders(AddPackFindersEvent event)
    {
        if (event.getPackType() != PackType.CLIENT_RESOURCES || !ModList.get().isLoaded("allthemodium"))
            return;
        Pack pack = Pack.readMetaAndCreate(
                new PackLocationInfo("mod/" + MegaTools.id(PACK_FOLDER), Component.literal("Mega Tools: Allthemodium guide"),
                        PackSource.BUILT_IN, Optional.empty()),
                new JarContentsPackResources.JarContentsResourcesSupplier(
                        ModList.get().getModFileById(MegaTools.MODID).getFile().getContents(), PACK_FOLDER),
                PackType.CLIENT_RESOURCES,
                new PackSelectionConfig(true, Pack.Position.TOP, false)); // required: always on
        if (pack == null)
        {
            MegaTools.LOGGER.warn("The built-in Allthemodium guide pack could not be read");
            return;
        }
        Pack hidden = pack.hidden();
        event.addRepositorySource(consumer -> consumer.accept(hidden));
    }
}
