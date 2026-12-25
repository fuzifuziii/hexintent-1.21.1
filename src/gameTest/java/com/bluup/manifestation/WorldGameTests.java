package com.bluup.manifestation;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.block.circle.BlockAbstractImpetus;
import at.petrak.hexcasting.common.blocks.circles.BlockSlate;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import com.bluup.manifestation.server.iota.UiButtonIota;
import net.minecraft.world.level.block.state.properties.AttachFace;
import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import com.bluup.manifestation.server.splinter.SplinterOwner;
import com.bluup.manifestation.server.splinter.SplinterStateStore;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame;
import at.petrak.hexcasting.api.casting.eval.vm.FrameForEach;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.lib.HexItems;
import com.bluup.manifestation.common.HexData;
import com.bluup.manifestation.common.menu.*;
import com.bluup.manifestation.server.block.*;
import com.bluup.manifestation.server.iota.MemoryIota;
import com.bluup.manifestation.server.projector.CircleChoice;
import com.bluup.manifestation.server.splinter.ManifestationExternalizedForEachFrame;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("minecraft")
@PrefixGameTestTemplate(false)
public final class WorldGameTests {
    private static final String EMPTY = "bastion/treasure/extensions/empty";
    private static final BlockPos START = new BlockPos(1, 1, 1);
    private static final BlockPos END = START.east(3);

