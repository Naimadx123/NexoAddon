package zone.vao.nexoAddon.utils.hooks;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.nexomc.nexo.api.FurnitureItemOverride;
import com.nexomc.nexo.api.NexoFurniture;
import com.nexomc.nexo.api.events.NexoItemsLoadedEvent;
import com.nexomc.nexo.mechanics.furniture.FurnitureMechanic;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.event.ModelEventListener;
import kr.toxicity.model.api.event.PluginEndReloadEvent;
import kr.toxicity.model.api.tracker.EntityTracker;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BetterModelHook implements Listener, AutoCloseable {
  private final Plugin plugin;
  private final NamespacedKey ownedModel;
  private final ModelEventListener reloadListener;
  private final Map<UUID, ItemDisplay> displays = new ConcurrentHashMap<>();
  private final Set<UUID> pending = ConcurrentHashMap.newKeySet();
  private volatile Map<String, String> models = Map.of();

  public BetterModelHook(Plugin plugin) {
    this.plugin = plugin;
    ownedModel = new NamespacedKey(plugin, "bettermodel_id");
    reload();
    reloadListener = BetterModel.eventBus().subscribe(plugin::isEnabled, PluginEndReloadEvent.class,
        event -> displays.values().forEach(this::schedule));
  }

  @EventHandler
  public void onItemsLoaded(NexoItemsLoadedEvent event) {
    reload();
  }

  private void reload() {
    Map<String, String> configured = new HashMap<>();
    for (String id : NexoFurniture.furnitureIDs()) {
      FurnitureMechanic mechanic = NexoFurniture.furnitureMechanic(id);
      if (mechanic == null || mechanic.isModelEngine()) continue;
      String model = mechanic.getSection().getString("bettermodel_id");
      if (model != null && !model.isBlank()) configured.put(id, model.trim());
    }
    models = Map.copyOf(configured);
    NexoFurniture.unregisterItemOverrides(plugin);
    if (!models.isEmpty()) NexoFurniture.registerItemOverride(plugin, this::itemFor, models.keySet());
    displays.values().forEach(this::schedule);
  }

  private ItemStack itemFor(FurnitureItemOverride.Furniture furniture) {
    ItemDisplay display = furniture.getBaseEntity();
    String model = models.get(furniture.getItemID());
    if (model == null) return null;
    UUID uuid = display.getUniqueId();
    if (!displays.containsKey(uuid)) schedule(display);
    EntityTracker tracker = tracker(uuid, model);
    return tracker != null && !tracker.isClosed() ? ItemStack.empty() : null;
  }

  @EventHandler
  public void onAdded(EntityAddToWorldEvent event) {
    if (!(event.getEntity() instanceof ItemDisplay display)) return;
    if (display.getPersistentDataContainer().has(ownedModel) || configuredModel(display) != null) schedule(display);
  }

  @EventHandler
  public void onRemoved(EntityRemoveFromWorldEvent event) {
    if (!(event.getEntity() instanceof ItemDisplay display)) return;
    displays.remove(display.getUniqueId());
    detach(display);
  }

  private void schedule(ItemDisplay display) {
    UUID uuid = display.getUniqueId();
    if (!plugin.isEnabled() || !pending.add(uuid)) return;
    var task = display.getScheduler().run(plugin, scheduled -> {
      pending.remove(uuid);
      if (display.isValid()) update(display);
    }, () -> pending.remove(uuid));
    if (task == null) pending.remove(uuid);
  }

  private String configuredModel(ItemDisplay display) {
    if (models.isEmpty()) return null;
    FurnitureMechanic mechanic = NexoFurniture.furnitureMechanic(display);
    return mechanic == null ? null : models.get(mechanic.getItemID());
  }

  private void update(ItemDisplay display) {
    String model = configuredModel(display);
    var data = display.getPersistentDataContainer();
    String previous = data.get(ownedModel, PersistentDataType.STRING);
    if (previous != null && !previous.equals(model)) detach(display);
    if (model == null) {
      displays.remove(display.getUniqueId());
    } else {
      displays.put(display.getUniqueId(), display);
      var renderer = BetterModel.modelOrNull(model);
      if (renderer == null) {
        detach(display);
      } else if (tracker(display.getUniqueId(), model) == null) {
        var tracker = renderer.getOrCreate(BukkitAdapter.adapt(display));
        if (!tracker.isClosed()) data.set(ownedModel, PersistentDataType.STRING, model);
      }
    }
    NexoFurniture.refreshFurnitureItem(display);
  }

  private static EntityTracker tracker(UUID uuid, String model) {
    return BetterModel.registry(uuid).map(registry -> registry.tracker(model)).orElse(null);
  }

  private void detach(ItemDisplay display) {
    var data = display.getPersistentDataContainer();
    String previous = data.get(ownedModel, PersistentDataType.STRING);
    if (previous == null) return;
    data.remove(ownedModel);
    EntityTracker tracker = tracker(display.getUniqueId(), previous);
    if (tracker != null) tracker.close();
  }

  @Override
  public void close() {
    reloadListener.unregister();
    NexoFurniture.unregisterItemOverrides(plugin);
    models = Map.of();
    Plugin nexo = Bukkit.getPluginManager().getPlugin("Nexo");
    for (ItemDisplay display : displays.values()) {
      if (Bukkit.isOwnedByCurrentRegion(display)) update(display);
      else if (nexo != null && nexo.isEnabled()) {
        display.getScheduler().run(nexo, task -> update(display), null);
      }
    }
    displays.clear();
  }
}
