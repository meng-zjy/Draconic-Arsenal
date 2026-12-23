package dev.draconicarsenal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Dedicated channel fuel, intentionally excluded from other GWR items' generic projectile pool. */
final class RaevyxCell extends Item {
    RaevyxCell() {
        super(new Properties().rarity(Rarity.UNCOMMON));
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.draconic_arsenal.raevyx_cell.desc", StormFlow.CELL / 20)
                .withStyle(ChatFormatting.GRAY));
    }
}
