package zone.vao.nexoAddon.items;

import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.event.Listener;
import zone.vao.nexoAddon.NexoAddon;
import zone.vao.nexoAddon.items.mechanics.*;

import java.util.List;
import java.util.Map;

@Getter
public class Mechanics {

  private final String id;
  private Repair repair;
  private BigMining bigMining;
  private VeinMiner veinMiner;
  private BedrockBreak bedrockBreak;
  private List<Aura> aura;
  private SpawnerBreak spawnerBreak;
  private MiningTools miningTools;
  private DropExperience dropExperience;
  private Infested infested;
  private KillMessage killMessage;
  private Stackable stackable;
  private Decay decay;
  private ShiftBlock shiftBlock;
  private BottledExp bottledExp;
  private Unstackable unstackable;
  private BlockAura blockAura;
  private Signal signal;
  private Remember remember;
  private Enchantify enchantify;
  private AutoCatch autoCatch;
  private UniqueId uniqueId;
  private InventoryType inventoryType;
  private CustomCrafting customCrafting;
  private Lifesteal lifesteal;
  private Spread spread;
  private Thor thor;
  private EnergyBlast energyBlast;
  private Liquid liquid;
  private Fuel fuel;

  public Mechanics(String id) {
    this.id = id;
  }

  public void setRepair(double ration, int fixedAmount, List<Material> materials, List<String> nexoIds, List<Material> materialsBlacklist, List<String> nexoIdsBlacklist) {
    this.repair = new Repair(ration, fixedAmount, materials, nexoIds, materialsBlacklist, nexoIdsBlacklist);
  }

  public void setBigMining(int radius, int depth, boolean switchable, List<Material> materials, Sound sound) {
    this.bigMining = new BigMining(radius, depth, switchable, materials, sound);
  }

  public void setVeinMiner(int distance, boolean toggleable, boolean sameMaterial, int limit, List<Material> materials, List<String> nexoIds) {
    this.veinMiner = new VeinMiner(distance, toggleable, sameMaterial, limit, materials, nexoIds);
  }

  public void setBedrockBreak(int hardness, double probability, int durabilityCost, boolean disableOnFirstLayer, Sound sound) {
    this.bedrockBreak = new BedrockBreak(hardness, probability, durabilityCost, disableOnFirstLayer, sound);
  }

  public void setAura(List<Aura> aura) {
    this.aura = aura;
  }

  public void setMiningTools(final List<Material> materials, final List<String> nexoIds, final String type) {
    this.miningTools = new MiningTools(materials, nexoIds, type);
  }

  public void setSpawnerBreak(double probability, boolean dropExperience) {
    this.spawnerBreak = new SpawnerBreak(probability, dropExperience);
  }

  public void setDropExperience(double experience) {
    this.dropExperience = new DropExperience(experience);
  }

  public void setInfested(List<EntityType> entities, List<String> mythicMobs, double probability, String selector, boolean particles, boolean drop, boolean safeSpawn) {
    this.infested = new Infested(entities, mythicMobs, probability, selector, particles, drop, safeSpawn);
  }
  
  public void setKillMessage(String deathMessage) {
    this.killMessage = new KillMessage(deathMessage);
  }
  
  public void setStackable(String next, String group){
    this.stackable = new Stackable(next, group);
  }

  public void setDecay(int time, double chance, List<Material> base, List<String> nexoBase, int radius){this.decay = new Decay(time, chance, base, nexoBase, radius);}

  public void setShiftBlock(String replaceTo, int time, List<Material> materials, List<String> nexoIds, boolean onInteract, boolean onDestroy, boolean onPlace){this.shiftBlock = new ShiftBlock(replaceTo, time, materials, nexoIds, onInteract, onDestroy, onPlace);}

  public void setBottledExp(Double ration, int cost) {this.bottledExp = new BottledExp(ration, cost);}

  public void setUnstackable(String next, String give, List<Material> materials, List<String> nexoIds) {setUnstackable(next, give, materials, nexoIds, null);}

  public void setUnstackable(String next, String give, List<Material> materials, List<String> nexoIds, String take) {this.unstackable = new Unstackable(next, give, materials, nexoIds, take);}

