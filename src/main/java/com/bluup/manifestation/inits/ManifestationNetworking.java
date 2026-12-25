package com.bluup.manifestation.common;

import com.bluup.manifestation.Manifestation;
import net.minecraft.resources.ResourceLocation;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;
import java.util.function.Consumer;

public final class ManifestationNetworking {

    public static final ResourceLocation SHOW_MENU_S2C = Manifestation.id("show_menu");
    public static final ResourceLocation MENU_INVALIDATE_S2C = Manifestation.id("menu_invalidate");
    public static final ResourceLocation MENU_STATE_S2C = Manifestation.id("menu_state");
    public static final ResourceLocation DISPATCH_ACTION_C2S = Manifestation.id("dispatch_action");
    public static final ResourceLocation PROJECTOR_ACTION_C2S = Manifestation.id("projector_action");
    public static final ResourceLocation PROJECTOR_EDIT_C2S = Manifestation.id("projector_edit");
    public static final ResourceLocation PROJECTOR_STATE_S2C = Manifestation.id("projector_state");
    public static final ResourceLocation INTENT_SHIFTER_RUNES_S2C = Manifestation.id("intent_shifter_runes");
    public static final ResourceLocation SPLINTER_SNAPSHOT_S2C = Manifestation.id("splinter_snapshot");
    public static final ResourceLocation HEX_TRAIL_S2C = Manifestation.id("hex_trail");
    public static final ResourceLocation EQUATION_CLOUD_S2C = Manifestation.id("equation_cloud");
    public static final ResourceLocation SPELL_CIRCLE_S2C = Manifestation.id("spell_circle");
    public static final ResourceLocation OPEN_EQUATION_SYNTH_S2C = Manifestation.id("open_equation_synth");
    public static final ResourceLocation WRITE_EQUATION_PARTICLE_C2S = Manifestation.id("write_equation_particle");

    public static final StreamCodec<io.netty.buffer.ByteBuf, net.minecraft.network.chat.Component> COMPONENT =
        net.minecraft.network.codec.ByteBufCodecs.fromCodec(net.minecraft.network.chat.ComponentSerialization.CODEC);
    private record Packet(Type<Packet> type, byte[] data) implements CustomPacketPayload {}
    public interface ServerReceiver {
        void accept(MinecraftServer server, ServerPlayer player, FriendlyByteBuf buffer);
    }
    private static final Map<ResourceLocation, ServerReceiver> server = new HashMap<>();
    public static final Map<ResourceLocation, Consumer<FriendlyByteBuf>> client = new HashMap<>();

    public static FriendlyByteBuf buffer() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    public static void registerGlobalReceiver(ResourceLocation id, ServerReceiver receiver) {
        server.put(id, receiver);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        for (var id : List.of(MENU_INVALIDATE_S2C, SHOW_MENU_S2C, MENU_STATE_S2C, DISPATCH_ACTION_C2S, PROJECTOR_ACTION_C2S,
                PROJECTOR_EDIT_C2S, PROJECTOR_STATE_S2C, INTENT_SHIFTER_RUNES_S2C, SPLINTER_SNAPSHOT_S2C,
                HEX_TRAIL_S2C, EQUATION_CLOUD_S2C, SPELL_CIRCLE_S2C, OPEN_EQUATION_SYNTH_S2C, WRITE_EQUATION_PARTICLE_C2S)) {
            var type = new CustomPacketPayload.Type<Packet>(id);
            StreamCodec<RegistryFriendlyByteBuf, Packet> codec = StreamCodec.of(
                (buf, packet) -> buf.writeBytes(packet.data()), buf -> {
                    byte[] bytes = new byte[buf.readableBytes()];
                    buf.readBytes(bytes);
                    return new Packet(type, bytes);
                });
            if (server.containsKey(id)) {
                registrar.playToServer(type, codec, (packet, context) -> {
                    ServerPlayer player = (ServerPlayer) context.player();
                    server.get(id).accept(player.server, player, new FriendlyByteBuf(Unpooled.wrappedBuffer(packet.data())));
                });
            } else {
                registrar.playToClient(type, codec, (packet, context) ->
                    client.get(id).accept(new FriendlyByteBuf(Unpooled.wrappedBuffer(packet.data()))));
            }
        }
    }

    private static Packet packet(ResourceLocation id, FriendlyByteBuf buf) {
        byte[] bytes = new byte[buf.readableBytes()];
        buf.getBytes(buf.readerIndex(), bytes);
        return new Packet(new CustomPacketPayload.Type<>(id), bytes);
    }

    public static void send(ServerPlayer player, ResourceLocation id, FriendlyByteBuf buf) {
        PacketDistributor.sendToPlayer(player, packet(id, buf));
    }

    public static void send(ResourceLocation id, FriendlyByteBuf buf) {
        PacketDistributor.sendToServer(packet(id, buf));
    }

    private ManifestationNetworking() {
    }
}
