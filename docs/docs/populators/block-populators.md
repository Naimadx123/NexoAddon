---
description: Generate Nexo blocks, furniture and vanilla blocks in new chunks.
---

# Block Populators

Configurations live in `plugins/NexoAddon/populators/block_populator.yml`, or in `.yml` files inside `plugins/NexoAddon/populators/blocks/`. Each top-level key is the Nexo item ID or vanilla block material to place. `/nexoaddon reload` reloads these rules for future generation.

Use [Biome Populators](biome-populators.md) to change a chunk's biome. They run before block populators, so block rules can match the newly assigned biome.

To generate a full tree or building from a `.schem` or `.schematic` file, use [Structure Populators](structure-populators.md).

{% hint style="info" %}
Choose between [automatic population and the NexoAddon generator](world-generation.md). Use a Nexo ID for custom blocks and furniture, or a vanilla material such as `END_STONE`. The placement lists use vanilla block materials.
{% endhint %}

### Flowers Populator Example

With Block Populators you can simply populate your world with for eg. flowers:

```yaml
# Example

sword_flower:                             # nexo item id
  iterations: 5
  worlds: [ world ]
  maxY: 120
  minY: 20
  biomes: [ PLAINS, BIRCH_FOREST ]
  chance: 1
  air_only: true                          # Replace Air only
  place_on: [ GRASS_BLOCK ]
```

### Ore Populator Example

Create custom ores in veins!

```yaml
# Example

ruby_ore:
  iterations: 10
  worlds: [ world ]
  maxY: 20
  minY: 0
  biomes: [  ]
  chance: 0.4
  replace: [ STONE, DEEPSLATE ]
  vein_size: 5
  cluster_chance: 1
```

### Place below - Icicles

```yaml
# Example made by Phil (discord: voogle)

icicle:
  iterations: 50
  worlds: [ world ]
  maxY: 150
  minY: 61
  biomes: [ SNOWY_TAIGA, SNOWY_BEACH, SNOWY_SLOPES, SNOWY_PLAINS ]
  chance: 1
  air_only: true                                                     # Replace Air only
  place_below: [ SPRUCE_LEAVES, OAK_LEAVES ]
```

<table data-card-size="large" data-view="cards"><thead><tr><th></th><th></th><th></th><th data-hidden data-card-cover data-type="files"></th></tr></thead><tbody><tr><td></td><td></td><td></td><td><a href="../.gitbook/assets/obraz_2025-01-04_232133289.png">obraz_2025-01-04_232133289.png</a></td></tr><tr><td></td><td></td><td></td><td><a href="../.gitbook/assets/obraz_2025-01-04_231941587.png">obraz_2025-01-04_231941587.png</a></td></tr></tbody></table>

### Side placement

Use `place_side` to attach a Nexo mushroom to the side of a log. The rule checks the four horizontal neighbours. With `air_only: true`, the mushroom can only occupy an air block.

```yaml
small_mushroom:
  worlds: [ world ]
  minY: 60
  maxY: 120
  iterations: "3-6"
  chance: 0.3
  place_side: [ OAK_LOG, BIRCH_LOG, SPRUCE_LOG ]
  air_only: true
```

### Directional blocks

Use the parent Nexo item ID for a directional note block. NexoAddon chooses the model variant from the placement face. For example, if `maple_poplar_log` has `Mechanics.custom_block.directional.type` set to `LOG`, this rule replaces matching logs with the vertical variant defined by `y_variation`.

```yaml
maple_poplar_log:
  worlds: [ Wilderness ]
  biomes: [ DAPPLED_FOREST ]
  minY: 0
  maxY: 180
  iterations: 10
  chance: 0.3
  replace: [ POPLAR_LOG ]
```

Use a biome and material available on your server version. The variation numbers belong in the Nexo item definition. The populator only needs the item ID.

| Placement rule | Face used to select the variant |
| --- | --- |
| `replace`, `place_on` | Up, even when the replaced log was horizontal. |
| `place_below` | Down. |
| `place_side` | The horizontal face pointing away from the supporting block. |

If the requested face is unavailable, NexoAddon tries the up variant, then north. If neither default exists, it skips the rule with a warning.

At startup, NexoAddon can load vanilla rules while Nexo is still registering items. It reloads the rules once Nexo finishes. Check newly generated chunks after the server starts. Existing blocks keep their previous variants.

### Biome filters

An empty `biomes` list allows all registered biomes. Vanilla names accept `PLAINS`, `plains` and `minecraft:plains`. For custom biomes, use the full ID:

```yaml
biomes: [ minecraft:plains, nexoaddon:customx ]
```

Prefix an ID with `!` to exclude it.

```yaml
biomes: [ '!minecraft:desert', '!nexoaddon:toxic_water' ]
```

Positive entries limit placement to the listed biomes. Exclusions take precedence, and a list containing only exclusions allows every other biome. An unknown biome ID causes the entire rule to be skipped with a warning.

### Random counts and existing chunks

`iterations` and `vein_size` can be fixed integers or quoted ranges, for example `iterations: "5-10"` and `vein_size: "3-6"`. Use `worlds: [ all ]` to apply a rule to every world.

Populators normally affect new chunks. The experimental [`/nexoaddon repopulate`](../commands/commands.md#repopulate) command reruns them on loaded chunks and can place additional blocks or furniture there.

### Available options

| Key | Description |
| --- | --- |
| `enabled` | Defaults to `true`. The bundled examples are disabled. |
| `iterations` | Target number of placements per chunk. Defaults to `50`. Accepts an integer or a quoted range. Placement conditions can reduce the actual count. |
| `worlds` | Worlds where the rule applies. Use `[ all ]` for every world. A rule without a matching world is skipped. |
| `minY`, `maxY` | Height range used for random placement. Both default to `0`; set them for the intended area. |
| `biomes` | Source biome filter. Defaults to all registered biomes. Supports namespaced IDs and exclusion lists. |
| `chance` | Chance of running the rule in a chunk, from `0.0` to `1.0`. Defaults to `0.1`. |
| `replace` | Vanilla materials that may be replaced by the configured block. Defaults to an empty list. |
| `place_on` | Vanilla materials the block or furniture can be placed above. Defaults to an empty list. |
| `place_below` | Vanilla materials the block or furniture can be placed below. Defaults to an empty list. |
| `place_side` | Vanilla materials that can support the target on a horizontal side. |
| `air_only` | Require air for `place_on`, `place_below` and `place_side`. Defaults to `false`. |
| `vein_size` | Maximum blocks in a vein. Defaults to `0`, which disables veins. Accepts an integer or a quoted range. |
| `cluster_chance` | Chance of generating a vein at a selected position. Defaults to `0.0`; use it with a positive `vein_size`. |

Set at least one placement list. NexoAddon checks `replace` first. If it matches, the block can be replaced even with `air_only: true`. Otherwise it checks `air_only`, then `place_on`, `place_below` and `place_side` in that order. Blocks in a vein count towards `iterations`.

### Replacing every matching block

Set `iterations: -1` to check every position in the configured height range of each selected chunk. The chunk chance, world, biome and placement filters still apply, including for furniture. This mode skips vein generation.

```yaml
END_STONE:
  worlds: [ world ]
  minY: 5
  maxY: 12
  iterations: -1
  chance: 1.0
  replace: [ STONE ]
```

This replaces every stone block from Y 5 through Y 12 in new chunks of `world`. Keep the height range narrow when scanning for suitable surfaces.
