---
description: Give protection plugins time to cancel the initial block break.
---

# Block break timing

If a protection plugin cancels the original block break after [BigMining](../mechanics/bigmining.md) or [VeinMiner](../mechanics/veinminer.md) has already started breaking nearby blocks, enable this setting in `plugins/NexoAddon/config.yml`.

```yaml
check_break_for_next_tick: true
```

NexoAddon waits until the next tick and checks the original break event. If the event was cancelled, it skips the extra blocks. The default is `false`, which processes the extra blocks immediately.

Run [`/nexoaddon reload`](../commands/commands.md#reload) after changing the setting.
