package com.bluup.manifestation;

import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@net.neoforged.fml.common.Mod(Manifestation.MOD_ID)
public final class Manifestation {
    public static final String MOD_ID = "manifestation";
    public static final Logger LOGGER = LoggerFactory.getLogger("Manifestation");

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public Manifestation(net.neoforged.bus.api.IEventBus bus) {
        com.bluup.manifestation.server.ManifestationServer.INSTANCE.onInitialize(bus);
        bus.addListener(com.bluup.manifestation.common.ManifestationNetworking::register);
    }
}
