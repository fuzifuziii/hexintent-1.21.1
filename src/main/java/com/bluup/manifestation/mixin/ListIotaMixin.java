package com.bluup.manifestation.mixin;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import org.spongepowered.asm.mixin.Mixin;

// NeoForge checks component equality reflectively in development. On dedicated
// servers the lookup must stop before Iota's client-only Font signature (pre-64).
@Mixin(value = ListIota.class, remap = false)
abstract class ListIotaMixin extends Iota {
    private ListIotaMixin() { super(() -> ListIota.TYPE); }

    @Override public boolean equals(Object other) { return super.equals(other); }
}
