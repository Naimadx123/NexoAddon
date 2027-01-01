---
description: Display particles around custom blocks and furniture.
---

# BlockAura

Add `block_aura` to a custom block or furniture item to show particles while it is placed. The effect resumes when the chunk loads and stops when the block or furniture is broken.

### Dust particles

Use `DUST` for red dust or `DUST_COLOR_TRANSITION` for dust that fades from red to white. Both use a fixed size of `1`. BlockAura supplies the colours and size automatically.

```yaml
Mechanics:
  block_aura:
    particle: DUST_COLOR_TRANSITION
    yOffset: 1.1
    amount: 4
```

Particle names are case-insensitive. You can also use any particle that needs no extra data. If a name is unknown or the particle requires other data, NexoAddon skips the aura and logs a warning with the item ID.

### Campfire smoke

```yaml
Mechanics:
  block_aura:
    particle: campfire_cosy_smoke
    xOffset: ..1       # selects a random number between 0 and 1, defaults to 0.5
    yOffset: 0.85      # always 0.85 as there is no range defined, defaults to 0.5
    zOffset: 0..       # selects a random number between 0 and 1, defaults to 0.5
    amount: 0          # amount of particles, defaults to 10
    deltaX: 0          # how much it should spread on the X axis, defaults to 0.6
    deltaY: 0.075      # how much it should spread on the Y axis, defaults to 0.6
    deltaZ: 0          # how much it should spread on the Z axis, defaults to 0.6
    speed: 1           # how fast the particles should move, defaults to 0.05
    force: false       # makes them render higher distances and more, defaults to true
```

### Cherry Blossom recreation

```yaml
Mechanics:
  block_aura:
    particle: spore_blossom_air
    xOffset: 0.5
    yOffset: 0.5
    zOffset: 0.5
    amount: 100
    deltaX: 4
    deltaY: 4
    deltaZ: 4
    speed: 0.05
    force: true
```