  public void setBlockAura(Particle particle, String xOffset, String yOffset, String zOffset, int amount, double deltaX, double deltaY, double deltaZ, double speed, boolean force) {
    this.blockAura = new BlockAura(particle, xOffset, yOffset, zOffset, amount, deltaX, deltaY, deltaZ, speed, force);
  }

  public void setSignal(int radius, double channel, String role) {
    this.signal = new Signal(radius, channel, role);
  }

  public void setRemember(boolean isForRemember) {
    this.remember = new Remember(isForRemember);
  }

  public void setEnchantify(Map<Enchantment, Integer> enchants, Map<Enchantment, Integer> limits, List<Material> materials, List<String> nexoIds, List<Material> materialsBlacklist, List<String> nexoIdsBlacklist) {
    this.enchantify = new Enchantify(enchants, limits, materials, nexoIds, materialsBlacklist, nexoIdsBlacklist);
  }

  public void setAutoCatch(boolean toggable, boolean recast) {
    this.autoCatch = new AutoCatch(toggable, recast);
  }

  public void setUniqueId(boolean enabled) {
      this.uniqueId = new UniqueId(enabled);
  }

  public void setInventoryType(org.bukkit.event.inventory.InventoryType inventoryType, Component title) {
    this.inventoryType = new InventoryType(inventoryType, title);
  }

  public void setCustomCrafting(CustomCrafting customCrafting) {
    this.customCrafting = customCrafting;
  }

  public void setLifesteal(int amount, double cooldown) {
    this.lifesteal = new Lifesteal(amount, cooldown);
  }

  public void setSpread(Spread spread) {
    this.spread = spread;
  }

  public void setThor(int lightningBoltsAmount, double randomLocationVariation, int delay) {
    this.thor = new Thor(lightningBoltsAmount, randomLocationVariation, delay);
  }

  public void setEnergyBlast(EnergyBlast energyBlast) {
    this.energyBlast = energyBlast;
  }

  public void setLiquid(Liquid liquid) {
    this.liquid = liquid;
  }

  public void setFuel(int burnTime, List<Material> furnaces, String leftover) {
    this.fuel = new Fuel(burnTime, furnaces, leftover);
  }

  public static void registerListeners(NexoAddon plugin){

    registerListener(new AutoCatch.AutoCatchListener(), plugin);

    registerListener(new BigMining.BigMiningListener(), plugin);
    registerListener(new BlockAura.BlockAuraListener(), plugin);
    registerListener(new BottledExp.BottledExpListener(), plugin);

    registerListener(new CustomCrafting.CustomCraftingListener(), plugin);

    registerListener(new Decay.DecayListener(), plugin);
    registerListener(new DropExperience.DropExperienceListener(), plugin);

    registerListener(new Enchantify.EnchantifyListener(), plugin);
    registerListener(new EnergyBlast.EnergyBlastListener(), plugin);
    registerListener(new Fuel.FuelListener(), plugin);

    registerListener(new Infested.InfestedListener(), plugin);
    registerListener(new InventoryType.InventoryTypeListener(), plugin);

    registerListener(new KillMessage.KillMessageListener(), plugin);

    registerListener(new Lifesteal.LifestealListener(), plugin);
    registerListener(new Liquid.LiquidListener(), plugin);

    registerListener(new MiningTools.MiningToolsListener(), plugin);

    registerListener(new UniqueId.UniqueIdListener(), plugin);

    registerListener(new Remember.RememberListener(), plugin);
    registerListener(new Repair.RepairListener(), plugin);

    registerListener(new ShiftBlock.ShiftBlockListener(), plugin);
    registerListener(new SpawnerBreak.SpawnerBreakListener(), plugin);
    registerListener(new Stackable.StackableListener(), plugin);

    registerListener(new Unstackable.UnstackableListener(), plugin);

    registerListener(new Signal.SignalListener(), plugin);
    registerListener(new Spread.SpreadListener(), plugin);
    registerListener(new Thor.ThorListener(), plugin);
    registerListener(new VeinMiner.VeinMinerListener(), plugin);
  }

  private static void registerListener(Listener listener, NexoAddon plugin){
    plugin.getServer().getPluginManager().registerEvents(listener, plugin);
  }
}
