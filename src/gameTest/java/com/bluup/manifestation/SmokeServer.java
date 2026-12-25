package com.bluup.manifestation;

import at.petrak.hexcasting.common.lib.HexItems;
import com.bluup.manifestation.common.ManifestationNetworking;
import com.bluup.manifestation.common.menu.MenuEntry;
import com.bluup.manifestation.common.menu.MenuPayload;
import com.bluup.manifestation.server.ManifestationServer;
import com.bluup.manifestation.server.block.EquationSynthBlockEntity;
import com.bluup.manifestation.server.block.ManifestationBlocks;
import com.bluup.manifestation.server.block.CorridorPortalBlockEntity;
import com.bluup.manifestation.server.block.IntentProjectorBlockEntity;
import com.bluup.manifestation.server.MenuHexReader;
import com.bluup.manifestation.common.HexData;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.List;

@EventBusSubscriber(modid = Manifestation.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class SmokeServer {
    static final BlockPos POS = new BlockPos(0, 81, 3);
    static final BlockPos PROJECTOR = POS.east(2).below();
    static final BlockPos PORTAL = POS.west(2);
    private static int ticks, connected;
    private static boolean sent;

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!"server".equals(System.getProperty("manifestation.smoke"))) return;
        var server = event.getServer();
        var level = server.overworld();
        if (++ticks > 3600) {
            server.halt(false);
            throw new AssertionError("Smoke server timeout");
        }
        if (server.getPlayerList().getPlayers().isEmpty()) {
            if (connected > 0) server.halt(false);
            return;
        }
        var player = server.getPlayerList().getPlayers().getFirst();
        if (++connected == 1) {
            player.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
            if (level.getBlockEntity(POS) instanceof EquationSynthBlockEntity previous && previous.hasPreviewEquation()) {
                Manifestation.LOGGER.info("Smoke: restored equation with {} points, speed {}, duration {}", previous.getPreviewEquation().pointCount(),
                        previous.getAnimationSpeed(), previous.getCloudDurationTicks());
            }
            if (level.getBlockEntity(PROJECTOR) instanceof IntentProjectorBlockEntity projector && projector.projection() != null)
                Manifestation.LOGGER.info("Smoke: restored projector checkbox {}", projector.projection().state(0).checked());
            if (level.getBlockEntity(PORTAL) instanceof CorridorPortalBlockEntity portal)
                Manifestation.LOGGER.info("Smoke: restored portal target {}", portal.getRenderTargetPos());
            for (int z = 0; z <= 3; z++) level.setBlockAndUpdate(new BlockPos(0, 79, z), Blocks.STONE.defaultBlockState());
            player.teleportTo(level, 0.5, 80, 0.5, 0, 0);
        }
        if (connected == 50) {
            level.setBlockAndUpdate(POS, ManifestationBlocks.EQUATION_SYNTH_BLOCK.defaultBlockState());
            ((EquationSynthBlockEntity) level.getBlockEntity(POS)).setFocus(new ItemStack(HexItems.FOCUS.get()));
            var second = PORTAL.south(4);
            for (var pos : List.of(PORTAL, second)) {
                level.setBlockAndUpdate(pos, ManifestationBlocks.CORRIDOR_PORTAL_BLOCK.defaultBlockState());
                var portal = (CorridorPortalBlockEntity) level.getBlockEntity(pos);
                portal.linkTo(level, pos.equals(PORTAL) ? second : PORTAL, level.dimension().location().toString(),
                        player.getUUID(), 2_000_000L, 1, 0, false, null, null);
            }
            level.setBlockAndUpdate(PROJECTOR, ManifestationBlocks.INTENT_PROJECTOR_BLOCK.defaultBlockState());
            var projector = (IntentProjectorBlockEntity) level.getBlockEntity(PROJECTOR);
            var projection = new MenuPayload(Component.literal("Проекция"), List.of(MenuEntry.checkbox(Component.literal("Флаг"), false)),
                    MenuPayload.Layout.LIST, MenuPayload.Theme.RITUAL, 1, InteractionHand.MAIN_HAND, MenuPayload.DispatchSource.STAFF);
            projector.install(new MenuHexReader.Menu(projection, HexData.encode(CastingImage.getCODEC(), new CastingImage())));
        }
        if (connected == 170) {
            if (!(level.getBlockEntity(POS) instanceof EquationSynthBlockEntity synth) || !synth.hasFocus()) {
                Manifestation.LOGGER.error("Smoke: synthesizer or focus missing at {}", POS);
                server.halt(false);
                return;
            }
            player.teleportTo(level, 0.5, 80, 0.5, 0, 0);
            ManifestationServer.openEquationSynth(player, POS);
        }
        if (connected > 170 && !sent && level.getBlockEntity(POS) instanceof EquationSynthBlockEntity synth && synth.hasPreviewEquation()
                && synth.getPreviewEquation().pointCount() == 256 && synth.getCloudDurationTicks() == 120) {
            var menu = new MenuPayload(Component.literal("Проверка"), List.of(MenuEntry.checkbox(Component.literal("Флаг"), true)),
                    MenuPayload.Layout.LIST, MenuPayload.Theme.RITUAL, 1, InteractionHand.MAIN_HAND, MenuPayload.DispatchSource.STAFF);
            var buf = ManifestationNetworking.buffer();
            menu.write(buf);
            ManifestationNetworking.send(player, ManifestationNetworking.SHOW_MENU_S2C, buf);
            sent = true;
            Manifestation.LOGGER.info("Smoke: equation received, menu sent");
        }
    }
}
