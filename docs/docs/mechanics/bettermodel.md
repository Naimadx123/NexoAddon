---
description: Render placed Nexo furniture with BetterModel and adjust its position, scale and rotation.
---

# BetterModel Furniture

Add `bettermodel_id` inside `Mechanics.furniture` in your Nexo item file. Use the name of a model loaded by BetterModel. The Nexo item ID and the BetterModel name can be different.

```yaml
oak_armchair:
  material: PAPER
  itemname: Oak Armchair
  Mechanics:
    furniture:
      bettermodel_id: armchair
```

Install BetterModel on the server and make its model assets available in the resource pack players receive. The `1.20.0-dev` integration uses the Nexo 1.30.2 and BetterModel 3.8.0 APIs.

### What players see

* Placing `oak_armchair` displays the BetterModel model named `armchair`. Keep your usual Nexo item model for the inventory and placement preview.
* If BetterModel is unavailable or the model name cannot be resolved, the furniture uses its normal Nexo appearance.
* An active `modelengine_id` takes precedence. Remove it from the furniture definition when switching to BetterModel.

### Furniture transforms

To adjust the oak armchair from the first example, add `properties` alongside `bettermodel_id`. These settings make the chair 20% smaller, turn it 90° around the Y axis and raise it by a quarter of a block.

```yaml
oak_armchair:
  material: PAPER
  itemname: Oak Armchair
  Mechanics:
    furniture:
      bettermodel_id: armchair
      properties:
        display_transform: NONE
        translation: 0, 0.25, 0
        scale: 0.8, 0.8, 0.8
        left_rotation: 90
        right_rotation: 0
```

| Property | Effect on the placed model |
| --- | --- |
| `translation` | Offset in blocks along X, Y and Z. Negative Y moves the model down. |
| `scale` | Multipliers along X, Y and Z. Use `1.5, 1.5, 1.5` to make the model 50% larger or `1, 1.5, 1` to stretch it vertically. |
| `display_transform` | Item display context for each visible model part, such as `NONE`, `FIXED`, `GROUND` or `GUI`. The appearance depends on the resource pack. |
| `left_rotation` | A number sets yaw in degrees around the Y axis. Use `90` for a quarter turn. |
| `right_rotation` | A number sets pitch in degrees around the X axis. Use `15` for a slight tilt. |

Both rotation fields also accept a quaternion in `x, y, z, w` order. The model uses `right_rotation` first, then `scale`, `left_rotation` and finally `translation`. If you switch to `FIXED`, set `scale` explicitly to keep the same size. Nexo defaults to `0.5, 0.5, 0.5` for that context.

{% hint style="info" %}
For animated models or parts that rotate, use the same scale on all three axes for the most predictable result. Unequal scaling is approximate for rotated parts.
{% endhint %}

### Aligning the hitbox

Nexo controls the interaction area separately from the visible model. If players can still click beside the armrests after you shrink the chair, reduce the width of the interaction box in `hitbox.interactions`.

### Updating models

Run `/nexo reload` after changing `bettermodel_id` or `properties`. Reload BetterModel after changing its model files. NexoAddon checks tracked furniture again when either plugin reloads its models or items. If the Nexo appearance persists, check the exact model name and the server log for an API compatibility warning.
