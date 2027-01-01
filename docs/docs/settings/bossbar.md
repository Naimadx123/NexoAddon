---
description: Show the name of the furniture a player is looking at.
---

# Bossbar

The furniture bossbar is disabled by default. In `plugins/NexoAddon/config.yml`, set `boss_bar.enabled` to `true` to show the name of the furniture a player is looking at.

```yaml
boss_bar:
  enabled: true
  color: WHITE
  overlay: PROGRESS
```

Older configurations with a single `boss_bar: true` or `boss_bar: false` line still work. To customise the appearance, replace that line with the section above. Use only one `boss_bar` entry.

The bar shows the furniture's item name or its Nexo ID when no name is set. Looking away hides it. Use uppercase values for both appearance settings.

| Setting | Accepted values |
| --- | --- |
| `color` | `WHITE`, `PINK`, `BLUE`, `RED`, `GREEN`, `YELLOW`, `PURPLE` |
| `overlay` | `PROGRESS`, `NOTCHED_6`, `NOTCHED_10`, `NOTCHED_12`, `NOTCHED_20` |

Run [`/nexoaddon reload`](../commands/commands.md#reload) to apply changes. Disabling the feature also clears furniture bars already visible to online players.

<figure><img src="https://i.imgur.com/nMBFvKO.gif" alt=""><figcaption><p>Bossbar preview</p></figcaption></figure>
