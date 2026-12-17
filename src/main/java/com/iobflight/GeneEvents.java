package com.iobflight;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.ChatFormatting;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Moves genes along the whole chain: parents -> egg entity -> (egg item) -> egg entity -> hatched dragon.
 *  - Isle of Berk posts Forge's BabyEntitySpawnEvent with the egg as the child, so that is where genes are inherited.
 *  - Hitting an egg drops it as an item and discards the entity; we copy its genes onto the item's NBT.
 *  - Placing that item creates a fresh egg entity; we hand the item's genes back to it.
 *  - IoB's hatch() adds the new dragon to the world BEFORE discarding the egg, so the dragon can read the egg's genes
 *    when it joins.
 *  - Anything without genes (wild spawns, old dragons, world-gen eggs) gets a random roll.
 */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public class GeneEvents {
    private record Pending(CompoundTag genes, long time, BlockPos pos) {}
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    @SubscribeEvent
    public static void onBaby(BabyEntitySpawnEvent e) {
        AgeableMob child = e.getChild();
        if (child == null || e.getParentA().level.isClientSide) return;
        if (!DragonLevels.isIoB(child) || !DragonGenes.isEggEntity(child)) return;
        if (!DragonLevels.isIoB(e.getParentA()) || !DragonLevels.isIoB(e.getParentB())) return;
        CompoundTag kid = DragonGenes.inherit(e.getParentA(), e.getParentB());
        kid.putString("parents", e.getParentA().getName().getString() + " x " + e.getParentB().getName().getString());
        child.getPersistentData().put(DragonGenes.KEY, kid);
    }

    /** Remember the genes on an egg item the moment a player tries to place it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlace(PlayerInteractEvent.RightClickBlock e) {
        if (e.getWorld().isClientSide) return;
        ItemStack s = e.getItemStack();
        if (!DragonGenes.isEggItem(s)) return;
        CompoundTag t = s.getTagElement(DragonGenes.KEY);
        if (t == null) return;
        PENDING.put(e.getPlayer().getUUID(), new Pending(t.copy(), e.getWorld().getGameTime(), e.getPos()));
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinWorldEvent e) {
        if (e.getWorld().isClientSide) return;
        Entity ent = e.getEntity();

        if (ent instanceof ItemEntity ie) {            // egg hit -> dropped as an item: keep its genes
            ItemStack stack = ie.getItem();
            if (DragonGenes.isEggItem(stack) && stack.getTagElement(DragonGenes.KEY) == null) {
                Entity egg = nearest(ie, DragonGenes::isEggEntity, 1.5D, true);
                if (egg != null) stack.getOrCreateTag().put(DragonGenes.KEY, DragonGenes.get(egg).copy());
            }
            return;
        }

        if (DragonGenes.isEggEntity(ent)) {            // egg entity appeared
            if (!DragonGenes.has(ent)) {
                CompoundTag g = takePending(ent);       // placed from an item?
                ent.getPersistentData().put(DragonGenes.KEY, g != null ? g : DragonGenes.roll());
            }
            return;
        }

        if (ent instanceof TamableAnimal t && DragonLevels.isIoB(t)) {   // a dragon appeared
            if (!DragonGenes.has(t)) {
                Entity egg = nearest(t, DragonGenes::isEggEntity, 1.0D, true);   // hatching: egg is still there
                t.getPersistentData().put(DragonGenes.KEY, egg != null ? DragonGenes.get(egg).copy() : DragonGenes.roll());
                if (egg != null) announceHatch(t);
            }
            DragonLevels.applyStats(t);
        }
    }

    private static CompoundTag takePending(Entity egg) {
        long now = egg.level.getGameTime();
        CompoundTag found = null;
        for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            Pending p = it.next().getValue();
            if (now - p.time() > 5L) { it.remove(); continue; }
            if (found == null && egg.blockPosition().distSqr(p.pos()) <= 25.0D) {
                found = p.genes();
                it.remove();
            }
        }
        return found;
    }

    private static Entity nearest(Entity around, java.util.function.Predicate<Entity> kind, double radius, boolean needGenes) {
        List<Entity> list = around.level.getEntitiesOfClass(Entity.class, around.getBoundingBox().inflate(radius),
                x -> x != around && kind.test(x) && (!needGenes || DragonGenes.has(x)));
        return list.stream().min(Comparator.comparingDouble(around::distanceToSqr)).orElse(null);
    }

    private static void announceHatch(TamableAnimal dragon) {
        Player p = dragon.level.getNearestPlayer(dragon, 24.0D);
        if (p != null) {
            p.displayClientMessage(new TextComponent("A " + dragon.getName().getString() + " hatched!  "
                    + DragonGenes.describe(dragon)).withStyle(ChatFormatting.AQUA), false);
        }
    }
}
