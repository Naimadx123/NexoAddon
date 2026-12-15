---
description: Generate trees, ruins and buildings from WorldEdit schematics in selected worlds and biomes.
---

# Structure Populators

Use a structure rule to place a complete schematic in newly generated chunks. You can use one file for a building or choose between several tree shapes with different weights.

### Placing a single schematic

1. Install WorldEdit or a compatible FastAsyncWorldEdit build on the server.
2. Save `abandoned_house.schem` in `plugins/NexoAddon/schematics/`. The loader accepts `.schem` and `.schematic` files.
3. Edit the disabled house example in `plugins/NexoAddon/populators/structure_populator.yml`. Set `worlds` to your world name and enable the rule.

```yaml
abandoned_house:
  enabled: true
  schematic: abandoned_house.schem
  worlds: [world]
  biomes: []
  iterations: 1
  chance: 0.01
  place_on: [GRASS_BLOCK]
  random_rotation: true
  replace_blocks: false
  min_distance: 16
  y_offset: 0
```

Run [`/nexoaddon reload`](../commands/commands.md#reload) after editing rules or replacing schematic files. Explore new chunks in the selected world. This example gives each chunk a 1% chance to attempt placement. The house still needs a suitable surface and enough space.

{% hint style="info" %}
NexoAddon copies block types and states, including facing and orientation. It always skips air, cave air, void air and structure void. Existing blocks in those gaps stay in place. Entities and block entity data such as chest contents and sign text are omitted.
{% endhint %}

### Trees with weighted variants

Copy each tree with the WorldEdit origin at its trunk. Save all three files in `schematics/` and use `schematics` in place of `schematic`. You can put this rule in `plugins/NexoAddon/populators/structures/trees.yml`.

```yaml
custom_oak_tree:
  enabled: true
  schematics:
    - file: oak_small.schem
      weight: 60
    - file: oak_medium.schem
      weight: 30
    - file: oak_large.schem
      weight: 10
  worlds: [world]
  biomes: [minecraft:forest]
  iterations: 5
  chance: 0.4
  minY: 60
  maxY: 150
  place_on: [GRASS_BLOCK, DIRT, PODZOL]
  random_rotation: true
  replace_blocks: false
  min_distance: 4
  y_offset: -1
```

Each chunk gets five attempts. Each attempt has a 40% chance to select a location and a tree. The small, medium and large trees have selection probabilities of 60%, 30% and 10%. Weights are relative, so `6`, `3` and `1` give the same distribution. Large trees may appear less often if they need more space.

To grow these trees only in the [red forest example](biome-populators.md#continuous-regions), change `biomes` to `[nexoaddon:red_forest]` after registering the biome. Structure rules run after biome and block rules in both [world generation modes](world-generation.md).

### Ground level and rotation

The anchor is the horizontal point where the schematic is placed and rotated. NexoAddon uses the clipboard origin on each horizontal axis. If the origin falls outside the occupied blocks on one axis, it uses the midpoint on that axis.

NexoAddon checks the highest non-air block at the anchor against `place_on`. Leaves, water or plants above the soil can prevent a match. Height and biome filters check the position **one block above** that surface, before applying `y_offset`.

For example, with grass at Y 64, the filter checks Y 65. At `y_offset: 0` the lowest occupied layer starts at Y 65. At `y_offset: -1` it starts at Y 64, allowing roots to sit in the soil. Empty layers at the bottom of the file do not add height.

### Overlap protection

Each successful placement reserves the horizontal rectangle enclosing its rotated blocks in every chunk it touches. This includes gaps between branches and the open space inside a building. A second structure cannot overlap that rectangle at any height, even with `min_distance: 0` or `replace_blocks: true`.

Reservations survive restarts, [repopulation](../commands/commands.md#repopulate) and manual removal of the blocks. They only cover structures placed by this populator. Player builds and manual WorldEdit pastes have no reservation.

{% hint style="warning" %}
Keep `replace_blocks: false` to reject the whole placement if any target block is occupied. With a negative offset, the foundation or roots may replace materials listed in `place_on` at or below the surface. Enabling `replace_blocks` allows the schematic to overwrite existing blocks, including player builds.
{% endhint %}

### Rule reference

NexoAddon reads `structure_populator.yml` first, then `populators/structures/*.yml` in filename order. Rules run from top to bottom within a file. Give each rule a name of your choice. Earlier placements can reserve space needed by later rules.

| Key | Behaviour |
| --- | --- |
| `enabled` | Defaults to `true`. Both bundled examples start disabled. |
| `schematic` or `schematics` | Choose exactly one. Use a single filename or a list of entries with `file` and an optional positive integer `weight`. The default weight is `1`. |
| `worlds` | Required list of world names. Use `[all]` for every world. |
| `biomes` | Optional [biome filter](biome-populators.md#biome-filters). An empty list allows all biomes. |
| `iterations` | Attempts per chunk. Defaults to `1`. Accepts a non-negative integer or a range such as `"2-5"`. |
| `chance` | Probability per attempt from `0.0` to `1.0`. Defaults to `1.0`. |
| `minY`, `maxY` | Inclusive height bounds above the surface. Omit both to use the world's full height. |
| `place_on` | Required list of vanilla block materials allowed under the anchor. |
| `random_rotation` | Choose 0°, 90°, 180° or 270° with equal probability. Defaults to `false`. |
| `replace_blocks` | Allow overwriting occupied positions. Defaults to `false`. Air is always skipped. |
| `min_distance` | Minimum horizontal distance in blocks from the new anchor to previously placed structure anchors. Defaults to `0`. |
| `y_offset` | Vertical shift in blocks. Negative values lower the structure. Defaults to `0`. |

### If nothing generates

* Check the server log after reloading. A missing, unreadable or empty schematic skips the rule, including its other variants.
* Test in new chunks with `chance: 1.0` and check the surface block and biome at the intended location.
* The entire structure must fit within the world's height limits. All chunks needed for the footprint and distance check must already be loaded and accessible to the same server region. NexoAddon skips the attempt if any are unavailable. Try a smaller `min_distance` or a smaller schematic.
