package zone.vao.nexoAddon;

import co.aikar.commands.PaperCommandManager;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.jeff_media.customblockdata.CustomBlockData;
import com.nexomc.nexo.api.NexoBlocks;
import com.nexomc.nexo.api.NexoItems;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.*;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.Listener;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import zone.vao.boundaryGuard.BoundaryGuard;
import zone.vao.nexoAddon.biomes.BiomeDefinition;
import zone.vao.nexoAddon.biomes.BiomeGenerator;
import zone.vao.nexoAddon.biomes.CustomBiomeState;
import zone.vao.nexoAddon.commands.NexoAddonCommand;
import zone.vao.nexoAddon.events.PlayerCommandPreprocessListener;
import zone.vao.nexoAddon.events.PrepareRecipesListener;
import zone.vao.nexoAddon.events.WorldLoadListener;
import zone.vao.nexoAddon.events.blocks.BlockBreakListener;
import zone.vao.nexoAddon.events.chunk.ChunkLoadListener;
import zone.vao.nexoAddon.events.nexo.NexoItemsLoadedListener;
import zone.vao.nexoAddon.events.nexo.NexoPackUploadListener;
import zone.vao.nexoAddon.events.nexo.furnitures.NexoFurnitureBreakListener;
import zone.vao.nexoAddon.events.nexo.furnitures.NexoFurnitureInteractListener;
import zone.vao.nexoAddon.events.player.PlayerMovementListener;
import zone.vao.nexoAddon.events.player.TotemSound;
import zone.vao.nexoAddon.fixes.NoteBlockFlickerFix;
import zone.vao.nexoAddon.items.Components;
import zone.vao.nexoAddon.items.Mechanics;
import zone.vao.nexoAddon.items.mechanics.CustomCrafting;
import zone.vao.nexoAddon.mobdrops.MobDropListener;
import zone.vao.nexoAddon.mobdrops.MobDropManager;
import zone.vao.nexoAddon.mobdrops.MythicMobDropListener;
import zone.vao.nexoAddon.populators.CustomChunkGenerator;
import zone.vao.nexoAddon.populators.PopulatorManager;
import zone.vao.nexoAddon.utils.*;
import zone.vao.nexoAddon.utils.handlers.BlockHardnessHandler;
import zone.vao.nexoAddon.utils.handlers.ParticleEffectManager;
import zone.vao.nexoAddon.utils.handlers.RecipeManager;
import zone.vao.nexoAddon.utils.hooks.PacketEventsHook;
import zone.vao.nexoAddon.utils.metrics.MechanicsMetrics;
import zone.vao.nexoAddon.utils.metrics.Metrics;
import zone.vao.thirdparties.updatechecker.UpdateCheckSource;
import zone.vao.thirdparties.updatechecker.UpdateChecker;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Getter
public final class NexoAddon extends JavaPlugin {

  @Getter
  public static NexoAddon instance;
  public static boolean isDebug = false;
  public Set<File> nexoFiles = new HashSet<>();
  public Map<String, Components> components = new HashMap<>();
  public Map<String, Mechanics> mechanics = new HashMap<>();
  private Map<String, ItemStack> skulls = new HashMap<>();
  public Map<UUID, BossBarUtil> bossBars = new HashMap<>();
  public FileConfiguration globalConfig;
  private final BoundaryGuard boundaryGuard = new BoundaryGuard();
  public PopulatorsConfigUtil populatorsConfig;
  private final PopulatorManager populatorManager = new PopulatorManager(this);
  public Map<String, String> jukeboxLocations = new HashMap<>();
  public Map<String, Integer> customBlockLights = new HashMap<>();
  public BlockHardnessHandler blockHardnessHandler;
  public PacketListenerCommon packetListenerCommon;
  private boolean packeteventsLoaded = false;
  private boolean mythicMobsLoaded = false;
  private ParticleEffectManager particleEffectManager;
  private MobDropManager mobDropManager;
  private NoteBlockFlickerFix noteBlockFlickerFix;
  private final Map<Location, ScheduledTask> particleTasks = new ConcurrentHashMap<>();
  private SpreadScheduler spreadScheduler;
  @Setter
  private Boolean isDecay = false;
  @Setter
  private Boolean isSpread = false;
  @Setter
  private Boolean isLiquid = false;
  private boolean biomesChanged = false;


