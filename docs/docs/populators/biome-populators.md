---
description: Populate your worlds with custom or vanilla biomes!
---

# Biome Populators

Biome Populators change the biome of newly generated chunks. Use them to place a [custom biome](../biomes/custom-biomes.md) in your world, or to replace one vanilla biome with another.

Configurations live in `plugins/NexoAddon/populators/biome_populator.yml`. You can also split them into `.yml` files inside `plugins/NexoAddon/populators/biomes/`. Each top-level key is a rule ID of your choice.

{% hint style="info" %}
Custom biomes must already be registered. Enable the biome in `custom_biomes/`, restart the server, and check `/nexoaddon biomes` before using its ID here.
{% endhint %}

### Replacing plains with a custom biome

```yaml
custom_plains:
  enabled: true
  biome: nexoaddon:customx
  worlds: [ world ]
  minY: -64
  maxY: 319
  biomes: [ minecraft:plains ]
  chance: 1.0
```

This rule changes every eligible plains cell in new chunks of `world` to `nexoaddon:customx`. The biome controls colours, weather and ambience. Terrain shape comes from the [world generator](world-generation.md).

### Continuous regions

Choose `NOISE` for large areas with natural borders. For example, to turn roughly half of the forest into red forest, first [register the forest biomes](../biomes/custom-biomes.md#forest-biomes) and then add this rule.

```yaml
red_forest:
  biome: nexoaddon:red_forest
  worlds: [ world ]
  biomes: [ minecraft:forest ]
  chance: 0.5
  generation:
    mode: NOISE
    scale: 256
    seed: 12345
```

`RANDOM` rolls once per chunk. `NOISE` uses the world seed and horizontal coordinates to choose the biome across chunk boundaries. It makes the same choice at every height in a column, subject to the source filter and height bounds. The percentage is an average over a large area. An individual forest can be mostly red or mostly vanilla.

Increase `scale` for broader regions. Changing the seed, scale or chances affects newly generated chunks and can create seams along existing terrain.

### Sharing an area between biomes

Use this pair of rules in place of the single rule above. Both use the same noise map. About 30% of eligible forest becomes red, 30% becomes blue and the remaining 40% stays forest.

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

blue_forest:
  biome: nexoaddon:blue_forest
  worlds: [ world ]
  biomes: [ minecraft:forest ]
  chance: 0.3
  generation:
    mode: NOISE
    group: forests
    scale: 256
```

For an even split between the two custom biomes, set both chances to `0.5`. Each member receives a separate interval in configuration order. Members must share the same `worlds`, `biomes`, height bounds, `scale` and `seed`. Omit `seed` on all members to derive it from the group name. A total above `1.0` or mismatched settings cause a warning and skip the group.

### Rule order

NexoAddon reads `biome_populator.yml` first, then the files in `populators/biomes/` by filename. Within a file, rules run from top to bottom. A group runs at its first member's position, even if its members span files.

Each independent rule sees the biome left by earlier rules. If two ungrouped rules both target only `minecraft:plains` with `chance: 1.0`, the first wins where they overlap. A later rule can still replace the first rule's result if its filter allows that biome.

### Available options

| Key | Description |
| --- | --- |
| `enabled` | Whether to load the rule. Defaults to `true`. The generated example starts disabled. |
| `biome` | Target biome ID. Required. Accepts registered custom and vanilla biomes. |
| `worlds` | World names where the rule applies. Required. Use `[ all ]` for every world. |
| `minY`, `maxY` | Inclusive height bounds. Omit them to cover the world's full height. |
| `biomes` | Source biome filter. An empty list or omitted field allows all registered biomes. |
| `chance` | Chunk probability in `RANDOM` or approximate area share in `NOISE`. Range `0.0` to `1.0`, default `1.0`. |
| `generation.mode` | `RANDOM` by default. Choose `NOISE` for continuous regions. |
| `generation.scale` | Positive integer in blocks for `NOISE`. Defaults to `256`. |
| `generation.seed` | Optional integer combined with the world seed. Defaults to a value derived from the group name or the individual rule ID. |
| `generation.group` | Optional name shared by `NOISE` rules dividing the same area. |

Unknown biome IDs, empty world lists, reversed height bounds and invalid chance values cause a warning and skip the affected rule or group.

### Biome filters

Vanilla biomes accept names such as `PLAINS`, `plains` or `minecraft:plains`. Custom biomes require the full namespaced ID, for example `nexoaddon:customx`.

```yaml
biomes: [ minecraft:plains, minecraft:forest, nexoaddon:customx ]
```

Prefix names with `!` to exclude them instead:

```yaml
biomes: [ '!minecraft:desert', '!nexoaddon:toxic_water' ]
```

You can mix both forms. When the list contains positive entries, only those biomes qualify. Exclusions always win. With only exclusions, every other biome qualifies.

For a datapack biome, use its full registered ID in either field. For example, `biomes: [ mypack:grove ]` replaces only cells where the world generator or an earlier rule has already placed `mypack:grove`.

{% hint style="warning" %}
Biomes are stored per **4x4x4 block cell**. Height bounds affect every cell they intersect, so a change may extend beyond `minY` or `maxY` within that cell.
{% endhint %}

### Using custom biomes with block populators

Biome Populators run before [Block Populators](block-populators.md), so block placement can filter by the newly assigned biome:

```yaml
ruby_ore:
  iterations: 10
  worlds: [ world ]
  minY: 0
  maxY: 20
  biomes: [ nexoaddon:customx ]
  chance: 0.4
  replace: [ STONE, DEEPSLATE ]
  vein_size: 5
  cluster_chance: 1
```

Put this block rule in `populators/block_populator.yml` or a `.yml` file inside `populators/blocks/`.

You can use the same `biomes` filter in [Structure Populators](structure-populators.md#trees-with-weighted-variants) to generate trees or buildings in the new biome. The filter checks the biome just above the surface at the structure's anchor.

### Reloading and existing chunks

`/nexoaddon reload` reloads populator rules for future chunk generation. Adding or changing the custom biome itself still requires a full server restart.

Existing chunks keep their biomes. To change a selected area, use [`/minecraft:fillbiome`](../biomes/custom-biomes.md#changing-the-biome-of-an-existing-area). The experimental [`/nexoaddon repopulate`](../commands/commands.md#repopulate) command can rerun populators on loaded chunks, including block, furniture and structure placement.
