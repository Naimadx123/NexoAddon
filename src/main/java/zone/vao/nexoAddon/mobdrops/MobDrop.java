package zone.vao.nexoAddon.mobdrops;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public record MobDrop(String itemId, ItemStack template, int minAmount, int maxAmount, double chance, double lootingBonus) {

  public List<ItemStack> roll(int lootingLevel) {
    double effectiveChance = chance + lootingBonus * Math.max(0, lootingLevel);
    if (ThreadLocalRandom.current().nextDouble() >= effectiveChance) return List.of();

    int amount = minAmount == maxAmount ? minAmount : ThreadLocalRandom.current().nextInt(minAmount, maxAmount + 1);
    if (amount <= 0) return List.of();

    int maxStackSize = Math.max(1, template.getMaxStackSize());
    List<ItemStack> stacks = new ArrayList<>();
    while (amount > 0) {
      int size = Math.min(amount, maxStackSize);
      ItemStack stack = template.clone();
      stack.setAmount(size);
      stacks.add(stack);
      amount -= size;
    }
    return stacks;
  }
}
