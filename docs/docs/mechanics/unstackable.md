---
description: Change the stage of a string block or furniture and exchange items.
---

# Unstackable

Use `Mechanics.unstackable` on a Nexo string block or furniture item. Each interaction can give an item, consume one from the player's main hand, or do both. Set `next` and at least one of `give` or `take`.

### Giving an item

Add this section to a three-slice cake. The player receives one `cake_piece` and the placed cake changes to `cake_2`. Define each stage as a separate Nexo item of the same kind.

```yaml
Mechanics:
  unstackable:
    next: cake_2
    give: cake_piece
    items: [ forest_axe, DIAMOND_AXE ]
```

`items` restricts which held items can trigger the interaction. This example accepts either the Nexo item `forest_axe` or a diamond axe. Omit the list to allow any item.

### Taking an item

For a dispenser that exchanges one empty bottle for a drink, add the following to the full stage.

```yaml
Mechanics:
  unstackable:
    next: dispenser_empty
    take: GLASS_BOTTLE
    give: berry_juice
```

The player must hold a glass bottle in the main hand. The interaction consumes one bottle, gives `berry_juice` and changes the stage to `dispenser_empty`. If you also specify `items`, the held item must pass that filter and match `take`.

To consume a Nexo item without giving a reward, omit `give`.

```yaml
Mechanics:
  unstackable:
    next: dispenser_full
    take: berry_refill
```

For `take` and `give`, use a vanilla material name or a bare Nexo item ID. Vanilla material names take precedence if a name matches both.

### Final stage

`next: stop` removes a string block after the interaction. On furniture it leaves the current stage in place, so the interaction can be repeated. To finish a furniture sequence, point `next` to an empty furniture stage without `unstackable`.
