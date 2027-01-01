package zone.vao.nexoAddon.utils;

import com.google.common.collect.Sets;
import com.jeff_media.customblockdata.CustomBlockData;
import com.nexomc.nexo.api.NexoBlocks;
import com.nexomc.nexo.api.NexoFurniture;
import com.nexomc.nexo.mechanics.custom_block.CustomBlockMechanic;
import com.nexomc.nexo.mechanics.furniture.FurnitureMechanic;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import zone.vao.nexoAddon.NexoAddon;
import zone.vao.nexoAddon.items.Mechanics;
import zone.vao.nexoAddon.items.mechanics.BlockAura;
import zone.vao.nexoAddon.items.mechanics.Decay;
import zone.vao.nexoAddon.items.mechanics.Spread;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class BlockUtil {

  public static final Set<Material> UNBREAKABLE_BLOCKS = Sets.newHashSet(Material.BEDROCK, Material.BARRIER, Material.NETHER_PORTAL, Material.END_PORTAL_FRAME, Material.END_PORTAL, Material.END_GATEWAY);
  public static final Set<Location> processedCustomBlocks = ConcurrentHashMap.newKeySet();
  private static final ShiftBlockTracker shiftBlocks = new ShiftBlockTracker();
  public static final Set<Location> processedShiftblocks = shiftBlocks.locations();

  public static void cancelShiftBlocks() {
    for (Location location : List.copyOf(processedShiftblocks)) shiftBlocks.clear(location);
  }

  public static void clearShiftBlock(Location location) {
    if (shiftBlocks.clear(location)) removeShiftBlockTarget(location);
  }

  private static void finishShiftBlock(Location location, ShiftBlockTracker.Change change) {
    if (shiftBlocks.finish(location, change)) removeShiftBlockTarget(location);
  }

  private static void removeShiftBlockTarget(Location location) {
    new CustomBlockData(location.getBlock(), NexoAddon.getInstance())
        .remove(new NamespacedKey(NexoAddon.getInstance(), "shiftblock_target"));
  }

  public static void startShiftBlock(Location location, CustomBlockMechanic to, CustomBlockMechanic target, int time) {
    if (location.getWorld() == null) return;
    Location finalLocation = location.getBlock().getLocation();
    ShiftBlockTracker.Change change = shiftBlocks.begin(finalLocation);
    if (change == null) return;
    try {
      if (time > 0) {
        PersistentDataContainer pdc = new CustomBlockData(finalLocation.getBlock(), NexoAddon.getInstance());
        pdc.set(new NamespacedKey(NexoAddon.getInstance(), "shiftblock_target"), PersistentDataType.STRING, target.getItemID());
      }
      finalLocation.getBlock().setType(Material.AIR);
      change.track(Bukkit.getRegionScheduler().runDelayed(NexoAddon.getInstance(), finalLocation, task -> {
        if (!shiftBlocks.isCurrent(finalLocation, change)) return;
        try {
          NexoBlocks.place(to.getItemID(), finalLocation);
        } catch (RuntimeException failure) {
          finishShiftBlock(finalLocation, change);
          throw failure;
        }
        if (time <= 0) finishShiftBlock(finalLocation, change);
      }, 1L));
      if (time <= 0) return;
      change.track(Bukkit.getRegionScheduler().runDelayed(NexoAddon.getInstance(), finalLocation, later -> {
        if (!shiftBlocks.isCurrent(finalLocation, change)) return;
        CustomBlockMechanic current = NexoBlocks.customBlockMechanic(finalLocation);
        if (current == null || !current.getItemID().equalsIgnoreCase(to.getItemID())) {
          finishShiftBlock(finalLocation, change);
          return;
        }
        // Keep ownership until the original block has actually been restored.
        try {
          finalLocation.getBlock().setType(Material.AIR);
          change.track(Bukkit.getRegionScheduler().runDelayed(NexoAddon.getInstance(), finalLocation, task -> {
            if (!shiftBlocks.isCurrent(finalLocation, change)) return;
            try {
              NexoBlocks.place(target.getItemID(), finalLocation);
            } finally {
              finishShiftBlock(finalLocation, change);
            }
          }, 1L));
        } catch (RuntimeException failure) {
          finishShiftBlock(finalLocation, change);
          throw failure;
        }
      }, time * 20L));
    } catch (RuntimeException failure) {
      finishShiftBlock(finalLocation, change);
      throw failure;
    }
  }

  public static void startShiftBlock(ItemDisplay itemDisplay, FurnitureMechanic to, FurnitureMechanic target, int time) {
    FurnitureMechanic previous = NexoFurniture.furnitureMechanic(itemDisplay);
    if (previous == null) return;
    Location finalLocation = itemDisplay.getLocation().clone();
    ShiftBlockTracker.Change change = shiftBlocks.begin(finalLocation);
    if (change == null) return;
    try {
      ItemDisplay templateEntity = (ItemDisplay) itemDisplay.copy();

      PersistentDataContainer pdc = new CustomBlockData(finalLocation.getBlock(), NexoAddon.getInstance());
      if (time > 0)
        pdc.set(new NamespacedKey(NexoAddon.getInstance(), "shiftblock_target"), PersistentDataType.STRING, target.getItemID());
      ItemDisplay newOne = to.place(finalLocation, templateEntity.getYaw(), templateEntity.getFacing(), false);
      if(!newOne.getLocation().equals(finalLocation)) {
        newOne.teleport(finalLocation);
      }
      if(NexoFurniture.furnitureDye(templateEntity) != null) {
        NexoFurniture.furnitureDye(newOne, NexoFurniture.furnitureDye(templateEntity));
      }
      itemDisplay.getScheduler().runDelayed(NexoAddon.getInstance(), task -> {
        previous.removeBaseEntity(itemDisplay);
        if (newOne.isValid())
          newOne.getScheduler().run(NexoAddon.getInstance(), refresh ->
              to.getHitbox().refreshHitboxes(newOne, to), null);
      }, null, 3L);

      if (time <= 0) {
        finishShiftBlock(finalLocation, change);
        return;
      }
      change.track(Bukkit.getRegionScheduler().runDelayed(NexoAddon.getInstance(), finalLocation, shiftBlock -> {
        if (!shiftBlocks.isCurrent(finalLocation, change)) return;
        try {
          if(!newOne.isValid() || !NexoFurniture.isFurniture(finalLocation) ||
              !NexoFurniture.furnitureMechanic(finalLocation).getItemID().equalsIgnoreCase(to.getItemID())
          ) {
            return;
          }

          ItemDisplay oldFurniture = newOne;
          ItemDisplay original = target.place(finalLocation, templateEntity.getYaw(), templateEntity.getFacing(), false);
          if(NexoFurniture.furnitureDye(templateEntity) != null) {
            NexoFurniture.furnitureDye(original, NexoFurniture.furnitureDye(templateEntity));
          }
          if(oldFurniture != null && NexoFurniture.furnitureMechanic(newOne) != null)
            NexoFurniture.furnitureMechanic(newOne).removeBaseEntity(oldFurniture);
        } finally {
          finishShiftBlock(finalLocation, change);
        }
      }, time*20L));
    } catch (RuntimeException failure) {
      finishShiftBlock(finalLocation, change);
      throw failure;
    }
  }

  public static void startDecay(Location location) {
    int radius = 10;
    World world = location.getWorld();

    if(!NexoAddon.instance.getIsDecay()) return;

    if (world == null) {
      return;
    }

    Map<Long, List<Location>> locations = new HashMap<>();
    for (int x = -radius; x <= radius; x++) {
      for (int y = -radius; y <= radius; y++) {
        for (int z = -radius; z <= radius; z++) {
          Location currentLocation = location.clone().add(x, y, z);
          long chunk = (long) (currentLocation.getBlockX() >> 4) << 32 | ((currentLocation.getBlockZ() >> 4) & 0xFFFFFFFFL);
          locations.computeIfAbsent(chunk, key -> new ArrayList<>()).add(currentLocation);
        }
      }
    }
    for (List<Location> chunk : locations.values()) {
      Bukkit.getRegionScheduler().run(NexoAddon.getInstance(), chunk.getFirst(), startDecay -> {
        for (Location currentLocation : chunk) {
          Block block = currentLocation.getBlock();

          if (processedCustomBlocks.contains(currentLocation)) {
            continue;
          }

          if (NexoBlocks.isCustomBlock(block)) {
            String itemId = NexoBlocks.customBlockMechanic(block.getLocation()).getItemID();
            Mechanics mechanic = NexoAddon.getInstance().getMechanics().get(itemId);

            if (mechanic != null && mechanic.getDecay() != null) {
              Decay decay = mechanic.getDecay();

              processedCustomBlocks.add(currentLocation);
              startDecayTimer(block, decay);
            }
          }
        }
      });
    }
  }

  private static void startDecayTimer(Block block, Decay decay) {
    Bukkit.getRegionScheduler().runAtFixedRate(NexoAddon.getInstance(), block.getLocation(), decayTimer -> {
      if (block.getType() == Material.AIR && !NexoBlocks.isCustomBlock(block)) {
        processedCustomBlocks.remove(block.getLocation());
        decayTimer.cancel();
        return;
      }

      boolean isConnected = isConnectedToBase(block, decay);

      if (!isConnected && Math.random() <= decay.chance()) {
        Bukkit.getRegionScheduler().run(NexoAddon.getInstance(), block.getLocation(), removeBlock -> NexoBlocks.remove(block.getLocation()));
        processedCustomBlocks.remove(block.getLocation());
        decayTimer.cancel();
      }else if (isConnected) {
        processedCustomBlocks.remove(block.getLocation());
        decayTimer.cancel();
      }
    }, 1L, Math.max(1L, decay.time() * 20L));
  }

  private static boolean isConnectedToBase(Block startBlock, Decay decay) {
    // Check if the block itself is a base
    if (isBaseBlock(startBlock, decay)) {
      return true;
    }

    String originalBlockId = NexoBlocks.isCustomBlock(startBlock) ?
            NexoBlocks.customBlockMechanic(startBlock.getLocation()).getItemID() : null;

    if (originalBlockId == null) {
      return false;
    }

    // A* algorithm implementation
    Set<Location> visited = new HashSet<>();
    PriorityQueue<BlockNode> openSet = new PriorityQueue<>();

    // Add starting block to open set
    openSet.add(new BlockNode(startBlock, 0));

    while (!openSet.isEmpty()) {
      BlockNode current = openSet.poll();

      if (visited.contains(current.block.getLocation())) {
        continue;
      }

      visited.add(current.block.getLocation());

      if (isBaseBlock(current.block, decay)) {
        return true;
      }

      if (current.distance >= decay.radius()) {
        continue;
      }

      int[][] directions = {{0,1,0}, {0,-1,0}, {1,0,0}, {-1,0,0}, {0,0,1}, {0,0,-1}};
      for (int[] dir : directions) {
        Location adjacentLocation = current.block.getLocation().add(dir[0], dir[1], dir[2]);
        if (!Bukkit.isOwnedByCurrentRegion(adjacentLocation)) return true;
        Block adjacent = current.block.getWorld().getBlockAt(
                current.block.getX() + dir[0],
                current.block.getY() + dir[1],
                current.block.getZ() + dir[2]
        );

        if (visited.contains(adjacent.getLocation())) {
          continue;
        }

        // Only continue with same type blocks or base blocks
        if (isBaseBlock(adjacent, decay) ||
                (NexoBlocks.isCustomBlock(adjacent) &&
                        NexoBlocks.customBlockMechanic(adjacent.getLocation()) != null &&
                        originalBlockId.equals(NexoBlocks.customBlockMechanic(adjacent.getLocation()).getItemID()))) {

          int newDistance = current.distance + 1;
          openSet.add(new BlockNode(adjacent, newDistance));
        }
      }
    }

    return false;
  }

  // Helper class for A* algorithm
  private static class BlockNode implements Comparable<BlockNode> {
    Block block;
    int distance;

    public BlockNode(Block block, int distance) {
      this.block = block;
      this.distance = distance;
    }

    @Override
    public int compareTo(BlockNode other) {
      return Integer.compare(this.distance, other.distance);
    }
  }

  private static boolean isBaseBlock(Block block, Decay decay) {
    return decay.base().contains(block.getType()) ||
            (NexoBlocks.isCustomBlock(block) &&
                    NexoBlocks.customBlockMechanic(block.getLocation()) != null &&
                    decay.nexoBase().contains(NexoBlocks.customBlockMechanic(block.getLocation()).getItemID()));
  }

  public static void startBlockAura(Particle particle, Location location, String xOffsetRange, String yOffsetRange, String zOffsetRange, int amount, double deltaX, double deltaY, double deltaZ, double speed, boolean force) {
    Particle.DustOptions particleData = BlockAura.particleData(particle);
    ScheduledTask task = Bukkit.getRegionScheduler().runAtFixedRate(NexoAddon.getInstance(), location, aura -> {
      World world = location.getWorld();
      if (!NexoBlocks.isCustomBlock(location.getBlock()) && !NexoFurniture.isFurniture(location)) {
        aura.cancel();
        stopBlockAura(location);
        return;
      }
      if (world != null) {
        double xOffset = RandomRangeUtil.parseAndGetRandomValue(xOffsetRange);
        double yOffset = RandomRangeUtil.parseAndGetRandomValue(yOffsetRange);
        double zOffset = RandomRangeUtil.parseAndGetRandomValue(zOffsetRange);

        world.spawnParticle(
            particle,
            location.clone().add(xOffset, yOffset, zOffset),
            amount,
            deltaX, deltaY, deltaZ,
            speed,
            particleData,
            force
        );
      }
    }, 1L, Math.max(1L, NexoAddon.getInstance().getGlobalConfig().getLong("aura_mechanic_delay", 10)));

    NexoAddon.getInstance().getParticleTasks().put(location, task);
  }

  public static void stopBlockAura(Location location) {
    ScheduledTask task = NexoAddon.getInstance().getParticleTasks().remove(location);
    if(NexoBlocks.isCustomBlock(location.getBlock())){
      CustomBlockData customBlockData =  new CustomBlockData(location.getBlock(), NexoAddon.getInstance());
      customBlockData.remove(new NamespacedKey(NexoAddon.getInstance(), "blockAura"));
    }
    if (task != null) {
      task.cancel();
    }
  }

  public static void restartBlockAura(Chunk chunk){
    for(Block block : CustomBlockData.getBlocksWithCustomData(NexoAddon.getInstance(), chunk)){
      CustomBlockData customBlockData = new CustomBlockData(block, (NexoAddon.getInstance()));
      if(!customBlockData.has(new NamespacedKey(NexoAddon.getInstance(), "blockAura"), PersistentDataType.STRING)) continue;
      if(!NexoBlocks.isCustomBlock(block)){
        customBlockData.clear();
        continue;
      }

      if(NexoAddon.getInstance().getMechanics().isEmpty()) continue;

      if(NexoAddon.getInstance().getParticleTasks().containsKey(block.getLocation())) continue;
      Mechanics mechanics = NexoAddon.getInstance().getMechanics().get(NexoBlocks.customBlockMechanic(block.getLocation()).getItemID());
      if (mechanics == null || mechanics.getBlockAura() == null) continue;
      Particle particle = mechanics.getBlockAura().particle();
      Location location = block.getLocation();
      String xOffsetRange = mechanics.getBlockAura().xOffset();
      String yOffsetRange = mechanics.getBlockAura().yOffset();
      String zOffsetRange = mechanics.getBlockAura().zOffset();
      int amount = mechanics.getBlockAura().amount();
      double deltaX = mechanics.getBlockAura().deltaX();
      double deltaY = mechanics.getBlockAura().deltaY();
      double deltaZ = mechanics.getBlockAura().deltaZ();
      double speed = mechanics.getBlockAura().speed();
      boolean force = mechanics.getBlockAura().force();
      BlockUtil.startBlockAura(particle, location, xOffsetRange, yOffsetRange, zOffsetRange, amount, deltaX, deltaY, deltaZ, speed, force);
    }

    for (Entity entity : chunk.getEntities()) {
      PersistentDataContainer pdc = entity.getPersistentDataContainer();
      if(!pdc.has(new NamespacedKey(NexoAddon.getInstance(), "blockAura"), PersistentDataType.STRING)) continue;
      if(!NexoFurniture.isFurniture(entity)) continue;

      if(NexoAddon.getInstance().getMechanics().isEmpty()) continue;

      if(NexoAddon.getInstance().getParticleTasks().containsKey(entity.getLocation())) continue;

      FurnitureMechanic furnitureMechanic = NexoFurniture.furnitureMechanic(entity);
      if(furnitureMechanic == null) continue;

      Mechanics mechanics = NexoAddon.getInstance().getMechanics().get(furnitureMechanic.getItemID());
      if (mechanics == null || mechanics.getBlockAura() == null) continue;
      Particle particle = mechanics.getBlockAura().particle();
      Location location = entity.getLocation();
      String xOffsetRange = mechanics.getBlockAura().xOffset();
      String yOffsetRange = mechanics.getBlockAura().yOffset();
      String zOffsetRange = mechanics.getBlockAura().zOffset();
      int amount = mechanics.getBlockAura().amount();
      double deltaX = mechanics.getBlockAura().deltaX();
      double deltaY = mechanics.getBlockAura().deltaY();
      double deltaZ = mechanics.getBlockAura().deltaZ();
      double speed = mechanics.getBlockAura().speed();
      boolean force = mechanics.getBlockAura().force();
      BlockUtil.startBlockAura(particle, location, xOffsetRange, yOffsetRange, zOffsetRange, amount, deltaX, deltaY, deltaZ, speed, force);
    }
  }

  public static boolean isInteractable(Block block) {
    BlockData data = block.getBlockData();

    if (data instanceof org.bukkit.block.data.type.Switch) return true;

    if (data instanceof org.bukkit.block.data.Openable) return true;

    if (block.getState() instanceof org.bukkit.inventory.InventoryHolder) return true;

    Material type = block.getType();
    if (org.bukkit.Tag.CAULDRONS.isTagged(type)) return true;
    if (org.bukkit.Tag.CANDLES.isTagged(type)) return true;
    if (org.bukkit.Tag.SIGNS.isTagged(type)) return true;

    return switch (type) {
      case BELL,
           NOTE_BLOCK,
           REPEATER,
           COMPARATOR,
           DAYLIGHT_DETECTOR,
           FLOWER_POT,
           LODESTONE,
           GRINDSTONE,
           STONECUTTER,
           LECTERN,
           BEACON,
           JUKEBOX,
           CAKE,
           RESPAWN_ANCHOR -> true;
      default -> false;
    };
  }

  public static void startSpread(Location location) {
    if (location == null || location.getWorld() == null) return;
    if (!NexoAddon.instance.getIsSpread()) return;

    SpreadScheduler scheduler = NexoAddon.getInstance().getSpreadScheduler();
    if (scheduler == null || scheduler.isRegistered(location)) return;

    Block block = location.getBlock();
    if (!NexoBlocks.isCustomBlock(block)) return;

    CustomBlockMechanic customBlockMechanic = NexoBlocks.customBlockMechanic(location);
    if (customBlockMechanic == null) return;

    Mechanics mechanic = NexoAddon.getInstance().getMechanics().get(customBlockMechanic.getItemID());
    if (mechanic == null || mechanic.getSpread() == null) return;

    scheduler.register(location, mechanic.getSpread(), customBlockMechanic.getItemID());
  }

  public static void stopSpread(Location location) {
    if (location == null) return;
    SpreadScheduler scheduler = NexoAddon.getInstance().getSpreadScheduler();
    if (scheduler != null) scheduler.unregister(location);
  }

  public static void restartSpread(Chunk chunk) {
    if (!NexoAddon.instance.getIsSpread()) return;
    if (NexoAddon.getInstance().getMechanics().isEmpty()) return;

    SpreadScheduler scheduler = NexoAddon.getInstance().getSpreadScheduler();
    if (scheduler == null) return;

    for (Block block : CustomBlockData.getBlocksWithCustomData(NexoAddon.getInstance(), chunk)) {
      CustomBlockData customBlockData = new CustomBlockData(block, NexoAddon.getInstance());
      if (!customBlockData.has(SpreadScheduler.spreadKey(), PersistentDataType.STRING)) continue;

      Location location = block.getLocation();
      if (scheduler.isRegistered(location)) continue;

      if (!NexoBlocks.isCustomBlock(block)) {
        customBlockData.remove(SpreadScheduler.spreadKey());
        continue;
      }

      CustomBlockMechanic customBlockMechanic = NexoBlocks.customBlockMechanic(location);
      Mechanics mechanic = customBlockMechanic == null ? null
          : NexoAddon.getInstance().getMechanics().get(customBlockMechanic.getItemID());
      if (mechanic == null || mechanic.getSpread() == null) {
        customBlockData.remove(SpreadScheduler.spreadKey());
        continue;
      }

      scheduler.register(location, mechanic.getSpread(), customBlockMechanic.getItemID(), false);
    }
  }

  private record SpreadCandidate(Block block, String resultId) {}

  static void trySpread(Block source, Spread spread, String sourceId) {
    List<SpreadCandidate> candidates = findSpreadCandidates(source, spread, sourceId);
    if (candidates.isEmpty()) return;

    if (spread.mode() == Spread.Mode.MULTI) {
      for (SpreadCandidate candidate : candidates) {
        convert(source, candidate.block(), candidate.resultId(), spread);
      }
      return;
    }

    SpreadCandidate target = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    convert(source, target.block(), target.resultId(), spread);
  }

  private static List<SpreadCandidate> findSpreadCandidates(Block source, Spread spread, String sourceId) {
    int radius = spread.radius();
    int maxNearby = spread.maxNearby();
    boolean limitNearby = spread.hasNearbyLimit();
    Set<String> resultIds = spread.resultIds(sourceId);

    int nearby = 0;
    List<SpreadCandidate> candidates = new ArrayList<>();

    for (int x = -radius; x <= radius; x++) {
      for (int y = -radius; y <= radius; y++) {
        for (int z = -radius; z <= radius; z++) {
          if (x == 0 && y == 0 && z == 0) continue;

          Location candidate = source.getLocation().add(x, y, z);
          if (!Bukkit.isOwnedByCurrentRegion(candidate)) return List.of();
          Block relative = candidate.getBlock();
          nearby += collectSpreadCandidate(relative, spread, sourceId, resultIds, candidates);
          if (limitNearby && nearby >= maxNearby) return List.of();
        }
      }
    }

    return candidates;
  }

  private static int collectSpreadCandidate(Block block, Spread spread, String sourceId,
                                            Set<String> resultIds, List<SpreadCandidate> candidates) {
    Material type = block.getType();
    Spread.Rule rule = spread.ruleFor(type);
    if (rule != null && rule.wildcard() && UNBREAKABLE_BLOCKS.contains(type)) return 0;
    if (rule == null && !spread.hasNearbyLimit()) return 0;
    if (isResultBlock(block, resultIds)) return 1;
    if (rule == null || !matchesConditions(block, spread)) return 0;

    candidates.add(new SpreadCandidate(block, Spread.resolveResult(rule.result(), sourceId)));
    return 0;
  }

  private static void convert(Block source, Block target, String resultId, Spread spread) {
    Location location = target.getLocation();
    Bukkit.getRegionScheduler().run(NexoAddon.getInstance(), location, r -> {
      if (!Bukkit.isOwnedByCurrentRegion(source.getLocation())) return;
      if (!allowSpread(source, target, spread)) return;

      target.setType(Material.AIR);
      Bukkit.getRegionScheduler().runDelayed(NexoAddon.getInstance(), location, task -> {
        NexoBlocks.place(resultId, location);
        startSpread(location);
      }, 1L);
    });
  }

  private static boolean allowSpread(Block source, Block target, Spread spread) {
    if (!spread.protectionEnabled() || !spread.respectClaims()) return true;

    try {
      BlockState newState = target.getState();
      newState.setBlockData(source.getBlockData());
      return EventUtil.callEvent(new BlockSpreadEvent(target, source, newState));
    } catch (Throwable ignored) {
      return true;
    }
  }

  private static boolean matchesConditions(Block block, Spread spread) {
    if (spread.requiresAirAbove() && !block.getRelative(BlockFace.UP).getType().isAir()) {
      return false;
    }

    int light = block.getLightLevel();
    if (light < spread.lightMin() || light > spread.lightMax()) {
      return false;
    }

    if (!spread.biomes().isEmpty() && !spread.biomes().contains(biomeName(block))) {
      return false;
    }

    return true;
  }

  private static boolean isResultBlock(Block block, Set<String> resultIds) {
    if (!NexoBlocks.isCustomBlock(block)) return false;
    CustomBlockMechanic mechanic = NexoBlocks.customBlockMechanic(block.getLocation());
    return mechanic != null && resultIds.contains(mechanic.getItemID());
  }

  private static String biomeName(Block block) {
    try {
      return block.getBiome().getKey().getKey().toLowerCase();
    } catch (Throwable ignored) {
      return block.getBiome().toString().toLowerCase();
    }
  }
}
