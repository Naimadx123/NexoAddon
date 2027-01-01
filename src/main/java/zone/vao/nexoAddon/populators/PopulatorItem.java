package zone.vao.nexoAddon.populators;

import com.nexomc.nexo.mechanics.furniture.FurnitureMechanic;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public record PopulatorItem(String id, BlockData data, BlockData upperData, FurnitureMechanic furniture,
                            Integer saplingTime, Map<BlockFace, BlockData> variants) {

  public PopulatorItem {
    variants = Map.copyOf(variants);
  }

  public PopulatorItem(String id, BlockData data, BlockData upperData, FurnitureMechanic furniture, Integer saplingTime) {
    this(id, data, upperData, furniture, saplingTime, Map.of());
  }

  public static PopulatorItem directional(String id, Function<BlockFace, BlockData> resolve) {
    // Resolve Nexo variants at config load, before chunk generation runs on worker threads.
    Map<BlockFace, BlockData> variants = new EnumMap<>(BlockFace.class);
    for (BlockFace face : List.of(BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST)) {
      BlockData variant = resolve.apply(face);
      if (variant != null) variants.put(face, variant.clone());
    }
    // Horizontal-only blocks (e.g. furnaces) have no UP variant for replace/place_on.
    BlockData fallback = variants.getOrDefault(BlockFace.UP, variants.get(BlockFace.NORTH));
    if (fallback == null) throw new IllegalArgumentException("No placeable directional block variant");
    return new PopulatorItem(id, fallback, null, null, null, variants);
  }

  public boolean requiresWorld() {
    return furniture != null || saplingTime != null;
  }

  public BlockData blockData(BlockFace facing) {
    BlockData result = variants.getOrDefault(facing, data).clone();
    if (result instanceof Directional directional && directional.getFaces().contains(facing))
      directional.setFacing(facing);
    return result;
  }
}
