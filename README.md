# NexoAddon
Backward compability and new features for Nexo plugin!

[![CodeFactor](https://www.codefactor.io/repository/github/naimadx123/nexoaddon/badge)](https://www.codefactor.io/repository/github/naimadx123/nexoaddon)

---

### 📕 [Documentation](https://nexoaddon.gitbook.io/nexoaddon-docs)

### 📥 Download
- [Polymart](https://polymart.org/r/6950)
- [Spigot](https://www.spigotmc.org/resources/nexoaddon.121241)

### 📞 Contact
- [Discord](https://discord.com/invite/aSRYxqSjVJ)
---
### ✍ Description
NexoAddon is a powerful expansion for the Nexo plugin, bringing high-performance gameplay mechanics, block behaviors, and data-driven customization to your Minecraft server using Nexo-managed assets.

Designed as a feature-rich addon for servers using Nexo, NexoAddon enhances your content with intuitive mechanics.

### ✨ Core Features:

🔧 **Block & Item Mechanics**
* Aura / BlockAura – Area-based effects for entities or surrounding blocks.
* BigMining – Mine multiple blocks with one action.
* BedrockBreak – Add logic to break normally unbreakable blocks.
* BottledExp – Bottle and retrieve experience.
* Decay – Leaves-style decay for CustomBlocks.
* Infested – Silverfish-like infested block behavior.
* KillMessage – Custom messages on entity death.
* MiningTools – Restrict breaking to specific tools.
* Repair – Custom repair logic using defined items.
* ShiftBlock – Swap blocks & furniture.
* Signal – Redstone-style logic system for CustomBlocks.
* SpawnerBreak – Custom spawner-breaking conditions.
* Stackable / Unstackable – Toggle stacking on items.

⚙️ **Utility Components**
* equippable – Control equippable item logic.
* fertilizer – Trigger effects using bonemeal.
* jukebox_playable – Play custom items in jukeboxes.
* skull_value – Register & handle custom skulls.

🗿 **Totem Animation**
* Play custom totem animation

💀 **Custom Mob Drops**
* Add Nexo items or vanilla items as drops to vanilla mobs, MythicMobs or tagged mobs.
* Keep the default drops and add your own on top, or replace them completely.
* Chances, amount ranges, Looting bonus, experience, world and spawner filters.
* Configure everything in one file or sort it into several files inside the `mob_drops/` folder.

🌱 **World Populators**
* Modify terrain generation with ores, decorations, or block overrides.
* Choose automatic populators or the `NexoAddon` world generator, using the same rules.

⚒️ **Crafting Enhancements**
* Smithing Recipe Support.
* CustomCrafting – Slot-based recipes inside your own menu, opened from a CustomBlock or Furniture.

🆕 **And more coming soon...**

🛠️ Built for Performance:
* Lightweight, optimized, and fully modular.
* Easily configurable via `config.yml`.
* Seamless compatibility with Nexo item system.

### BetterModel furniture

Install BetterModel and load your model and its resource pack as usual. In the Nexo item definition, set `bettermodel_id` to the registered model name.

```yaml
oak_chair:
  material: PAPER
  Mechanics:
    furniture:
      bettermodel_id: oak_chair
```

BetterModel renders the placed furniture. The inventory item and placement preview use the Nexo item model. If BetterModel or the named model is unavailable, the placed furniture also uses its Nexo appearance. An active `modelengine_id` takes precedence when both keys are present.

### CustomCrafting Sounds

Each station can define sounds in its item's `Mechanics.custom_crafting` section:

```yaml
Mechanics:
  custom_crafting:
    station_id: example_station
    open_sound:
      sound: minecraft:block.chest.open
      pitch: 1
      volume: 1
    close_sound:
      sound: minecraft:block.chest.close
      pitch: 1
      volume: 1
    craft_sound:
      sound: minecraft:block.anvil.use
      pitch: 1
      volume: 1
```

Vanilla and custom resource pack sound IDs are supported. Each sound section is optional; omit it or leave its `sound` empty to disable it. Both `pitch` and `volume` default to `1`. The open sound plays after the menu opens successfully, the close sound when it closes, and the craft sound after a successful craft. These settings also apply when opening a station with `/nexoaddon customcrafting`.

### World Generation

By default, NexoAddon attaches its populators to worlds without the `NexoAddon` generator. To create a world using the generator with Multiverse-Core:

```text
/mv create custom_world normal --generator NexoAddon
```

The generator keeps vanilla terrain and applies block replacement rules directly to chunk data before vanilla decorations. Placement rules using `place_on`, `place_below` or `place_side`, furniture and saplings run on the owning region after the chunk is generated. Biome changes also run after decoration, preserving vanilla trees and plants. Both modes use `populators/block_populator.yml`, `populators/blocks/*.yml` and the biome populator files. Set the rule's `worlds` list to include the new world.

To use only explicitly selected generator worlds, disable automatic populators in `config.yml`:

```yaml
populators:
  enabled: false
```

The generator remains available with this setting. Select it when creating or loading a world after NexoAddon is enabled. Existing chunks are unaffected; new chunks use the selected mode. NexoAddon does not attach its populator to worlds using its generator.

#### Continuous biome regions

Use `generation.mode: NOISE` in `populators/biome_populator.yml` or `populators/biomes/*.yml` to create large regions with natural boundaries. The default `RANDOM` mode rolls once per chunk. Register the target biomes before enabling the rules.

```yaml
red_forest:
  biome: nexoaddon:red_forest
  worlds: [ world ]
  biomes: [ minecraft:forest ]
  chance: 0.3
  generation:
    mode: NOISE
    group: forests
    scale: 256
    seed: 12345

blue_forest:
  biome: nexoaddon:blue_forest
  worlds: [ world ]
  biomes: [ minecraft:forest ]
  chance: 0.3
  generation:
    mode: NOISE
    group: forests
    scale: 256
    seed: 12345
```

These rules share a 2D Simplex noise map. Across a large area, each replaces about 30% of eligible forest and leaves about 40% as forest. Individual forests can vary considerably. For a single replacement covering roughly half the forest, keep one rule, remove `group` and set `chance: 0.5`.

* `scale` defaults to 256 blocks. Larger positive integers produce broader regions. The same horizontal position uses the same selection throughout the allowed height range.
* `seed` combines with the world seed. It defaults to a value derived from the group name or the individual rule ID. Keep the seed, scale and rule order stable for continuous borders in newly generated chunks.
* A group runs at its first rule's position. NexoAddon reads the main file first, then the files in `biomes/` by filename. Each rule receives a separate interval in that order. Group members must share the same worlds, source biome filters, height range, scale and seed. If these differ or the chances total more than 1.0, NexoAddon logs a warning and skips the group.

### 📥 **Downloads & Docs:**  
Available on [Polymart/voxel.shop](<https://voxel.shop/product/6950/nexoaddon>), [Spigot](<https://www.spigotmc.org/resources/nexoaddon.121241/>), and [GitHub](<https://github.com/Naimadx123/NexoAddon>).  
[Join our Discord](https://discord.gg/aSRYxqSjVJ) for support, tutorials, and feature previews!
[Documentation](<https://nexoaddon.gitbook.io/docs>)

🔗 Expand your Nexo-powered server with deep custom interactions using **NexoAddon**.

---
### 👥 Contributors
<a href="https://github.com/Naimadx123/NexoAddon/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=Naimadx123/NexoAddon&max=30" alt="Contributors"/>
</a>
