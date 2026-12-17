package com.iobflight;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "iobelytraflight");
    public static final RegistryObject<Item> DRAGON_XP_BOTTLE = ITEMS.register("dragon_xp_bottle", DragonXpBottle::new);
    public static final RegistryObject<Item> DRAGON_LEDGER = ITEMS.register("dragon_ledger", DragonLedgerItem::new);
    public static final RegistryObject<Item> TASK_WHISTLE = ITEMS.register("task_whistle", DragonTasks.WhistleItem::new);
    public static final RegistryObject<Item> GEAR_SWIFTWING = ITEMS.register("swiftwing_rig", () -> new DragonGear.GearItem("swiftwing"));
    public static final RegistryObject<Item> GEAR_PLATED = ITEMS.register("plated_harness", () -> new DragonGear.GearItem("plated"));
    public static final RegistryObject<Item> GEAR_FANGGUARD = ITEMS.register("fangguard_saddle", () -> new DragonGear.GearItem("fangguard"));
    public static final RegistryObject<Item> GEAR_LIFEWELL = ITEMS.register("lifewell_pack", () -> new DragonGear.GearItem("lifewell"));
    private ModItems() {}
}
