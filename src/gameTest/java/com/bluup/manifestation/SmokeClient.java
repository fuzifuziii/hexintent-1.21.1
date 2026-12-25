package com.bluup.manifestation;

import com.bluup.manifestation.client.equation_synth.EquationSynthScreen;
import com.bluup.manifestation.client.menu.ui.MenuScreen;
import com.bluup.manifestation.client.render.IrisCompat;
import com.bluup.manifestation.common.ManifestationNetworking;
import com.bluup.manifestation.common.equation.EquationParticleConfig;
import com.bluup.manifestation.server.block.EquationSynthBlockEntity;
import com.bluup.manifestation.server.block.IntentProjectorBlockEntity;
import com.bluup.manifestation.server.block.CorridorPortalBlockEntity;
import com.bluup.manifestation.common.menu.MenuEntryState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.resources.ResourceLocation;
import vazkii.patchouli.api.PatchouliAPI;
import vazkii.patchouli.common.book.BookRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Manifestation.MOD_ID, value = Dist.CLIENT)
public final class SmokeClient {
    private static int ticks, synthTicks, menuTicks, worldTicks;
    private static boolean edited;
    private static final ResourceLocation BOOK = ResourceLocation.parse("hexcasting:thehexbook");

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!"client".equals(System.getProperty("manifestation.smoke"))) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 1800) {
            throw new AssertionError("Smoke client timeout: " + mc.screen);
        }
        if (worldTicks >= 40) {
            if (++worldTicks == 65) {
                if (!BOOK.equals(PatchouliAPI.get().getOpenBookGui())) throw new AssertionError("Book did not open");
                Screenshot.grab(mc.gameDirectory, "book.png", mc.getMainRenderTarget(), ignored -> {});
            } else if (worldTicks == 78) {
                Manifestation.LOGGER.info("Smoke: menu, equation preview, portal link and projector edit received");
                mc.stop();
            }
            return;
        }
        if (mc.screen instanceof EquationSynthScreen && ++synthTicks == 30) {
            // Keep the local server's chat warning off the projector and book screenshots.
            mc.getToasts().clear();
            Screenshot.grab(mc.gameDirectory, "synth.png", mc.getMainRenderTarget(), ignored -> {});
            var config = new EquationParticleConfig("cos(t)", "u", "sin(t)", 0, 6.28, -1, 1, true, 256).normalized();
            var buf = ManifestationNetworking.buffer();
            buf.writeBlockPos(SmokeServer.POS);
            buf.writeNbt(config.serializeToNbt());
            buf.writeUtf("rotate", 32);
            buf.writeDouble(1.5);
            buf.writeDouble(1);
            buf.writeVarInt(120);
            ManifestationNetworking.send(ManifestationNetworking.WRITE_EQUATION_PARTICLE_C2S, buf);
            mc.setScreen(null);
        }
        if (mc.screen instanceof MenuScreen && ++menuTicks >= 30 && mc.level != null
                && mc.level.getBlockEntity(SmokeServer.POS) instanceof EquationSynthBlockEntity synth
                && synth.hasPreviewEquation() && synth.getPreviewEquation().pointCount() == 256) {
            Screenshot.grab(mc.gameDirectory, "menu.png", mc.getMainRenderTarget(), ignored -> {});
            mc.setScreen(null);
        }
        if (menuTicks < 30 || mc.screen != null || mc.level == null || !(mc.level.getBlockEntity(SmokeServer.PROJECTOR) instanceof IntentProjectorBlockEntity host)
                || host.projection() == null || !(mc.level.getBlockEntity(SmokeServer.PORTAL) instanceof CorridorPortalBlockEntity portal)
                || !SmokeServer.PORTAL.south(4).equals(portal.getRenderTargetPos())) return;
        if (!edited) {
            var buf = ManifestationNetworking.buffer();
            buf.writeBlockPos(SmokeServer.PROJECTOR);
            buf.writeUUID(host.projection().id());
            buf.writeVarInt(1);
            buf.writeVarInt(0);
            MenuEntryState.checkbox(true).write(buf);
            ManifestationNetworking.send(ManifestationNetworking.PROJECTOR_EDIT_C2S, buf);
            edited = true;
        } else if (host.projection().state(0).checked() && ++worldTicks == 30) {
            if (Boolean.getBoolean("manifestation.requireShaders")) {
                if (!IrisCompat.isShaderPackActive() || !IrisCompat.finalPassHookActive()) {
                    throw new AssertionError("Iris shader pack or final pass hook inactive");
                }
                Manifestation.LOGGER.info("Smoke: Iris shader pack and final pass hook active");
            }
            Screenshot.grab(mc.gameDirectory, "world.png", mc.getMainRenderTarget(), ignored -> {});
        } else if (worldTicks == 40) {
            var entries = BookRegistry.INSTANCE.books.get(BOOK).getContents().entries;
            var addon = entries.entrySet().stream().filter(e -> e.getKey().getPath().startsWith("manifestation/")).toList();
            int pages = addon.stream().mapToInt(e -> e.getValue().getPages().size()).sum();
            Manifestation.LOGGER.info("Smoke: loaded {} Patchouli entries with {} pages", addon.size(), pages);
            if (addon.size() != 13 || pages < 75) throw new AssertionError("Missing book content: " + entries.keySet());
            PatchouliAPI.get().openBookEntry(BOOK, ResourceLocation.parse("hexcasting:manifestation/intent_projector"), 0);
        }
    }
}
