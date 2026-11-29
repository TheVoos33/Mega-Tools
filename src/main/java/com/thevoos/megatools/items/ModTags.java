package com.thevoos.megatools.items;

import com.thevoos.megatools.MegaTools;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Tag keys used by the mod. */
public final class ModTags
{
    /** Blocks a paxel mines: pickaxe, axe, shovel and hoe blocks combined. */
    public static final TagKey<Block> MINEABLE_WITH_PAXEL =
            TagKey.create(Registries.BLOCK, MegaTools.id("mineable/paxel"));

    /** Blocks the Mega Tool is not the correct tool for; on these it mines and drops like an empty hand. */
    public static final TagKey<Block> NOT_MINEABLE =
            TagKey.create(Registries.BLOCK, MegaTools.id("not_mineable"));

    /** Blocks the regular Mega Tool is the wrong tool for: those needing an Allthemodium tool or better. */
    public static final TagKey<Block> NEEDS_ALLTHEMODIUM_MEGA_TOOL =
            TagKey.create(Registries.BLOCK, MegaTools.id("needs_allthemodium_mega_tool"));

    /** Blocks the Allthemodium Mega Tool is the wrong tool for: those needing a Vibranium tool or better. */
    public static final TagKey<Block> NEEDS_VIBRANIUM_MEGA_TOOL =
            TagKey.create(Registries.BLOCK, MegaTools.id("needs_vibranium_mega_tool"));

    /** Blocks the Vibranium Mega Tool is the wrong tool for: those needing an Unobtainium tool. */
    public static final TagKey<Block> NEEDS_UNOBTAINIUM_MEGA_TOOL =
            TagKey.create(Registries.BLOCK, MegaTools.id("needs_unobtainium_mega_tool"));

    /**
     * Extra blocks the Brush ability works on. Blocks extending {@code BrushableBlock} or with a
     * {@code BrushableBlockEntity} are always brushable.
     */
    public static final TagKey<Block> BRUSHABLE =
            TagKey.create(Registries.BLOCK, MegaTools.id("brushable"));

    /** Items allowed in tool storage; {@code StorageWhitelist} adds the config file's entries when tags load. */
    public static final TagKey<Item> STORABLE_ITEM =
            TagKey.create(Registries.ITEM, MegaTools.id("storable_item"));

    /** Extra items allowed in the torch slot, for light sources {@code LightSources#isTorch} doesn't detect. */
    public static final TagKey<Item> TORCHES =
            TagKey.create(Registries.ITEM, MegaTools.id("torches"));

    private ModTags() {}
}
