package zone.vao.nexoAddon.events.player.movements;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import com.nexomc.nexo.mechanics.furniture.FurnitureMechanic;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import zone.vao.nexoAddon.NexoAddon;
import zone.vao.nexoAddon.utils.BossBarUtil;
import zone.vao.nexoAddon.utils.RayTraceUtil;

public class FurnituresRaytrace {

  public static void onFurnituresRaytrace(PlayerMoveEvent event){
    Player player = event.getPlayer();
    var bars = NexoAddon.getInstance().getBossBars();
    FurnitureMechanic fm = RayTraceUtil.ray(player);
    if(fm == null){
      BossBarUtil bossBar = bars.remove(player.getUniqueId());
      if (bossBar != null) bossBar.removeFromPlayer(player);
      return;
    }
    ItemBuilder itemBuilder = NexoItems.itemFromId(fm.getItemID());
    Component name = itemBuilder != null && itemBuilder.getItemName() != null
        ? itemBuilder.getItemName() : Component.text(fm.getItemID());
    BossBarUtil bossBar = bars.computeIfAbsent(player.getUniqueId(), id -> {
      if (!BossBarUtil.isEnabled()) return null;
      BossBarUtil created = new BossBarUtil(name);
      created.sendToPlayer(player);
      return created;
    });
    if (bossBar != null) bossBar.setMessage(name);
  }
}