  @Override
  public void onLoad() {
    instance = this;
    if (isPacketEventsPresent()) {
      packeteventsLoaded = true;
      PacketEventsHook.registerListener();
    }else{
      getLogger().warning("");
      getLogger().warning("PacketEvents not found. Some features remain disabled!");
      getLogger().warning("");
    }
  }

  @Override
  public void onEnable() {
    boundaryGuard.init(this);
    loadMainConfig();
    isDebug = globalConfig.getBoolean("debug", false);
    spreadScheduler = new SpreadScheduler(globalConfig.getInt("spread.max_per_tick", 40));
    initializeCommandManager();
    if (Bukkit.getPluginManager().getPlugin("MythicMobs") != null &&
        Bukkit.getPluginManager().getPlugin("MythicMobs").isEnabled())
    {
      mythicMobsLoaded = true;
    }

    mobDropManager = new MobDropManager(this);
    mobDropManager.saveDefaults();
    registerEvents();
    configureNoteBlockFlickerFix();
    particleEffectManager = new ParticleEffectManager();
    particleEffectManager.startAuraEffectTask();
    initializeMetrics();
    reportCustomBiomes();
    initializePopulators();
    BossBarUtil.setupConfig();
    getLogger().info("NexoAddon enabled!");
  }

  @Override
  public void onDisable() {
    if (noteBlockFlickerFix != null) noteBlockFlickerFix.close();
    boundaryGuard.close();
    bossBars.values().forEach(BossBarUtil::removeBar);
    clearPopulators();
    if(packeteventsLoaded)
      PacketEvents.getAPI().getEventManager().unregisterListener(packetListenerCommon);
    RecipeManager.clearRegisteredRecipes();
    for (Location shiftblock : BlockUtil.processedShiftblocks) {
      if (!Bukkit.isOwnedByCurrentRegion(shiftblock)) continue;
      PersistentDataContainer pdc = new CustomBlockData(shiftblock.getBlock(), this);
      String targetBlock =  pdc.get(new NamespacedKey(NexoAddon.getInstance(), "shiftblock_target"), PersistentDataType.STRING);
      if(targetBlock == null || NexoBlocks.blockData(targetBlock) == null) continue;

      shiftblock.getBlock().setBlockData(NexoBlocks.blockData(targetBlock));

      pdc.remove(new NamespacedKey(NexoAddon.getInstance(), "shiftblock_target"));
    }
    BlockUtil.cancelShiftBlocks();
    particleTasks.values().forEach(ScheduledTask::cancel);
    particleTasks.clear();
    if (spreadScheduler != null) spreadScheduler.stop();
    LiquidUtil.clear();
    CooldownUtil.clearAll();
    BreakCascade.clearAll();
  }

  @Override
  public ChunkGenerator getDefaultWorldGenerator(@NotNull String worldName, String id) {
    return new CustomChunkGenerator(populatorManager);
  }

