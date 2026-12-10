package com.tphome.simplygohome.util;

import com.tphome.simplygohome.Config;
import com.tphome.simplygohome.data.HomeLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Helpers for dimension-based admin restrictions (The End + cross-dimension).
 */
public final class DimensionRules {
    private DimensionRules() {
    }

    public static boolean isTheEnd(ResourceKey<Level> levelKey) {
        if (levelKey == null) {
            return false;
        }
        if (Level.END.equals(levelKey)) {
            return true;
        }
        return "minecraft:the_end".equals(levelKey.identifier().toString());
    }

    public static boolean isTheEnd(Level level) {
        return level != null && isTheEnd(level.dimension());
    }

    public static boolean isTheEnd(HomeLocation location) {
        return location != null && isTheEnd(location.levelKey());
    }

    public static boolean isTheEndDimensionKey(String dimensionKey) {
        if (dimensionKey == null || dimensionKey.isEmpty()) {
            return false;
        }
        return "minecraft:the_end".equals(dimensionKey) || dimensionKey.endsWith(":the_end");
    }

    public static boolean canSetHomeIn(Level level) {
        if (!isTheEnd(level)) {
            return true;
        }
        return Config.allowSetHomeInEnd.get();
    }

    public static boolean canTpaToPlayerIn(Level targetLevel) {
        if (!isTheEnd(targetLevel)) {
            return true;
        }
        return Config.allowTpaToPlayersInEnd.get();
    }

    public static boolean canDeathTeleportTo(HomeLocation deathLocation) {
        if (!isTheEnd(deathLocation)) {
            return true;
        }
        return Config.allowDeathTeleportInEnd.get();
    }

    /**
     * Whether any mod teleport may change the player's dimension.
     * Covers home, emergency home, TPA, and death teleport.
     */
    public static boolean canCrossDimensionTeleport(Level fromLevel, ResourceKey<Level> targetDimension) {
        if (fromLevel == null || targetDimension == null) {
            return false;
        }
        if (Config.allowCrossDimensionHomeTeleport.get()) {
            return true;
        }
        return fromLevel.dimension().equals(targetDimension);
    }

    public static boolean canCrossDimensionTeleport(Level fromLevel, Level targetLevel) {
        return targetLevel != null && canCrossDimensionTeleport(fromLevel, targetLevel.dimension());
    }

    public static boolean canCrossDimensionTeleport(Level fromLevel, HomeLocation destination) {
        return destination != null && canCrossDimensionTeleport(fromLevel, destination.levelKey());
    }

    /**
     * Full check for home / emergency home teleport (cross-dim + End home rule).
     */
    public static boolean canTeleportToHomeFrom(Level playerLevel, HomeLocation home) {
        if (playerLevel == null || home == null) {
            return false;
        }
        if (!canCrossDimensionTeleport(playerLevel, home)) {
            return false;
        }
        // /setendrule tphome — block teleporting to homes that sit in The End
        if (isTheEnd(home) && !Config.allowTeleportToHomesInEnd.get()) {
            return false;
        }
        return true;
    }

    /**
     * Full check for player-to-player teleport (End target + cross-dim).
     */
    public static boolean canTpaBetween(Level requesterLevel, Level targetLevel) {
        if (requesterLevel == null || targetLevel == null) {
            return false;
        }
        if (!canTpaToPlayerIn(targetLevel)) {
            return false;
        }
        return canCrossDimensionTeleport(requesterLevel, targetLevel);
    }

    /**
     * Full check for death-location teleport (End death + cross-dim).
     */
    public static boolean canDeathTeleportFrom(Level playerLevel, HomeLocation deathLocation) {
        if (playerLevel == null || deathLocation == null) {
            return false;
        }
        if (!canDeathTeleportTo(deathLocation)) {
            return false;
        }
        return canCrossDimensionTeleport(playerLevel, deathLocation);
    }

    public static boolean isSameDimension(Level playerLevel, String destinationDimensionKey) {
        if (playerLevel == null || destinationDimensionKey == null || destinationDimensionKey.isEmpty()) {
            return false;
        }
        return playerLevel.dimension().identifier().toString().equals(destinationDimensionKey);
    }

    public static String crossDimensionBlockedMessage() {
        return "Cross-dimension teleport is disabled by the server.";
    }

    public static String endHomeBlockedMessage() {
        return "Teleporting to homes in The End is disabled by the server.";
    }
}
