package com.iobflight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Persistent record of every dragon a player owns (for the Dragon Ledger screen). */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public class Ledger extends SavedData {
    private static final String NAME = "iobelytraflight_ledger";
    private final Map<UUID, Map<UUID, CompoundTag>> byOwner = new HashMap<>();

    public static Ledger get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(Ledger::load, Ledger::new, NAME);
    }

    static Ledger load(CompoundTag t) {
        Ledger l = new Ledger();
        ListTag list = t.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            if (!e.hasUUID("owner") || !e.hasUUID("id")) continue;
            l.byOwner.computeIfAbsent(e.getUUID("owner"), k -> new HashMap<>()).put(e.getUUID("id"), e);
        }
        return l;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag list = new ListTag();
        for (Map<UUID, CompoundTag> m : byOwner.values()) list.addAll(m.values());
        t.put("entries", list);
        return t;
    }

    static CompoundTag snapshot(TamableAnimal d) {
        CompoundTag e = new CompoundTag();
        e.putUUID("id", d.getUUID());
        e.putUUID("owner", d.getOwnerUUID());
        ResourceLocation key = ForgeRegistries.ENTITIES.getKey(d.getType());
        e.putString("species", key == null ? "dragon" : key.getPath());
        e.putString("name", d.getName().getString());
        int lvl = DragonLevels.level(d);
        e.putInt("level", lvl);
        e.putInt("xp", DragonLevels.xpOf(d));
        e.putInt("need", DragonLevels.xpNeeded(lvl));
        e.putBoolean("alpha", DragonLevels.isAlpha(d));
        for (String g : DragonGenes.NAMES) e.putInt(g, DragonGenes.stat(d, g));
        e.putString("traits", String.join(",", DragonGenes.traits(d)));
        e.putString("gear", DragonGear.id(d));
        e.putString("line", DragonVariants.group(d));
        e.putString("personality", DragonPersonality.of(d));
        e.putInt("bond", DragonBond.get(d));
        e.putString("task", DragonTasks.label(DragonTasks.task(d)));
        e.putString("parents", DragonGenes.get(d).getString("parents"));
        e.putInt("x", d.getBlockX());
        e.putInt("y", d.getBlockY());
        e.putInt("z", d.getBlockZ());
        e.putString("dim", d.level.dimension().location().toString());
        return e;
    }

    public static void record(TamableAnimal d) {
        if (d.level.isClientSide || d.getOwnerUUID() == null || d.level.getServer() == null || !DragonLevels.isDragon(d)) return;
        Ledger l = get(d.level.getServer());
        l.byOwner.computeIfAbsent(d.getOwnerUUID(), k -> new HashMap<>()).put(d.getUUID(), snapshot(d));
        l.setDirty();
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntityLiving() instanceof TamableAnimal d) || d.level.isClientSide || d.getOwnerUUID() == null) return;
        if (!DragonLevels.isIoB(d) || d.level.getServer() == null) return;
        Ledger l = get(d.level.getServer());
        Map<UUID, CompoundTag> m = l.byOwner.get(d.getOwnerUUID());
        if (m != null && m.remove(d.getUUID()) != null) l.setDirty();
    }

    /** Refresh loaded dragons of this player, then send the list to the client. */
    public static void send(ServerPlayer sp) {
        for (Entity e : sp.getLevel().getAllEntities()) {
            if (e instanceof TamableAnimal d && DragonLevels.isDragon(d) && sp.getUUID().equals(d.getOwnerUUID())) record(d);
        }
        Ledger l = get(sp.server);
        List<CompoundTag> mine = new ArrayList<>(l.byOwner.getOrDefault(sp.getUUID(), Map.of()).values());
        mine.sort((a, b) -> Integer.compare(b.getInt("level"), a.getInt("level")));
        ListTag list = new ListTag();
        list.addAll(mine);
        CompoundTag root = new CompoundTag();
        root.put("list", list);
        root.putInt("alpha", FlightConfig.alphaLevel());
        Net.CH.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> sp), new Net.LedgerList(root));
    }
}
