---
description: Render placed Nexo furniture with a BetterModel model.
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

### Updating models

Run `/nexo reload` after changing `bettermodel_id`. Reload BetterModel after changing its model files. NexoAddon checks tracked furniture again when either plugin reloads its models or items. If the Nexo appearance persists, check the exact model name and the server log for an API compatibility warning.
