---
description: The BigMining mechanic
---

# BigMining

The BigMining mechanic allows players to break multiple blocks around a target block efficiently, respecting protection rules, unbreakable blocks, and player permissions.

<figure><img src="../.gitbook/assets/bigmining.gif" alt="" width="640"><figcaption></figcaption></figure>

{% hint style="info" %}
`radius` and `depth` options are required!
{% endhint %}

If another plugin cancels breaks late, see [Block break timing](../settings/block-break-timing.md).

### Simple

```yaml
# Example

Mechanics:
  bigmining:
    radius: 2         # The radius of blocks around the destroyed block to break.
    depth: 3          # The depth of blocks to break in the direction of mining.
```

### Switchable

```yaml
# Example

Mechanics:
  bigmining:
    radius: 1
    depth: 3
    switchable: true  # Will switch bigmining mode on right-click
```

### Breaking material whitelist

```yaml
# Example

Mechanics:
  bigmining:
    radius: 1
    depth: 3
    materials:       # List of whitelisted materials
    - STONE
```

### Custom break sound

```yaml
# Example

Mechanics:
  bigmining:
    radius: 1
    depth: 3
    sound: block.stone.break  # Sound played when blocks are broken, defaults to block.stone.break.
                              # Accepts a namespaced key (e.g. minecraft:block.stone.break or namespace:key).
```
