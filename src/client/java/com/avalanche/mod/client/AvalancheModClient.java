package com.avalanche.mod.client;

import com.avalanche.mod.AvalancheMod;
import com.avalanche.mod.entity.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

@Environment(EnvType.CLIENT)
public class AvalancheModClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        AvalancheMod.LOGGER.info("Initializing Avalanche Mod Client!");

        // Register entity renderers
        EntityRendererRegistry.register(ModEntities.BREAKER_PROJECTILE, BreakerProjectileRenderer::new);

        AvalancheMod.LOGGER.info("Avalanche Mod Client initialized!");
    }
}
