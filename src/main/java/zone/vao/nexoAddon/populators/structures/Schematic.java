package zone.vao.nexoAddon.populators.structures;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.IntSummaryStatistics;
import java.util.List;

record Schematic(List<Cell> blocks, int minX, int maxX, int minZ, int maxZ, int height) {
  record Cell(int x, int y, int z, BlockData data) {}

  static class Builder {
    private final List<Cell> blocks = new ArrayList<>();
    private final IntSummaryStatistics xs = new IntSummaryStatistics();
    private final IntSummaryStatistics ys = new IntSummaryStatistics();
    private final IntSummaryStatistics zs = new IntSummaryStatistics();

    void add(int x, int y, int z, BlockData data) {
      Material type = data.getMaterial();
      if (type.isAir() || type == Material.STRUCTURE_VOID) return;
      blocks.add(new Cell(x, y, z, data));
      xs.accept(x);
      ys.accept(y);
      zs.accept(z);
    }

    Schematic build(int originX, int originZ) {
      if (blocks.isEmpty()) throw new IllegalArgumentException("Schematic contains no blocks");
      int x = anchor(originX, xs);
      int z = anchor(originZ, zs);
      var relative = blocks.stream().map(b -> new Cell(b.x - x, b.y - ys.getMin(), b.z - z, b.data)).toList();
      return new Schematic(relative, xs.getMin() - x, xs.getMax() - x, zs.getMin() - z, zs.getMax() - z,
          ys.getMax() - ys.getMin() + 1);
    }

    private int anchor(int origin, IntSummaryStatistics axis) {
      if (origin >= axis.getMin() && origin <= axis.getMax()) return origin;
      return axis.getMin() + (axis.getMax() - axis.getMin()) / 2;
    }
  }

  Schematic rotate() {
    var palette = new IdentityHashMap<BlockData, BlockData>();
    var rotated = new ArrayList<Cell>(blocks.size());
    for (Cell block : blocks) {
      BlockData data = palette.computeIfAbsent(block.data, original -> {
        BlockData copy = original.clone();
        copy.rotate(StructureRotation.CLOCKWISE_90);
        return copy;
      });
      rotated.add(new Cell(-block.z, block.y, block.x, data));
    }
    return new Schematic(List.copyOf(rotated), -maxZ, -minZ, minX, maxX, height);
  }
}
