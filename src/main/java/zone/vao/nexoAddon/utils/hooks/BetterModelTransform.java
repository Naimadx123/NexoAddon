package zone.vao.nexoAddon.utils.hooks;

import com.nexomc.nexo.mechanics.furniture.FurnitureMechanic;
import kr.toxicity.model.api.bone.BoneName;
import kr.toxicity.model.api.data.Float3;
import kr.toxicity.model.api.data.blueprint.BlueprintElement;
import kr.toxicity.model.api.data.renderer.ModelRenderer;
import kr.toxicity.model.api.data.renderer.RendererGroup;
import kr.toxicity.model.api.platform.PlatformItemTransform;
import kr.toxicity.model.api.tracker.EntityTracker;
import kr.toxicity.model.api.util.MathUtil;
import org.bukkit.util.Transformation;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;
import java.util.UUID;
import java.util.function.Function;

record BetterModelTransform(Vector3f translation, Quaternionf left, Vector3f scale, Quaternionf right,
                            PlatformItemTransform displayTransform) {
  static BetterModelTransform from(Transformation placed, FurnitureMechanic mechanic) {
    var properties = mechanic.getProperties();
    var context = mechanic.getSection().contains("properties.display_transform")
        ? PlatformItemTransform.valueOf(properties.getDisplayTransform().name()) : null;
    return new BetterModelTransform(
        effectiveTranslation(placed.getTranslation(), properties.getTranslation()),
        rotation(placed.getLeftRotation(), properties.getLeftRotation()),
        effectiveScale(placed.getScale(), properties.getScale()),
        rotation(placed.getRightRotation(), properties.getRightRotation()),
        context);
  }

  static Vector3f effectiveTranslation(Vector3f placed, Vector3f configured) {
    return new Vector3f(placed.lengthSquared() == 0 ? configured : placed);
  }

  static Function<Vector3f, Vector3f> translatedPosition(Function<Vector3f, Vector3f> passengerPosition, Vector3f offset) {
    return position -> passengerPosition.apply(position.zero()).negate().add(offset);
  }

  static Vector3f effectiveScale(Vector3f placed, Vector3f configured) {
    return new Vector3f(placed.equals(1, 1, 1) ? configured : placed);
  }

  static Quaternionf rotation(Quaternionf placed, Quaternionf configured) {
    Quaternionf value = placed.equals(new Quaternionf()) ? configured : placed;
    return value.isFinite() && value.lengthSquared() > 0 ? new Quaternionf(value).normalize() : new Quaternionf();
  }

  private boolean uniform() {
    return scale.x == scale.y && scale.x == scale.z;
  }

  void apply(EntityTracker tracker) {
    var pipeline = tracker.getPipeline();
    if (translation.lengthSquared() != 0) {
      pipeline.defaultPosition(translatedPosition(tracker.sourceEntity()::passengerPosition, translation));
    }
    if (uniform() && scale.x != 1) pipeline.scale(() -> scale.x);
    if (displayTransform == null) return;
    pipeline.forEach(bone -> {
      var display = bone.getDisplay();
      if (display != null) display.display(displayTransform);
    });
  }

  ModelRenderer renderer(ModelRenderer source) {
    var groups = source.rendererGroups();
    if (!uniform()) groups = scaledGroups(groups, new Vector3f(), new Vector3f(), right);
    Quaternionf rotation = new Quaternionf(left).mul(right);
    if (rotation.x != 0 || rotation.y != 0 || rotation.z != 0) {
      UUID id = UUID.randomUUID();
      BoneName name = BoneName.of("nexoaddon_transform_" + id);
      var parent = new BlueprintElement.Group(id, name, Float3.ZERO, angles(rotation), List.of(), true);
      var root = new RendererGroup(1, null, parent, groups, null);
      groups = new LinkedHashMap<>();
      groups.put(name, root);
    }
    return groups == source.rendererGroups() ? source
        : new ModelRenderer(source.name(), source.type(), groups, source.animations());
  }

  private SequencedMap<BoneName, RendererGroup> scaledGroups(SequencedMap<BoneName, RendererGroup> groups,
                                                            Vector3f origin, Vector3f scaledOrigin, Quaternionf axes) {
    if (groups.isEmpty()) return groups;
    var result = new LinkedHashMap<BoneName, RendererGroup>();
    Matrix3f stretch = stretch(axes);
    for (var group : groups.values()) {
      Vector3f position = new Vector3f(group.getPosition()).sub(origin).mul(stretch).add(scaledOrigin);
      Vector3f rotation = group.getParent().rotation().toVector();
      Quaternionf localAxes = new Quaternionf(axes).mul(MathUtil.toQuaternion(rotation));
      var item = group.getItemStack();
      Matrix3f localStretch = stretch(localAxes);
      item.scale().mul(localStretch.getScale(new Vector3f()));
      item.offset().mul(localStretch);
      var children = scaledGroups(group.getChildren(), group.getPosition(), position, localAxes);
      result.put(group.name(), new RendererGroup(group.getParent(), position, rotation, item, children,
          group.getHitBox(), group.getHitboxPosition(), group.getItemMapper(), group.getMountController()));
    }
    return result;
  }

  Matrix3f stretch(Quaternionf axes) {
    return new Matrix3f().rotation(axes).transpose().scale(scale).rotate(axes);
  }

  static Float3 angles(Quaternionf rotation) {
    Matrix3f matrix = new Matrix3f().rotation(rotation);
    double horizontal = Math.hypot(matrix.m00(), matrix.m01());
    boolean vertical = horizontal < 1e-6;
    double x = vertical ? Math.atan2(-matrix.m21(), matrix.m11()) : Math.atan2(matrix.m12(), matrix.m22());
    double y = Math.atan2(-matrix.m02(), horizontal);
    double z = vertical ? 0 : Math.atan2(matrix.m01(), matrix.m00());
    return new Float3((float) Math.toDegrees(x), (float) Math.toDegrees(y), (float) Math.toDegrees(z));
  }
}