  public void reload() {
    loadMainConfig();
    configureNoteBlockFlickerFix();
    isDebug = globalConfig.getBoolean("debug", false);
    Bukkit.getGlobalRegionScheduler().run(this, init -> {
      initializePopulators();
    });
    regenerateCustomBiomes();
    reloadNexoFiles();
    loadComponentsIfSupported();
    bossBars.values().forEach(BossBarUtil::removeBar);
    RecipeManager.clearRegisteredRecipes();
    RecipesUtil.loadRecipes();
    mobDropManager.load();
    SkullUtil.applyTextures();
    particleEffectManager.stopAuraEffectTask();
    Bukkit.getGlobalRegionScheduler().runDelayed(this, task -> {
      particleEffectManager.startAuraEffectTask();
    }, 2L);

    if (spreadScheduler != null) {
      spreadScheduler.stop();
      spreadScheduler.setMaxPerTick(globalConfig.getInt("spread.max_per_tick", 40));
    }

    Bukkit.getGlobalRegionScheduler().runDelayed(this, task -> {
      for (World world : Bukkit.getWorlds()) {
        for (Chunk chunk : world.getLoadedChunks()) {
          Bukkit.getRegionScheduler().run(this, world, chunk.getX(), chunk.getZ(), restart -> {
            BlockUtil.restartBlockAura(chunk);
            BlockUtil.restartSpread(chunk);
          });
        }
      }
    }, 10L);
    BossBarUtil.setupConfig();
  }

  private synchronized void loadMainConfig() {
    File file = new File(getDataFolder(), "config.yml");
    if (!file.exists()) {
      saveDefaultConfig();
    } else {
      try (Reader defaults = getTextResource("config.yml")) {
        if (defaults == null) throw new IOException("Missing config.yml in the plugin JAR");
        int added = ConfigUpdater.addMissingDefaults(file.toPath(), defaults);
        if (added > 0) getLogger().info("Added " + added + " new default value(s) to config.yml.");
      } catch (IOException | InvalidConfigurationException e) {
        getLogger().warning("Failed to update config.yml with new defaults: " + e.getMessage());
      }
    }
    reloadConfig();
    globalConfig = getConfig();
  }

