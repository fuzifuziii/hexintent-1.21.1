package com.bluup.manifestation;

import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.common.lib.HexItems;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import com.bluup.manifestation.common.HexData;
import com.bluup.manifestation.common.ItemData;
import com.bluup.manifestation.common.equation.EquationParticleConfig;
import com.bluup.manifestation.server.block.EquationSynthBlockEntity;
import com.bluup.manifestation.server.block.IntentProjectorBlockEntity;
import com.bluup.manifestation.server.block.ManifestationBlocks;
import com.bluup.manifestation.server.block.MindVaultBlockEntity;
import com.bluup.manifestation.server.iota.*;
import com.bluup.manifestation.server.item.ManifestationItems;
import com.bluup.manifestation.server.item.MemoryCrystalData;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("minecraft")
@PrefixGameTestTemplate(false)
public final class PortGameTests {
    private static final String EMPTY = "bastion/treasure/extensions/empty";

    @GameTest(template = EMPTY)
    public static void equationFocus(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, ManifestationBlocks.EQUATION_SYNTH_BLOCK);
        EquationSynthBlockEntity synth = test.getBlockEntity(pos);
        var config = new EquationParticleConfig("cos(t)", "u", "sin(t)", 0, 6.28, -1, 1, true, 256).normalized();
        synth.setFocus(new ItemStack(HexItems.FOCUS.get()));
        test.assertTrue(test.getBlockEntity(pos) == synth && synth.hasFocus(), "Synth lost focus on state update");
        var error = synth.writeEquation(config, "rotate", 1.5, 120);
        test.assertTrue(error == null, "Write equation: " + error);
        test.assertTrue(test.getBlockEntity(pos) == synth && synth.hasPreviewEquation(), "Synth lost preview on state update");
        var access = test.getLevel().registryAccess();
        var focus = ItemStack.parse(access, synth.popFocus().save(access)).orElseThrow();
        test.assertTrue(!synth.hasPreviewEquation(), "Preview retained after focus removal");
        synth.setFocus(focus);
        test.assertTrue(config.equals(synth.getPreviewEquation()), "Lost equation parameters");
        test.assertTrue(synth.getAnimationSpeed() == 1.5 && synth.getCloudDurationTicks() == 120, "Lost animation settings");
        test.succeed();
    }

    @GameTest(template = EMPTY)
    public static void mindVaultDropAndPlace(GameTestHelper test) {
        var level = test.getLevel();
        var pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, ManifestationBlocks.MIND_VAULT_BLOCK);
        MindVaultBlockEntity vault = test.getBlockEntity(pos);
        var villager = EntityType.VILLAGER.create(level);
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.LIBRARIAN).setLevel(2));
        test.assertTrue(vault.tryStore(villager) == MindVaultBlockEntity.StoreResult.STORED, "Store librarian");
        test.assertTrue(vault.claimForFlay(level.getGameTime()), "Claim stored mind");
        var drops = Block.getDrops(vault.getBlockState(), level, vault.getBlockPos(), vault);
        test.assertTrue(drops.size() == 1, "Missing vault drop");
        test.setBlock(pos, Blocks.AIR);
        test.setBlock(pos.below(), Blocks.STONE);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, drops.getFirst());
        var floor = test.absolutePos(pos.below());
        var hit = new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false);
        drops.getFirst().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        MindVaultBlockEntity restored = test.getBlockEntity(pos);
        test.assertTrue(restored.occupiedSlotCount() == 1 && restored.lockedVillagerLevel() == 2
                && "minecraft:librarian".equals(restored.lockedProfessionIdString()), "Lost vault profile");
        test.assertTrue(!restored.claimForFlay(level.getGameTime()), "Lost vault cooldown");
        test.succeed();
    }

    @GameTest(template = EMPTY)
    public static void intentCodecs(GameTestHelper test) {
        var level = test.getLevel();
        var label = new DoubleIota(2.5);
        List<Iota> options = List.of(label, new MemoryIota("AbcDef"));
        var button = new UiButtonIota(label, options, true);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            for (var iota : List.of(new PresenceIntentIota(new Vec3(1, 2, 3), new Vec3(0, 0, 1), "minecraft:overworld"),
                    button, new UiIdentifiedIota(label, button), new UiInputIota(label),
                    new UiNumericInputIota(label, 1.5), new UiCheckboxIota(label, true), new UiSectionIota(label),
                    new UiSliderIota(label, -1, 5, 0.5), new UiSelectListIota(label, options, 3, true),
                    new UiDropdownIota(label, options, 1))) {
                var restored = HexData.deserialize(HexData.serialize(iota), level);
                test.assertTrue(Iota.tolerates(iota, restored), "NBT: " + iota.getClass());
                IotaType.TYPED_STREAM_CODEC.encode(buffer, iota);
                var decoded = IotaType.TYPED_STREAM_CODEC.decode(buffer);
                test.assertTrue(!buffer.isReadable() && Iota.tolerates(iota, decoded), "Stream: " + iota.getClass());
            }
        } finally {
            buffer.release();
        }
        test.succeed();
    }

    @GameTest(template = EMPTY)
    public static void crystalImprint(GameTestHelper test) {
        var level = test.getLevel();
        var crystal = new ItemStack(ManifestationItems.MEMORY_CRYSTAL);
        var id = MemoryCrystalData.ensureMemoryId(crystal);
        var value = new MemoryIota(id);
        MemoryCrystalData.writeStoredIota(crystal, value);
        var staff = new ItemStack(ManifestationItems.LIGHT_STAFF);
        var input = CraftingInput.of(2, 1, List.of(crystal, staff));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var output = recipe.value().assemble(input, level.registryAccess());
        var saved = output.save(level.registryAccess());
        var restored = ItemStack.parse(level.registryAccess(), saved).orElseThrow();
        test.assertTrue(restored.is(staff.getItem()) && id.equals(MemoryCrystalData.getMemoryId(restored)), "Imprint ID");
        test.assertTrue(Iota.tolerates(value, MemoryCrystalData.readStoredIota(restored, level)), "Imprint iota");
        test.assertTrue(!MemoryCrystalData.hasMemoryData(staff), "Crafting changed input staff");
        test.succeed();
    }

    @GameTest(template = EMPTY)
    public static void staffRecharge(GameTestHelper test) {
        var level = test.getLevel();
        var stack = new ItemStack(ManifestationItems.LIGHT_STAFF);
        var holder = IXplatAbstractions.INSTANCE.findMediaHolder(stack);
        test.assertTrue(holder != null && holder.getMedia() > 0, "Staff media capability");
        long full = holder.getMedia();
        holder.setMedia(full - 1);
        test.assertTrue(holder.getMedia() == full - 1, "Staff discharge");
        ItemData.update(stack, tag -> tag.putLong("ManifestationStaffRechargeAnchorTick", level.getGameTime() - 600));
        stack.getItem().inventoryTick(stack, level, test.makeMockPlayer(GameType.SURVIVAL), 0, true);
        test.assertTrue(holder.getMedia() == full, "Staff did not recharge");
        test.succeed();
    }

    @GameTest(template = EMPTY)
    public static void projectorMedia(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, ManifestationBlocks.INTENT_PROJECTOR_BLOCK);
        IntentProjectorBlockEntity projector = test.getBlockEntity(pos);
        var dust = new ItemStack(HexItems.AMETHYST_DUST.get());
        var amount = projector.insertMedia(dust);
        test.assertTrue(amount > 0 && dust.isEmpty(), "Dust not consumed");
        test.assertTrue(projector.payMedia(amount, true) == 0 && projector.media() == amount, "Simulation spent media");
        var unlocker = new ItemStack(HexItems.CREATIVE_UNLOCKER.get());
        test.assertTrue(projector.acceptsMedia(unlocker), "Creative unlocker rejected");
        projector.insertMedia(unlocker);
        var access = test.getLevel().registryAccess();
        var copy = new IntentProjectorBlockEntity(projector.getBlockPos(), projector.getBlockState());
        copy.loadWithComponents(projector.saveWithoutMetadata(access), access);
        test.assertTrue(unlocker.isEmpty() && copy.hasInfiniteMedia(), "Infinite media not restored");
        test.succeed();
    }
}
