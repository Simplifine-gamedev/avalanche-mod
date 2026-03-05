package com.avalanche.mod;

import com.avalanche.mod.entity.ModEntities;
import com.avalanche.mod.item.ModItems;
import com.avalanche.mod.physics.AvalancheManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AvalancheMod implements ModInitializer {
    public static final String MOD_ID = "avalanchemod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Avalanche Physics Mod!");
        
        ModItems.registerItems();
        ModEntities.registerEntities();
        
        // Register server tick for avalanche processing
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            server.getWorlds().forEach(world -> {
                AvalancheManager.tick(world);
            });
        });
        
        LOGGER.info("Avalanche Physics Mod initialized!");
    }
}
