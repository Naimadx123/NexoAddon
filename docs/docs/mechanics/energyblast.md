---
description: Fire a cone of particles that deals fixed damage or a percentage of each target's maximum or current health.
---

# EnergyBlast

Right-click with the item to fire a narrowing cone of particles in the direction you are looking. The blast travels one block per tick and can hit several players or mobs. Each target can take damage only once per cast. The caster is immune to their own blast.

EnergyBlast checks whether the player can use the item at the clicked block or, when clicking air, at their own location. It also checks whether the player can damage each target. Right-clicking an interactive block such as a chest normally uses the block instead.

### Fixed damage

This wand fires up to five blocks and has a 20-second cooldown. It uses the original Nexo configuration, including the `REDSTONE` particle name.

```yaml
energy_wand:
  material: BLAZE_ROD
  itemname: <aqua>Energy Wand
  Mechanics:
    energyblast:
      delay: 20000
      length: 5
      damage: 2.0
      particle:
        type: REDSTONE
        size: 1
        color:
          red: 0
          green: 255
          blue: 255
```

{% hint style="warning" %}
EnergyBlast keeps the original Nexo damage multiplier. It deals **three times** the configured `damage` in health points. In this example, `damage: 2.0` deals 6 health points (3 hearts) before armour and other reductions.
{% endhint %}

### Percentage damage in PvP

By default, `damage_percentage` uses each target's maximum health. This wand deals 20% of that maximum and ignores armour.

```yaml
duelling_wand:
  material: BLAZE_ROD
  itemname: <gold>Duelling Wand
  Mechanics:
    energyblast:
      delay: 5000
      length: 10
      damage_percentage: 20
      ignore_armor: true
      charges: 5
      particle:
        type: FLAME
```

A player with 25 maximum hearts takes 5 hearts of base damage, even if they have only 10 hearts left. A player with 10 maximum hearts takes 2 hearts. A positive `damage_percentage` replaces `damage` and skips the multiplier. Set it to `0` or omit it to use fixed damage.

With `ignore_armor: true`, the blast deals magic damage. Resistance and other protections can still reduce or cancel the damage.

The wand shows its remaining charges in the item lore. Each cast spends one charge, even if it misses. The fifth cast consumes the wand. If the items are stacked, the next wand starts with five charges.

### Damage based on current health

Set `use_current_health: true` to recalculate damage from the target's remaining HP on each hit. Absorption hearts are excluded from the calculation.

```yaml
magic_book:
  material: WOODEN_HOE
  Mechanics:
    energyblast:
      delay: 150000
      length: 60
      damage_percentage: 90
      use_current_health: true
      ignore_armor: true
      particle:
        type: DRIPPING_OBSIDIAN_TEAR
```

For a player starting at 50 HP (25 hearts), the first hit deals 45 damage and leaves 5 HP. The second hit deals 90% of those 5 HP, leaving **0.5 HP**. This assumes no healing between hits and no other damage modifiers.

### Available options

| Key | Description |
| --- | --- |
| `delay` | Cooldown in **milliseconds** per player and item ID. Defaults to `0` (no delay). |
| `length` | Range in blocks, from `1` to `256`. Defaults to `5`. |
| `damage` | Non-negative fixed damage value, multiplied by three before reductions. Defaults to `0`. |
| `damage_percentage` | Percentage of the target's health, from `0` to `100`. Defaults to `0` (use fixed damage). |
| `use_current_health` | Set to `true` to calculate `damage_percentage` from current HP. Defaults to `false` (maximum HP). Has no effect on fixed damage. |
| `ignore_armor` | Set to `true` to bypass armour. Defaults to `false`. |
| `charges` | Casts per item. A positive value enables limited uses. Defaults to `-1` (unlimited). |
| `particle.type` | Defaults to `DUST`. Accepts the legacy name `REDSTONE` and particles that require no extra data, such as `FLAME`. |
| `particle.size` | Dust particle size, from `0.01` to `4`. Defaults to `1`. |
| `particle.color` | Dust colour with `red`, `green` and `blue` values from `0` to `255`. Omit the section for aqua (`0, 255, 255`). Missing channels in a supplied section default to `0`. |

{% hint style="info" %}
If Nexo already has an active `energyblast` mechanic, NexoAddon leaves it in control to prevent double casts. The percentage and armour options apply when NexoAddon handles the mechanic.
{% endhint %}
