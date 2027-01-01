---
description: Fire a beam, a spreading wave or a projectile that follows a custom path. Set its speed and choose fixed or percentage damage.
---

# EnergyBlast

Right-click with the item to fire an EnergyBlast. The shot keeps the direction you aimed at cast time. It can hit several players or mobs, but each target can take damage only once per cast. The caster is immune to their own blast.

EnergyBlast checks whether the player can use the item at the clicked block or, when clicking air, at their own location. It also checks whether the player can damage each target. Right-clicking an interactive block such as a chest normally uses the block instead.

### Choosing a shape

| `shape` | How the blast travels | When you omit `speed` |
| --- | --- | --- |
| `BEAM` (default) | A straight beam with narrowing rings. | The centre line hits immediately. The rings follow at one block per tick and can hit additional targets. |
| `ARC` | A wave that spreads out to both sides of your aim. | The wave advances one block per tick. |
| `CUSTOM` | A single projectile follows a curve you define. | The projectile travels one block per tick along the curve. |

Set `speed` to a value from `0.1` to `16` blocks per tick. With an explicit speed, all three shapes deal damage as they reach each target. For an instant beam, omit `speed`. Setting it to `0` is invalid.

### Spreading wave

Use `ARC` to hit targets across a wide area. This wave covers 30 degrees on each side of your aim and reaches its full range of 20 blocks in 10 ticks.

```yaml
Mechanics:
  energyblast:
    shape: ARC
    arc_angle: 60
    length: 20
    speed: 2
    damage: 2
    particle:
      type: FLAME
```

### Custom trajectories

Use `CUSTOM` for a projectile that rises and falls, curves sideways or spirals. This example starts one block ahead at eye height, rises four blocks and returns to eye height 21 blocks ahead. A target directly below the peak can dodge the shot because hit detection follows the curve.

```yaml
Mechanics:
  energyblast:
    shape: CUSTOM
    length: 20
    speed: 0.8
    use_pitch: false
    custom: "x, 16*t*(1-t), 0"
    damage: 2
    particle:
      type: END_ROD
```

The `custom` formula uses the same three-expression syntax as [Aura](aura.md#advanced-aura). For EnergyBlast the three values give offsets in blocks from the caster's eyes, in the order **forward, up, right**. Use negative values to move backwards, down or left.

By default, only the horizontal direction you face affects the path. Looking up or down leaves the curve unchanged. Set `use_pitch: true` to tilt the entire path with your aim, including its starting offset.

| Variable | Value along the path |
| --- | --- |
| `t` | Progress through the formula, from `0` to `1`. |
| `length` | The configured length in blocks. |
| `distance` | `t * length`. |
| `x` | `1 + distance`. Using `x` for the first expression starts the shot one block ahead. Use `distance` to start at the caster's eyes. |
| `y`, `z` | Both are constant at `0`. Use `y + 1` to raise the path one block or `z - 1` to shift it one block left. |
| `angle` | `2 * Math_PI * t`, one full turn in radians. |
| `Math_PI` | The constant π. |

Try replacing just the `custom` value in the example above.

| Path | `custom` |
| --- | --- |
| Parabola with a peak six blocks high | `"x, 24*t*(1-t), 0"` |
| Three sideways waves, two blocks to each side | `"x, 0, 2*sin(3*angle)"` |
| Four turns around the aim direction | `"x, sin(4*angle), cos(4*angle)"` |

NexoAddon samples the formula at eight intervals per block of `length` when it loads the item. The projectile moves at `speed` along the resulting path, so a curved shot can take longer than a straight shot with the same `length`.

{% hint style="warning" %}
The path must move, stay within 257 blocks of the caster's eye position at launch and cover at most 512 blocks in total. If the formula is invalid or produces a non-finite value, NexoAddon skips EnergyBlast for that item and logs a warning with the item ID.
{% endhint %}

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
| `shape` | `BEAM` (default), `ARC` or `CUSTOM`. |
| `length` | Integer from `1` to `256`, default `5`. Sets the range of a beam or wave and the input length for a custom formula. |
| `speed` | Blocks per tick, from `0.1` to `16`. If omitted, `BEAM` hits immediately and both `ARC` and `CUSTOM` travel at `1` block per tick. |
| `arc_angle` | Full opening angle of an `ARC` in degrees, greater than `0` and up to `180`. Defaults to `90`. |
| `custom` | Required for `CUSTOM`. Three comma-separated expressions for the forward, upward and rightward offsets. |
| `use_pitch` | Tilt a `CUSTOM` trajectory with the caster's vertical aim. Defaults to `false`. |
| `damage` | Non-negative fixed damage value, multiplied by three before reductions. Defaults to `0`. |
| `damage_percentage` | Percentage of the target's health, from `0` to `100`. Defaults to `0` (use fixed damage). |
| `use_current_health` | Set to `true` to calculate `damage_percentage` from current HP. Defaults to `false` (maximum HP). Has no effect on fixed damage. |
| `ignore_armor` | Set to `true` to bypass armour. Defaults to `false`. |
| `charges` | Casts per item. A positive value enables limited uses. Defaults to `-1` (unlimited). |
| `particle.type` | Defaults to `DUST`. Accepts the legacy name `REDSTONE` and particles that require no extra data, such as `FLAME`. |
| `particle.size` | Dust particle size, from `0.01` to `4`. Defaults to `1`. |
| `particle.color` | Dust colour with `red`, `green` and `blue` values from `0` to `255`. Omit the section for aqua (`0, 255, 255`). Missing channels in a supplied section default to `0`. |

{% hint style="info" %}
If Nexo already has an active `energyblast` mechanic, NexoAddon leaves it in control to prevent double casts. The options on this page apply when NexoAddon handles the mechanic.
{% endhint %}
