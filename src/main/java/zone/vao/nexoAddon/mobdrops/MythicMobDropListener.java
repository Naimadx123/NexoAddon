package zone.vao.nexoAddon.mobdrops;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.bukkit.events.MythicMobDeathEvent;
import io.lumine.mythic.core.mobs.ActiveMob;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import zone.vao.nexoAddon.NexoAddon;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class MythicMobDropListener implements Listener {

  private static final Map<UUID, String> recentDeaths = new ConcurrentHashMap<>();

  public static String mobType(Entity entity) {
    String type = MythicBukkit.inst().getMobManager().getActiveMob(entity.getUniqueId())
        .map(ActiveMob::getMobType)
        .orElse(null);
    return type != null ? type : recentDeaths.get(entity.getUniqueId());
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onMythicMobDeath(MythicMobDeathEvent event) {
    if (!(event.getEntity() instanceof LivingEntity entity)) return;
    String type = event.getMob().getMobType();
    UUID uuid = entity.getUniqueId();
    recentDeaths.put(uuid, type);
    Bukkit.getGlobalRegionScheduler().runDelayed(NexoAddon.getInstance(), task -> recentDeaths.remove(uuid), 20L);

    MobDropManager manager = NexoAddon.getInstance().getMobDropManager();
    if (manager == null || manager.isEmpty()) return;

    boolean override = manager.matching(entity, type).stream().anyMatch(MobDropRule::overrideDefaultDrops);
    if (override) event.setDrops(new ArrayList<>());
  }
}
