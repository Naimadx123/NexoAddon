---
description: Choose how NexoAddon applies biome, block and structure rules to new chunks.
---

# World Generation

Choose a populator for what you want to generate. Include the world in the rule's `worlds` list and run [`/nexoaddon reload`](../commands/commands.md#reload). Explore new chunks to see the result.

| Populator | Use it for | File under `plugins/NexoAddon/populators/` |
| --- | --- | --- |
| [Biome Populators](biome-populators.md) | Assign vanilla or custom biomes. | `biome_populator.yml` |
| [Block Populators](block-populators.md) | Place blocks, ore veins, saplings and furniture. | `block_populator.yml` |
| [Structure Populators](structure-populators.md) | Place trees or buildings from WorldEdit schematics. | `structure_populator.yml` |

In both modes, structures run last. They see the biome and surface left by earlier rules. For example, you can [create a continuous red forest](biome-populators.md#continuous-regions) and [generate custom trees](structure-populators.md#trees-with-weighted-variants) only inside it.

### Automatic populators

By default, NexoAddon attaches its populator to worlds using other generators. Biome rules run first, so block rules can select a newly assigned biome. Furniture and saplings are placed once the new chunk loads.

### Using the NexoAddon generator

Choose `NexoAddon` as the generator when creating a world. With Multiverse-Core, for example, run the following command after NexoAddon has enabled.

```text
/mv create custom_world normal --generator NexoAddon
```

Include `custom_world` in your rules' `worlds` lists. The generator keeps vanilla terrain, caves, structures and decorations. It uses the same files as automatic population.

* Pure `replace` rules for ordinary blocks run before vanilla decoration. Their biome filters already see the planned biome changes.
* The generator applies the biome changes to the world after decoration, so vanilla trees and plants follow the original biome.
* Rules using `place_on`, `place_below` or `place_side`, along with furniture and saplings, run after generation. A rule combining `replace` with a placement condition runs in this later step.

### Restricting generation to selected worlds

To use only worlds explicitly assigned the NexoAddon generator, set the following in `plugins/NexoAddon/config.yml` and reload.

```yaml
populators:
  enabled: false
```

This setting controls automatic attachment and defaults to `true`. Worlds using the NexoAddon generator run their rules once regardless of this setting. The experimental [repopulate command](../commands/commands.md#repopulate) can still apply rules to existing loaded chunks.
