---
navigation:
  title: Controls and settings
  icon: minecraft:comparator
  parent: index.md
  position: 90
---

# Controls and settings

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
only works while you hold a paxel or Mega Tool in either hand, and switches that ability on the held tool. The
message above the hotbar shows the new state.

## Settings

Click the gear in the title bar of any tool menu to open your settings: the tool menu (Classic or Compact),
the Mega Tool animation, the Delayed Break delay, one-hit hard blocks, the plate on the tool's slot and the tool look (3D models or flat textures). To change the delay by one tick, scroll the mouse wheel over its slider. Changes are saved
when you click Done; Esc or a click outside the settings cancels them. Changing the tool look reloads the resources once. The same settings except the tool look, plus the held tool light and the tool stats, are under
Mods > Mega Tools > Config.

## Chat commands

These settings can also be changed in chat, without operator rights or cheats, also on a server. They
change your own config/megatools-common.toml right away. Type a command without a value to see the current setting.

| Command | What it changes |
|---|---|
| `/megatools animation true` or `false` | Mega Tool poke animation (`false`: the normal tool swing) |
| `/megatools delayed_break <1-200>` | Ticks between blocks while holding left click with Delayed Break on (20 ticks = 1 second) |
| `/megatools menu classic` or `compact` | Which tool menu opens |
| `/megatools one_hit_hard_blocks true` or `false` | Mega Tools break hard blocks no tool is right for in one hit |
| `/megatools plate_indicator true` or `false` | Loaded Enchantment Plate shown on the tool's slot |

Operators (or players with cheats enabled) can switch the held tool light for every player with
`/megatools held_light true` or `false`, and get a set of filled tools for testing with `/megatools kit`.

## 3D models or flat textures

By default, the tools and heads use 3D models. To use flat 2D textures instead, set **Tool look** to
*Flat textures* in the settings (gear button in the tool menu), or enable **Mega Tools Flat Textures** under
Options > Resource Packs. Both switch the same pack. Every tool picture in this guide shows the look you
have selected:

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

## Mega Tool animation

**Mega Tool animation** in the settings (`megaToolAnimation` in
`config/megatools-common.toml`) picks how every Mega Tool moves while mining and attacking: **Poke** (the
tool turns forward and pokes the block) or **Vanilla** (the normal tool swing). It works with the 3D models
and with the flat textures.
