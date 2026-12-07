package zone.vao.nexoAddon.events.nexo;

import com.nexomc.nexo.api.events.NexoItemsLoadedEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import zone.vao.nexoAddon.NexoAddon;
import zone.vao.nexoAddon.utils.ItemConfigUtil;
import zone.vao.nexoAddon.utils.SkullUtil;

public class NexoItemsLoadedListener implements Listener {

  @EventHandler
  public void on(NexoItemsLoadedEvent event) {
    NexoAddon.getInstance().getNexoFiles().clear();
    NexoAddon.getInstance().getNexoFiles().addAll(ItemConfigUtil.getItemFiles());

    ItemConfigUtil.loadComponents();
    ItemConfigUtil.loadMechanics();

    SkullUtil.applyTextures();

    NexoAddon.getInstance().getMobDropManager().load();

    NexoAddon.getInstance().getParticleEffectManager().stopAuraEffectTask();
    Bukkit.getGlobalRegionScheduler().runDelayed(NexoAddon.getInstance(), task -> {
      NexoAddon.getInstance().getParticleEffectManager().startAuraEffectTask();
    },2L);

    Bukkit.getGlobalRegionScheduler().run(NexoAddon.getInstance(), task -> NexoAddon.getInstance().initializePopulators());
  }
}
