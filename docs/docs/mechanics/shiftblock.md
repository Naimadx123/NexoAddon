---
description: Switch a custom block or furniture to another stage.
---

# ShiftBlock

Set `replace_to` to the Nexo ID of another custom block or, for furniture, another furniture item. Set `time` in seconds. A positive duration restores the original stage after the timer expires. Use `time: 0` for a permanent change.

### Change CustomBlock

```yaml
Mechanics:
  shiftblock:
    time: 5
    replace_to: test_block2
```

A position can have one active shift at a time. Breaking the shifted block or furniture cancels its pending restoration, so placing something else there will not bring the old stage back.

### Change CustomBlock if clicked with specified items

`items` accepts Nexo IDs and vanilla materials. A match with either is sufficient. For a keycard check, list only the Nexo keycard ID. Adding `PAPER` would also accept ordinary paper and other paper-based items.

```yaml
# Example

Mechanics:
  custom_block:
    type: NOTEBLOCK
  shiftblock:
    time: 60                     # Time in seconds
    replace_to: test_block2      # Id of CustomBlock
    items:                       # Allow to use this Mechanic only using those items
    - bunker_keycard
```

### Shift triggers

By default, interaction triggers the change. Enable `on_break` to swap the stage when the player tries to break it, or `on_place` to swap it after placement.

```yaml
# Example

Mechanics:
  custom_block:
    type: NOTEBLOCK
  shiftblock:
    time: 5                      # Time in seconds
    replace_to: test_block2      # Id of CustomBlock

    on_interact: true            # true is default
    on_break: false              # false is default
    on_place: false              # false is default
```

### Use Case examples

#### Resource generation with `on_break`

```yaml
honeycomb_normal:
  Mechanics:
    custom_block:
      type: NOTEBLOCK
      hardness: 999
```

```yaml
honeycomb_ore:
  Mechanics:
    custom_block:
      type: NOTEBLOCK
    shiftblock:
      time: 5
      replace_to: honeycomb_normal
      on_interact: false
      on_break: true
      on_place: false
```

<figure><img src="../.gitbook/assets/on_break.gif" alt="" width="640"><figcaption></figcaption></figure>

#### ‎ ‎ Block transform with `on_place`

```yaml
honeycomb_normal:
  Mechanics:
    custom_block:
      type: NOTEBLOCK
      hardness: 999
```

```yaml
cut_nano_flux:
  Mechanics:
    custom_block:
      type: NOTEBLOCK
    shiftblock:
      time: 5
      replace_to: honeycomb_normal
      on_interact: false
      on_break: false
      on_place: true
```

<figure><img src="../.gitbook/assets/on_place.gif" alt="" width="640"><figcaption></figcaption></figure>
