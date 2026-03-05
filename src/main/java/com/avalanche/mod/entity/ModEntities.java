package com.avalanche.mod.entity;

import com.avalanche.mod.AvalancheMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModEntities {
    public static final EntityType<BreakerProjectileEntity> BREAKER_PROJECTILE = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(AvalancheMod.MOD_ID, "breaker_projectile"),
            FabricEntityTypeBuilder.<BreakerProjectileEntity>create(SpawnGroup.MISC, BreakerProjectileEntity::new)
                    .dimensions(EntityDimensions.fixed(0.5F, 0.5F))
                    .trackRangeChunks(64)
                    .trackedUpdateRate(1)
                    .build()
    );

    public static void registerEntities() {
        AvalancheMod.LOGGER.info("Registering entities for " + AvalancheMod.MOD_ID);
    }
}
