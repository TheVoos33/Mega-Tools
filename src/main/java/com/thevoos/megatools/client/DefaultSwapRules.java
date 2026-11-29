package com.thevoos.megatools.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.component.SwapRules;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.network.ApplyDefaultRulesPayload;
import com.thevoos.megatools.tool.ToolData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Loads {@code config/megatools-default-rules.json}, swap rules tools receive automatically:
 *
 * <pre>
 * {
 *   "rules": {
 *     "evilcraft": [
 *       { "tool": "minecraft:flint_and_steel", "block": "evilcraft:hardened_blood" }
 *     ]
 *   }
 * }
 * </pre>
 *
 * Groups are keyed by mod id and only used if that mod is loaded. Each rule names the stored {@code tool} and
 * exactly one of {@code block} (a block or part item id), {@code tag} (a block tag) or {@code mod}, plus an
 * optional {@code "blacklist": true}.
 *
 * <p>A default rule is copied onto a tool the first time the named tool is in its storage, and becomes an
 * ordinary rule. Each tool records the defaults it has received, so removed ones don't return. The file is
 * per player and re-read on every join. {@link #save} writes a tool's rules in the same format.
 */
public final class DefaultSwapRules
{
    public static final String FILE_NAME = "megatools-default-rules.json";
    /** File written by {@link #save}. */
    public static final String SAVED_FILE_NAME = "megatools-saved-rules.json";
    /** Current file format version. */
    private static final int VERSION = 2;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static SwapRules rules = SwapRules.EMPTY;
    private static boolean loaded = false;
    /** Maps a file rule to the filter it becomes on a tool. */
    private static final Map<SwapRules.Rule, SwapRules.Rule> FILTERS = new HashMap<>();

    private DefaultSwapRules() {}

    /** Returns the default rules of the loaded mods. */
    public static SwapRules get()
    {
        if (!loaded)
            reload();
        return rules;
    }

    /**
     * Sends the server the default rules this tool hasn't received yet whose tool is in its storage. Called
     * when the held tool, its storage or its rules change.
     */
    public static void offer(ItemStack held, ItemContainerContents storage)
    {
        SwapRules defaults = get();
        if (defaults.isEmpty() || storage == null
                || !(held.getItem() instanceof MultiToolItem multiTool) || !multiTool.getTier().hasAutoSwap())
            return;

        List<SwapRules.Rule> applied = ToolData.getAppliedDefaults(held).rules();
        List<SwapRules.Rule> missing = null;
        for (SwapRules.Rule rule : defaults.rules())
        {
            if (applied.contains(rule) || !isStored(storage, rule.tool()))
                continue;
            if (missing == null)
                missing = new ArrayList<>();
            if (missing.size() < SwapRules.MAX_TOTAL && !missing.contains(rule))
                missing.add(rule);
        }
        if (missing == null || applied.size() + missing.size() > SwapRules.MAX_APPLIED)
            return;

        List<SwapRules.Rule> filters = new ArrayList<>(missing.size());
        for (SwapRules.Rule rule : missing)
            filters.add(asFilter(rule));
        PacketDistributor.sendToServer(new ApplyDefaultRulesPayload(new SwapRules(missing), new SwapRules(filters)));
    }

    private static boolean isStored(ItemContainerContents storage, ResourceLocation tool)
    {
        for (ItemStack stored : storage.nonEmptyItems())
            if (BuiltInRegistries.ITEM.getKey(stored.getItem()).equals(tool))
                return true;
        return false;
    }

    /**
     * Returns the rule as a filter. A filter slot shows an item, so a tag rule shows the first block of its
     * tag and a mod rule the first block or item of that mod; without one, the rule is used as is.
     */
    private static SwapRules.Rule asFilter(SwapRules.Rule rule)
    {
        return FILTERS.computeIfAbsent(rule, key ->
        {
            ResourceLocation shown = switch (key.mode())
            {
                case ITEM -> null;
                case TAG -> BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, key.tag().orElseThrow()))
                        .flatMap(tag -> tag.stream().map(holder -> holder.value().asItem()).filter(item -> item != Items.AIR).findFirst())
                        .map(BuiltInRegistries.ITEM::getKey).orElse(null);
                case MOD ->
                {
                    String mod = key.target().getNamespace();
                    ResourceLocation any = null;
                    for (Item item : BuiltInRegistries.ITEM)
                    {
                        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                        if (!id.getNamespace().equals(mod))
                            continue;
                        if (item instanceof BlockItem)
                        {
                            any = id;
                            break;
                        }
                        if (any == null)
                            any = id;
                    }
                    yield any;
                }
            };
            return shown == null ? key : new SwapRules.Rule(key.tool(), shown, key.mode(), key.tag(), key.blacklist());
        });
    }

    /** Reads the file, creating it with defaults if missing. Never throws. */
    public static void reload()
    {
        loaded = true;
        FILTERS.clear();
        Path path = FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
        try
        {
            if (Files.notExists(path))
                write(path, defaultFile());

            JsonObject root;
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8))
            {
                JsonReader json = new JsonReader(reader);
                json.setLenient(true); // allows hand-written comments and trailing commas
                root = JsonParser.parseReader(json).getAsJsonObject();
            }

            if (version(root) < VERSION)
            {
                upgrade(root);
                write(path, root);
                MegaTools.LOGGER.info("[{}] updated to format {}: new default rules were added", FILE_NAME, VERSION);
            }

            List<SwapRules.Rule> result = new ArrayList<>();
            int skippedMods = 0;
            if (root.has("rules") && root.get("rules").isJsonObject())
            {
                for (Map.Entry<String, JsonElement> group : root.getAsJsonObject("rules").entrySet())
                {
                    if (!ModList.get().isLoaded(group.getKey().trim().toLowerCase(Locale.ROOT)))
                    {
                        skippedMods++;
                        continue;
                    }
                    if (!group.getValue().isJsonArray())
                        continue;
                    for (JsonElement entry : group.getValue().getAsJsonArray())
                    {
                        SwapRules.Rule rule = entry.isJsonObject() ? readRule(entry.getAsJsonObject()) : null;
                        if (rule == null)
                            MegaTools.LOGGER.warn("[{}] ignoring invalid rule {}", FILE_NAME, entry);
                        else
                            result.add(rule);
                    }
                }
            }
            rules = new SwapRules(result);
            MegaTools.LOGGER.info("[{}] loaded {} default rule(s) ({} mod group(s) skipped, mod not loaded)",
                    FILE_NAME, result.size(), skippedMods);
        }
        catch (Exception e)
        {
            // An invalid file must not crash the game.
            rules = SwapRules.EMPTY;
            MegaTools.LOGGER.error("[{}] could not be read, default rules disabled until it is fixed", FILE_NAME, e);
        }
    }

    /**
     * Returns the rule, or null if it lacks a valid {@code tool}, has not exactly one valid target, or has a
     * non-boolean {@code blacklist}.
     */
    private static SwapRules.Rule readRule(JsonObject json)
    {
        ResourceLocation tool = id(json, "tool");
        int targets = (json.has("block") ? 1 : 0) + (json.has("tag") ? 1 : 0) + (json.has("mod") ? 1 : 0);
        if (tool == null || targets != 1)
            return null;
        Boolean blacklist = bool(json, "blacklist");
        if (blacklist == null)
            return null;

        if (json.has("block"))
        {
            ResourceLocation block = id(json, "block");
            return block == null ? null : new SwapRules.Rule(tool, block, blacklist);
        }
        if (json.has("tag"))
        {
            ResourceLocation tag = id(json, "tag");
            return tag == null ? null : new SwapRules.Rule(tool, tag, SwapRules.Mode.TAG, Optional.of(tag), blacklist);
        }
        // Only the namespace matters for a mod rule.
        String mod = string(json, "mod");
        ResourceLocation target = mod == null ? null : ResourceLocation.tryBuild(mod, "any");
        return target == null ? null : new SwapRules.Rule(tool, target, SwapRules.Mode.MOD, Optional.empty(), blacklist);
    }

    /** Returns an optional boolean: false if missing, null if not a boolean. */
    private static Boolean bool(JsonObject json, String key)
    {
        JsonElement value = json.get(key);
        if (value == null)
            return false;
        return value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() : null;
    }

    private static String string(JsonObject json, String key)
    {
        JsonElement value = json.get(key);
        if (value == null || !value.isJsonPrimitive())
            return null;
        String text = value.getAsString().trim().toLowerCase(Locale.ROOT);
        return text.isEmpty() ? null : text;
    }

    /** Returns an id; a leading "#" is optional. */
    private static ResourceLocation id(JsonObject json, String key)
    {
        String text = string(json, key);
        if (text == null)
            return null;
        return ResourceLocation.tryParse(text.startsWith("#") ? text.substring(1) : text);
    }

    private static int version(JsonObject root)
    {
        try
        {
            return root.has("version") ? root.get("version").getAsInt() : 1;
        }
        catch (RuntimeException e)
        {
            return 1;
        }
    }

    /** Updates a file from an older version: adds new default rules, keeping existing ones. */
    private static void upgrade(JsonObject root)
    {
        JsonObject defaults = defaultFile();
        root.add("_help", defaults.get("_help"));
        root.addProperty("version", VERSION);
        if (!root.has("rules") || !root.get("rules").isJsonObject())
            root.add("rules", new JsonObject());
        JsonObject groups = root.getAsJsonObject("rules");
        for (Map.Entry<String, JsonElement> group : defaults.getAsJsonObject("rules").entrySet())
        {
            if (!groups.has(group.getKey()) || !groups.get(group.getKey()).isJsonArray())
            {
                groups.add(group.getKey(), group.getValue());
                continue;
            }
            JsonArray existing = groups.getAsJsonArray(group.getKey());
            for (JsonElement rule : group.getValue().getAsJsonArray())
                if (!existing.contains(rule))
                    existing.add(rule);
        }
    }

    /**
     * Writes all of a tool's rules to {@link #SAVED_FILE_NAME} in the default rules format, overwriting an
     * older save. Rules are grouped by the mod of their target; tag rules by the mod of the stored tool.
     *
     * @return the written file
     */
    public static Path save(SwapRules toolRules) throws Exception
    {
        JsonObject groups = new JsonObject();
        for (SwapRules.Rule rule : toolRules.rules())
        {
            JsonObject json = new JsonObject();
            json.addProperty("tool", rule.tool().toString());
            String group = switch (rule.mode())
            {
                case ITEM ->
                {
                    json.addProperty("block", rule.target().toString());
                    yield rule.target().getNamespace();
                }
                case TAG ->
                {
                    json.addProperty("tag", "#" + rule.tag().orElse(rule.target()));
                    yield rule.tool().getNamespace();
                }
                case MOD ->
                {
                    json.addProperty("mod", rule.target().getNamespace());
                    yield rule.target().getNamespace();
                }
            };
            if (rule.blacklist())
                json.addProperty("blacklist", true);
            if (!groups.has(group))
                groups.add(group, new JsonArray());
            JsonArray list = groups.getAsJsonArray(group);
            if (!list.contains(json))
                list.add(json);
        }

        JsonObject root = new JsonObject();
        root.add("_help", defaultFile().get("_help"));
        root.addProperty("_saved", "Saved with \"Save the file\" in the Custom Rules menu of a Mega Tools tool. Rename "
                + "this file to " + FILE_NAME + " (replacing the old one) to give these rules to new tools, also in "
                + "another modpack.");
        root.addProperty("version", VERSION);
        root.add("rules", groups);
        Path path = FMLPaths.CONFIGDIR.get().resolve(SAVED_FILE_NAME);
        write(path, root);
        MegaTools.LOGGER.info("[{}] saved {} custom rule(s)", SAVED_FILE_NAME, toolRules.rules().size());
        return path;
    }

    private static JsonObject defaultFile()
    {
        JsonObject root = new JsonObject();
        root.addProperty("_help",
                "Default custom rules of Mega Tools: which stored tool is pre-selected for which block. Rules are "
              + "grouped by mod id; a group is only used if that mod is installed. Each rule has a 'tool' (item id of "
              + "the stored tool) and exactly one of 'block' (a block id, or the item id of a part such as a P2P "
              + "tunnel), 'tag' (a block tag, like #c:chests) or 'mod' "
              + "(a mod id: every block of that mod). Add \"blacklist\": true to a rule to make it a blacklist filter: "
              + "the tool is then NOT pre-selected for those blocks. A rule is added to a paxel or Mega Tool by itself, once, when the "
              + "tool is put in its tool storage. After that it is a normal filter in the Custom Rules menu and can be "
              + "changed or removed there; a removed one does not come back on that tool. This file is yours: edit it "
              + "to set the defaults you like. Use F3+H in game to see ids. Read when you join a world.");
        root.addProperty("version", VERSION);

        JsonObject exampleRule = new JsonObject();
        exampleRule.addProperty("tool", "minecraft:shears");
        exampleRule.addProperty("tag", "#minecraft:leaves");
        JsonArray exampleGroup = new JsonArray();
        exampleGroup.add(exampleRule);
        JsonObject example = new JsonObject();
        example.add("minecraft", exampleGroup);
        root.add("_example_rules", example);

        JsonObject groups = new JsonObject();
        // Flint and Steel breaks Hardened Blood into shards.
        groups.add("evilcraft", blockRules("minecraft:flint_and_steel", "evilcraft:hardened_blood"));
        // P2P tunnels are linked with the Memory Card; a block rule also matches the part under the crosshair.
        groups.add("ae2", blockRules("ae2:memory_card",
                "ae2:me_p2p_tunnel", "ae2:item_p2p_tunnel", "ae2:fluid_p2p_tunnel", "ae2:fe_p2p_tunnel",
                "ae2:redstone_p2p_tunnel", "ae2:light_p2p_tunnel"));
        root.add("rules", groups);
        return root;
    }

    /** Returns one block rule per target for the same stored tool. */
    private static JsonArray blockRules(String tool, String... blocks)
    {
        JsonArray rules = new JsonArray();
        for (String block : blocks)
        {
            JsonObject rule = new JsonObject();
            rule.addProperty("tool", tool);
            rule.addProperty("block", block);
            rules.add(rule);
        }
        return rules;
    }

    private static void write(Path path, JsonObject root) throws Exception
    {
        Files.createDirectories(path.getParent());
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8))
        {
            GSON.toJson(root, writer);
        }
    }
}
