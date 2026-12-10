package zone.vao.nexoAddon.fixes;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.*;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPong;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPing;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes.Property;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

final class MiningPackets implements PacketListener {
  private final Map<User, Mask> masks = new ConcurrentHashMap<>();
  private final PacketListenerCommon listener;

  MiningPackets() {
    listener = PacketEvents.getAPI().getEventManager().registerListener(this, PacketListenerPriority.HIGHEST);
  }

  User client(Player player) {
    User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
    if (user == null || user.getClientVersion() == null) return null;
    return MiningProtocol.supports(user.getClientVersion().getProtocolVersion()) ? user : null;
  }

  void suppress(User user, int entityId, MiningSession session) {
    int ping = ThreadLocalRandom.current().nextInt();
    masks.put(user, new Mask(entityId, ping, session));
    user.sendPacket(new WrapperPlayServerUpdateAttributes(entityId, List.of(zeroSpeed())));
    user.sendPacket(new WrapperPlayServerPing(ping));
  }

  @Override
  public void onPacketSend(PacketSendEvent event) {
    if (event.getPacketType() != PacketType.Play.Server.UPDATE_ATTRIBUTES) return;
    Mask mask = masks.get(event.getUser());
    if (mask == null) return;
    var packet = new WrapperPlayServerUpdateAttributes(event);
    if (packet.getEntityId() != mask.entityId()) return;
    var properties = packet.getProperties();
    for (int i = 0; i < properties.size(); i++) {
      if (!Attributes.BLOCK_BREAK_SPEED.equals(properties.get(i).getAttribute())) continue;
      var copy = new ArrayList<>(properties);
      copy.set(i, zeroSpeed());
      packet.setProperties(copy);
      event.markForReEncode(true);
      return;
    }
  }

  @Override
  public void onPacketReceive(PacketReceiveEvent event) {
    var type = event.getPacketType();
    if (type != PacketType.Play.Client.PONG && type != PacketType.Play.Client.PLAYER_DIGGING) return;
    User user = event.getUser();
    Mask mask = masks.get(user);
    if (mask == null) return;
    if (type == PacketType.Play.Client.PONG) {
      if (new WrapperPlayClientPong(event).getId() == mask.ping()) mask.session().confirm();
      return;
    }
    DiggingAction action = new WrapperPlayClientPlayerDigging(event).getAction();
    if (action == DiggingAction.START_DIGGING || action == DiggingAction.CANCELLED_DIGGING
        || action == DiggingAction.FINISHED_DIGGING) mask.session().end();
  }

  void restore(User user, Player player) {
    masks.remove(user);
    if (!player.isOnline()) return;
    var handle = ((CraftPlayer) player).getHandle();
    var speed = handle.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_BREAK_SPEED);
    handle.connection.send(new ClientboundUpdateAttributesPacket(player.getEntityId(), List.of(speed)));
  }

  void close() {
    PacketEvents.getAPI().getEventManager().unregisterListener(listener);
  }

  private static Property zeroSpeed() {
    return new Property(Attributes.BLOCK_BREAK_SPEED, 0, List.of());
  }

  private record Mask(int entityId, int ping, MiningSession session) {}
}
