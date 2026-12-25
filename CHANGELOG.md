# Changelog

## v1.4.1

Bug fixes for tools that are lost or duplicated while swapped out. Update both the client and the server.

### Added
- New command `/megatools recover`, for every player and without cheats: gives back a paxel or Mega Tool that disappeared together with its swapped-out tool because of a bug, such as shift-clicking the result out of a Refined Storage crafting grid. Tools that burned, exploded, despawned or broke can't be recovered, and neither can tools lost before this version.
- More tools in the default storage whitelist: ExtendedAE's ME Wireless Advanced Setup Kit, wrenches from Refined Storage, Masterful Machinery, Dimensional Pockets II, Cosmos Library, Sanguine Networks, Redstone Arsenal and Industrial Foregoing Extra Upgrades (`ifeu`), and linking and configuration tools from more mods.

### Fixed
- Duplication bug: after dropping a swapped-out tool, the swap key gave the paxel or Mega Tool back while the dropped tool still had it inside.
- The paxel or Mega Tool disappeared when a swapped-out tool cleared its data, such as ExtendedAE's ME Wireless Setup Kit after linking two connectors or AE2's Memory Card when cleared.
- The paxel or Mega Tool was lost when a swapped-out tool was used up by a recipe in an AE2 crafting terminal.
- Just Dire Things' Machine Settings Copier wasn't in the default storage whitelist (wrong item id).

### Changed
- Allthemodium's alloy paxel and ProjectE's Red Matter Katar can no longer be stored in tools: they were allowed because their mods tag them as shears. Take them out of your tools before updating.
- Industrial Foregoing's Machine Settings Copier is no longer in the default storage whitelist: it can't copy settings while swapped out.
- Existing `megatools-storage-whitelist.json` files don't get the whitelist changes; edit them, or delete the file to regenerate it.

## v1.4

Clients and servers must both run v1.4.

