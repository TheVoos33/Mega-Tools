---
navigation:
  title: Torches and light
  icon: minecraft:torch
  parent: index.md
  position: 60
---

# Torches and light

<ItemImage id="minecraft:torch" scale="2" />

Put any torch in the torch slot (up to 256): torches, soul torches, redstone torches and torches
from other mods. The light is full brightness no matter the torch.

* **Light**: the area around you is lit while you hold the tool.
* **Place Torch**: right-click a block to place a torch from the slot.
* **Picking up torches**: torches you pick up go into a tool already holding the same kind: the tool in
  your hand first, then the off hand, then tools in your inventory. What doesn't fit goes to your inventory.

## Light blocks or shader light

* **Light blocks**: active whenever shader light isn't. An invisible light block follows you. It lights up your surroundings, prevents mob spawns and can be seen by other players.
* **Shader light**: active if a shader or dynamic light mod that renders light for held items like torches is present. The shader or mod renders the light instead, and no invisible light sources follow the player. The light is smoother this way, but only appears on your screen, and does not prevent mob spawns.

Switch the light blocks off with **Held tool light** under Mods > Mega Tools > Config, or `heldLight = false` in `config/megatools-common.toml`. Shaders and dynamic lights mods still light the held tool, since they don't need light blocks.

A light block only replaces air or still water and is removed when you move on. Until then, something that
needs that space (a growing sapling, some machines) waits until you have moved away.
