package zone.vao.nexoAddon.events.player;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import zone.vao.nexoAddon.NexoAddon;
import zone.vao.nexoAddon.events.player.movements.FurnituresRaytrace;
import zone.vao.nexoAddon.events.player.movements.LiquidEnter;
import zone.vao.nexoAddon.utils.BossBarUtil;

public class PlayerMovementListener implements Listener {

  @EventHandler
  public void onPlayerMove(PlayerMoveEvent event) {

    if (BossBarUtil.isEnabled())
      FurnituresRaytrace.onFurnituresRaytrace(event);

    LiquidEnter.onLiquidEnter(event);
  }

  @EventHandler
  public void onQuit(PlayerQuitEvent event) {
    NexoAddon.getInstance().getBossBars().remove(event.getPlayer().getUniqueId());
  }
}
