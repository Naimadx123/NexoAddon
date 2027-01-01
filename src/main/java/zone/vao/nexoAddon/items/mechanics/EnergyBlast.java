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

public record EnergyBlast(
    long delay,
    int length,
    double damage,
    double damagePercentage,
    boolean useCurrentHealth,
    boolean ignoreArmor,
    int charges,
    Particle particle,
    Particle.DustOptions dust,
    Shape shape,
    double speed,
    double arcAngle,
    BlastTrajectory trajectory
) {

  private static final NamespacedKey CHARGES = NamespacedKey.fromString("nexoaddon:charges");
  private static final ThreadLocal<DamageTrace> ACTIVE_DAMAGE = new ThreadLocal<>();

  public enum Shape {
    BEAM,
    ARC,
    CUSTOM
  }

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
    if (!Double.isFinite(damage) || damage < 0 || damage > Float.MAX_VALUE / 3.0) {
      throw new IllegalArgumentException("invalid damage");
    }
    if (!Double.isFinite(percentage) || percentage < 0 || percentage > 100) {
      throw new IllegalArgumentException("damage_percentage must be between 0 and 100");
    }

    Shape shape;
    try {
      shape = Shape.valueOf(section.getString("shape", "BEAM").trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new IllegalArgumentException("shape must be BEAM, ARC or CUSTOM");
    }

    double speed = shape == Shape.BEAM ? 0.0 : 1.0;
    if (section.contains("speed")) {
      speed = section.getDouble("speed", Double.NaN);
      if (!Double.isFinite(speed) || speed < 0.1 || speed > 16) {
        throw new IllegalArgumentException("speed must be 0.1-16 blocks per tick");
      }
    }

    double arcAngle = section.contains("arc_angle") ? section.getDouble("arc_angle", Double.NaN) : 90;
    if (!Double.isFinite(arcAngle) || arcAngle <= 0 || arcAngle > 180) {
      throw new IllegalArgumentException("arc_angle must be greater than 0 and at most 180 degrees");
    }

    BlastTrajectory trajectory = null;
    if (shape == Shape.CUSTOM) {
      if (section.contains("use_pitch") && !section.isBoolean("use_pitch")) {
        throw new IllegalArgumentException("use_pitch must be true or false");
      }
      trajectory = BlastTrajectory.compile(section.getString("custom"), length, section.getBoolean("use_pitch", false));
    }

    return new EnergyBlast(Math.max(0, section.getLong("delay")), length, damage, percentage,
        section.getBoolean("use_current_health", false), section.getBoolean("ignore_armor", false),
        section.getInt("charges", -1), particle, dust, shape, speed, arcAngle, trajectory);
  }

  double damageFor(double maxHealth, double currentHealth) {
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
      boolean inAir = event.getAction() == Action.RIGHT_CLICK_AIR;
      Location useAt = event.getClickedBlock() == null ? player.getLocation() : event.getClickedBlock().getLocation();
      var guard = plugin.getBoundaryGuard();
      if (NexoAddon.isDebug) {
        var result = inAir ? guard.checkUseItemInAir(player, useAt) : guard.checkUse(player, useAt);
        if (!result.allowed()) {
          plugin.getLogger().info("[EnergyBlast] " + id + " use denied for " + player.getName()
              + " (" + event.getAction() + " at " + useAt.getWorld().getName() + " "
              + useAt.getBlockX() + " " + useAt.getBlockY() + " " + useAt.getBlockZ()
              + ") by " + result.issues());
          return;
        }
      } else {
        boolean allowed = inAir ? guard.canUseItemInAir(player, useAt) : guard.canUse(player, useAt);
        if (!allowed) return;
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
    double yaw = Math.toRadians(center.getYaw());
    Vector right = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
    Vector up = direction.getCrossProduct(right);
    if (speed > 0) {
      travel(plugin, player, center, direction, right, up);
      return;
    }

    Set<UUID> hit = new HashSet<>();
    double range = drawBeam(center, direction, length);
    strikeBeam(plugin, player, center, direction, range, hit);
    if (NexoAddon.isDebug) plugin.getLogger().info("[EnergyBlast] " + player.getName()
        + " beam range=" + range + "/" + length + ", direct damage attempts=" + hit.size());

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

  private double drawBeam(Location start, Vector forward, double distance) {
    World world = start.getWorld();
    int samples = Math.max(1, (int) Math.ceil(distance * 10 - 1e-9));
    Vector step = forward.clone().multiply(distance / samples);
    Location tip = start.clone();
    int chunkX = start.getBlockX() >> 4;
    int chunkZ = start.getBlockZ() >> 4;
    for (int i = 0; i < samples; i++) {
      tip.add(step);
      if (chunkX != tip.getBlockX() >> 4 || chunkZ != tip.getBlockZ() >> 4) {
        chunkX = tip.getBlockX() >> 4;
        chunkZ = tip.getBlockZ() >> 4;
        if (!Bukkit.isOwnedByCurrentRegion(tip) || !tip.isChunkLoaded()) return distance * i / samples;
      }
      world.spawnParticle(particle, tip, 1, 0, 0, 0, 0, dust);
    }
    return distance;
  }

  private void strikeBeam(NexoAddon plugin, Player player, Location center, Vector direction,
                          double range, Set<UUID> hit) {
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

  private double travelDistance() {
    return trajectory == null ? length : trajectory.distance();
  }

  double distanceAt(int tick) {
    return Math.min(travelDistance(), tick * speed);
  }

  private void travel(NexoAddon plugin, Player player, Location origin, Vector forward, Vector right, Vector up) {
    World world = origin.getWorld();
    BlastTrajectory.Flight flight = trajectory == null ? null : trajectory.launch(origin);
    Set<UUID> hit = new HashSet<>();
    player.getScheduler().runAtFixedRate(plugin, new Consumer<>() {
      private int tick;

      @Override
      public void accept(ScheduledTask task) {
        if (!player.isOnline() || player.getWorld() != world) {
          task.cancel();
          return;
        }
        double from = distanceAt(tick);
        double to = distanceAt(++tick);
        boolean active = switch (shape) {
          case BEAM -> advanceBeam(plugin, player, origin, forward, right, up, from, to, hit);
          case ARC -> advanceArc(plugin, player, origin, forward, right, from, to, hit);
          case CUSTOM -> advanceCustom(plugin, player, world, flight, from, to, hit);
        };
        if (!active || to >= travelDistance()) {
          task.cancel();
          if (NexoAddon.isDebug) plugin.getLogger().info("[EnergyBlast] " + player.getName()
              + " shape=" + shape + ", ticks=" + tick + ", damage attempts=" + hit.size());
        }
      }
    }, null, 1L, 1L);
  }

  private boolean advanceCustom(NexoAddon plugin, Player player, World world, BlastTrajectory.Flight flight,
                                double from, double to, Set<UUID> hit) {
    List<Vector> path = flight.segment(from, to);
    BoundingBox area = BoundingBox.of(path.getFirst(), path.getLast());
    for (Vector point : path) area.union(point);
    if (!available(world, area.expand(0.001))) return false;
    for (Entity entity : world.getNearbyEntities(area)) {
      if (entity instanceof LivingEntity target && target != player && Bukkit.isOwnedByCurrentRegion(target)
          && !hit.contains(target.getUniqueId()) && BlastTrajectory.intersects(path, target.getBoundingBox())) {
        tryStrike(plugin, player, target, hit);
      }
    }

    int samples = Math.max(1, (int) Math.ceil((to - from) * 8));
    for (int i = from == 0 ? 0 : 1; i <= samples; i++) {
      Vector point = i == samples ? path.getLast() : flight.at(from + (to - from) * i / samples);
      world.spawnParticle(particle, point.getX(), point.getY(), point.getZ(), 1, 0, 0, 0, 0, dust);
    }
    return true;
  }

  private boolean advanceBeam(NexoAddon plugin, Player player, Location origin, Vector forward,
                              Vector right, Vector up, double from, double to, Set<UUID> hit) {
    Location start = origin.clone().add(forward.clone().multiply(from));
    if (!Bukkit.isOwnedByCurrentRegion(start) || !start.isChunkLoaded()) return false;
    World world = start.getWorld();
    double traveled = drawBeam(start, forward, to - from);
    if (traveled <= 0) return false;
    Location tip = start.clone().add(forward.clone().multiply(traveled));
    Vector eye = origin.toVector();
    BoundingBox area = BoundingBox.of(start, tip).expand(radiusAt(from) + 0.001);
    for (Entity entity : world.getNearbyEntities(area)) {
      if (entity instanceof LivingEntity target && target != player && Bukkit.isOwnedByCurrentRegion(target)
          && !hit.contains(target.getUniqueId())
          && intersectsMovingBeam(eye, forward, from, from + traveled, target.getBoundingBox())) {
        tryStrike(plugin, player, target, hit);
      }
    }
    if (traveled < to - from) return false;
    ring(tip, right, up, radiusAt(to));
    if (to >= length) world.spawnParticle(particle, tip, 100, 0.3, 0.3, 0.3, 0.3, dust);
    return true;
  }

  private double radiusAt(double distance) {
    return 2.0 * (1 - distance / (length + 1));
  }

  boolean intersectsMovingBeam(Vector eye, Vector forward, double from, double to, BoundingBox box) {
    double along = box.getCenter().subtract(eye).dot(forward);
    double extent = (Math.abs(forward.getX()) * box.getWidthX() + Math.abs(forward.getY()) * box.getHeight()
        + Math.abs(forward.getZ()) * box.getWidthZ()) * 0.5;
    if (along + extent < from || along - extent > to) return false;
    double distance = Math.clamp(along, from, to);
    Vector point = eye.clone().add(forward.clone().multiply(distance));
    double dx = point.getX() - Math.clamp(point.getX(), box.getMinX(), box.getMaxX());
    double dy = point.getY() - Math.clamp(point.getY(), box.getMinY(), box.getMaxY());
    double dz = point.getZ() - Math.clamp(point.getZ(), box.getMinZ(), box.getMaxZ());
    double radius = radiusAt(distance);
    return dx * dx + dy * dy + dz * dz <= radius * radius
        || intersectsBeam(eye.clone().add(forward.clone().multiply(from)), forward, to - from, box);
  }

  private static Vector arcDirection(Vector forward, Vector right, double angle) {
    return forward.clone().multiply(Math.cos(angle)).add(right.clone().multiply(Math.sin(angle)));
  }

  boolean intersectsArc(Vector origin, Vector forward, Vector right, double from, double to, BoundingBox bounds) {
    Vector relative = bounds.getCenter().subtract(origin);
    double half = Math.toRadians(arcAngle) / 2;
    double angle = Math.atan2(relative.dot(right), relative.dot(forward));
    Vector ray = arcDirection(forward, right, Math.clamp(angle, -half, half));
    Vector start = origin.clone().add(ray.clone().multiply(from));
    return intersectsBeam(start, ray, to - from, bounds);
  }

  private boolean advanceArc(NexoAddon plugin, Player player, Location origin, Vector forward,
                             Vector right, double from, double to, Set<UUID> hit) {
    World world = origin.getWorld();
    Vector eye = origin.toVector();
    double angle = Math.toRadians(arcAngle);
    int sections = Math.max(1, (int) Math.ceil(angle * to / 8));
    int points = Math.clamp((int) Math.ceil(angle * to / 0.25), 8, 192);
    boolean active = false;
    for (int i = 0; i < sections; i++) {
      double middle = angle * ((i + 0.5) / sections - 0.5);
      Vector axis = arcDirection(forward, right, middle);
      Vector start = eye.clone().add(axis.clone().multiply(from));
      Vector end = eye.clone().add(axis.clone().multiply(to));
      BoundingBox area = BoundingBox.of(start, end).expand(angle * to / (2 * sections) + 0.001);
      if (!available(world, area)) continue;
      active = true;
      for (Entity entity : world.getNearbyEntities(area)) {
        if (entity instanceof LivingEntity target && target != player && Bukkit.isOwnedByCurrentRegion(target)
            && !hit.contains(target.getUniqueId())
            && intersectsArc(eye, forward, right, from, to, target.getBoundingBox())) {
          tryStrike(plugin, player, target, hit);
        }
      }
    }
    if (!active) return false;
    for (int i = 0; i <= points; i++) {
      Vector ray = arcDirection(forward, right, angle * ((double) i / points - 0.5));
      Location point = origin.clone().add(ray.multiply(to));
      if (Bukkit.isOwnedByCurrentRegion(point) && point.isChunkLoaded()) {
        world.spawnParticle(particle, point, 1, 0, 0, 0, 0, dust);
      }
    }
    return true;
  }

  private static boolean available(World world, BoundingBox area) {
    int minX = Location.locToBlock(area.getMinX()) >> 4;
    int minZ = Location.locToBlock(area.getMinZ()) >> 4;
    int maxX = Location.locToBlock(area.getMaxX()) >> 4;
    int maxZ = Location.locToBlock(area.getMaxZ()) >> 4;
    for (int x = minX; x <= maxX; x++) {
      for (int z = minZ; z <= maxZ; z++) {
        if (!Bukkit.isOwnedByCurrentRegion(world, x, z) || !world.isChunkLoaded(x, z)) return false;
      }
    }
    return true;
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

    Snowball projectile = player.getWorld().createEntity(player.getEyeLocation(), Snowball.class);
    projectile.setShooter(player);
    return DamageSource.builder(DamageType.THROWN).withCausingEntity(player).withDirectEntity(projectile).build();
  }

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
