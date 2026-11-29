---
navigation:
  title: Allthemodium upgrades
  icon: megatools:mega_tool_unobtainium
  parent: index.md
  position: 25
item_ids:
- megatools:mega_tool_allthemodium
- megatools:mega_tool_vibranium
- megatools:mega_tool_unobtainium
---

# Allthemodium upgrades

<Row>
  <ItemImage id="megatools:mega_tool_allthemodium" scale="2" />
  <ItemImage id="megatools:mega_tool_vibranium" scale="2" />
  <ItemImage id="megatools:mega_tool_unobtainium" scale="2" />
</Row>

This modpack has the **Allthemodium** mod, so the [Mega Tool](mega_tool.md) can be upgraded three times:
Mega Tool → **Allthemodium** → **Vibranium** → **Unobtainium**.

* **Everything stays**: stored tools, Enchantment Plates, torches, the Support Tool, settings and custom
  rules move over to the upgraded tool.
* Every tier works exactly like the Mega Tool: instant mining, Delayed Break, every paxel ability,
  36 slots of [tool storage](tool_storage.md), attack speed 3.5, never wears out and doesn't burn.
* Each upgrade adds attack damage and makes the tool the right tool for tougher Allthemodium blocks.

## Attack damage and the right tier for each block

| Tool | Attack damage | Right tool for |
|---|---|---|
| Mega Tool | 28 | every block except those that need an Allthemodium, Vibranium or Unobtainium tool |
| Mega Tool – Allthemodium | 38 | every block except those that need a Vibranium or Unobtainium tool |
| Mega Tool – Vibranium | 48 | every block except those that need an Unobtainium tool |
| Mega Tool – Unobtainium | 60 | every block |

The tiers follow Allthemodium's own tool tiers. With Allthemodium's own tags in this version, vibranium ore, unobtainium ore and the ancient stone blocks all need an Allthemodium tool, so the Allthemodium Mega Tool is enough for every one of them.

On a block its tier is too weak for, the tool is the wrong tool, as Jade shows: it mines at normal speed
instead of in one hit, like a lower-tier pickaxe, and nothing drops.

Attack damage values are the defaults (`megatools-startup.toml`). Modpack developers can change which blocks
need which tier, see [For modpack developers](modpack_developers.md).

## Recipes

<RecipeFor id="megatools:mega_tool_allthemodium" fallbackText="The Mega Tool – Allthemodium has no recipe in this modpack." />

<RecipeFor id="megatools:mega_tool_vibranium" fallbackText="The Mega Tool – Vibranium has no recipe in this modpack." />

<RecipeFor id="megatools:mega_tool_unobtainium" fallbackText="The Mega Tool – Unobtainium has no recipe in this modpack." />
