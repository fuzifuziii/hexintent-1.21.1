package com.bluup.manifestation.server.block

import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.item.IotaHolderItem
import com.bluup.manifestation.server.MenuHexReader
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState

class IntentProjectorItem(block: Block, properties: Properties) : BlockItem(block, properties), IotaHolderItem {

    override fun writeable(stack: ItemStack): Boolean = true

    override fun canWrite(stack: ItemStack, iota: Iota?): Boolean {
        return iota == null || MenuHexReader.read(iota) is MenuHexReader.Menu
    }

    override fun writeDatum(stack: ItemStack, iota: Iota?) {
        val component = at.petrak.hexcasting.common.lib.HexDataComponents.IOTA_HOLDER_IOTA.get()
        if (iota == null) stack.remove(component) else stack.set(component, iota)
    }

    override fun appendHoverText(stack: ItemStack, level: net.minecraft.world.item.Item.TooltipContext, lines: MutableList<Component>, flag: TooltipFlag) {
        super.appendHoverText(stack, level, lines, flag)
        IotaHolderItem.appendHoverText(this, stack, lines, flag)
    }

    override fun updateCustomBlockEntityTag(
        pos: BlockPos,
        level: Level,
        player: Player?,
        stack: ItemStack,
        state: BlockState
    ): Boolean {
        val updated = super.updateCustomBlockEntityTag(pos, level, player, stack, state)
        val hex = (level as? ServerLevel)?.let { readIota(stack) } ?: return updated
        val menu = MenuHexReader.read(hex) as? MenuHexReader.Menu ?: return updated
        val projector = level.getBlockEntity(pos) as? IntentProjectorBlockEntity ?: return updated
        projector.install(menu)
        return true
    }

}
