package com.iobflight;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "iobelytraflight");
    public static final RegistryObject<Item> DRAGON_XP_BOTTLE = ITEMS.register("dragon_xp_bottle", DragonXpBottle::new);
    public static final RegistryObject<Item> DRAGON_LEDGER = ITEMS.register("dragon_ledger", DragonLedgerItem::new);
    private ModItems() {}
}
