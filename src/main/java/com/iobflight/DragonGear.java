package com.iobflight;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/** Saddle gear: right-click your dragon with a piece to equip it (one piece at a time, swapping returns the old one). */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public class DragonGear {
    public static final String KEY = "iobelytraflight_gear";
    public static final String[] IDS = {"swiftwing", "plated", "fangguard", "lifewell"};

    public static String id(Entity e) { return e.getPersistentData().getString(KEY); }

    public static String describe(String id) {
        return switch (id) {
            case "swiftwing" -> "Swiftwing Rig: +15% flight speed";
            case "plated" -> "Plated Harness: -15% damage taken";
            case "fangguard" -> "Fangguard Saddle: +15% damage dealt";
            case "lifewell" -> "Lifewell Pack: +20% max health";
            default -> "";
        };
    }

    public static class GearItem extends Item {
        public final String gear;
        public GearItem(String gear) {
            super(new Item.Properties().tab(CreativeModeTab.TAB_MISC).stacksTo(1).rarity(Rarity.RARE));
            this.gear = gear;
        }
        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            tip.add(new TextComponent(describe(gear)).withStyle(ChatFormatting.GRAY));
            tip.add(new TextComponent("Right-click your dragon to equip").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static ItemStack stackFor(String id) {
        return switch (id) {
            case "swiftwing" -> new ItemStack(ModItems.GEAR_SWIFTWING.get());
            case "plated" -> new ItemStack(ModItems.GEAR_PLATED.get());
            case "fangguard" -> new ItemStack(ModItems.GEAR_FANGGUARD.get());
            case "lifewell" -> new ItemStack(ModItems.GEAR_LIFEWELL.get());
            default -> ItemStack.EMPTY;
        };
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.EntityInteract e) {
        ItemStack st = e.getItemStack();
        if (!(st.getItem() instanceof GearItem gi)) return;
        if (!(e.getTarget() instanceof TamableAnimal d) || !DragonLevels.isDragon(d)) return;
        Player p = e.getPlayer();
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(p.level.isClientSide));
        if (p.level.isClientSide) return;
        if (!d.isOwnedBy(p)) {
            p.displayClientMessage(new TextComponent("That isn't your dragon."), true);
            return;
        }
        String old = id(d);
        d.getPersistentData().putString(KEY, gi.gear);
        if (!old.isEmpty()) {
            ItemStack back = stackFor(old);
            if (!back.isEmpty() && !p.getInventory().add(back)) p.drop(back, false);
        }
        if (!p.getAbilities().instabuild) st.shrink(1);
        DragonLevels.applyStats(d);
        Ledger.record(d);
        p.displayClientMessage(new TextComponent(d.getName().getString() + " equipped: " + describe(gi.gear)).withStyle(ChatFormatting.AQUA), true);
    }
}
