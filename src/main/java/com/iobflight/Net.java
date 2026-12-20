package com.iobflight;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("iobelytraflight", "main"), () -> V, V::equals, V::equals);
    private static boolean done;

    public static synchronized void init() {
        if (done) return;
        done = true;
        CH.registerMessage(0, Emote.class, Emote::write, Emote::new, Emote::handle);
        CH.registerMessage(1, Level.class, Level::write, Level::new, Level::handle);
        CH.registerMessage(2, LedgerList.class, LedgerList::write, LedgerList::new, LedgerList::handle);
        CH.registerMessage(3, OpenLedger.class, OpenLedger::write, OpenLedger::new, OpenLedger::handle);
        CH.registerMessage(4, CallDragon.class, CallDragon::write, CallDragon::new, CallDragon::handle);
    }

    public static void sendLevel(ServerPlayer p, TamableAnimal d) {
        long left = Math.max(0L, FlightConfig.abilityCooldown() - (d.level.getGameTime() - d.getPersistentData().getLong("iobflight_ability")));
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Level(DragonLevels.level(d), DragonLevels.speedMilli(d), DragonBond.get(d),
                (int) left, FlightConfig.abilityCooldown(), DragonPersonality.of(d)));
    }

    /** client -> server: play emote 0 cheer, 1 roar, 2 wing flare */
    public static class Emote {
        final int id;
        public Emote(int id) { this.id = id; }
        public Emote(FriendlyByteBuf b) { this.id = b.readVarInt(); }
        void write(FriendlyByteBuf b) { b.writeVarInt(id); }

        void handle(Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context c = sup.get();
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p == null) return;
                Entity v = p.getVehicle();
                if (!(v instanceof TamableAnimal d) || !DragonLevels.isDragon(d) || !d.isOwnedBy(p)) return;
                String key = id == 0 ? "cheer" : id == 1 ? "roar" : id == 2 ? "flare" : "ability";
                if (DragonLevels.level(d) < FlightConfig.unlock(key)) return;
                long now = d.level.getGameTime();
                if (id == 3) {
                    if (now - d.getPersistentData().getLong("iobflight_ability") < FlightConfig.abilityCooldown()) {
                        p.displayClientMessage(new net.minecraft.network.chat.TextComponent("Ability recharging..."), true);
                        return;
                    }
                    if (DragonAbilities.use(p, d)) d.getPersistentData().putLong("iobflight_ability", now);
                    return;
                }
                if (now - d.getPersistentData().getLong("iobflight_emote") < 30L) return;
                d.getPersistentData().putLong("iobflight_emote", now);
                play(d, id);
            });
            c.setPacketHandled(true);
        }
    }

    static void play(TamableAnimal d, int id) {
        if (!(d.level instanceof ServerLevel sl)) return;
        double cx = d.getX(), cy = d.getY() + d.getBbHeight() * 0.6, cz = d.getZ();
        double yr = Math.toRadians(d.getYRot());
        double rx = -Math.cos(yr), rz = -Math.sin(yr);
        double w = d.getBbWidth() * 1.1;
        if (id == 0) {                                   // cheer
            sl.sendParticles(ParticleTypes.HEART, cx, cy + 0.6, cz, 10, w * 0.6, 0.4, w * 0.6, 0.02);
            sl.sendParticles(ParticleTypes.NOTE, cx, cy + 0.8, cz, 8, w * 0.6, 0.4, w * 0.6, 1.0);
            sl.playSound(null, cx, cy, cz, SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 1.6F);
        } else if (id == 1) {                            // roar
            for (int r = 1; r <= 3; r++)
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8.0;
                    sl.sendParticles(ParticleTypes.CLOUD, cx, cy, cz, 0, Math.cos(a) * 0.25 * r, 0.02, Math.sin(a) * 0.25 * r, 1.0);
                }
            sl.sendParticles(ParticleTypes.CRIT, cx, cy, cz, 25, 0.5, 0.5, 0.5, 0.4);
            sl.playSound(null, cx, cy, cz, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.NEUTRAL, 1.6F, 1.2F);
        } else {                                         // wing flare
            for (int side = -1; side <= 1; side += 2)
                for (int i = 1; i <= 6; i++)
                    sl.sendParticles(ParticleTypes.END_ROD, cx + rx * side * w * i * 0.5, cy + i * 0.12, cz + rz * side * w * i * 0.5,
                            2, 0.05, 0.05, 0.05, 0.01);
            sl.playSound(null, cx, cy, cz, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 1.5F, 0.9F);
        }
    }

    /** server -> client: level of the dragon the player is riding */
    public static class Level {
        final int level, speed, bond, abLeft, abMax;
        final String pers;
        public Level(int level, int speed, int bond, int abLeft, int abMax, String pers) {
            this.level = level; this.speed = speed; this.bond = bond; this.abLeft = abLeft; this.abMax = abMax; this.pers = pers;
        }
        public Level(FriendlyByteBuf b) {
            this.level = b.readVarInt(); this.speed = b.readVarInt(); this.bond = b.readVarInt();
            this.abLeft = b.readVarInt(); this.abMax = b.readVarInt(); this.pers = b.readUtf(32);
        }
        void write(FriendlyByteBuf b) {
            b.writeVarInt(level); b.writeVarInt(speed); b.writeVarInt(bond); b.writeVarInt(abLeft); b.writeVarInt(abMax); b.writeUtf(pers, 32);
        }
        void handle(Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context c = sup.get();
            c.enqueueWork(() -> {
                ClientState.level = level; ClientState.speedMilli = speed; ClientState.bond = bond;
                ClientState.abilityLeft = abLeft; ClientState.abilityMax = abMax; ClientState.personality = pers;
            });
            c.setPacketHandled(true);
        }
    }

    /** server -> client: the ledger contents; opens the screen */
    public static class LedgerList {
        final net.minecraft.nbt.CompoundTag data;
        public LedgerList(net.minecraft.nbt.CompoundTag d) { this.data = d; }
        public LedgerList(FriendlyByteBuf b) { this.data = b.readNbt(); }
        void write(FriendlyByteBuf b) { b.writeNbt(data); }
        void handle(Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context c = sup.get();
            c.enqueueWork(() -> ClientHooks.openLedger(data));
            c.setPacketHandled(true);
        }
    }

    /** client -> server: open the ledger by hotkey (needs a Dragon Ledger in the inventory) */
    public static class OpenLedger {
        public OpenLedger() {}
        public OpenLedger(FriendlyByteBuf b) {}
        void write(FriendlyByteBuf b) {}
        void handle(Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context c = sup.get();
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p == null) return;
                if (p.getAbilities().instabuild || p.getInventory().contains(new net.minecraft.world.item.ItemStack(ModItems.DRAGON_LEDGER.get())))
                    Ledger.send(p);
                else p.displayClientMessage(new net.minecraft.network.chat.TextComponent("You need a Dragon Ledger in your inventory."), true);
            });
            c.setPacketHandled(true);
        }
    }

    /** client -> server: bring one of my loaded dragons to me */
    public static class CallDragon {
        final java.util.UUID id;
        public CallDragon(java.util.UUID id) { this.id = id; }
        public CallDragon(FriendlyByteBuf b) { this.id = b.readUUID(); }
        void write(FriendlyByteBuf b) { b.writeUUID(id); }
        void handle(Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context c = sup.get();
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p == null) return;
                for (Entity e : p.getLevel().getAllEntities()) {
                    if (e.getUUID().equals(id) && e instanceof TamableAnimal d && d.isOwnedBy(p) && DragonLevels.isDragon(d)) {
                        d.setOrderedToSit(false);
                        d.getNavigation().stop();
                        d.teleportTo(p.getX(), p.getY(), p.getZ());
                        p.displayClientMessage(new net.minecraft.network.chat.TextComponent(d.getName().getString() + " flew to you!"), true);
                        return;
                    }
                }
                p.displayClientMessage(new net.minecraft.network.chat.TextComponent("That dragon isn't loaded here (same dimension, nearby chunks)."), true);
            });
            c.setPacketHandled(true);
        }
    }
}
