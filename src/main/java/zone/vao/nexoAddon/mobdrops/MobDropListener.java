package zone.vao.nexoAddon.mobdrops;

import org.bukkit.Bukkit;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import zone.vao.nexoAddon.NexoAddon;

import java.util.List;

public class MobDropListener implements Listener {

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onEntityDeath(EntityDeathEvent event) {
    LivingEntity entity = event.getEntity();
    if (entity instanceof Player) return;

    NexoAddon plugin = NexoAddon.getInstance();
    MobDropManager manager = plugin.getMobDropManager();
    if (manager == null || manager.isEmpty()) return;

    String mythicType = plugin.isMythicMobsLoaded() ? MythicMobDropListener.mobType(entity) : null;
    List<MobDropRule> rules = manager.matching(entity, mythicType);
    if (rules.isEmpty()) return;

    if (rules.stream().anyMatch(MobDropRule::overrideDefaultDrops)) event.getDrops().clear();

    long experience = rules.stream().anyMatch(MobDropRule::overrideDefaultExperience) ? 0 : event.getDroppedExp();
    int lootingLevel = lootingLevel(entity, rules);

    for (MobDropRule rule : rules) {
      experience += rule.rollExperience();
      for (MobDrop drop : rule.drops()) {
        event.getDrops().addAll(drop.roll(lootingLevel));
      }
    }

    event.setDroppedExp(Math.clamp(experience, 0, Integer.MAX_VALUE));
  }

  private static int lootingLevel(LivingEntity entity, List<MobDropRule> rules) {
    boolean usesLooting = rules.stream().flatMap(rule -> rule.drops().stream()).anyMatch(drop -> drop.lootingBonus() != 0);
    if (!usesLooting) return 0;

    Player killer = entity.getKiller();
    if (killer == null || !Bukkit.isOwnedByCurrentRegion(killer)) return 0;
    ItemStack weapon = killer.getInventory().getItemInMainHand();
    return weapon.isEmpty() ? 0 : weapon.getEnchantmentLevel(Enchantment.LOOTING);
  }
}
