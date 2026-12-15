---
description: Show the name of the furniture a player is looking at.
---

# Bossbar

In `plugins/NexoAddon/config.yml`, replace the old `boss_bar: true` or `boss_bar: false` line with a section. Set `enabled` to the value you used before. The bundled configuration starts with the bar disabled.

```yaml
boss_bar:
  enabled: true
  color: WHITE
  overlay: PROGRESS
```

The bar shows the furniture's item name or its Nexo ID when no name is set. Looking away hides it. Use uppercase values for both appearance settings.

| Setting | Accepted values |
| --- | --- |
| `color` | `WHITE`, `PINK`, `BLUE`, `RED`, `GREEN`, `YELLOW`, `PURPLE` |
| `overlay` | `PROGRESS`, `NOTCHED_6`, `NOTCHED_10`, `NOTCHED_12`, `NOTCHED_20` |

Run [`/nexoaddon reload`](../commands/commands.md#reload) to apply the change.

<figure><img src="https://i.imgur.com/nMBFvKO.gif" alt=""><figcaption><p>Bossbar preview</p></figcaption></figure>
