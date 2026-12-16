package com.iobflight;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/** Right-click your tamed Isle of Berk dragon with it to feed it experience. */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public class DragonXpBottle extends Item {
    public DragonXpBottle() {
        super(new Item.Properties().tab(net.minecraft.world.item.CreativeModeTab.TAB_MISC).stacksTo(16).rarity(Rarity.UNCOMMON)
                .craftRemainder(Items.GLASS_BOTTLE));
    }

    @Override public boolean isFoil(ItemStack s) { return true; }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
        tip.add(new TextComponent("Right-click your dragon to give it " + FlightConfig.bottleXp() + " XP").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.EntityInteract e) {
        ItemStack st = e.getItemStack();
        if (!(st.getItem() instanceof DragonXpBottle)) return;
        if (!(e.getTarget() instanceof TamableAnimal d) || !DragonLevels.isDragon(d)) return;
        Player p = e.getPlayer();
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(p.level.isClientSide));
        if (p.level.isClientSide) return;
        if (!d.isOwnedBy(p)) {
            p.displayClientMessage(new TextComponent("That isn't your dragon."), true);
            return;
        }
        if (DragonLevels.isAlpha(d)) {
            p.displayClientMessage(new TextComponent(d.getName().getString() + " is already an Alpha!").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        DragonLevels.addXp(d, FlightConfig.bottleXp());
        if (!p.getAbilities().instabuild) {
            st.shrink(1);
            if (!p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) p.drop(new ItemStack(Items.GLASS_BOTTLE), false);
        }
        if (d.level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ENCHANT, d.getX(), d.getY() + d.getBbHeight() * 0.7, d.getZ(), 30, d.getBbWidth() * 0.5, 0.6, d.getBbWidth() * 0.5, 0.5);
            sl.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.GENERIC_DRINK, SoundSource.NEUTRAL, 1.0F, 1.0F);
            sl.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 1.0F, 1.2F);
        }
    }
}
