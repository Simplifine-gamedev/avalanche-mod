package com.avalanche.mod.entity;

import com.avalanche.mod.physics.AvalancheManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class BreakerProjectileEntity extends PersistentProjectileEntity {
    private static final int AVALANCHE_RADIUS = 25; // Radius of the avalanche effect
    public int age = 0;

    public BreakerProjectileEntity(EntityType<? extends PersistentProjectileEntity> entityType, World world) {
        super(entityType, world);
        this.setNoGravity(false);
    }

    public BreakerProjectileEntity(World world, LivingEntity owner) {
        super(ModEntities.BREAKER_PROJECTILE, owner, world, ItemStack.EMPTY, null);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
    }

    @Override
    public void tick() {
        super.tick();
        age++;

        // Spawn trail particles
        if (this.getWorld().isClient) {
            // Glowing trail
            for (int i = 0; i < 3; i++) {
                this.getWorld().addParticle(ParticleTypes.END_ROD,
                        this.getX() + (this.random.nextDouble() - 0.5) * 0.2,
                        this.getY() + (this.random.nextDouble() - 0.5) * 0.2,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 0.2,
                        0, 0, 0);
            }
            
            // Energy particles
            this.getWorld().addParticle(ParticleTypes.ELECTRIC_SPARK,
                    this.getX(), this.getY(), this.getZ(),
                    (this.random.nextDouble() - 0.5) * 0.1,
                    (this.random.nextDouble() - 0.5) * 0.1,
                    (this.random.nextDouble() - 0.5) * 0.1);
        }

        // Timeout - discard if flying too long
        if (age > 200) {
            this.discard();
        }
    }

    @Override
    protected void onBlockHit(BlockHitResult blockHitResult) {
        super.onBlockHit(blockHitResult);
        
        if (!this.getWorld().isClient && this.getWorld() instanceof ServerWorld serverWorld) {
            BlockPos hitPos = blockHitResult.getBlockPos();
            
            // Trigger the avalanche!
            triggerAvalanche(serverWorld, hitPos);
            
            this.discard();
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult entityHitResult) {
        // Don't damage entities, just pass through or trigger on the ground behind them
        // This makes it purely a terrain weapon
    }

    private void triggerAvalanche(ServerWorld world, BlockPos hitPos) {
        // Play impact sound
        world.playSound(null, hitPos.getX(), hitPos.getY(), hitPos.getZ(),
                SoundEvents.ENTITY_WITHER_BREAK_BLOCK, SoundCategory.BLOCKS, 3.0F, 0.5F);
        
        // Spawn impact particles
        world.spawnParticles(ParticleTypes.FLASH,
                hitPos.getX(), hitPos.getY(), hitPos.getZ(),
                5, 0.5, 0.5, 0.5, 0.0);
        
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
                hitPos.getX(), hitPos.getY(), hitPos.getZ(),
                2, 0.0, 0.0, 0.0, 0.0);
        
        // Electric discharge effect
        for (int i = 0; i < 30; i++) {
            double angle = world.random.nextDouble() * Math.PI * 2;
            double dist = world.random.nextDouble() * 5;
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
                    hitPos.getX() + Math.cos(angle) * dist,
                    hitPos.getY() + world.random.nextDouble() * 3,
                    hitPos.getZ() + Math.sin(angle) * dist,
                    1, 0.1, 0.1, 0.1, 0.2);
        }
        
        // Start the avalanche
        AvalancheManager.startAvalanche(world, hitPos, AVALANCHE_RADIUS);
    }

    @Override
    protected ItemStack getDefaultItemStack() {
        return new ItemStack(Items.FIRE_CHARGE); // Fallback texture
    }
}
