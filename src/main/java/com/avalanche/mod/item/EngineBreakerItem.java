package com.avalanche.mod.item;

import com.avalanche.mod.AvalancheMod;
import com.avalanche.mod.entity.BreakerProjectileEntity;
import com.avalanche.mod.entity.ModEntities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class EngineBreakerItem extends Item {
    private static final int COOLDOWN_TICKS = 100; // 5 seconds

    public EngineBreakerItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack itemStack = user.getStackInHand(hand);

        if (!world.isClient) {
            // Create and fire the projectile
            BreakerProjectileEntity projectile = new BreakerProjectileEntity(ModEntities.BREAKER_PROJECTILE, world);
            projectile.setOwner(user);
            projectile.setPosition(user.getX(), user.getEyeY() - 0.1, user.getZ());
            projectile.setVelocity(user, user.getPitch(), user.getYaw(), 0.0F, 2.5F, 0.0F);
            world.spawnEntity(projectile);

            // Play fire sound
            world.playSound(null, user.getX(), user.getY(), user.getZ(),
                    SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.PLAYERS, 1.0F, 0.8F);
            world.playSound(null, user.getX(), user.getY(), user.getZ(),
                    SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.5F, 2.0F);

            // Add cooldown
            user.getItemCooldownManager().set(this, COOLDOWN_TICKS);
        }

        return TypedActionResult.success(itemStack, world.isClient());
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }
}
