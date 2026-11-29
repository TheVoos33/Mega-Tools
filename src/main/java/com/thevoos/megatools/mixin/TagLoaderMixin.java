package com.thevoos.megatools.mixin;

import com.thevoos.megatools.items.ModTags;
import com.thevoos.megatools.tool.StorageWhitelist;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Adds the entries of {@code megatools-storage-whitelist.json} to {@code #megatools:storable_item} while
 * item tags load. They are placed before the datapack entries, so a datapack can still remove them.
 */
@Mixin(TagLoader.class)
public abstract class TagLoaderMixin
{
    @Shadow @Final private String directory;

    @Inject(method = "load", at = @At("RETURN"))
    private void megatools$addStorableItems(ResourceManager resourceManager,
            CallbackInfoReturnable<Map<ResourceLocation, List<TagLoader.EntryWithSource>>> cir)
    {
        if (!Registries.tagsDirPath(Registries.ITEM).equals(this.directory))
            return;

        Map<ResourceLocation, List<TagLoader.EntryWithSource>> tags = cir.getReturnValue();
        List<TagEntry> entries = StorageWhitelist.withoutLoops(StorageWhitelist.loadTagEntries(),
                id -> tags.getOrDefault(id, List.of()).stream().map(TagLoader.EntryWithSource::entry).toList());
        List<TagLoader.EntryWithSource> tag = tags.computeIfAbsent(ModTags.STORABLE_ITEM.location(), id -> new ArrayList<>());
        List<TagLoader.EntryWithSource> fromConfig = new ArrayList<>();
        for (TagEntry entry : entries)
            fromConfig.add(new TagLoader.EntryWithSource(entry, StorageWhitelist.FILE_NAME));
        tag.addAll(0, fromConfig);
    }
}
