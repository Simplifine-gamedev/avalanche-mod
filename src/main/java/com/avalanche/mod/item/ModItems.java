package com.avalanche.mod.item;

import com.avalanche.mod.AvalancheMod;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public class ModItems {
    public static final EngineBreakerItem ENGINE_BREAKER = registerItem("engine_breaker",
            new EngineBreakerItem(new Item.Settings()
                    .maxCount(1)
                    .rarity(Rarity.EPIC)));

    private static <T extends Item> T registerItem(String name, T item) {
        return Registry.register(Registries.ITEM, Identifier.of(AvalancheMod.MOD_ID, name), item);
    }

    public static void registerItems() {
        AvalancheMod.LOGGER.info("Registering items for " + AvalancheMod.MOD_ID);

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(ENGINE_BREAKER);
        });
    }
}
