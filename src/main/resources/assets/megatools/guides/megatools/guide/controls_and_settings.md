---
navigation:
  title: Controls and settings
  icon: minecraft:comparator
  parent: index.md
  position: 90
---

# Controls and settings

## Current keybinds

| Action | Key |
|---|---|
| Open the tool menu | <KeyBind id="key.megatools.open_gui" /> |
| Switch Enchantment Plate | <KeyBind id="key.megatools.switch_plate" /> |
| Load a plate from the tool menu | Hover it, then <KeyBind id="key.megatools.swap_tool" /> |
| Swap to the pre-selected tool / back | <KeyBind id="key.megatools.swap_tool" /> |
| Swap to the last tool | <KeyBind id="key.megatools.swap_last" /> |
| Pick between pre-selected tools | Shift + mouse wheel |

Every switch in the tool menu also has its own key: *Toggle Strip*, *Toggle Break*, *Toggle Light* and so on.
They have no key by default; bind the ones you want under Options > Controls > Key Binds > Mega Tools. The key
only works while you hold a paxel or Mega Tool in either hand, and switches that ability only on the current tool in your hand. The
message above the hotbar shows the new state.

## Settings

Click the gear ![gear](gear_icon.png) in the title bar of a tool menu to open the settings. Changes are only
applied after pressing **Done**.

![The Settings menu](settings_menu.png)

* **Tool menu**: Classic or Compact.
* **Mega Tool animation**: **Poke** (the tool turns forward and pokes the block) or **Vanilla** (the normal swing).
* **Delayed Break**: scroll the mouse wheel over the slider to change it by one tick.
* **One-hit hard blocks**: Break hard blocks like reinforced deepslate or vaults in one hit or as slowly as with an empty hand.
* **Enchantment indicator**: the loaded Enchantment Plate is shown on the tool's slot.
* **Tool look**: 3D models or flat textures. Changing it reloads the resources once.

The same settings except the tool look, plus the held tool light and the tool stats, are under
Mods > Mega Tools > Config.

## Chat commands

The above settings can also be changed with chat commands. Type a command without a value to see the current
setting.

| Command | What it changes |
|---|---|
| `/megatools animation true` or `false` | Mega Tool poke animation (`false`: the normal tool swing) |
| `/megatools delayed_break <1-200>` | Ticks between blocks while holding left click with Delayed Break on (20 ticks = 1 second) |
| `/megatools menu classic` or `compact` | Which tool menu opens |
| `/megatools one_hit_hard_blocks true` or `false` | Mega Tools break hard blocks no tool is right for in one hit |
| `/megatools plate_indicator true` or `false` | Loaded Enchantment Plate shown on the tool's slot |

Server-wide commands need cheats enabled or operator status: `/megatools held_light true` or `false` switches
the held tool light for every player, and `/megatools kit` gives a set of filled tools for testing.

## 3D models or flat textures

The tools and heads use 3D models by default. For flat 2D textures, set **Tool look** to *Flat textures*
in the settings or enable **Mega Tools Flat Textures** under Options > Resource Packs; both switch the same
pack. Every tool picture in this guide follows the selected look:

<Row>
  <ItemImage id="megatools:stone_paxel" scale="2" />
  <ItemImage id="megatools:iron_paxel" scale="2" />
  <ItemImage id="megatools:diamond_paxel" scale="2" />
  <ItemImage id="megatools:netherite_paxel" scale="2" />
  <ItemImage id="megatools:mega_tool" scale="2" />
</Row>

<Row>
  <ItemImage id="megatools:iron_head" scale="2" />
  <ItemImage id="megatools:diamond_head" scale="2" />
  <ItemImage id="megatools:netherite_head" scale="2" />
</Row>
