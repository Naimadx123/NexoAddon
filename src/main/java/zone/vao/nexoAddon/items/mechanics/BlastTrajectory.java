package zone.vao.nexoAddon.items.mechanics;

import net.objecthunter.exp4j.Expression;
import org.bukkit.Location;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class BlastTrajectory {

  private static final int SAMPLES_PER_BLOCK = 8;
  private static final int MAX_PATH_LENGTH = 512;
  private static final int MAX_DISTANCE_FROM_ORIGIN = 257;

  private final Vector[] points;
  private final double[] distances;
  private final boolean usePitch;

  private BlastTrajectory(Vector[] points, double[] distances, boolean usePitch) {
    this.points = points;
    this.distances = distances;
    this.usePitch = usePitch;
  }

  static BlastTrajectory compile(String formula, int length, boolean usePitch) {
    if (formula == null || formula.isBlank()) throw new IllegalArgumentException("CUSTOM requires a custom formula");

    try {
      Expression[] axes = Aura.compile(formula, "x", "y", "z", "distance", "length", "t", "angle", "Math_PI");
      if (axes == null) throw new IllegalArgumentException("expected three expressions: forward, up, right");

      for (Expression axis : axes) {
        axis.setVariable("length", length)
            .setVariable("Math_PI", Math.PI)
            .setVariable("y", 0)
            .setVariable("z", 0);
      }

      int steps = length * SAMPLES_PER_BLOCK;
      Vector[] points = new Vector[steps + 1];
      double[] distances = new double[steps + 1];
      int count = 0;

      for (int i = 0; i <= steps; i++) {
        double t = (double) i / steps;
        double distance = t * length;

        for (Expression axis : axes) {
          axis.setVariable("t", t)
              .setVariable("angle", 2 * Math.PI * t)
              .setVariable("distance", distance)
              .setVariable("x", 1 + distance);
        }

        Vector point = new Vector(axes[0].evaluate(), axes[1].evaluate(), axes[2].evaluate());
        if (!Double.isFinite(point.lengthSquared()) || point.length() > MAX_DISTANCE_FROM_ORIGIN) {
          throw new IllegalArgumentException("invalid or out-of-range position at t=" + t);
        }

        if (count > 0) {
          double step = point.distance(points[count - 1]);
          if (step < 1e-8) continue;

          distances[count] = distances[count - 1] + step;
          if (distances[count] > MAX_PATH_LENGTH) {
            throw new IllegalArgumentException("path exceeds " + MAX_PATH_LENGTH + " blocks");
          }
        }
        points[count++] = point;
      }

      if (count < 2) throw new IllegalArgumentException("path must move");
      return new BlastTrajectory(Arrays.copyOf(points, count), Arrays.copyOf(distances, count), usePitch);
    } catch (RuntimeException ex) {
      throw new IllegalArgumentException("invalid custom trajectory: " + ex.getMessage(), ex);
    }
  }

  public boolean usePitch() {
    return usePitch;
  }

  public double distance() {
    return distances[distances.length - 1];
  }

  Flight launch(Location eye) {
    Location aim = eye.clone();
    if (!usePitch) aim.setPitch(0);

    double yaw = Math.toRadians(aim.getYaw());
    Vector forward = aim.getDirection();
    Vector right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
    return new Flight(aim.toVector(), forward, right.getCrossProduct(forward), right);
  }

  final class Flight {

    private final Vector origin;
    private final Vector forward;
    private final Vector up;
    private final Vector right;

    private Flight(Vector origin, Vector forward, Vector up, Vector right) {
      this.origin = origin;
      this.forward = forward;
      this.up = up;
      this.right = right;
    }

    private Vector toWorldPosition(Vector point) {
      return origin.clone()
          .add(forward.clone().multiply(point.getX()))
          .add(up.clone().multiply(point.getY()))
          .add(right.clone().multiply(point.getZ()));
    }

    Vector at(double distance) {
      int index = Arrays.binarySearch(distances, distance);
      if (index >= 0) return toWorldPosition(points[index]);

      int end = -index - 1;
      double fraction = (distance - distances[end - 1]) / (distances[end] - distances[end - 1]);
      Vector start = points[end - 1];
      return toWorldPosition(points[end].clone().subtract(start).multiply(fraction).add(start));
    }

    List<Vector> segment(double from, double to) {
      List<Vector> path = new ArrayList<>();
      path.add(at(from));

      int index = Arrays.binarySearch(distances, from);
      int next = index >= 0 ? index + 1 : -index - 1;
      while (next < distances.length && distances[next] < to) {
        path.add(toWorldPosition(points[next++]));
      }

      path.add(at(to));
      return path;
    }
  }

  static boolean intersects(List<Vector> path, BoundingBox box) {
    for (int i = 1; i < path.size(); i++) {
      Vector start = path.get(i - 1);
      Vector delta = path.get(i).clone().subtract(start);
      double length = delta.length();
      if (box.contains(start) || (length > 0 && box.rayTrace(start, delta, length) != null)) return true;
    }
    return false;
  }
}
