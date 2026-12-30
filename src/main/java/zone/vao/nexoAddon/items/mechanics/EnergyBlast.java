package zone.vao.nexoAddon.items.mechanics;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.configs.Message;
import com.nexomc.nexo.items.ItemBuilder;
import com.nexomc.nexo.utils.BlockHelpers;
import com.nexomc.nexo.utils.ItemUtils;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import zone.vao.nexoAddon.NexoAddon;
import zone.vao.nexoAddon.items.Mechanics;
import zone.vao.nexoAddon.utils.CooldownUtil;

import java.util.*;
import java.util.function.Consumer;

public record EnergyBlast(long delay, int length, double damage, double damagePercentage,
                          boolean useCurrentHealth, boolean ignoreArmor, int charges,
                          Particle particle, Particle.DustOptions dust) {
  private static final NamespacedKey CHARGES = NamespacedKey.fromString("nexoaddon:charges");

  public static EnergyBlast parse(ConfigurationSection section) {
    String type = section.getString("particle.type", "DUST").trim().toUpperCase(Locale.ROOT);
    Particle particle = type.equals("REDSTONE") ? Particle.DUST : Particle.valueOf(type);
    Particle.DustOptions dust = null;
    if (particle == Particle.DUST) {
      ConfigurationSection rgb = section.getConfigurationSection("particle.color");
      Color color = rgb == null ? Color.AQUA : Color.fromRGB(rgb.getInt("red"), rgb.getInt("green"), rgb.getInt("blue"));
      dust = new Particle.DustOptions(color, (float) section.getDouble("particle.size", 1));
    } else if (particle.getDataType() != Void.class) {
      throw new IllegalArgumentException(type + " requires extra particle data");
    }

    int length = section.getInt("length", 5);
    double damage = section.getDouble("damage");
    double percentage = section.getDouble("damage_percentage");
    if (length < 1 || length > 256) throw new IllegalArgumentException("length must be 1-256 blocks");
    if (!Double.isFinite(damage) || damage < 0 || damage > Float.MAX_VALUE / 3.0)
      throw new IllegalArgumentException("invalid damage");
    if (!Double.isFinite(percentage) || percentage < 0 || percentage > 100)
      throw new IllegalArgumentException("damage_percentage must be between 0 and 100");
    return new EnergyBlast(Math.max(0, section.getLong("delay")), length, damage, percentage,
        section.getBoolean("use_current_health", false), section.getBoolean("ignore_armor", false),
        section.getInt("charges", -1), particle, dust);
  }

  double damageFor(double maxHealth, double currentHealth) {
    // Legacy Nexo applied three times the configured flat damage.
    if (damagePercentage == 0) return damage * 3.0;
    return (useCurrentHealth ? currentHealth : maxHealth) * damagePercentage / 100.0;
  }

  public void initializeCharges(ItemBuilder builder) {
    if (charges <= 0 || builder == null) return;
    ItemStack item = builder.getFinalItemStack();
    if (item == null) item = builder.regenerateItem().getFinalItemStack();
    if (item != null) setCharges(item, charges);
  }

  void consumeCharge(ItemStack item) {
    if (charges <= 0) return;
    int left = item.getPersistentDataContainer().getOrDefault(CHARGES, PersistentDataType.INTEGER, charges);
    if (left == -1 || left > charges) left = charges;
    if (left <= 1) {
      item.setAmount(item.getAmount() - 1);
      if (item.getAmount() > 0) setCharges(item, charges);
    } else {
      setCharges(item, left - 1);
    }
  }

  private void setCharges(ItemStack item, int left) {
    item.editMeta(meta -> {
      meta.getPersistentDataContainer().set(CHARGES, PersistentDataType.INTEGER, left);
      meta.lore(chargeLore(meta.lore(), left));
    });
  }

  private List<Component> chargeLore(List<Component> previous, int left) {
    List<Component> lore = previous == null ? new ArrayList<>() : new ArrayList<>(previous);
    if (!lore.isEmpty() && lore.getFirst() instanceof TextComponent line
        && line.content().matches("Charges [0-9]+/[0-9]+")) lore.removeFirst();
    lore.addFirst(Component.text("Charges " + left + "/" + charges));
    return lore;
  }

  public static class EnergyBlastListener implements Listener {
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageByEntityEvent event) {
      if (!NexoAddon.isDebug) return;
      DamageTrace trace = ACTIVE_DAMAGE.get();
      if (trace != null && event.getEntity() == trace.target && event.getDamager() == trace.direct) {
        trace.event = event;
      }
    }

    @EventHandler
    public void onCast(PlayerInteractEvent event) {
      if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
      ItemStack item = event.getItem();
      if (item == null || event.useItemInHand() == Event.Result.DENY) return;
      String id = NexoItems.idFromItem(item);
      if (id == null) return;
      NexoAddon plugin = NexoAddon.getInstance();
      Mechanics mechanics = plugin.getMechanics().get(id);
      if (mechanics == null || mechanics.getEnergyBlast() == null) return;
      Player player = event.getPlayer();
      if (player.hasCooldown(item)) return;
      if (event.useInteractedBlock() == Event.Result.ALLOW && BlockHelpers.isInteractable(event.getClickedBlock(), player)) return;
      Location useAt = event.getClickedBlock() == null ? player.getLocation() : event.getClickedBlock().getLocation();
      if (!plugin.getBoundaryGuard().canUse(player, useAt)) {
        if (NexoAddon.isDebug) plugin.getLogger().info("[EnergyBlast] " + id + " use denied for " + player.getName());
        return;
      }

      EnergyBlast blast = mechanics.getEnergyBlast();
      long remaining = CooldownUtil.consumeOrRemainingMillis("energyblast:" + id, player.getUniqueId(), blast.delay);
      if (remaining > 0) {
        Message.COOLDOWN.send(player, Placeholder.unparsed("time", String.format(Locale.ROOT, "%.2f", remaining / 1000.0)));
        return;
      }
      blast.cast(plugin, player);
      ItemUtils.INSTANCE.triggerCooldown(player, item);
      blast.consumeCharge(item);
    }
  }

  private void cast(NexoAddon plugin, Player player) {
    Location center = player.getEyeLocation();
    World world = center.getWorld();
    Vector direction = center.getDirection().normalize();
    Vector step = direction.clone().multiply(0.1);
    Location ray = center.clone();
    int chunkX = center.getBlockX() >> 4;
    int chunkZ = center.getBlockZ() >> 4;
    int samples = 0;
    for (int i = 0; i < length * 10; i++) {
      ray.add(step);
      if (chunkX != ray.getBlockX() >> 4 || chunkZ != ray.getBlockZ() >> 4) {
        chunkX = ray.getBlockX() >> 4;
        chunkZ = ray.getBlockZ() >> 4;
        if (!Bukkit.isOwnedByCurrentRegion(ray) || !ray.isChunkLoaded()) break;
      }
      world.spawnParticle(particle, ray, 1, 0, 0, 0, 0, dust);
      samples++;
    }

    // The line is visible immediately. A moving target may leave it before the rings arrive.
    Set<UUID> hit = new HashSet<>();
    double range = samples / 10.0;
    strikeBeam(plugin, player, center, direction, range, hit);
    if (NexoAddon.isDebug) plugin.getLogger().info("[EnergyBlast] " + player.getName()
        + " beam range=" + range + "/" + length + ", direct damage attempts=" + hit.size());

    // A horizontal axis perpendicular to the shot stays valid even when looking straight up.
    double yaw = Math.toRadians(center.getYaw());
    Vector right = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
    Vector up = direction.getCrossProduct(right);
    player.getScheduler().runAtFixedRate(plugin, new Consumer<>() {
      private int distance;

      @Override
      public void accept(ScheduledTask task) {
        if (!player.isOnline() || player.getWorld() != world || !Bukkit.isOwnedByCurrentRegion(center)
            || !center.isChunkLoaded()) {
          task.cancel();
          return;
        }
        double shrink = 2.0 / (length + 1);
        double radius = 2.0 - shrink * distance;
        ring(center, right, up, radius);
        for (LivingEntity target : world.getNearbyLivingEntities(center, Math.max(0.5, radius - shrink))) {
          if (target != player && Bukkit.isOwnedByCurrentRegion(target)) tryStrike(plugin, player, target, hit);
        }
        if (distance + 1 > range) {
          task.cancel();
          world.spawnParticle(particle, center, 100, 0.3, 0.3, 0.3, 0.3, dust);
        } else {
          distance++;
          center.add(direction);
        }
      }
    }, null, 1L, 1L);
  }

  private void strikeBeam(NexoAddon plugin, Player player, Location center, Vector direction,
                          double range, Set<UUID> hit) {
    // Short sections avoid scanning a large cuboid on long diagonal shots.
    Vector origin = center.toVector();
    Vector start = origin;
    for (int offset = 0; offset < range; offset += 8) {
      Vector end = origin.clone().add(direction.clone().multiply(Math.min(offset + 8, range)));
      BoundingBox area = BoundingBox.of(start, end).expand(0.001);
      for (Entity entity : center.getWorld().getNearbyEntities(area)) {
        if (entity instanceof LivingEntity target && target != player && Bukkit.isOwnedByCurrentRegion(target)
            && intersectsBeam(origin, direction, range, target.getBoundingBox())) {
          tryStrike(plugin, player, target, hit);
        }
      }
      start = end;
    }
  }

  static boolean intersectsBeam(Vector origin, Vector direction, double range, BoundingBox bounds) {
    return bounds.contains(origin) || bounds.rayTrace(origin, direction, range) != null;
  }

  private void ring(Location center, Vector right, Vector up, double radius) {
    int points = Math.max(8, (int) Math.ceil(32 * radius));
    for (int i = 0; i < points; i++) {
      double angle = 2 * Math.PI * i / points;
      double x = radius * Math.cos(angle);
      double y = radius * Math.sin(angle);
      center.getWorld().spawnParticle(particle,
          center.getX() + right.getX() * x + up.getX() * y,
          center.getY() + up.getY() * y,
          center.getZ() + right.getZ() * x + up.getZ() * y, 1, 0, 0, 0, 0, dust);
    }
  }

  private void tryStrike(NexoAddon plugin, Player player, LivingEntity target, Set<UUID> hit) {
    if (hit.contains(target.getUniqueId()) || target.isDead()) return;
    if (target.isInvulnerable()) {
      if (NexoAddon.isDebug) plugin.getLogger().info("[EnergyBlast] " + target.getName() + " is invulnerable");
      return;
    }
    if (NexoAddon.isDebug) {
      var result = plugin.getBoundaryGuard().checkDamage(player, target);
      if (!result.allowed()) {
        plugin.getLogger().info("[EnergyBlast] " + player.getName() + " -> " + target.getName()
            + " denied by " + result.issues());
        return;
      }
    } else if (!plugin.getBoundaryGuard().canDamage(player, target)) return;

    var maxHealth = damagePercentage > 0 && !useCurrentHealth ? target.getAttribute(Attribute.MAX_HEALTH) : null;
    double amount = damageFor(maxHealth == null ? 0 : maxHealth.getValue(), target.getHealth());
    if (amount <= 0) return;
    hit.add(target.getUniqueId());
    DamageSource source = damageSource(player);
    if (!NexoAddon.isDebug) {
      target.damage(amount, source);
      return;
    }

    double before = target.getHealth() + target.getAbsorptionAmount();
    int cooldown = target.getNoDamageTicks();
    DamageTrace trace = new DamageTrace(target, source.getDirectEntity());
    DamageTrace previous = ACTIVE_DAMAGE.get();
    ACTIVE_DAMAGE.set(trace);
    try {
      target.damage(amount, source);
    } finally {
      if (previous == null) ACTIVE_DAMAGE.remove();
      else ACTIVE_DAMAGE.set(previous);
    }
    var event = trace.event;
    String result = event == null ? "no damage event observed"
        : "cause=" + event.getCause() + ", cancelled=" + event.isCancelled() + ", final=" + event.getFinalDamage();
    plugin.getLogger().info("[EnergyBlast] " + player.getName() + " -> " + target.getName()
        + " base=" + amount + ", " + result + ", health including absorption=" + before + " -> "
        + (target.getHealth() + target.getAbsorptionAmount()) + ", prior noDamageTicks=" + cooldown
        + (target instanceof Player victim ? ", mode=" + victim.getGameMode() + ", pvp=" + victim.getWorld().getPVP() : ""));
  }

  private DamageSource damageSource(Player player) {
    if (ignoreArmor) {
      return DamageSource.builder(DamageType.MAGIC).withCausingEntity(player).withDirectEntity(player).build();
    }
    // Paper uses the direct entity to classify ranged hits. Never spawn the carrier in the world.
    Snowball projectile = player.getWorld().createEntity(player.getEyeLocation(), Snowball.class);
    projectile.setShooter(player);
    return DamageSource.builder(DamageType.THROWN).withCausingEntity(player).withDirectEntity(projectile).build();
  }

  // Damage events run synchronously, potentially on different Folia region threads.
  private static final ThreadLocal<DamageTrace> ACTIVE_DAMAGE = new ThreadLocal<>();

  private static final class DamageTrace {
    private final LivingEntity target;
    private final Entity direct;
    private EntityDamageByEntityEvent event;

    private DamageTrace(LivingEntity target, Entity direct) {
      this.target = target;
      this.direct = direct;
    }
  }
}
