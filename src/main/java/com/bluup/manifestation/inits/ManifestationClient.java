package com.bluup.manifestation.client;

import com.bluup.manifestation.Manifestation;
import com.bluup.manifestation.client.menu.projection.MenuProjector;
import com.bluup.manifestation.client.menu.projection.ProjectorLensOverlay;
import com.bluup.manifestation.client.menu.ui.MenuScreen;
import com.bluup.manifestation.client.menu.ui.MenuShaders;
import com.bluup.manifestation.client.hud.StaffBatteryHudOverlay;
import com.bluup.manifestation.client.render.CorridorPortalBlockEntityRenderer;
import com.bluup.manifestation.client.render.CorridorPortalShader;
import com.bluup.manifestation.client.render.EquationSynthBlockEntityRenderer;
import com.bluup.manifestation.client.equation_synth.EquationShaderLibrary;
import com.bluup.manifestation.client.equation_synth.EquationSynthScreen;
import com.bluup.manifestation.client.render.IntentRelayBlockEntityRenderer;
import com.bluup.manifestation.client.render.MindVaultBlockEntityRenderer;
import com.bluup.manifestation.common.ManifestationNetworking;
import com.bluup.manifestation.common.menu.MenuEntryState;
import com.bluup.manifestation.common.menu.MenuPayload;
import com.bluup.manifestation.server.ManifestationConfig;
import com.bluup.manifestation.server.block.ManifestationBlocks;
import com.bluup.manifestation.server.item.ManifestationItems;
import com.bluup.manifestation.server.item.MemoryCrystalData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@net.neoforged.fml.common.Mod(value = Manifestation.MOD_ID, dist = net.neoforged.api.distmarker.Dist.CLIENT)
public final class ManifestationClient {
    private static net.neoforged.bus.api.IEventBus modBus;
    public static void reloadListener(net.minecraft.server.packs.resources.ResourceManagerReloadListener listener) {
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent e) -> e.registerReloadListener(listener));
    }
    public static void receive(net.minecraft.resources.ResourceLocation id,
            java.util.function.BiConsumer<Minecraft, net.minecraft.network.FriendlyByteBuf> handler) {
        ManifestationNetworking.client.put(id, buf -> handler.accept(Minecraft.getInstance(), buf));
    }
    public static void world(boolean start, java.util.function.Consumer<net.neoforged.neoforge.client.event.RenderLevelStageEvent> listener) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent e) -> {
            if (e.getStage() == (start ? net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY : net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)) listener.accept(e);
        });
    }

    private static final int MAX_STATE_UPDATES = 1024;

    public ManifestationClient(net.neoforged.bus.api.IEventBus bus) {
        modBus = bus;
        Manifestation.LOGGER.info("Manifestation client initializing.");
        // NeoForge posts RegisterClientReloadListenersEvent before client setup.
        MenuShaders.register();
        MenuProjector.registerShaders();
        EquationShaderLibrary.register();
        CorridorPortalShader.register();
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(() -> {

        net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(
            ManifestationBlocks.INTENT_RELAY_BLOCK,
            RenderType.cutout()
        );
        net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(
            ManifestationBlocks.CORRIDOR_PORTAL_BLOCK,
            RenderType.translucent()
        );
        net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(
            ManifestationBlocks.EQUATION_SYNTH_BLOCK,
            RenderType.cutout()
        );
        }));
        bus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) -> {
        event.registerBlockEntityRenderer(
            ManifestationBlocks.CORRIDOR_PORTAL_BLOCK_ENTITY,
            CorridorPortalBlockEntityRenderer::new
        );
        event.registerBlockEntityRenderer(
            ManifestationBlocks.INTENT_RELAY_BLOCK_ENTITY,
            IntentRelayBlockEntityRenderer::new
        );
        event.registerBlockEntityRenderer(
            ManifestationBlocks.MIND_VAULT_BLOCK_ENTITY,
            MindVaultBlockEntityRenderer::new
        );
        event.registerBlockEntityRenderer(
            ManifestationBlocks.EQUATION_SYNTH_BLOCK_ENTITY,
            EquationSynthBlockEntityRenderer::new
        );
        });
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            HexReliquaryLensOverlay.register();
            IntentShifterLensOverlay.register();
            MindVaultLensOverlay.register();
            ProjectorLensOverlay.register();
            IntentShifterRuneEffects.register();
            SplinterVisuals.register();
            HexTrailVisuals.register();
            EquationCloudVisuals.register();
            SpellCircleVisuals.register();
            StaffBatteryHudOverlay.register();
            MenuProjector.register();
        }));

        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) -> {
            var stack = e.getItemStack();
            var lines = e.getToolTip();
            if (stack.isEmpty() || stack.is(ManifestationItems.MEMORY_CRYSTAL)) {
                return;
            }

            String memoryId = MemoryCrystalData.getMemoryId(stack);
            if (memoryId == null) {
                return;
            }

            lines.add(Component.translatable("item.manifestation.memory_crystal").append(" [" + memoryId + "]"));
        });

        receive(ManifestationNetworking.MENU_INVALIDATE_S2C, (client, buf) -> {
            UUID token = buf.readUUID();
            Component message = ManifestationNetworking.COMPONENT.decode(buf);
            if (client.screen instanceof MenuScreen screen && screen.sessionToken().equals(token)) {
                client.setScreen(null);
                if (client.player != null) client.player.displayClientMessage(message, true);
            }
        });
        ManifestationClient.receive(
                ManifestationNetworking.SHOW_MENU_S2C,
                (client, buf) -> {
                    final MenuPayload payload;
                    try {
                        payload = MenuPayload.read(buf);
                    } catch (Throwable t) {
                        Manifestation.LOGGER.error(
                                "Manifestation: failed to decode menu packet", t);
                        return;
                    }

                    client.execute(() -> openMenu(client, payload));
                }
        );

        ManifestationClient.receive(
                ManifestationNetworking.MENU_STATE_S2C,
                (client, buf) -> {
                    final UUID token;
                    final Map<Integer, MenuEntryState> updates = new LinkedHashMap<>();
                    try {
                        token = buf.readUUID();
                        int count = buf.readVarInt();
                        if (count < 0 || count > MAX_STATE_UPDATES) {
                            Manifestation.LOGGER.warn("Manifestation: ignoring menu state packet with {} updates", count);
                            return;
                        }
                        for (int i = 0; i < count; i++) {
                            int index = buf.readVarInt();
                            updates.put(index, MenuEntryState.read(buf));
                        }
                    } catch (Throwable t) {
                        Manifestation.LOGGER.error("Manifestation: failed to decode menu state packet", t);
                        return;
                    }

                    client.execute(() -> {
                        if (client.screen instanceof MenuScreen screen && screen.sessionToken().equals(token)) {
                            screen.applyStateUpdates(updates);
                        }
                    });
                }
        );

        ManifestationClient.receive(
                ManifestationNetworking.PROJECTOR_STATE_S2C,
                (client, buf) -> {
                    final BlockPos pos;
                    final UUID menuId;
                    final boolean answer;
                    final Map<Integer, MenuEntryState> states = new LinkedHashMap<>();
                    try {
                        pos = buf.readBlockPos();
                        menuId = buf.readUUID();
                        answer = buf.readBoolean();
                        int count = buf.readVarInt();
                        if (count < 0 || count > MAX_STATE_UPDATES) {
                            Manifestation.LOGGER.warn("Manifestation: ignoring projector state packet with {} updates", count);
                            return;
                        }
                        for (int i = 0; i < count; i++) {
                            int index = buf.readVarInt();
                            states.put(index, MenuEntryState.read(buf));
                        }
                    } catch (Throwable t) {
                        Manifestation.LOGGER.error("Manifestation: failed to decode projector state packet", t);
                        return;
                    }

                    client.execute(() -> MenuProjector.receiveState(pos, menuId, answer, states));
                }
        );

        ManifestationClient.receive(
                ManifestationNetworking.OPEN_EQUATION_SYNTH_S2C,
                (client, buf) -> {
                    final var pos = buf.readBlockPos();
                    client.execute(() -> client.setScreen(new EquationSynthScreen(pos)));
                }
        );

    }

    private static void openMenu(Minecraft mc, MenuPayload payload) {
        ActiveMenuState state = ActiveMenuState.get();

        if (state.isReopenSuppressed(payload)) {
            Manifestation.LOGGER.debug(
                    "Manifestation: menu arrived during close-suppression window; dropping.");
            return;
        }

        if (state.isActive() && !(mc.screen instanceof MenuScreen)) {
            Manifestation.LOGGER.debug(
                    "Manifestation: clearing stale active menu state with no menu screen present.");
            state.clear();
        }

        if (state.isActive()) {
            Manifestation.LOGGER.debug(
                    "Manifestation: menu arrived while another is active; replacing it.");
        }

        InteractionHand hand = payload.hand();
        mc.setScreen(new MenuScreen(payload, hand));
        state.open(payload, hand);
    }
}
