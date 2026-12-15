---
description: Add or replace items and experience dropped by mobs.
---

# Custom Mob Drops

Create a file such as `plugins/NexoAddon/mob_drops/zombies.yml`. Each top-level key names a rule. NexoAddon reads `.yml` and `.yaml` files in this folder and its subfolders. The bundled `example.yml` starts with all rules disabled.

### Add a rare drop

```yaml
zombie_ruby:
  entities: [ ZOMBIE, HUSK, DROWNED ]
  worlds: [ world ]
  require_player_kill: true
  exclude_spawner_mobs: true
  drops:
    - item: nexo:ruby
      amount: 1
      chance: 0.05
      looting_bonus: 0.01
    - item: minecraft:emerald
      amount: "1-2"
      chance: 0.25
```

A player killing a matching mob in `world` keeps the usual loot and gets two independent rolls. The ruby starts at 5% and reaches 8% with Looting III. The emerald chance stays at 25%. Define `ruby` in Nexo before loading this rule.

### Select mobs

Use at least one of `entities`, `mythic_mobs` or `tags`. Player deaths are excluded.

| Key | How it matches |
| --- | --- |
| `entities` | Vanilla entity types such as `ZOMBIE` or `minecraft:skeleton`. For a MythicMob, use its internal name in `mythic_mobs`. |
| `mythic_mobs` | Internal MythicMobs names, such as `SkeletonKing`. Requires MythicMobs. A rule can list both vanilla and MythicMobs targets. |
| `tags` | At least one listed scoreboard tag must match. Tags alone select any tagged mob with a matching tag. When combined with mob types, the tag condition also applies. |
| `worlds` | List of world names. Omit it or use `[]` for all worlds. |
| `require_player_kill` | Require a player kill. Defaults to `false`. |
| `exclude_spawner_mobs` | Skip mobs the server marks as coming from a mob spawner. Defaults to `false`. |
| `enabled` | Set to `false` to disable this rule. Defaults to `true`. |

For example, `entities: [ WITHER_SKELETON ]` together with `tags: [ boss, elite ]` matches a vanilla wither skeleton carrying either tag.

### Replace a boss's loot

```yaml
skeleton_king:
  mythic_mobs: [ SkeletonKing ]
  override_default_drops: true
  override_default_experience: true
  experience: "10-15"
  drops:
    - item: nexo:kings_crown
      amount: 1
      chance: 1.0
```

Both overrides default to `false`. With this rule alone, the boss drops the crown and the death event awards 10–15 XP. `override_default_drops` also clears MythicMobs item drops. MythicMobs experience entries are handled separately from the death event's XP.

**All matching rules apply.** If any match overrides drops, NexoAddon clears the default drops once, then rolls every matching rule. The same principle applies to death XP. Duplicate rule IDs in different files produce a warning and both rules still run.

### Drop values

| Key | Value |
| --- | --- |
| `item` | Required. Use `nexo:ruby` or `minecraft:diamond` to select a source explicitly. A bare ID tries Nexo first, then vanilla. |
| `amount` | Non-negative integer or inclusive range such as `"1-3"`. Defaults to `1`. Large amounts split into stacks. |
| `chance` | Probability per drop from `0.0` to `1.0`. Defaults to `1.0`. |
| `looting_bonus` | Added to the chance for each Looting level on the killer's main-hand item. Defaults to `0`. |

Set `experience` on the rule, alongside `drops`. It accepts a non-negative integer or inclusive range and defaults to `0`. To remove normal items without adding replacements, set `override_default_drops: true` and `drops: []`.

### Reloading

Run [`/nexoaddon reload`](commands/commands.md#reload) after editing rules. They also reload when Nexo reloads its items. To disable all rules, change `plugins/NexoAddon/config.yml` and reload.

```yaml
mob_drops:
  enabled: false
```
