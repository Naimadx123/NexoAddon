package zone.vao.nexoAddon.fixes;

import com.github.retrooper.packetevents.protocol.player.User;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.phys.AABB;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.time.Duration;
import java.util.*;

public final class NoteBlockFlickerFix implements Listener, AutoCloseable {
  private static final long PONG_TIMEOUT_NANOS = Duration.ofSeconds(5).toNanos();
  private static final int NO_CLIENT_SEQUENCE = -1;
  private final Map<Player, Dig> digging = new HashMap<>();
  private final Map<Block, Set<Dig>> targets = new HashMap<>();
  private final Plugin plugin;
  private final MiningPackets packets;
  private final VarHandle destroying;
  private final VarHandle delayedDestroy;
  private final VarHandle destroyPos;
  private final VarHandle gameTicks;
  private final VarHandle destroyProgressStart;

  public NoteBlockFlickerFix(Plugin plugin) throws ReflectiveOperationException {
    this.plugin = plugin;
    int protocol = Bukkit.getUnsafe().getProtocolVersion();
    if (!MiningProtocol.supports(protocol)) {
      throw new IllegalStateException("Unsupported server protocol " + protocol);
    }
    var lookup = MethodHandles.privateLookupIn(ServerPlayerGameMode.class, MethodHandles.lookup());
    destroying = lookup.findVarHandle(ServerPlayerGameMode.class, "isDestroyingBlock", boolean.class);
    delayedDestroy = lookup.findVarHandle(ServerPlayerGameMode.class, "hasDelayedDestroy", boolean.class);
    destroyPos = lookup.findVarHandle(ServerPlayerGameMode.class, "destroyPos", BlockPos.class);
    gameTicks = lookup.findVarHandle(ServerPlayerGameMode.class, "gameTicks", int.class);
    destroyProgressStart = lookup.findVarHandle(ServerPlayerGameMode.class, "destroyProgressStart", int.class);
    packets = new MiningPackets();
    try {
      Bukkit.getPluginManager().registerEvents(this, plugin);
    } catch (RuntimeException | LinkageError error) {
      close();
      throw error;
    }
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onStart(BlockDamageEvent event) {
    Player player = event.getPlayer();
    stop(player);
    if (event.isCancelled() || event.getInstaBreak() || player.getGameMode() != GameMode.SURVIVAL) return;
    Block block = event.getBlock();
    if (!NoteBlockTarget.matches(block)) return;
    float speed = block.getBreakSpeed(player);
    if (!(speed > 0 && speed < 1)) return;
    User client = packets.client(player);
    if (client == null) return;
    Dig dig = new Dig(player, block, client);
    digging.put(player, dig);
    targets.computeIfAbsent(block, key -> new HashSet<>()).add(dig);
    dig.task = Bukkit.getScheduler().runTaskTimer(plugin, dig::tick, 1, 1);
    try {
      packets.suppress(client, player.getEntityId(), dig.session);
    } catch (RuntimeException | LinkageError error) {
      close();
      plugin.getLogger().warning("Note block flicker fix disabled after a packet error: " + error);
    }
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onBreak(BlockBreakEvent event) {
    Set<Dig> miners = targets.get(event.getBlock());
    if (miners == null) return;
    for (Dig dig : List.copyOf(miners)) {
      if (dig.session.finishing() || (event.isCancelled() && !dig.player.equals(event.getPlayer()))) continue;
      dig.session.end();
    }
  }

  @EventHandler
  public void onAbort(BlockDamageAbortEvent event) {
    Dig dig = digging.get(event.getPlayer());
    if (dig != null && dig.block.equals(event.getBlock())) stop(dig.player);
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onTeleport(PlayerTeleportEvent event) { stop(event.getPlayer()); }

  @EventHandler
  public void onWorldChange(PlayerChangedWorldEvent event) { stop(event.getPlayer()); }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onSlot(PlayerItemHeldEvent event) { stop(event.getPlayer()); }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onSwap(PlayerSwapHandItemsEvent event) { stop(event.getPlayer()); }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onGameMode(PlayerGameModeChangeEvent event) { stop(event.getPlayer()); }

  @EventHandler
  public void onDeath(PlayerDeathEvent event) { stop(event.getEntity()); }

  @EventHandler
  public void onQuit(PlayerQuitEvent event) { stop(event.getPlayer()); }

  private void stop(Player player) {
    Dig dig = digging.remove(player);
    if (dig == null) return;
    dig.session.end();
    dig.task.cancel();
    Set<Dig> miners = targets.get(dig.block);
    miners.remove(dig);
    if (miners.isEmpty()) targets.remove(dig.block);
    try {
      if (player.isOnline() && player.getWorld().equals(dig.block.getWorld())) {
        player.sendBlockDamage(dig.block.getLocation(), 0, ~player.getEntityId());
      }
    } finally {
      packets.restore(dig.client, player);
    }
  }

  @Override
  public void close() {
    HandlerList.unregisterAll(this);
    List.copyOf(digging.keySet()).forEach(this::stop);
    packets.close();
  }

  private final class Dig {
    final Player player;
    final Block block;
    final User client;
    final BlockPos pos;
    final AABB bounds;
    final BlockData state;
    final ItemStack tool;
    BukkitTask task;
    final MiningSession session = new MiningSession();
    final long started = System.nanoTime();
    int lastStage = -1;

    Dig(Player player, Block block, User client) {
      this.player = player;
      this.block = block;
      this.client = client;
      pos = new BlockPos(block.getX(), block.getY(), block.getZ());
      bounds = new AABB(pos);
      state = block.getBlockData();
      tool = player.getInventory().getItemInMainHand().clone();
    }

    void tick() {
      if (session.denied() && sameTargetAndTool()) return;
      var gameMode = ((CraftPlayer) player).getHandle().gameMode;
      boolean timedOut = session.waiting() && System.nanoTime() - started > PONG_TIMEOUT_NANOS;
      if (!session.active() || !isCurrent(gameMode) || timedOut) {
        syncTarget();
        stop(player);
        return;
      }
      int ticks = (int) gameTicks.get(gameMode) - (int) destroyProgressStart.get(gameMode) + 1;
      float progress = block.getBreakSpeed(player) * ticks;
      int stage = Math.clamp((int) (progress * 10), 0, 9);
      if (stage != lastStage) {
        lastStage = stage;
        player.sendBlockDamage(block.getLocation(), (stage + 1) / 10f, ~player.getEntityId());
      }
      if (!session.beginFinish(progress)) return;
      try {
        gameMode.handleBlockBreakAction(pos, ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
            Direction.UP, block.getWorld().getMaxHeight() - 1, NO_CLIENT_SEQUENCE);
      } finally {
        if (digging.get(player) == this) afterFinish();
      }
    }

    void afterFinish() {
      syncTarget();
      if (sameTargetAndTool() && session.denyUntilRelease()) {
        player.sendBlockDamage(block.getLocation(), 0, ~player.getEntityId());
      } else {
        stop(player);
      }
    }

    void syncTarget() {
      if (player.getWorld().equals(block.getWorld()) && block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
        player.sendBlockChange(block.getLocation(), block.getBlockData());
      }
    }

    boolean isCurrent(ServerPlayerGameMode gameMode) {
      return (boolean) destroying.get(gameMode) && !(boolean) delayedDestroy.get(gameMode)
          && pos.equals(destroyPos.get(gameMode)) && sameTargetAndTool();
    }

    boolean sameTargetAndTool() {
      var handle = ((CraftPlayer) player).getHandle();
      double reach = handle.blockInteractionRange() + 1.0;
      return player.getWorld().equals(block.getWorld()) && !player.isDead()
          && bounds.distanceToSqr(handle.getEyePosition()) < reach * reach
          && block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
          && state.equals(block.getBlockData()) && tool.equals(player.getInventory().getItemInMainHand());
    }
  }
}
