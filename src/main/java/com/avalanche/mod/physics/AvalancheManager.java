package com.avalanche.mod.physics;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Realistic avalanche physics - blocks fall based on support structure
 */
public class AvalancheManager {
    
    private static final int MAX_FALLING_BLOCKS = 500;
    private static final int BLOCKS_PER_TICK = 25;
    
    // Track falling blocks for bounce physics
    private static final Map<World, Set<FallingBlockEntity>> trackedBlocks = new ConcurrentHashMap<>();
    private static final Map<FallingBlockEntity, BounceData> bounceData = new ConcurrentHashMap<>();
    
    // Active avalanches
    private static final Map<World, List<AvalancheInstance>> activeAvalanches = new ConcurrentHashMap<>();
    
    public static class BounceData {
        public Vec3d lastVelocity = Vec3d.ZERO;
        public int bounceCount = 0;
        public float bounciness = 0.4f;
        public float friction = 0.8f;
        public int ticksAlive = 0;
        public boolean wasOnGround = false;
    }
    
    public static class AvalancheInstance {
        public final BlockPos epicenter;
        public final int radius;
        public int ticksAlive = 0;
        
        // All blocks in the affected area
        public final Set<BlockPos> affectedBlocks;
        // Blocks that have been converted to falling
        public final Set<BlockPos> processedBlocks;
        // Blocks ready to fall (lost support)
        public final Queue<BlockPos> readyToFall;
        
        public AvalancheInstance(BlockPos epicenter, int radius) {
            this.epicenter = epicenter;
            this.radius = radius;
            this.affectedBlocks = new HashSet<>();
            this.processedBlocks = new HashSet<>();
            this.readyToFall = new LinkedList<>();
        }
    }
    
