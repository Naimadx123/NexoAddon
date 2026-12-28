package zone.vao.nexoAddon.utils;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CooldownUtil {

  private static final Map<String, Map<UUID, Long>> pools = new ConcurrentHashMap<>();

  public static boolean tryConsume(String pool, UUID id, double seconds) {
    return consumeOrRemainingMillis(pool, id, (long) (seconds * 1000L)) == 0;
  }

  public static long consumeOrRemainingMillis(String pool, UUID id, long delay) {
    if (pool == null || id == null || delay <= 0) return 0;

    Map<UUID, Long> cooldowns = pools.computeIfAbsent(pool, key -> new ConcurrentHashMap<>());
    long now = System.currentTimeMillis();
    long[] remaining = {0};
    cooldowns.compute(id, (key, current) -> {
      if (current != null && current > now) {
        remaining[0] = current - now;
        return current;
      }
      return now + delay;
    });
    return remaining[0];
  }

  public static void forget(UUID id) {
    if (id == null) return;
    pools.values().forEach(cooldowns -> cooldowns.remove(id));
  }

  public static void clearAll() {
    pools.clear();
  }
}
