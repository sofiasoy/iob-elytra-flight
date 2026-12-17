package com.iobflight;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Dragon tasks. Right-click your dragon with the Task Whistle to cycle its task; tasks only run while it is sitting.
 *  - train_*: slowly raises one gene (up to trainCap), then just gives XP
 *  - guard:   zaps hostile mobs near the dragon (kills give XP as usual)
 *  - forage:  now and then drops useful loot
 */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public class DragonTasks {
    public static final String KEY = "iobelytraflight_task";
    public static final String[] TASKS = {"", "train_speed", "train_fire", "train_vit", "train_res", "guard", "forage"};
    private static final Random RNG = new Random();

    public static String task(net.minecraft.world.entity.Entity e) { return e.getPersistentData().getString(KEY); }

    public static String label(String t) {
        return switch (t) {
            case "train_speed" -> "Training: Speed";
            case "train_fire" -> "Training: Fire Power";
            case "train_vit" -> "Training: Vitality";
            case "train_res" -> "Training: Resilience";
            case "guard" -> "Guard duty";
            case "forage" -> "Foraging";
            default -> "No task";
        };
    }

    public static class WhistleItem extends Item {
        public WhistleItem() { super(new Item.Properties().tab(CreativeModeTab.TAB_MISC).stacksTo(1)); }
        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
            tip.add(new TextComponent("Right-click your dragon to cycle its task.").withStyle(ChatFormatting.GRAY));
            tip.add(new TextComponent("Tasks run while the dragon is sitting.").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @SubscribeEvent
    public static void onWhistle(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getItemStack().getItem() instanceof WhistleItem)) return;
        if (!(e.getTarget() instanceof TamableAnimal d) || !DragonLevels.isDragon(d)) return;
        Player p = e.getPlayer();
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(p.level.isClientSide));
        if (p.level.isClientSide) return;
        if (!d.isOwnedBy(p)) { p.displayClientMessage(new TextComponent("That isn't your dragon."), true); return; }
        String cur = task(d);
        int i = 0;
        for (int k = 0; k < TASKS.length; k++) if (TASKS[k].equals(cur)) i = k;
        String next = TASKS[(i + 1) % TASKS.length];
        d.getPersistentData().putString(KEY, next);
        CompoundTag c = d.getPersistentData().getCompound("iobelytraflight_taskdata");
        c.putInt("progress", 0);
        d.getPersistentData().put("iobelytraflight_taskdata", c);
        Ledger.record(d);
        p.displayClientMessage(new TextComponent(d.getName().getString() + ": " + label(next)
                + (next.isEmpty() || d.isOrderedToSit() ? "" : "  (tell it to sit to start)")).withStyle(ChatFormatting.GREEN), true);
    }

    /** Called every tick for every tamed IoB dragon (server side). Cheap early-outs first. */
    public static void tick(TamableAnimal d) {
        if (d.tickCount % 20 != 11 || !d.isOrderedToSit()) return;
        String t = task(d);
        if (t.isEmpty() || !(d.level instanceof ServerLevel sl)) return;
        CompoundTag data = d.getPersistentData().getCompound("iobelytraflight_taskdata");
        int prog = data.getInt("progress") + 1;                  // one step per second
        if (t.startsWith("train_")) {
            if (prog >= FlightConfig.trainSeconds()) {
                prog = 0;
                String gene = t.substring(6);
                int cur = DragonGenes.stat(d, gene);
                if (cur < FlightConfig.trainCap()) {
                    CompoundTag g = DragonGenes.has(d) ? DragonGenes.get(d) : DragonGenes.roll();
                    g.putInt(gene, cur + 1);
                    d.getPersistentData().put(DragonGenes.KEY, g);
                    DragonLevels.applyStats(d);
                    tell(d, d.getName().getString() + " trained hard: " + gene + " is now " + (cur + 1) + "!");
                } else {
                    tell(d, d.getName().getString() + " has trained as far as it can. (+XP)");
                }
                DragonLevels.addXp(d, 15);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, d.getX(), d.getY() + d.getBbHeight(), d.getZ(), 12, 0.5, 0.4, 0.5, 0.0);
                Ledger.record(d);
            }
        } else if (t.equals("guard")) {
            prog = 0;
            if (d.tickCount % 60 == 11) {
                List<LivingEntity> foes = sl.getEntitiesOfClass(LivingEntity.class, new AABB(d.blockPosition()).inflate(12.0),
                        x -> x instanceof Enemy && x.isAlive());
                LivingEntity near = foes.stream().min(Comparator.comparingDouble(d::distanceToSqr)).orElse(null);
                if (near != null) {
                    near.hurt(DamageSource.mobAttack(d), 4.0F);
                    sl.sendParticles(ParticleTypes.CRIT, near.getX(), near.getY() + near.getBbHeight() * 0.5, near.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, d.getX(), d.getY() + d.getBbHeight() * 0.7, d.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
                }
            }
        } else if (t.equals("forage")) {
            if (prog >= FlightConfig.forageSeconds()) {
                prog = 0;
                int n = 1 + DragonLevels.level(d) / 10;
                ItemLike[] loot = {Items.COD, Items.SALMON, Items.FEATHER, Items.BONE, Items.IRON_NUGGET, Items.LAPIS_LAZULI, Items.SWEET_BERRIES, Items.EMERALD};
                ItemLike pick = loot[RNG.nextInt(loot.length)];
                int count = pick == Items.EMERALD ? 1 : n + RNG.nextInt(2);
                sl.addFreshEntity(new ItemEntity(sl, d.getX(), d.getY() + 0.5, d.getZ(), new ItemStack(pick, count)));
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, d.getX(), d.getY() + d.getBbHeight(), d.getZ(), 8, 0.5, 0.4, 0.5, 0.0);
                tell(d, d.getName().getString() + " found something!");
            }
        }
        data.putInt("progress", prog);
        d.getPersistentData().put("iobelytraflight_taskdata", data);
    }

    private static void tell(TamableAnimal d, String msg) {
        if (d.getOwner() instanceof Player p) p.displayClientMessage(new TextComponent(msg).withStyle(ChatFormatting.GREEN), true);
    }
}
