---
navigation:
  title: Enchantment Plates
  icon: megatools:enchantment_plate
  parent: index.md
  position: 50
item_ids:
- megatools:enchantment_plate
---

# Enchantment Plates

<ItemImage id="megatools:enchantment_plate" scale="2" />

The tools can't be enchanted directly. Enchant a plate instead and load it into the tool.

* Enchant plates in an enchanting table, or combine them with enchanted books in an anvil.
* Every tool holds two plates, in the two plate slots of the [tool menu](tool_menu.md) (red box below).

![The tool menu with its two Enchantment Plate slots; the loaded plate has a gold frame](enchantment_plates_menu.png)

* The plate with the **gold frame** is loaded: the tool has its enchantments.
* Press <KeyBind id="key.megatools.switch_plate" /> to switch to the enchantments of the other plate, for
  example between Silk Touch and Fortune. The gold frame moves to that plate.
* In the tool menu, hover a plate and press <KeyBind id="key.megatools.swap_tool" /> to swap to it. The menu stays open.

## Enchantment plate indicator

The tool's slot in the hotbar and inventories shows the loaded plate in gold: the first letter of its name if you
renamed it in an anvil (**F** for "Fortune", **S** for "Silk Touch"), otherwise its slot number, **1** or **2**.

![Tools in the hotbar showing their loaded plates: F, S, 1 and 2](plate_hotbar.png)

Turn it off with **Enchantment indicator** in the settings (gear button in the tool menu) or `/megatools plate_indicator false`.

## Crafting

<RecipeFor id="megatools:enchantment_plate" />
