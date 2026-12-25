package com.bluup.manifestation.common;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public final class HexData {
    private static DynamicOps<Tag> ops() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) return server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return Client.ops();
        return NbtOps.INSTANCE;
    }

    private static final class Client {
        static DynamicOps<Tag> ops() {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            return level == null ? NbtOps.INSTANCE : level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        }
    }

    public static <T> CompoundTag encode(Codec<T> codec, T value) {
        return (CompoundTag) codec.encodeStart(ops(), value).getOrThrow();
    }
    public static <T> T decode(Codec<T> codec, Tag tag) {
        return codec.parse(ops(), tag).getOrThrow();
    }
    public static CompoundTag serialize(Iota value) { return encode(IotaType.TYPED_CODEC, value); }
    public static Iota deserialize(CompoundTag tag, ServerLevel level) {
        return decode(IotaType.TYPED_CODEC, tag);
    }
    public static Component getDisplay(CompoundTag tag) { return deserialize(tag, null).display(); }
    public static CastingImage image(CompoundTag tag, ServerLevel level) {
        return decode(CastingImage.getCODEC(), tag);
    }
}
