package com.tphome.simplygohome.data;

/**
 * Represents cooldown data for a specific home location.
 * Tracks online time accumulated towards cooldown completion.
 */
public class HomeCooldownData {
    private long totalOnlineTime;      // Total online time accumulated (ticks)
    private long cooldownDuration;     // Total cooldown duration (ticks)
    private long lastUpdateTick;       // Last update time (for calculating delta)

    /**
     * Creates new cooldown data with specified duration.
     * @param cooldownDuration Total cooldown duration in ticks
     */
    public HomeCooldownData(long cooldownDuration) {
        this.totalOnlineTime = 0;
        this.cooldownDuration = cooldownDuration;
        this.lastUpdateTick = 0;
    }

    /**
     * Default constructor for JSON deserialization.
     */
    public HomeCooldownData() {
        this(0);
    }

    /**
     * Updates the accumulated online time.
     * @param deltaTicks Number of ticks to add
     */
    public void addOnlineTime(long deltaTicks) {
        this.totalOnlineTime += deltaTicks;
    }

    /**
     * Checks if the cooldown is complete.
     * @return true if cooldown is complete
     */
    public boolean isComplete() {
        return totalOnlineTime >= cooldownDuration;
    }

    /**
     * Gets remaining cooldown time in ticks.
     * @return Remaining ticks, or 0 if complete
     */
    public long getRemainingTicks() {
        if (isComplete()) {
            return 0;
        }
        return cooldownDuration - totalOnlineTime;
    }

    /**
     * Reduces the cooldown duration by specified amount.
     * Used for acceleration.
     * @param reductionTicks Amount to reduce in ticks
     */
    public void reduceBy(long reductionTicks) {
        this.totalOnlineTime += reductionTicks;
        // Ensure we don't go negative
        if (this.totalOnlineTime > this.cooldownDuration) {
            this.totalOnlineTime = this.cooldownDuration;
        }
    }

    // Getters and setters
    public long getTotalOnlineTime() {
        return totalOnlineTime;
    }

    public void setTotalOnlineTime(long totalOnlineTime) {
        this.totalOnlineTime = totalOnlineTime;
    }

    public long getCooldownDuration() {
        return cooldownDuration;
    }

    public void setCooldownDuration(long cooldownDuration) {
        this.cooldownDuration = cooldownDuration;
    }

    public long getLastUpdateTick() {
        return lastUpdateTick;
    }

    public void setLastUpdateTick(long lastUpdateTick) {
        this.lastUpdateTick = lastUpdateTick;
    }
}
