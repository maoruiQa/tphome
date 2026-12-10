package com.tphome.simplygohome.data;



import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;

/**
 * Simple POJO for a home location with JSON (de)serialisation helpers.
 */
public class HomeLocation {
    private String dimension;
    private int x;
    private int y;
    private int z;
    private float yaw;
    private float pitch;
    /** Epoch millis when this home was created/overwritten. 0 = legacy home (no creation lock). */
    private long createdAtEpochMs;

    public HomeLocation() {
        // For gson
    }

    public HomeLocation(ResourceKey<Level> levelKey, BlockPos pos, float yaw, float pitch) {
        this.dimension = levelKey.identifier().toString();
        this.x = pos.getX();
        this.y = pos.getY();
        this.z = pos.getZ();
        this.yaw = yaw;
        this.pitch = pitch;
        this.createdAtEpochMs = System.currentTimeMillis();
    }

    public ResourceKey<Level> levelKey() {
        Identifier rl = Identifier.parse(dimension);
        return ResourceKey.create(Registries.DIMENSION, rl);
    }

    public BlockPos blockPos() {
        return new BlockPos(x, y, z);
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public long getCreatedAtEpochMs() {
        return createdAtEpochMs;
    }

    public void setCreatedAtEpochMs(long createdAtEpochMs) {
        this.createdAtEpochMs = createdAtEpochMs;
    }

    public void stampCreatedNow() {
        this.createdAtEpochMs = System.currentTimeMillis();
    }

    /**
     * Remaining creation-lock time in milliseconds. 0 if not locked.
     */
    public long getCreationRemainingMs(int cooldownSeconds) {
        if (cooldownSeconds <= 0 || createdAtEpochMs <= 0) {
            return 0L;
        }
        long unlockAt = createdAtEpochMs + (cooldownSeconds * 1000L);
        return Math.max(0L, unlockAt - System.currentTimeMillis());
    }

    public boolean isCreationLocked(int cooldownSeconds) {
        return getCreationRemainingMs(cooldownSeconds) > 0L;
    }

    /**
     * Remaining creation lock expressed as game ticks (20 ticks = 1 second).
     */
    public long getCreationRemainingTicks(int cooldownSeconds) {
        long remainingMs = getCreationRemainingMs(cooldownSeconds);
        if (remainingMs <= 0L) {
            return 0L;
        }
        return (remainingMs + 49L) / 50L; // ceil ms -> ticks
    }
}
