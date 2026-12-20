package com.iobflight;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;

/**
 * Level + Alpha system for Isle of Berk dragons. Entirely server-side (no packets, no client code):
 * data is stored in the dragon's persistent NBT, stats via an attribute modifier and a damage multiplier,
 * and feedback via action-bar / chat messages and particles.
 */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public class DragonLevels {
    private static final String TAG = "iobelytraflight";
    private static final UUID HP_ID = UUID.fromString("5d3c7f0e-6a1b-4f0a-9c55-2b1e8d7a4c11");

    private static final ClassValue<Boolean> IOB_CHAIN = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null; c = c.getSuperclass())
                if (c.getName().equals("com.GACMD.isleofberk.entity.base.dragon.ADragonBase")) return Boolean.TRUE;
            return Boolean.FALSE;
        }
    };

    // ------------------------------------------------------------------ data helpers
    /** An Isle of Berk entity (any), by registry namespace, so we don't need IoB on the compile classpath. */
    public static boolean isIoB(Entity e) {
        if (e == null) return false;
        ResourceLocation key = ForgeRegistries.ENTITIES.getKey(e.getType());
        if (key != null && "isleofberk".equals(key.getNamespace())) return true;
        return IOB_CHAIN.get(e.getClass());      // addon dragons that extend Isle of Berk's base class
    }

    /** A tamed Isle of Berk dragon. */
    public static boolean isDragon(Entity e) {
        return e instanceof TamableAnimal t && t.isTame() && isIoB(e);
    }

    public static int level(Entity e) {
        return Math.max(1, e.getPersistentData().getCompound(TAG).getInt("level"));
    }

    public static int xpOf(Entity e) { return xp(e); }

    private static int xp(Entity e) {
        return e.getPersistentData().getCompound(TAG).getInt("xp");
    }

    public static int xpNeeded(int level) {
        return 40 + 10 * level;
    }

    public static boolean isAlpha(Entity e) {
        return level(e) >= FlightConfig.alphaLevel();
    }

    private static void store(Entity e, int level, int xp) {
        CompoundTag t = e.getPersistentData().getCompound(TAG);
        t.putInt("level", level);
        t.putInt("xp", xp);
        e.getPersistentData().put(TAG, t);
    }

    // ------------------------------------------------------------------ stats
    public static void applyStats(TamableAnimal d) {
        AttributeInstance hp = d.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        hp.removeModifier(HP_ID);
        int lvl = level(d);
        double amount = FlightConfig.hpPerLevel() * (lvl - 1) + (isAlpha(d) ? FlightConfig.alphaHp() : 0.0)
                + (DragonGenes.factor(d, "vit") - 1.0) + ("lifewell".equals(DragonGear.id(d)) ? 0.2 : 0.0);
        if (amount != 0.0) {
            hp.addPermanentModifier(new AttributeModifier(HP_ID, "iobelytraflight level", amount,
                    AttributeModifier.Operation.MULTIPLY_BASE));
        }
    }

    /** Everything that scales flight speed, x1000 (synced to the riding client, which simulates the flight). */
    public static int speedMilli(Entity d) {
        double f = DragonGenes.factor(d, "speed");
        long t = d.level.getDayTime() % 24000L;
        if (DragonGenes.hasTrait(d, "nightstalker") && t >= 13000L && t < 23000L) f *= 1.25;
        if (DragonGenes.hasTrait(d, "gale")) f *= 1.10;
        if ("galechaser".equals(DragonVariants.group(d))) f *= 1.10;
        if ("swiftwing".equals(DragonGear.id(d))) f *= 1.15;
        if ("playful".equals(DragonPersonality.of(d))) f *= 1.05;
        f *= DragonBond.speedFactor(d);
        return (int) Math.round(f * 1000.0);
    }

    public static double damageMultiplier(Entity d) {
        return (1.0 + FlightConfig.dmgPerLevel() * (level(d) - 1) + (isAlpha(d) ? FlightConfig.alphaDmg() : 0.0))
                * DragonGenes.factor(d, "fire")
                * ("fangguard".equals(DragonGear.id(d)) ? 1.15 : 1.0)
                * DragonBond.damageFactor(d)
                * ("brave".equals(DragonPersonality.of(d)) ? 1.05 : "grumpy".equals(DragonPersonality.of(d)) ? 1.08 : 1.0)
                * (DragonGenes.hasTrait(d, "berserker") && d instanceof LivingEntity le && le.getHealth() < le.getMaxHealth() * 0.5F ? 1.15 : 1.0);
    }

    // ------------------------------------------------------------------ xp
    public static void addXp(TamableAnimal d, double amount) {
        int max = FlightConfig.alphaLevel();
        int level = level(d);
        if (level >= max) return;
        int gain = (int) Math.max(1L, Math.round(amount * FlightConfig.xpMult() * ("curious".equals(DragonPersonality.of(d)) ? 1.10 : 1.0)));
        if (FlightConfig.xpMult() <= 0.0) return;
        int xp = xp(d) + gain;
        boolean leveled = false;
        while (level < max && xp >= xpNeeded(level)) {
            xp -= xpNeeded(level);
            level++;
            leveled = true;
        }
        if (level >= max) xp = 0;
        store(d, level, xp);
        if (leveled) {
            onLevelUp(d, level);
        } else {
            long now = d.level.getGameTime();
            CompoundTag t = d.getPersistentData().getCompound(TAG);
            if (now - t.getLong("lastMsg") >= 20L) {
                t.putLong("lastMsg", now);
                d.getPersistentData().put(TAG, t);
                notifyRiders(d, status(d), true);
            }
        }
    }

    private static String status(TamableAnimal d) {
        int lvl = level(d);
        if (lvl >= FlightConfig.alphaLevel()) return d.getName().getString() + "  -  ALPHA";
        return d.getName().getString() + "  -  Lv " + lvl + "  (" + xp(d) + "/" + xpNeeded(lvl) + " XP)";
    }

    private static void notifyRiders(TamableAnimal d, String text, boolean actionBar) {
        TextComponent c = new TextComponent(text);
        c.withStyle(ChatFormatting.GOLD);
        LivingEntity owner = d.getOwner();
        if (owner instanceof Player p) p.displayClientMessage(c, actionBar);
        Entity rider = d.getControllingPassenger();
        if (rider instanceof Player p && p != owner) p.displayClientMessage(c, actionBar);
    }

    private static void onLevelUp(TamableAnimal d, int level) {
        applyStats(d);
        Ledger.record(d);
        d.setHealth(d.getMaxHealth());
        boolean alpha = level >= FlightConfig.alphaLevel();
        if (d.level instanceof ServerLevel sl) {
            sl.sendParticles(alpha ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.TOTEM_OF_UNDYING,
                    d.getX(), d.getY() + d.getBbHeight() * 0.5, d.getZ(), alpha ? 80 : 30,
                    d.getBbWidth() * 0.6, d.getBbHeight() * 0.5, d.getBbWidth() * 0.6, 0.1);
            sl.playSound(null, d.getX(), d.getY(), d.getZ(),
                    alpha ? SoundEvents.ENDER_DRAGON_GROWL : SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL,
                    alpha ? 1.5F : 1.0F, 1.0F);
        }
        notifyRiders(d, alpha
                ? d.getName().getString() + " has ascended to its ALPHA form!"
                : d.getName().getString() + " reached level " + level + "!", false);
    }

    // ------------------------------------------------------------------ who dealt the damage?
    /** The dragon responsible for a damage source: the dragon itself, or its rider via an IoB projectile (breath). */
    private static TamableAnimal responsibleDragon(DamageSource source) {
        Entity attacker = source.getEntity();
        if (isDragon(attacker)) return (TamableAnimal) attacker;
        if (attacker instanceof Player p && p.getVehicle() != null && isDragon(p.getVehicle())
                && isIoB(source.getDirectEntity())) {
            return (TamableAnimal) p.getVehicle();
        }
        return null;
    }

    // ------------------------------------------------------------------ events
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntityLiving().level.isClientSide) return;
        if (isDragon(e.getEntityLiving())) {                       // resilience gene: damage taken
            if ((DragonGenes.hasTrait(e.getEntityLiving(), "stormborn") || "shatteredspark".equals(DragonVariants.group(e.getEntityLiving()))) && e.getSource() == DamageSource.LIGHTNING_BOLT) {
                e.setCanceled(true);
                return;
            }
            double red = DragonGenes.factor(e.getEntityLiving(), "res");
            if (DragonGenes.hasTrait(e.getEntityLiving(), "ironhide")) red /= 0.9;
            if ("plated".equals(DragonGear.id(e.getEntityLiving()))) red /= 0.85;
            e.setAmount((float) (e.getAmount() / red));
        }
        TamableAnimal d = responsibleDragon(e.getSource());
        if (d == null || e.getEntityLiving() == d.getOwner()) return;
        e.setAmount((float) (e.getAmount() * damageMultiplier(d)));
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        LivingEntity victim = e.getEntityLiving();
        if (victim.level.isClientSide || isDragon(victim) || victim instanceof Player) return;
        TamableAnimal d = responsibleDragon(e.getSource());
        if (d == null) return;
        double xp = victim.getMaxHealth() * (victim instanceof Enemy ? 1.0 : 0.25);
        addXp(d, xp);
    }

    @SubscribeEvent
    public static void onMount(EntityMountEvent e) {
        if (e.getWorldObj().isClientSide || !e.isMounting()) return;
        if (e.getEntityMounting() instanceof Player p && isDragon(e.getEntityBeingMounted())) {
            TamableAnimal d = (TamableAnimal) e.getEntityBeingMounted();
            p.displayClientMessage(new TextComponent(status(d) + "   |   " + DragonGenes.describe(d)).withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** Flight XP + Alpha aura. Runs for every living entity, so bail out fast. */
    @SubscribeEvent
    public static void onTick(LivingEvent.LivingUpdateEvent e) {
        if (!(e.getEntityLiving() instanceof TamableAnimal d) || d.level.isClientSide) return;
        if (!isDragon(d)) return;
        if (d.tickCount % 200 == 7) Ledger.record(d);
        DragonTasks.tick(d);
        DragonPersonality.tick(d);
        DragonBond.tick(d);
        if (d.tickCount % 10 == 0 && d.getControllingPassenger() instanceof net.minecraft.server.level.ServerPlayer sp) Net.sendLevel(sp, d);

        if (d.tickCount % 6 == 0 && FlightConfig.alphaAura() && isAlpha(d) && d.level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, d.getX(), d.getY() + d.getBbHeight() * 0.5, d.getZ(), 2,
                    d.getBbWidth() * 0.5, d.getBbHeight() * 0.35, d.getBbWidth() * 0.5, 0.01);
        }

        if (d.getControllingPassenger() instanceof Player && !d.isOnGround() && !d.isInWater()) {
            double dx = d.getX() - d.xo, dy = d.getY() - d.yo, dz = d.getZ() - d.zo;
            if (dx * dx + dy * dy + dz * dz > 0.36) {          // faster than ~0.6 blocks/tick
                CompoundTag t = d.getPersistentData().getCompound(TAG);
                int air = t.getInt("airTicks") + 1;
                if (air >= 100) {                                // 5 seconds of real flight = 1 XP
                    air = 0;
                    t.putInt("airTicks", air);
                    d.getPersistentData().put(TAG, t);
                    addXp(d, 1.0);
                } else {
                    t.putInt("airTicks", air);
                    d.getPersistentData().put(TAG, t);
                }
            }
        }
    }

    // ------------------------------------------------------------------ /iobflight setlevel <n>  (for testing)
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> root =
                Commands.literal("iobflight").requires(src -> !FlightConfig.commandsNeedOp() || src.hasPermission(2));
        root.then(Commands.literal("stats").executes(ctx -> {
            Player p = ctx.getSource().getPlayerOrException();
            Entity v = p.getVehicle();
            if (!isDragon(v)) {
                ctx.getSource().sendFailure(new TextComponent("Ride one of your tamed Isle of Berk dragons first."));
                return 0;
            }
            ctx.getSource().sendSuccess(new TextComponent(status((TamableAnimal) v) + "\n"
                    + DragonGenes.describeDetailed(v)), false);
            return 1;
        }));
        for (String gene : DragonGenes.NAMES) {
            root.then(Commands.literal("setgene").then(Commands.literal(gene)
                    .then(Commands.argument("value", IntegerArgumentType.integer(1, DragonGenes.MAX)).executes(ctx -> {
                        Player p = ctx.getSource().getPlayerOrException();
                        Entity v = p.getVehicle();
                        if (!isDragon(v)) {
                            ctx.getSource().sendFailure(new TextComponent("Ride one of your tamed Isle of Berk dragons first."));
                            return 0;
                        }
                        CompoundTag g = DragonGenes.has(v) ? DragonGenes.get(v) : DragonGenes.roll();
                        g.putInt(gene, IntegerArgumentType.getInteger(ctx, "value"));
                        v.getPersistentData().put(DragonGenes.KEY, g);
                        applyStats((TamableAnimal) v);
                        if (p instanceof net.minecraft.server.level.ServerPlayer sp2) Net.sendLevel(sp2, (TamableAnimal) v);
                        ctx.getSource().sendSuccess(new TextComponent(DragonGenes.describe(v)), false);
                        return 1;
                    }))));
        }
        e.getDispatcher().register(root
                .then(Commands.literal("setlevel")
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 200))
                                .executes(ctx -> {
                                    Player p = ctx.getSource().getPlayerOrException();
                                    Entity v = p.getVehicle();
                                    if (!isDragon(v)) {
                                        ctx.getSource().sendFailure(new TextComponent("Ride one of your tamed Isle of Berk dragons first."));
                                        return 0;
                                    }
                                    TamableAnimal d = (TamableAnimal) v;
                                    int lvl = Math.min(IntegerArgumentType.getInteger(ctx, "level"), FlightConfig.alphaLevel());
                                    store(d, lvl, 0);
                                    onLevelUp(d, lvl);
                                    return 1;
                                }))));
    }
}
