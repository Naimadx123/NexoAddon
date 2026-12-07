package zone.vao.nexoAddon.mobdrops;

import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public record MobDropRule(
    String id,
    Set<EntityType> entities,
    Set<String> mythicMobs,
    Set<String> tags,
    Set<String> worlds,
    boolean requirePlayerKill,
    boolean excludeSpawnerMobs,
    boolean overrideDefaultDrops,
    boolean overrideDefaultExperience,
    int minExperience,
    int maxExperience,
    List<MobDrop> drops
) {

  public boolean matches(LivingEntity entity, String mythicMobType) {
    if (!worlds.isEmpty() && !worlds.contains(entity.getWorld().getName().toLowerCase(Locale.ROOT))) return false;
    if (requirePlayerKill && entity.getKiller() == null) return false;
    if (excludeSpawnerMobs && entity.fromMobSpawner()) return false;
    if (!matchesIdentity(entity, mythicMobType)) return false;
    return tags.isEmpty() || entity.getScoreboardTags().stream()
        .anyMatch(tag -> tags.contains(tag.toLowerCase(Locale.ROOT)));
  }

  private boolean matchesIdentity(LivingEntity entity, String mythicMobType) {
    if (entities.isEmpty() && mythicMobs.isEmpty()) return true;
    if (mythicMobType != null) return mythicMobs.contains(mythicMobType.toLowerCase(Locale.ROOT));
    return entities.contains(entity.getType());
  }

  public int rollExperience() {
    if (maxExperience <= 0) return Math.max(0, minExperience);
    if (minExperience == maxExperience) return minExperience;
    return (int) ThreadLocalRandom.current().nextLong(minExperience, (long) maxExperience + 1);
  }
}
