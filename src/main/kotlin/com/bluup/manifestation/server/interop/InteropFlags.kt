package com.bluup.manifestation.server

import com.bluup.manifestation.Manifestation

object InteropFlags {
    @JvmField
    val HEXICAL_INTEROP: Boolean = net.neoforged.fml.ModList.get().isLoaded("hexical")

    fun logDetectedInterop() {
        if (HEXICAL_INTEROP) {
            Manifestation.LOGGER.info("Manifestation interop: Hexical detected, enabling Hexical compatibility hooks.")
        } else {
            Manifestation.LOGGER.info("Manifestation interop: Hexical not detected, Hexical compatibility remains inactive.")
        }
    }
}