    /**
     * Start avalanche - collect all blocks and find initial unsupported ones
     */
    public static void startAvalanche(ServerWorld world, BlockPos center, int radius) {
        AvalancheInstance avalanche = new AvalancheInstance(center, radius);
        
        // First pass: collect ALL blocks in the impact zone
        List<BlockPos> allBlocks = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x*x + y*y + z*z <= radius*radius) {
                        BlockPos pos = center.add(x, y, z);
                        BlockState state = world.getBlockState(pos);
                        if (canConvert(state, world, pos)) {
                            allBlocks.add(pos);
                            avalanche.affectedBlocks.add(pos);
                        }
                    }
                }
            }
        }
        
        // Sort by Y (lowest first) - this is the natural order
        allBlocks.sort(Comparator.comparingInt(BlockPos::getY));
        
        // Second pass: find blocks that are ALREADY unsupported or at the bottom edge
        // These will be the first to fall
        for (BlockPos pos : allBlocks) {
            if (isUnsupportedOrEdge(world, pos, avalanche.affectedBlocks, avalanche.processedBlocks, center, radius)) {
                avalanche.readyToFall.add(pos);
            }
        }
        
        // If nothing is unsupported, force the bottom layer to start falling
        if (avalanche.readyToFall.isEmpty()) {
            int minY = allBlocks.stream().mapToInt(BlockPos::getY).min().orElse(center.getY());
            for (BlockPos pos : allBlocks) {
                if (pos.getY() <= minY + 2) {
                    avalanche.readyToFall.add(pos);
                }
            }
        }
        
        // Impact effects
        world.playSound(null, center.getX(), center.getY(), center.getZ(),
                SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 2.0F, 0.5F);
        world.playSound(null, center.getX(), center.getY(), center.getZ(),
                SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 2.0F, 0.6F);
        
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, 
                center.getX(), center.getY(), center.getZ(), 3, 1, 1, 1, 0);
        world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                center.getX(), center.getY(), center.getZ(), 20, 2, 2, 2, 0.05);
        
        activeAvalanches.computeIfAbsent(world, k -> new ArrayList<>()).add(avalanche);
    }
    
    /**
     * Check if a block should fall - either unsupported or at the edge of impact
     */
    private static boolean isUnsupportedOrEdge(World world, BlockPos pos, 
            Set<BlockPos> affected, Set<BlockPos> processed, BlockPos center, int radius) {
        
        BlockPos below = pos.down();
        
        // If block below is air, definitely unsupported
        if (world.getBlockState(below).isAir()) {
            return true;
        }
        
        // If block below was already processed (fell), unsupported
        if (processed.contains(below)) {
            return true;
        }
        
        // If block below is in affected zone, it will fall eventually
        // Check if we're at the bottom of the affected area
        if (affected.contains(below)) {
            // We're not at the bottom, wait for blocks below to fall first
            return false;
        }
        
        // Block below is solid ground outside affected area - this is a bottom edge block
        // These should fall first to create the cascade
        
        // Check distance from center - blocks closer to impact point fall first
        double distFromCenter = Math.sqrt(pos.getSquaredDistance(center));
        if (distFromCenter <= radius * 0.5) {
            return true; // Close to impact, fall immediately
        }
        
        return false;
    }
    
    private static boolean canConvert(BlockState state, World world, BlockPos pos) {
        if (state.isAir()) return false;
        if (state.getBlock() == Blocks.BEDROCK) return false;
        if (state.getBlock() == Blocks.OBSIDIAN) return false;
        if (state.getHardness(world, pos) < 0) return false;
        if (!state.getFluidState().isEmpty()) return false;
        return true;
    }
    
    /**
     * Main tick
     */
    public static void tick(World world) {
        if (!(world instanceof ServerWorld serverWorld)) return;
        
        processAvalanches(serverWorld);
        applyBouncePhysics(serverWorld);
    }
    
    private static void processAvalanches(ServerWorld world) {
        List<AvalancheInstance> avalanches = activeAvalanches.get(world);
        if (avalanches == null) return;
        
        Set<FallingBlockEntity> tracked = trackedBlocks.computeIfAbsent(world, k -> ConcurrentHashMap.newKeySet());
        
        // Clean up dead entities
        tracked.removeIf(e -> e.isRemoved() || !e.isAlive());
        bounceData.keySet().removeIf(e -> e.isRemoved() || !e.isAlive());
        
        int currentCount = tracked.size();
        
        Iterator<AvalancheInstance> iter = avalanches.iterator();
        while (iter.hasNext()) {
            AvalancheInstance av = iter.next();
            av.ticksAlive++;
            
            // Calculate how many we can spawn
            int available = MAX_FALLING_BLOCKS - currentCount;
            int toSpawn = Math.min(BLOCKS_PER_TICK, Math.max(0, available));
            
            int spawned = 0;
            
            // Process blocks that are ready to fall
            while (!av.readyToFall.isEmpty() && spawned < toSpawn) {
                BlockPos pos = av.readyToFall.poll();
                
                if (av.processedBlocks.contains(pos)) continue;
                
                BlockState state = world.getBlockState(pos);
                if (!canConvert(state, world, pos)) {
                    av.processedBlocks.add(pos);
                    continue;
                }
                
                // Spawn falling block
                FallingBlockEntity falling = spawnFallingBlock(world, pos, state, av.epicenter);
                if (falling != null) {
                    tracked.add(falling);
                    av.processedBlocks.add(pos);
                    spawned++;
                    currentCount++;
                    
                    // NOW check blocks above - they may become unsupported
                    checkBlocksAbove(world, pos, av);
                }
            }
            
            // Also periodically scan for newly unsupported blocks
            if (av.ticksAlive % 3 == 0) {
                findNewlyUnsupportedBlocks(world, av);
            }
            
            // Rumble sound
            if (av.ticksAlive % 10 == 0 && !av.readyToFall.isEmpty()) {
                world.playSound(null, av.epicenter.getX(), av.epicenter.getY(), av.epicenter.getZ(),
                        SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 0.5F, 0.3F);
            }
            
            // Check if done
            boolean allProcessed = av.processedBlocks.containsAll(av.affectedBlocks);
            boolean nothingLeft = av.readyToFall.isEmpty() && av.ticksAlive > 20;
            
            if (allProcessed || (nothingLeft && av.ticksAlive > 100) || av.ticksAlive > 600) {
                iter.remove();
            }
        }
    }
    
    /**
     * When a block falls, check the blocks directly above it
     */
    private static void checkBlocksAbove(ServerWorld world, BlockPos fallenPos, AvalancheInstance av) {
        // Check block directly above
        BlockPos above = fallenPos.up();
        if (av.affectedBlocks.contains(above) && !av.processedBlocks.contains(above)) {
            if (!av.readyToFall.contains(above)) {
                av.readyToFall.add(above);
            }
        }
        
        // Also check diagonal blocks that might have lost support
        BlockPos[] diagonals = {
            above.north(), above.south(), above.east(), above.west(),
            above.north().east(), above.north().west(),
            above.south().east(), above.south().west()
        };
        
        for (BlockPos diag : diagonals) {
            if (av.affectedBlocks.contains(diag) && !av.processedBlocks.contains(diag)) {
                if (isNowUnsupported(world, diag, av.processedBlocks)) {
                    if (!av.readyToFall.contains(diag)) {
                        av.readyToFall.add(diag);
                    }
                }
            }
        }
    }
    
    /**
     * Scan for blocks that have become unsupported
     */
    private static void findNewlyUnsupportedBlocks(ServerWorld world, AvalancheInstance av) {
        List<BlockPos> newlyUnsupported = new ArrayList<>();
        
        for (BlockPos pos : av.affectedBlocks) {
            if (av.processedBlocks.contains(pos)) continue;
            if (av.readyToFall.contains(pos)) continue;
            
            if (isNowUnsupported(world, pos, av.processedBlocks)) {
                newlyUnsupported.add(pos);
            }
        }
        
        // Sort by Y so lower blocks fall first
        newlyUnsupported.sort(Comparator.comparingInt(BlockPos::getY));
        av.readyToFall.addAll(newlyUnsupported);
    }
    
    /**
     * Check if a block has lost its support
     */
    private static boolean isNowUnsupported(World world, BlockPos pos, Set<BlockPos> processed) {
        BlockPos below = pos.down();
        
        // If block below is air or was processed (fell), we're unsupported
        if (world.getBlockState(below).isAir() || processed.contains(below)) {
            return true;
        }
        
        // Check for partial support - need at least 2 solid neighbors below
        int support = 0;
        BlockPos[] supports = { below, below.north(), below.south(), below.east(), below.west() };
        
        for (BlockPos s : supports) {
            if (!world.getBlockState(s).isAir() && !processed.contains(s)) {
                support++;
            }
        }
        
        return support < 2;
    }
    
    private static FallingBlockEntity spawnFallingBlock(ServerWorld world, BlockPos pos, BlockState state, BlockPos epicenter) {
        // Remove block
        world.setBlockState(pos, Blocks.AIR.getDefaultState(), 18);
        
        // Create falling block
        FallingBlockEntity falling = FallingBlockEntity.spawnFromBlock(world, pos, state);
        if (falling == null) return null;
        
        // Small initial velocity - slight push away from epicenter
        Vec3d toBlock = Vec3d.ofCenter(pos).subtract(Vec3d.ofCenter(epicenter));
        double dist = toBlock.horizontalLength();
        Vec3d pushDir = dist > 0.1 ? toBlock.normalize() : Vec3d.ZERO;
        
        double vx = pushDir.x * 0.08 + (world.random.nextDouble() - 0.5) * 0.15;
        double vy = (world.random.nextDouble() - 0.5) * 0.05; // Small random vertical
        double vz = pushDir.z * 0.08 + (world.random.nextDouble() - 0.5) * 0.15;
        
        falling.setVelocity(vx, vy, vz);
        
        // Setup bounce data
        BounceData data = new BounceData();
        data.lastVelocity = new Vec3d(vx, vy, vz);
        setBounceProperties(data, state);
        bounceData.put(falling, data);
        
        // Dust particles
        world.spawnParticles(ParticleTypes.CLOUD, 
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 
                2, 0.2, 0.2, 0.2, 0.01);
        
        return falling;
    }
    
    private static void setBounceProperties(BounceData data, BlockState state) {
        String name = state.getBlock().toString().toLowerCase();
        
        if (name.contains("slime")) {
            data.bounciness = 0.8f;
            data.friction = 0.6f;
        } else if (name.contains("ice")) {
            data.bounciness = 0.3f;
            data.friction = 0.3f;
        } else if (name.contains("sand") || name.contains("gravel")) {
            data.bounciness = 0.15f;
            data.friction = 0.9f;
        } else if (name.contains("stone") || name.contains("ore")) {
            data.bounciness = 0.35f;
            data.friction = 0.7f;
        } else if (name.contains("dirt") || name.contains("grass")) {
            data.bounciness = 0.2f;
            data.friction = 0.85f;
        } else if (name.contains("wood") || name.contains("log")) {
            data.bounciness = 0.4f;
            data.friction = 0.65f;
        } else {
            data.bounciness = 0.3f;
            data.friction = 0.75f;
        }
    }
    
    /**
     * Apply bounce physics to falling blocks
     */
    private static void applyBouncePhysics(ServerWorld world) {
        Set<FallingBlockEntity> tracked = trackedBlocks.get(world);
        if (tracked == null) return;
        
        for (FallingBlockEntity falling : tracked) {
            if (falling.isRemoved()) continue;
            
            BounceData data = bounceData.get(falling);
            if (data == null) continue;
            
            data.ticksAlive++;
            
            Vec3d currentVel = falling.getVelocity();
            Vec3d lastVel = data.lastVelocity;
            
            // Detect ground collision
            boolean hitGround = falling.isOnGround();
            boolean suddenStop = lastVel.y < -0.1 && Math.abs(currentVel.y) < 0.05;
            
            if ((hitGround || suddenStop) && !data.wasOnGround && data.bounceCount < 6) {
                double impactSpeed = Math.abs(lastVel.y);
                double bounceVelY = impactSpeed * data.bounciness;
                
                if (bounceVelY > 0.06) {
                    // Bounce!
                    double scatterX = (world.random.nextDouble() - 0.5) * 0.25;
                    double scatterZ = (world.random.nextDouble() - 0.5) * 0.25;
                    
                    double newVelX = (lastVel.x * 0.5 + scatterX) * data.friction;
                    double newVelZ = (lastVel.z * 0.5 + scatterZ) * data.friction;
                    
                    falling.setVelocity(newVelX, bounceVelY, newVelZ);
                    falling.velocityModified = true;
                    
                    data.bounceCount++;
                    
                    // Impact sound
                    if (impactSpeed > 0.2) {
                        float volume = Math.min(0.8f, (float) impactSpeed);
                        world.playSound(null, falling.getX(), falling.getY(), falling.getZ(),
                                SoundEvents.BLOCK_STONE_FALL, SoundCategory.BLOCKS, 
                                volume, 0.75f + world.random.nextFloat() * 0.3f);
                        
                        world.spawnParticles(ParticleTypes.CLOUD,
                                falling.getX(), falling.getY(), falling.getZ(),
                                2, 0.15, 0.05, 0.15, 0.01);
                    }
                }
            }
            
            data.wasOnGround = hitGround;
            data.lastVelocity = currentVel;
        }
    }
    
    public static void clearAll(World world) {
        activeAvalanches.remove(world);
        Set<FallingBlockEntity> tracked = trackedBlocks.remove(world);
        if (tracked != null) {
            for (FallingBlockEntity e : tracked) {
                bounceData.remove(e);
            }
        }
    }
}
