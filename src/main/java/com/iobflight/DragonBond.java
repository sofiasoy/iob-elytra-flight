package com.iobflight;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Bond between a rider and a dragon (0-100). Grows by riding together and feeding; tiers give small bonuses. */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public final class DragonBond {
    public static final String KEY = "iobelytraflight_bond";
    private static final String FED = "iobflight_fed";
    private static final String[] TIERS = {"Wary", "Friendly", "Loyal", "Soulbound"};
    private DragonBond() {}

    public static int get(net.minecraft.world.entity.Entity d) { return d.getPersistentData().getInt(KEY); }

    public static int tier(int bond) { return bond >= 80 ? 3 : bond >= 50 ? 2 : bond >= 25 ? 1 : 0; }
    public static int tier(net.minecraft.world.entity.Entity d) { return FlightConfig.bondEnabled() ? tier(get(d)) : 0; }
    public static String tierName(int bond) { return TIERS[tier(bond)]; }

    public static double speedFactor(net.minecraft.world.entity.Entity d) { return 1.0 + 0.02 * tier(d); }
    public static double damageFactor(net.minecraft.world.entity.Entity d) { return 1.0 + 0.03 * tier(d); }

    public static void add(TamableAnimal d, int amount) {
        if (!FlightConfig.bondEnabled() || amount <= 0) return;
        int old = get(d);
        if (old >= 100) return;
        if ("affectionate".equals(DragonPersonality.of(d))) amount = (int) Math.ceil(amount * 1.5);
        int now = Math.min(100, old + amount);
        d.getPersistentData().putInt(KEY, now);
        if (tier(now) > tier(old)) {
            if (d.getOwner() instanceof Player o)
                o.displayClientMessage(new TextComponent(d.getName().getString() + " is now " + tierName(now) + "! (+"
                        + (2 * tier(now)) + "% speed, +" + (3 * tier(now)) + "% damage)").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
            if (d.level instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.HEART, d.getX(), d.getY() + d.getBbHeight() * 0.8, d.getZ(), 14, d.getBbWidth() * 0.5, 0.5, d.getBbWidth() * 0.5, 0.02);
        }
    }

    /** Server tick, called from DragonLevels.onTick: time spent flying together builds the bond. */
    public static void tick(TamableAnimal d) {
        if (d.tickCount % 400 == 11 && d.getControllingPassenger() instanceof Player p && d.isOwnedBy(p)) add(d, 1);
    }

    @SubscribeEvent
    public static void onFeed(PlayerInteractEvent.EntityInteract e) {
        if (e.getPlayer().level.isClientSide || !(e.getTarget() instanceof TamableAnimal d) || !DragonLevels.isDragon(d)) return;
        ItemStack st = e.getItemStack();
        if (!d.isOwnedBy(e.getPlayer()) || !st.isEdible()) return;
        var food = st.getItem().getFoodProperties();
        if (food == null || !food.isMeat()) return;
        long now = d.level.getGameTime();
        if (now - d.getPersistentData().getLong(FED) < 600L) return;
        d.getPersistentData().putLong(FED, now);
        add(d, 3);
        if (d.level instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.HEART, d.getX(), d.getY() + d.getBbHeight() * 0.8, d.getZ(), 5, 0.4, 0.4, 0.4, 0.02);
    }
}