  private void configureNoteBlockFlickerFix() {
    if (noteBlockFlickerFix != null) {
      noteBlockFlickerFix.close();
      noteBlockFlickerFix = null;
    }
    if (!globalConfig.getBoolean("fixes.noteblock-flicker.enabled", false)) return;
    if (VersionUtil.isVersionLessThan("1.21.4")
        || !VersionUtil.nexoVersionInRange("1.30", "1.30.2")
        || !VersionUtil.pluginVersionMatches("packetevents", "2.14.0")) {
      getLogger().warning("Note block flicker fix disabled. Requires Minecraft 1.21.4+, Nexo 1.30 through 1.30.2 and PacketEvents 2.14.0.");
      return;
    }
    try {
      if (com.nexomc.nexo.utils.VersionUtil.INSTANCE.isFoliaServer()) {
        getLogger().warning("Note block flicker fix disabled. Its mining scheduler does not support Folia.");
        return;
      }
      noteBlockFlickerFix = new NoteBlockFlickerFix(this);
      getLogger().info("Note block flicker fix enabled for supported Survival clients (Minecraft 1.21.4+).");
    } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
      getLogger().warning("Note block flicker fix disabled. Incompatible mining or packet API: " + e);
    }
  }

  private void initializeCommandManager() {
    PaperCommandManager manager = new PaperCommandManager(this);
    manager.registerCommand(new NexoAddonCommand());

    manager.getCommandCompletions().registerCompletion("nexoItems", c -> {
      Set<String> itemNames = NexoItems.itemNames();
      return new ArrayList<>(itemNames);
    });

    manager.getCommandCompletions().registerCompletion("craftingStations", c ->
        getMechanics().values().stream()
            .map(Mechanics::getCustomCrafting)
            .filter(Objects::nonNull)
            .map(CustomCrafting::station)
            .distinct()
            .sorted()
            .toList());

    manager.getCommandCompletions().registerCompletion("sounds", c -> {

      return Registry.SOUNDS.keyStream()
          .map(NamespacedKey::toString)
          .toList();
    });
  }

  public void initializePopulators() {
    populatorsConfig = new PopulatorsConfigUtil(getDataFolder(), getClassLoader(), getLogger());
    populatorManager.reload(populatorsConfig);
  }

  private void registerEvents() {
    registerEvent(new NexoItemsLoadedListener());
    registerEvent(new PlayerMovementListener());
    registerEvent(new NexoFurnitureBreakListener());
    registerEvent(new BlockBreakListener());
    registerEvent(new NexoFurnitureInteractListener());
    registerEvent(new ChunkLoadListener());
    registerEvent(new PrepareRecipesListener());
    registerEvent(new PlayerCommandPreprocessListener());
    registerEvent(new WorldLoadListener());
    registerEvent(new NexoPackUploadListener());
    registerEvent(new TotemSound());
    registerEvent(new MobDropListener());
    if (mythicMobsLoaded) registerEvent(new MythicMobDropListener());

    Mechanics.registerListeners(this);
    Components.registerListeners(this);
  }

  private void reportCustomBiomes() {
    if (!CustomBiomeState.bootstrapRan()) return;

    CustomBiomeState.warnings().forEach(warning -> getLogger().warning("[custom_biomes] " + warning));

    long enabled = CustomBiomeState.definitions().stream().filter(BiomeDefinition::enabled).count();
    if (enabled > 0) getLogger().info("Custom biomes registered: " + enabled + ". See /nexoaddon biomes.");
  }

  public boolean isBiomesChangedSinceStartup() {
    return biomesChanged;
  }

  private void regenerateCustomBiomes() {
    if (!CustomBiomeState.bootstrapRan() || CustomBiomeState.dataDir() == null) return;
    if (!globalConfig.getBoolean("custom_biomes.enabled", true)) return;

    try {
      BiomeGenerator generator = new BiomeGenerator(
          CustomBiomeState.dataDir(),
          globalConfig.getString("custom_biomes.namespace", "nexoaddon"),
          globalConfig.getString("custom_biomes.default_inherit", "minecraft:the_void"),
          globalConfig.getBoolean("custom_biomes.prune_orphans", false)
      );
      BiomeGenerator.Result result = generator.run();
      result.warnings().forEach(warning -> getLogger().warning("[custom_biomes] " + warning));

      String before = CustomBiomeState.startupHash();
      biomesChanged = result.hash() != null && before != null && !result.hash().equals(before);
      if (biomesChanged)
        getLogger().warning("Custom biome definitions changed on disk. Restart the server to apply them "
            + "— biome registries cannot be reloaded while running.");
    } catch (Throwable throwable) {
      getLogger().warning("Failed to regenerate custom biomes: " + throwable);
    }
  }

  private void initializeMetrics() {

    Metrics metrics = new Metrics(this, 24168);
    metrics.addCustomChart(new Metrics.SimplePie("marketplace", () -> "%%__POLYMART__%%".equals("1") ? "polymart" : "spigot"));
    metrics.addCustomChart(new Metrics.AdvancedBarChart("mechanics_usage", MechanicsMetrics::getUsage));
    metrics.addCustomChart(new Metrics.SimpleBarChart("mechanics_items", MechanicsMetrics::getItems));

    if(getGlobalConfig().getBoolean("update_checker", true))
      new UpdateChecker(this, UpdateCheckSource.POLYMART, "6950")
          .setDownloadLink(6950)
          .checkEveryXHours(24)
          .setNotifyOpsOnJoin(true)
          .setDonationLink("https://buymeacoffee.com/naimad")
          .checkNow();
  }

  private void reloadNexoFiles() {
    nexoFiles.clear();
    nexoFiles.addAll(ItemConfigUtil.getItemFiles());
  }

  private void loadComponentsIfSupported() {
    ItemConfigUtil.loadComponents();
    ItemConfigUtil.loadMechanics();
  }

  private void clearPopulators() {
    populatorManager.clear();
  }

  public boolean isPacketEventsPresent() {
    try {
      Class.forName("com.github.retrooper.packetevents.event.PacketListener");
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  private void registerEvent(Listener listener) {
    getServer().getPluginManager().registerEvents(listener, this);
  }
}