    @GameTest(template = EMPTY)
    public static void splinterContinuation(GameTestHelper test) {
        var codec = ContinuationFrame.Type.getTYPED_CODEC();
        var item = new MemoryIota("AbcDef");
        var data = TreeList.<Iota>from(List.of(item));
        var empty = TreeList.<Iota>empty();
        var frame = new FrameForEach(data, data, empty, empty, empty);
        var tag = HexData.encode(codec, frame);
        test.assertTrue(HexData.decode(codec, tag) instanceof FrameForEach restored
                && restored.getData().equals(data) && restored.getCode().equals(data), "Lost foreach data: " + tag);
        var body = List.of(HexData.serialize(item));
        var external = new ManifestationExternalizedForEachFrame(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), 1, 2, body, List.of(), UUID.randomUUID(), body);
        var saved = HexData.encode(codec, external);
        test.assertTrue(external.equals(HexData.decode(codec, saved)), "Lost externalized frame: " + saved);
        test.succeed();
    }

    @GameTest(template = EMPTY)
    public static void playerPortal(GameTestHelper test) {
        checkPlayerPortal(test, false);
    }

    @GameTest(template = EMPTY)
    public static void netherPortal(GameTestHelper test) {
        checkPlayerPortal(test, true);
    }

    private static void checkPlayerPortal(GameTestHelper test, boolean crossDimension) {
        var level = test.getLevel();
        var target = crossDimension ? level.getServer().getLevel(Level.NETHER) : level;
        var exit = crossDimension ? test.absolutePos(END).atY(140) : test.absolutePos(END);
        var dimension = level.dimension().location().toString();
        test.setBlock(START, ManifestationBlocks.CORRIDOR_PORTAL_BLOCK);
        test.assertTrue(target.isEmptyBlock(exit), "Exit occupied");
        target.setBlockAndUpdate(exit, ManifestationBlocks.CORRIDOR_PORTAL_BLOCK.defaultBlockState());
        CorridorPortalBlockEntity a = test.getBlockEntity(START);
        var b = (CorridorPortalBlockEntity) target.getBlockEntity(exit);
        // GameTestHelper's vanilla login lacks the mod channels Hex Casting syncs on login.
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "PortalTest"), false);
        var player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), connection, player, cookie);
        var start = Vec3.atCenterOf(a.getBlockPos());
        player.moveTo(start.x, start.y, start.z);
        try {
            level.addNewPlayer(player);
            a.linkTo(level, exit, target.dimension().location().toString(), player.getUUID(), 100000, 1, 0, false, null, null);
            b.linkTo(target, a.getBlockPos(), dimension, player.getUUID(), 100000, 1, 0, false, null, null);
            player.fallDistance = 5;
            a.tryTeleport(level, player);
            test.assertTrue(start.equals(player.position()), "Player moved before portal tick");
            a.serverTick(level);
            test.assertTrue(player.serverLevel() == target && target.getEntity(player.getUUID()) == player, "Wrong destination world");
            test.assertTrue(player.position().distanceTo(Vec3.atCenterOf(b.getBlockPos())) < 1.5, "Player missed exit");
            test.assertTrue(player.fallDistance == 0 && player.getDeltaMovement().equals(Vec3.ZERO), "Player kept falling");
        } finally {
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            channel.finishAndReleaseAll();
            target.removeBlock(exit, false);
        }
        test.succeed();
    }

    @GameTest(template = EMPTY)
    public static void portalPair(GameTestHelper test) {
        var level = test.getLevel();
        var dimension = level.dimension().location().toString();
        var block = ManifestationBlocks.CORRIDOR_PORTAL_BLOCK;
        test.setBlock(START, block);
        test.setBlock(END, block);
        CorridorPortalBlockEntity a = test.getBlockEntity(START);
        CorridorPortalBlockEntity b = test.getBlockEntity(END);
        a.linkTo(level, b.getBlockPos(), dimension, null, 100000, 1, 0, false, null, null);
        var pig = test.spawn(EntityType.PIG, START);
        var before = pig.position();
        a.tryTeleport(level, pig);
        test.assertTrue(before.equals(pig.position()), "Unpaired portal accepted an entity");
        b.linkTo(level, a.getBlockPos(), dimension, null, 100000, 1, 0, false, null, null);
        a.setPortalLabel("Порог");
        var registries = level.registryAccess();
        var saved = a.saveWithoutMetadata(registries);
        a.loadWithComponents(saved, registries);
        test.assertTrue("Порог".equals(a.getPortalLabel()) && b.getBlockPos().equals(a.getRenderTargetPos()), "Lost portal link");
        a.serverTick(level);
        var exit = pig.position();
        test.assertTrue(exit.distanceTo(Vec3.atCenterOf(b.getBlockPos())) < 1.5, "Entity did not reach exit");
        b.tryTeleport(level, pig);
        test.assertTrue(exit.equals(pig.position()), "Entity bounced back during cooldown");
        test.setBlock(START, Blocks.AIR);
        test.assertBlockNotPresent(block, END);
        test.succeed();
    }

    @GameTest(template = EMPTY)
    public static void circleProjectorChoice(GameTestHelper test) {
        var level = test.getLevel();
        var access = level.registryAccess();
        test.setBlock(START, ManifestationBlocks.CIRCLE_PROJECTOR_BLOCK);
        CircleProjectorBlockEntity projector = test.getBlockEntity(START);
        var action = StoredIota.of(new MemoryIota("AbcDef"));
        var entries = List.of(MenuEntry.checkbox(Component.literal("Флаг"), false).withStateId(MenuStateId.ofString("flag")),
                MenuEntry.button(Component.literal("Выбрать"), List.of(action)));
        var payload = new MenuPayload(Component.literal("Круг"), entries, MenuPayload.Layout.LIST,
                MenuPayload.Theme.RITUAL, 1, InteractionHand.MAIN_HAND, MenuPayload.DispatchSource.CIRCLE);
        var menu = ProjectedMenu.create(payload, HexData.encode(CastingImage.getCODEC(), new CastingImage()));
        menu.setState(0, MenuEntryState.checkbox(true));
        var impetus = test.absolutePos(END);
        projector.beginWait(menu, impetus, level.getGameTime() + 41);
        var view = ProjectedMenu.load(projector.getUpdateTag(access));
        test.assertTrue(view != null && view.state(0).checked() && view.id().equals(menu.id()), "Wrong projection state");
        test.assertTrue(view.image() == null && view.payload().entries().get(1).actions().isEmpty(), "View included server actions");
        projector.loadWithComponents(projector.saveWithoutMetadata(access), access);
        test.assertTrue(projector.isWaitingFor(impetus) && projector.secondsLeft(level.getGameTime()) == 3, "Lost waiting state");
        var choice = new CircleChoice(UUID.randomUUID(), projector.projection(), 1, List.of(0));
        test.assertTrue(projector.choose(choice) && !projector.choose(choice), "Choice must be accepted once");
        projector.loadWithComponents(projector.saveWithoutMetadata(access), access);
        var restored = projector.finishWait();
        test.assertTrue(restored != null && restored.chooser().equals(choice.chooser()) && restored.inputOrder().equals(List.of(0)), "Lost choice");
        var restoredEntries = restored.menu().payload().entries();
        test.assertTrue(restoredEntries.getFirst().stateId().equals(entries.getFirst().stateId()) && restored.menu().state(0).checked(), "Lost checkbox");
        test.assertTrue(restoredEntries.get(1).actions().getFirst().tag().equals(action.tag()), "Lost action");
        test.assertTrue(HexData.image(restored.menu().image(), level).getStack().isEmpty(), "Wrong casting image");
        test.assertTrue(!projector.isWaiting() && projector.finishWait() == null, "Choice was consumed twice");
        test.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 150)
    public static void closedCircle(GameTestHelper test) {
        runClosedCircle(test, false);
    }

    @GameTest(template = EMPTY, timeoutTicks = 150)
    public static void closedCircleTimeout(GameTestHelper test) {
        runClosedCircle(test, true);
    }

    private static void runClosedCircle(GameTestHelper test, boolean timeout) {
        var casterPos = START.east();
        var projectorPos = casterPos.south();
        var slatePos = START.south();
        test.setBlock(slatePos.below(), Blocks.STONE);
        test.setBlock(slatePos, HexBlocks.SLATE.get().defaultBlockState().setValue(BlockSlate.ATTACH_FACE, AttachFace.FLOOR));
        test.setBlock(casterPos, ManifestationBlocks.SPLINTER_CASTER_BLOCK);
        test.setBlock(projectorPos, ManifestationBlocks.CIRCLE_PROJECTOR_BLOCK);
        test.setBlock(START, HexBlocks.IMPETUS_REDSTONE.get().defaultBlockState().setValue(BlockAbstractImpetus.FACING, Direction.EAST));
        BlockEntityAbstractImpetus impetus = test.getBlockEntity(START);
        SplinterCasterBlockEntity caster = test.getBlockEntity(casterPos);
        CircleProjectorBlockEntity projector = test.getBlockEntity(projectorPos);
        var number = new PatternIota(HexPattern.fromAngleString("aqaawwwwwwwwww", HexDir.SOUTH_WEST));
        var focus = new ItemStack(HexItems.FOCUS.get());
        test.assertTrue(IXplatAbstractions.INSTANCE.findDataHolder(focus).writeIota(new ListIota(List.of(number)), false), "Cannot write focus");
        caster.setFocus(focus);
        impetus.setMedia(1_000_000L);
        long before = impetus.getMedia();
        impetus.startExecution(null);
        var state = impetus.getExecutionState();
        test.assertTrue(state != null, "Circle did not start: " + impetus.getDisplayMsg());
        // Supply the initial stack; the actual impetus scheduler advances every block.
        var button = new UiButtonIota(new DoubleIota(1), List.of(number));
        var escape = new PatternIota(HexPattern.fromAngleString("qqqaw", HexDir.WEST));
        var menu = new ListIota(List.of(escape, new ListIota(List.of(button)), number,
                new PatternIota(HexPattern.fromAngleString("awwaqwedwwd", HexDir.NORTH_EAST))));
        var image = state.currentImage;
        state.currentImage = image.copy(image.getStack().appended(menu), image.getParenCount(), image.getParenthesized(),
                image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed(), image.getComponents());
        test.startSequence().thenWaitUntil(() -> {
            test.assertTrue(projector.isWaitingFor(impetus.getBlockPos()), "No projection: " + impetus.getDisplayMsg());
        }).thenExecuteAfter(12, () -> {
            test.assertTrue(state.currentPos.equals(projector.getBlockPos()) && impetus.getExecutionState() == state,
                    "Wave left the projector before selection");
            test.assertTrue(impetus.getMedia() == before - 5 * MediaConstants.DUST_UNIT, "Incorrect summon cost");
            var choice = new CircleChoice(UUID.randomUUID(), projector.projection(), 0, List.of());
            if (timeout) {
                // Move only the deadline, leaving the scheduler and menu intact.
                projector.beginWait(choice.menu(), impetus.getBlockPos(), test.getLevel().getGameTime());
                test.assertTrue(!projector.choose(choice), "Late choice accepted");
            } else {
                test.assertTrue(projector.choose(choice), "Choice rejected");
            }
        }).thenWaitUntil(() -> test.assertTrue(impetus.getExecutionState() == null, "Circle still running"))
          .thenExecute(() -> {
              test.assertTrue(state.reachedPositions.containsAll(List.of(caster.getBlockPos(), projector.getBlockPos(), test.absolutePos(slatePos)))
                      && state.currentPos.equals(impetus.getBlockPos()), "Incomplete loop: " + state.currentPos + " " + impetus.getDisplayMsg());
              test.assertTrue(!projector.isWaiting() && !caster.isWaitingForSplinter(), "Component still waiting");
              var stack = state.currentImage.getStack();
              test.assertTrue(stack.size() == 1 && (timeout ? stack.get(0) instanceof NullIota
                      : stack.get(0) instanceof DoubleIota result && result.getDouble() == 10), "Wrong choice result: " + stack);
          }).thenSucceed();
    }

    @GameTest(template = EMPTY)
    public static void splinterSpell(GameTestHelper test) {
        var level = test.getLevel();
        var block = ManifestationBlocks.SPLINTER_CASTER_BLOCK;
        test.setBlock(START, block);
        test.setBlock(END, HexBlocks.IMPETUS_REDSTONE.get());
        BlockEntityAbstractImpetus impetus = test.getBlockEntity(END);
        impetus.setMedia(1_000_000L);
        long before = impetus.getMedia();
        var env = new CircleCastEnv(level, null) {
            @Override public BlockEntityAbstractImpetus getImpetus() { return impetus; }
        };
        SplinterCasterBlockEntity caster = test.getBlockEntity(START);
        var focus = new ItemStack(HexItems.FOCUS.get());
        // Read the splinter position, push a delay of 10 ticks, then renew at that position.
        var spell = new ListIota(List.of(
                new PatternIota(HexPattern.fromAngleString("dedadeeweewewewee", HexDir.SOUTH_WEST)),
                new PatternIota(HexPattern.fromAngleString("aqaawwwwwwwwww", HexDir.SOUTH_WEST)),
                new PatternIota(HexPattern.fromAngleString("dedaded", HexDir.SOUTH_WEST))));
        test.assertTrue(IXplatAbstractions.INSTANCE.findDataHolder(focus).writeIota(spell, false), "Cannot write spell");
        caster.setFocus(focus);
        var pos = caster.getBlockPos();
        block.acceptControlFlow(new CastingImage(), env, Direction.EAST, pos, caster.getBlockState(), level);
        var store = SplinterStateStore.Companion.get(level.getServer());
        var owner = SplinterOwner.Companion.circle(level, pos).getId();
        test.assertTrue(caster.isWaitingForSplinter() && store.count(owner) == 1, "No summon");
        var original = store.allByOwner(owner).getFirst();
        var remaining = before - 5 * MediaConstants.DUST_UNIT;
        test.assertTrue(impetus.getMedia() == remaining, "Wrong summon cost");
        block.acceptControlFlow(new CastingImage(), env, Direction.EAST, pos, caster.getBlockState(), level);
        test.assertTrue(store.count(owner) == 1 && impetus.getMedia() == remaining, "Waiting charged twice");
        test.runAfterDelay(4, () -> {
            test.assertTrue(store.count(owner) == 1, "Spell failed to renew");
            var renewed = store.allByOwner(owner).getFirst();
            test.assertTrue(!original.getId().equals(renewed.getId()) && renewed.getCastAtGameTime() > level.getGameTime()
                    && renewed.getPosition().equals(original.getPosition()), "Incorrect renewal");
            test.setBlock(START.west(), Blocks.REDSTONE_BLOCK);
            caster.tickServer(level);
            test.assertTrue(store.count(owner) == 0 && !caster.isWaitingForSplinter(), "Renewal survived redstone");
            test.assertTrue(impetus.getMedia() == remaining, "Renewal at anchor charged extra media");
            test.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void splinterCasterRedstone(GameTestHelper test) {
        var level = test.getLevel();
        test.setBlock(START, ManifestationBlocks.SPLINTER_CASTER_BLOCK);
        SplinterCasterBlockEntity caster = test.getBlockEntity(START);
        caster.setFocus(new ItemStack(HexItems.FOCUS.get()));
        caster.setWaitingForSplinter(true);
        var access = level.registryAccess();
        var saved = caster.saveWithoutMetadata(access);
        caster.popFocus();
        caster.loadWithComponents(saved, access);
        test.assertTrue(caster.hasFocus() && caster.isWaitingForSplinter(), "Lost caster state");
        test.setBlock(START.west(), Blocks.REDSTONE_BLOCK);
        caster.tickServer(level);
        test.assertTrue(!caster.isWaitingForSplinter(), "Redstone did not cancel waiting");
        test.assertBlockProperty(START, BlockCircleComponent.ENERGIZED, true);
        test.assertTrue(caster.popFocus().is(HexItems.FOCUS.get()), "Lost focus");
        caster.tickServer(level);
        test.assertBlockProperty(START, BlockCircleComponent.ENERGIZED, false);
        test.succeed();
    }
}
