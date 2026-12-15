package com.iobflight;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Shows an egg item's genes in its tooltip. */
@Mod.EventBusSubscriber(modid = "iobelytraflight", value = Dist.CLIENT)
public class ClientTooltips {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        ItemStack s = e.getItemStack();
        if (!DragonGenes.isEggItem(s)) return;
        CompoundTag t = s.getTagElement(DragonGenes.KEY);
        if (t == null) return;
        e.getToolTip().add(new TextComponent("Genes: " + DragonGenes.describe(t)).withStyle(ChatFormatting.AQUA));
    }
}
