---
description: Backward compatibility and new features for the Nexo plugin!
---

# NexoAddon

NexoAddon adds item mechanics, components, recipes and world populators to Nexo. Configure item features in your Nexo item files, and global settings in `plugins/NexoAddon/config.yml`.

Use [mechanics](mechanics/aura.md) to add behaviour to items, custom blocks and furniture. Register [custom biomes](biomes/custom-biomes.md) and use [world generation rules](populators/world-generation.md) to place biomes, blocks and structures in your worlds.

### New in 1.20.0-dev

* Fire an [EnergyBlast](mechanics/energyblast.md) as a beam, a spreading wave or a projectile with a [custom trajectory](mechanics/energyblast.md#custom-trajectories). Set its speed and choose fixed damage or a percentage of the target's maximum or current health. Choose whether armour reduces the damage.
* Add [dust effects](mechanics/blockaura.md#dust-particles) to blocks and furniture, or generate [directional Nexo blocks](populators/block-populators.md#directional-blocks) using their parent item ID.
* Generate [trees and buildings from schematics](populators/structure-populators.md) with weighted variants, random rotation and overlap protection.
* Render placed [furniture with BetterModel](mechanics/bettermodel.md) and [adjust its position, scale and rotation](mechanics/bettermodel.md#furniture-transforms) in the Nexo item file.
* Set [custom mob drops](mob-drops.md) for vanilla mobs, MythicMobs and mobs with scoreboard tags.
* Choose how [world generation](populators/world-generation.md) runs, create [continuous biome regions](populators/biome-populators.md#continuous-regions) and [place blocks on vertical surfaces](populators/block-populators.md#side-placement).
* Configure [crafting station sounds](mechanics/customcrafting.md#station-sounds), [consume an item with Unstackable](mechanics/unstackable.md#taking-an-item) or change the [furniture bossbar](settings/bossbar.md).

### Item templates

Addon `Mechanics` and `Components` are also loaded from Nexo item templates. Items can reference an existing template with `template`, either as a single ID or a list:

```yaml
storm_hammer:
  template: storm_tool
  material: IRON_AXE
  Mechanics:
    thor:
      delay: 3000
```

```yaml
storm_hammer:
  template: [ storm_tool, glowing_tool ]
  material: IRON_AXE
```

Templates are merged in order, then the item's own fields are applied. Later templates and explicit item fields take precedence. The `templates` list is also accepted when no `template` IDs are supplied.

### Reloading changes

Use [`/nexoaddon reload`](commands/commands.md#reload) after editing addon settings, mechanics, recipes, mob drops or populators. Use `/nexo reload` after editing Nexo furniture definitions. Custom biome definitions require a full server restart to update the biome registry.

