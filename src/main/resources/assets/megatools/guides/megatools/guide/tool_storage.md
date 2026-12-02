---
navigation:
  title: Tool storage and auto-swap
  icon: minecraft:chest
  parent: index.md
  position: 70
---

# Tool storage and auto-swap

The Iron, Diamond and Netherite Paxel and the Mega Tool store **9, 18, 27 and 36** other tools, such as wrenches.
Only tools with the `#megatools:storable_item` tag are allowed inside the storage.

## Auto-swap

![Pre-selected tools next to the hotbar](auto_swap_hud.png)

* Look at a block from another mod: its stored tools are shown next to your hotbar.
* Press <KeyBind id="key.megatools.swap_tool" /> to swap to that tool, and again to swap back.
* A dropped swapped-out tool keeps your paxel or Mega Tool inside: pick it up and swap back. It despawns like
  any item, won't burn if the tool inside is fireproof and can't be destroyed if it is a Mega Tool.
* If a swapped-out tool breaks, your paxel or Mega Tool comes back.
* Press <KeyBind id="key.megatools.swap_last" /> to swap to the last tool you used.
* **Shift + scroll** picks between several matching tools.

## Custom rules

If the default pre-selection behavior does not match your exact needs, you can customize the
pre-selection behavior through custom rules. Click **Custom Rule** in the [tool menu](tool_menu.md) to choose which blocks pre-select a stored tool.

![The Custom Rules menu of the Mega Tool](swap_rules_gui.png)

1. **Back** to the tool menu.
2. **Stored tools**: select the tool to set rules for.
3. **Filter slots**: put blocks here. Left-click a filter to match this block, a block tag or the whole mod;
   right-click to remove it.
4. **Copy** and **Paste** move all rules to another tool.

* **Whitelist / Blacklist** switches lists. Blacklist filters (red) stop the tool being pre-selected for those
  blocks. A more exact whitelist filter still wins: blacklist all of a mod, whitelist one block of it.
* **Save the file** writes this tool's rules to `config/megatools-saved-rules.json`. Rename it to
  `megatools-default-rules.json` (replacing the old one) and every new tool gets these rules once the tool
  they are for is in its storage. Copy the file to another modpack to take your rules along.
