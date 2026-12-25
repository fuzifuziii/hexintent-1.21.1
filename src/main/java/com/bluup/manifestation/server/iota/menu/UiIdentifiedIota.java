package com.bluup.manifestation.server.iota;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.utils.NBTHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class UiIdentifiedIota extends IntentIota {
    private final Iota id;
    private final Iota intent;
    private final int depth;
    private final int size;

    public UiIdentifiedIota(Iota id, Iota intent) {
        this(id, intent instanceof UiIdentifiedIota wrapped ? wrapped.intent : intent, true);
    }

    private UiIdentifiedIota(Iota id, Iota intent, boolean unwrapped) {
        super(() -> ManifestationUiIotaTypes.UI_IDENTIFIED);
        this.id = id;
        this.intent = intent;
        this.depth = Math.max(id.depth(), intent.depth()) + 1;
        this.size = 1 + id.size() + intent.size();
    }

    public Iota getId() {
        return id;
    }

    public Iota getIntent() {
        return intent;
    }

    @Override
    public boolean isTruthy(at.petrak.hexcasting.api.casting.eval.CastingEnvironment env) {
        return true;
    }

    @Override
    protected boolean toleratesOther(Iota that) {
        return that instanceof UiIdentifiedIota other
            && Iota.tolerates(this.id, other.id)
            && Iota.tolerates(this.intent, other.intent);
    }

    @Override
    public @NotNull Tag serialize() {
        CompoundTag out = new CompoundTag();
        NBTHelper.put(out, "id", com.bluup.manifestation.common.HexData.serialize(id));
        NBTHelper.put(out, "intent", com.bluup.manifestation.common.HexData.serialize(intent));
        return out;
    }

    @Override
    public @Nullable Iterable<Iota> subIotas() {
        return List.of(id, intent);
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public int depth() {
        return depth;
    }
}
