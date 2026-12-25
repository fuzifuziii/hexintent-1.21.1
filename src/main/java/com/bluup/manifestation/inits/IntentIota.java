package com.bluup.manifestation.server.iota;

import at.petrak.hexcasting.api.casting.iota.Iota;
import java.util.function.Supplier;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

public abstract class IntentIota extends Iota {
    protected IntentIota(Supplier<ManifestationUiIotaTypes.IntentType<?>> type) { super(type::get); }
    public abstract Tag serialize();
    @Override public Component display() { return ((ManifestationUiIotaTypes.IntentType<?>) getType()).display(serialize()); }
    // NeoForge reflects on component equality in dev. Stop the lookup here: Iota's
    // declared methods include a client-only Font parameter on Hex Casting pre-64.
    @Override public boolean equals(Object other) { return super.equals(other); }
    @Override public int hashCode() { return getType().hashCode(); }
}