### Added
- **Settings button** (gear) in every tool menu: tool menu style, Mega Tool animation, Delayed Break delay, one-hit hard blocks, enchantment indicator and tool look in one place. Changes are saved with *Done*; *Esc* or clicking outside cancels them.
- **Tool look** setting: 3D models or flat textures. It switches the built-in *Mega Tools Flat Textures* resource pack and stays in sync with *Options → Resource Packs*.
- **Enchantment plate indicator**: the bottom right of a tool's slot shows the loaded Enchantment Plate: the first letter of its name if renamed, otherwise 1 or 2. Toggle it in the settings or with `/megatools plate_indicator true|false`.
- **Load a plate from the menu**: hover an Enchantment Plate in the tool menu and press the swap key (**R** by default) to load it. The menu stays open.
- Block tag `megatools:brushable` for modded brushable blocks (Witchery's suspicious graveyard dirt by default).
- **One-hit hard blocks** setting (settings, config and `/megatools one_hit_hard_blocks true|false`): switch it off to mine hard blocks no tool is right for, such as reinforced deepslate, like with an empty hand instead of in one hit. Each player's own choice, also on a server.

### Fixed
- **Brush** works on everything a vanilla brush works on, including renamed or modded suspicious blocks such as Lootr's *Sand* and *Gravel* in ocean ruins.
- Combining two tools in an anvil, grindstone or crafting grid destroyed the second tool's contents; tools can no longer be combined.
- The tool menu could write its contents into a tool that replaced the open one.
- ExtendedAE's ME Wireless Setup Kit wasn't in the default storage whitelist (wrong mod id). Existing `megatools-storage-whitelist.json` files keep the old entry; delete the file to regenerate it.
- Plates: merging equal levels lowered levels above the maximum; levels now go up to each enchantment's maximum level.
- With Actually Additions, crafting the Stone Paxel or a head could give an AIOT instead, since both use the same recipe. An undamaged AIOT alone in a crafting grid now swaps for the paxel or head, and back.
- Sophisticated Inventory Interactions no longer adds its search and sort buttons to the Mega Tools menus, where they covered the settings and guide buttons.
- A swapped-out tool that broke (such as shears on a sheep, pumpkin or beehive) lost the paxel or Mega Tool inside it; the tool now comes back.

### Changed
- A dropped swapped-out tool (Q or on death) keeps the paxel or Mega Tool inside and despawns like any item; it doesn't burn if that tool is fireproof, and can't be destroyed if it is a Mega Tool.
- A dropped Mega Tool can't be destroyed by explosions or cactus; it still despawns.
- Mega Tool tooltip: "Indestructible - Instant Mining".
- Shorter tooltips in the tool menu.
- Guide: clearer Support Tool, Paxel and Tool Storage pages; the Enchantment Plates page shows where the plates go, the gold frame, the switch key, loading a plate with the swap key and a picture of the loaded plate on the slot; with Allthemodium, the Mega Tool page notes the upgrades needed for tougher Allthemodium blocks.
- Allthemodium: the Mega Tool tiers follow Allthemodium's own tool tier tags, so they need the same tier as Allthemodium's tools for every block, not just the ores. With Allthemodium's own tags in this version, vibranium ore, unobtainium ore and the ancient stone blocks all need an Allthemodium tool, so the Allthemodium Mega Tool is enough for every one of them. New block tag `megatools:needs_unobtainium_mega_tool`.
- Allthemodium: a Mega Tool tier too weak for a block is now the wrong tool instead of being unable to break it. It mines the block at its normal tool speed instead of in one hit, like a lower-tier pickaxe, nothing drops, and Jade shows it as the wrong tool.
- `/megatools kit` gives a ready-to-test set: a Stone Paxel with 60 uses left and every Mega Tool (all four tiers with Allthemodium), each with a Support Tool and torches inside; each Mega Tool stores the SFM Label Gun, AE2 Certus Quartz Wrench, Pipez wrench, ME Wireless Setup Kit and Create Wrench when installed, shears with 2 uses left and 3 random storable items; and *Silk Touch* and *Fortune* Enchantment Plates at the highest level.
- Held light does no chunk tracking while it is switched off.
- Delayed Break limits (1-200) are shared by the config, command and slider.
- Source comments cleaned up.
- Guide: tool pictures follow the selected tool look, the auto-swap picture no longer shows a fixed key, the tool menu pictures (also in the menu style picker) show the settings and guide buttons, and the Allthemodium page is shorter.
- Guide: notes on combining tools, Mega Tool repair and dropping swapped-out tools; settings and config pages corrected.
- Guide: the main page has a TLDR with the goal of the mod and a short overview of every feature; every page is shorter, the Custom Rules picture shows the *Save the file* button, and the settings page has a picture of the Settings menu.
- README: the player sections follow the in-game guide; the modpack developer section keeps every example.

## v1.3

Clients and servers must both run v1.3.

### Added
- **Mega Tool Core**: crafted from a Nether Star, a Dragon Head and a Sculk Shrieker down the middle column (top to bottom) with Dragon's Breath in the four corners.
- **Netherite Paxel** and **Netherite Head.** The Netherite Head is crafted from the five netherite tools (shapeless, like the Diamond Head); the Netherite Paxel from the Netherite Head, a chest and leather. The Netherite Paxel has 27 tool storage slots, the durability of the five netherite tools combined (10,155), mines 20% faster than netherite tools, does 22 attack damage with attack speed 3.0 and doesn't burn. Repaired with netherite ingots like the other paxels. 3D model and flat texture.
- **Allthemodium Mega Tool upgrades** (only when the Allthemodium mod is installed; without it they don't exist): **Mega Tool – Allthemodium** (38 attack damage), **Mega Tool – Vibranium** (48) and **Mega Tool – Unobtainium** (60), all with attack speed 3.5. Each is made in a smithing table from the tier before it with the matching upgrade smithing template and ingot (Mega Tool → Allthemodium → Vibranium → Unobtainium). The upgrade keeps everything: stored tools, plates, torches, the Support Tool, settings and custom rules. Otherwise they work exactly like the Mega Tool.
  - With Allthemodium installed, the regular Mega Tool can't break vibranium or unobtainium ore, the Allthemodium Mega Tool can't break unobtainium ore, and the Vibranium and Unobtainium Mega Tools break every block. New block tags `megatools:needs_allthemodium_mega_tool` and `megatools:needs_vibranium_mega_tool` decide which blocks; datapacks can add to them.
  - The in-game guide (GuideME) has an **Allthemodium upgrades** page, shown only when Allthemodium is installed, with attack damage, what each tier breaks and the upgrade recipes. The recipes are read from the game, so recipes changed by a modpack show as changed. Hold the guide key on any of the three tools to open it.
- **Save the file** button in the Custom Rules menu (right of *Inventory*). It writes all custom rules of the tool to `config/megatools-saved-rules.json`, in the format of `megatools-default-rules.json`. Rename it to `megatools-default-rules.json` to give those rules to every new tool, also in another modpack. The chat message after saving links to the file.
- **Mega Tool animation** option (`megaToolAnimation` in `config/megatools-common.toml`): **Poke** or **Vanilla**, for every Mega Tool, with the 3D model and with the flat textures.
- Torches you pick up go straight into the torch slot of a paxel or Mega Tool that already holds that kind of torch (main hand first, then off hand, then the inventory). What doesn't fit, or any torch while the slot is empty, goes to the inventory as before.
- **Ability keys**: every switch in the tool menu (Strip, Path, Till, Shear, Brush, Ignite, Delayed Break, Place Torch, Light, Break, Attack) has its own key binding under *Options → Controls → Key Binds → Mega Tools*, named *Toggle Strip* and so on. They are unbound by default. A key only works while a paxel or Mega Tool is in either hand (main hand first); it switches that ability on the held tool and shows the new state above the hotbar.
- **Chat commands for your own settings**, no operator rights or cheats needed, also on a server: `/megatools animation true|false` (poke animation), `/megatools delayed_break 1-200` (hold delay in ticks), and `/megatools menu classic|compact`. They change `config/megatools-common.toml` right away; without a value they show the current setting. On 1.20.1, which has no config screen, this is the in-game way to change them.
- `/megatools held_light true|false` for operators (or with cheats enabled), like `/megatools kit`: switches the held tool light on or off for every player and saves it in the server's `megatools-common.toml`, without a restart. Without a value it shows the current setting.
- Ignite (Support Tool) lights modded TNT too, such as Applied Energistics 2's Tiny TNT: every block that fire can set off.

### Changed
- **The Mega Tool is now an upgrade of the Netherite Paxel** in a smithing table: Netherite Paxel + Mega Tool Core, no template. Everything in the paxel moves over (stored tools, plates, torches, Support Tool, settings, custom rules, name); like every upgrade, the result is a fresh tool. The recipe keeps the ID `megatools:mega_tool`. The guide shows the Mega Tool Core and Mega Tool recipes as read from the game, so recipe changes by a modpack show up there.
- The torch slot accepts **any torch**: redstone torches and torches from other mods too, not only torches and soul torches. Modded torches no longer need to be added to the `megatools:torches` tag.
- The Mega Tool has **4 rows of tool storage (36 slots)** instead of 3, **28 attack damage** instead of 22 and **attack speed 3.5** instead of 3.0. In `megatools-startup.toml`, values that are still the old defaults are raised to the new ones once; any other value is kept.
- With **Break** switched off, a tool still breaks blocks that an empty hand breaks in one hit, such as torches, crops, sugar cane and flowers.
- The in-game guide and README show the Netherite Paxel everywhere the other paxels are listed, with the Netherite Head, Netherite Paxel and repair recipes.
- Every recipe in the in-game guide is now read from the game instead of a picture: paxels and heads, repair, Support Tool and Enchantment Plate, shown side by side like before. Hovering an item shows its tooltip (and its ID with F3+H), clicking it works like elsewhere in GuideME, the flat textures show when that pack is on, and recipes changed by a modpack show as changed.
- The poke animation now also works with the flat textures pack (before, the pack switched the Mega Tool to the vanilla animations).

### Removed
- **Mega Tool Head** (`megatools:mega_tool_head`) and its recipe: the Mega Tool no longer needs it. Mega Tool Heads in existing worlds disappear when the world is loaded with v1.3.
- `assets/megatools/mega_tool_animation.json`: resource packs no longer switch the Mega Tool animation. Use the `megaToolAnimation` config option instead.

## v1.2

Clients and servers must both run v1.2.

### Added
- **Blacklist filters in Custom Rules.** A **Whitelist / Blacklist** button above the filter slots switches between two lists per stored tool, 18 filters each.
  - Blacklist filters (this block, a tag or the whole mod, like whitelist filters) keep that tool from being pre-selected for their blocks, also when it would be pre-selected for being from the block's mod. The slots are red while the blacklist is shown.
  - A more exact whitelist filter still wins (this block before tag before whole mod; at the same level the whitelist wins). Example: a blacklist filter for all of Applied Energistics 2 plus whitelist filters for the P2P tunnels pre-selects the Memory Card for P2P tunnels and for no other AE2 block.
  - In `megatools-default-rules.json`, `"blacklist": true` makes a default rule a blacklist filter.
- **Flat textures resource pack.** A built-in resource pack, off by default. Enable **Mega Tools Flat Textures** under Options > Resource Packs to replace the 3D models of the paxels, the Mega Tool and the heads with flat 16×16 textures in the vanilla style. While it is on, the Mega Tool uses the vanilla tool animations instead of its poke animation, and the pictures in the in-game guide show the flat textures.
- Resource packs can switch the Mega Tool's poke animation off with `assets/megatools/mega_tool_animation.json` containing `{"poke": false}`.
- Block tag `megatools:not_mineable`. The Mega Tool is the right tool for every block except the blocks in this tag, which it mines like an empty hand (hand speed, only the drops a hand gets). Empty by default.
- The guide's Torches and light page explains the difference between the light blocks and the light from shader packs and dynamic lights mods, and how to switch the light blocks off with `heldLight`.

### Changed
- Place Torch now comes before Strip, Path and Till, so with Place Torch on, right-clicking logs, grass or dirt places a torch.
- The messages shown when a tool's Break or Attack is switched off now read "Breaking is off" and "Attacking is off".
- The in-game guide is much shorter: each page states the features briefly.
  - The tool menu page shows the Classic and Compact menus side by side, with the same number on the same part in both.
  - The Custom Rules picture shows the Whitelist / Blacklist button and the red blacklist slots.
  - The settings page shows the 3D models next to the flat textures of the Mega Tools Flat Textures pack.
- The README follows the order of the in-game guide, with new pictures for repair, the tool menus and the flat textures.
- The Netherite Head is now the **Mega Tool Head**, with the item ID `megatools:mega_tool_head` and a new flat texture. Netherite Heads in existing worlds are lost: craft them again, or finish them into a Mega Tool before updating.
- Paxel repair recipes are now shapeless, and each cobblestone, iron ingot or diamond repairs 1/8 of the paxel. A craft takes one from every slot that has some: 8 around the paxel repair it fully, 2 slots repair 1/4, and a stack in one slot repairs 1/8 per craft, so a paxel can be repaired in the 2x2 inventory grid. Material the paxel doesn't need stays in the grid. The repaired paxel still keeps everything on it.

### Fixed
- A newer version of a dynamic lights mod (Sodium Dynamic Lights, LambDynamicLights, RyoamicLights) can no longer crash the game through the held-light hook.
- A tag in `megatools-storage-whitelist.json` that itself contains `#megatools:storable_item` is skipped with a warning. Before, Minecraft threw out both tags and no item could be stored.
- Less work every tick while you look at a block with an auto-swap tool.
- Much less work for tools with storage, torches or rules: their data is no longer read from NBT again every tick and every frame.
- Light updates on busy servers check the players around a chunk faster.
- With PickleTweaks installed, its crafting grid repair no longer repairs Mega Tools tools (it fully repaired a paxel with 2 ingots). They always use Mega Tools' own repair recipe.

### Removed
- Recipe type `megatools:tool_repair`. A `megatools:crafting_shapeless_carry_over` recipe whose result is the same item as the tool in the grid now repairs that tool; the default repair recipes use it. Datapacks with `megatools:tool_repair` recipes need to switch to it.
- Block tag `megatools:mega_tool_unbreakable`. Use `megatools:not_mineable` instead; blocks that a datapack still puts in the old tag are treated as `not_mineable` (mined like with an empty hand).

## v1.1 for Minecraft 1.20.1 (Forge)

First release of Mega Tools for Minecraft 1.20.1, on Forge 47.4 or newer. It has the same features as Mega Tools v1.1 for 1.21.1. Clients and servers must both run v1.1.

### Differences from the 1.21.1 version
- The torch slot holds up to **64** torches (256 on 1.21.1), because 1.20.1 can't sync more than 127 items in one slot.
- There is no in-game config screen. Edit the files in the `config` folder and restart the game. The tool menu style is `menuStyle` in `megatools-common.toml`.
- Tool storage uses the Forge wrench and shears tags (`forge:tools/wrench`, `forge:tools/wrenches`, `forge:wrenches`, `forge:shears`) instead of the `c:` tags used on NeoForge.

### What's new in v1.1 (compared with v1.0 for 1.21.1)

#### Added
- **Break** and **Attack** buttons in the tool menu of every paxel and the Mega Tool, both on by default.
  - Break off: the tool breaks no blocks, in any game mode. Left-click actions on blocks (such as taking items out of drawers) still work in survival.
  - Attack off: the tool does not hit mobs or players, so it does no damage. Item frames, paintings, boats, minecarts and armor stands can still be hit.
- **Compact tool menu.** A second menu style, as wide as a chest, where every button is an item icon (green frame = on, red frame and struck through = off) and all special slots sit together on the right. The first time you open a tool menu you choose between Classic and Compact; change it later with `menuStyle` in `megatools-common.toml`.
- **Auto-swap for attachments.** When another mod has attached something to a block, that mod's stored tools are pre-selected first, then the tools for the block itself. Also works on vanilla blocks.
  - Logistics Network: a Logistics Node on the block you look at.
  - Transfer Labels: a label, while you look at the label itself.
  - More entity types can be listed under `attachments` in `megatools-tool-aliases.json`.
- **Custom rules for parts.** A filter can hold the item of a part (an AE2 P2P tunnel, a cable, a bus) and matches while you look at that part.
- **Default rule:** the AE2 Memory Card is pre-selected for all P2P tunnels, before the wrench.
- **Dynamic lights mods.** With Sodium Dynamic Lights, LambDynamicLights or RyoamicLights installed, that mod lights a held tool with torches, and Mega Tools no longer places its invisible light blocks for that player.
- **New default storable tools:** Logistics Network wrench, Transfer Labels Label Accessor, Machine Settings Copier (Industrial Foregoing, Just Dire Things), Mekanism Configuration Card, Hostile Neural Networks Fab Directive, Crystalix Wand, and the chisels of Rechiseled, Chisel Reborn and Chipped.

#### Changed
- **Tool storage is tag based.** It accepts exactly the items that have the item tag `megatools:storable_item`. `megatools-storage-whitelist.json` no longer allows items directly: it adds that tag to the items it lists.
- Datapacks have the last word over `megatools-storage-whitelist.json`: a `"remove"` list in a `megatools:storable_item` tag file takes out items the config file added.
- `megatools-storage-whitelist.json` has a new `tags` list (default `forge:tools/wrench`): every item with one of those tags also gets `megatools:storable_item`.
- `attackDamage` in `megatools-startup.toml` can be set up to 10,000 (was 1,000). Above 2048, the game's attack damage limit is raised to match.
- The tool menu and the Custom Rules menu are drawn from the game's own container texture, so resource packs that restyle the GUIs (dark themes) apply to them.
- The tool menu is one row taller (the Break / Attack row).
- Shift + scroll through pre-selected tools goes the other way (wheel up = next).

#### Fixed
- The Mega Tool's instant mining and hold delay no longer break when another mod removes the flying mining penalty (Draconic Evolution's mining stabilizer, Advanced AE armor, Apothic's Stable Footing and similar).
