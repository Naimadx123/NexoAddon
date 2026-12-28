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
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import zone.vao.nexoAddon.NexoAddon;
import zone.vao.nexoAddon.items.Mechanics;
import zone.vao.nexoAddon.utils.CooldownUtil;

import java.util.*;
import java.util.function.Consumer;

public record EnergyBlast(long delay, int length, double damage, double damagePercentage,
                          boolean ignoreArmor, int charges, Particle particle, Particle.DustOptions dust) {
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
        section.getBoolean("ignore_armor", false), section.getInt("charges", -1), particle, dust);
  }

  double damageFor(double maxHealth) {
    // Legacy Nexo applied three times the configured flat damage.
    return damagePercentage > 0 ? maxHealth * damagePercentage / 100.0 : damage * 3.0;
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
      if (!plugin.getBoundaryGuard().canUse(player, useAt)) return;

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
    for (int i = 0; i < length * 10; i++) {
      ray.add(step);
      world.spawnParticle(particle, ray, 1, 0, 0, 0, 0, dust);
    }

    // A horizontal axis perpendicular to the shot stays valid even when looking straight up.
    double yaw = Math.toRadians(center.getYaw());
    Vector right = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
    Vector up = direction.getCrossProduct(right);
    Set<UUID> hit = new HashSet<>();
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
          if (!Bukkit.isOwnedByCurrentRegion(target) || target == player || target.isDead() || target.isInvulnerable()
              || hit.contains(target.getUniqueId()) || !plugin.getBoundaryGuard().canDamage(player, target)) continue;
          hit.add(target.getUniqueId());
          strike(player, target);
        }
        if (distance == length) {
          task.cancel();
          world.spawnParticle(particle, center, 100, 0.3, 0.3, 0.3, 0.3, dust);
        } else {
          distance++;
          center.add(direction);
        }
      }
    }, null, 1L, 1L);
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

  private void strike(Player player, LivingEntity target) {
    var maxHealth = target.getAttribute(Attribute.MAX_HEALTH);
    if (damagePercentage > 0 && maxHealth == null) return;
    double amount = damageFor(maxHealth == null ? 0 : maxHealth.getValue());
    if (amount <= 0) return;
    DamageSource source = DamageSource.builder(ignoreArmor ? DamageType.MAGIC : DamageType.PLAYER_ATTACK)
        .withCausingEntity(player).withDirectEntity(player).build();
    target.damage(amount, source);
  }
}
