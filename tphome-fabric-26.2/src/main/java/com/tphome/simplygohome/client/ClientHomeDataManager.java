package com.tphome.simplygohome.client;

import com.tphome.simplygohome.network.HomeListResponsePacket;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

/**
 * Client-side manager for home data received from server.
 * Also manages cooldown display information.
 */
public class ClientHomeDataManager {
    private static List<HomeListResponsePacket.HomeData> homes = new ArrayList<>();
    private static final List<Runnable> updateListeners = new ArrayList<>();

    // Cooldown data for player teleport
    private static long playerTeleportCooldownTicks = 0;
    private static final List<Runnable> cooldownUpdateListeners = new ArrayList<>();

    // Home cooldown cache
    private static final Map<String, Long> homeCooldownCache = new HashMap<>();
    private static final Map<String, Long> homeCreationCooldownCache = new HashMap<>();

    // Server-synced feature flags (defaults true until first sync)
    private static boolean enableAcceleration = true;
    private static boolean enableEmergency = true;
    private static boolean enableDeathTeleport = true;
    private static boolean allowTpaToPlayersInEnd = true;
    private static boolean allowSetHomeInEnd = true;
    private static boolean allowDeathTeleportInEnd = true;
    private static boolean allowCrossDimensionHomeTeleport = true;
    private static boolean allowTeleportToHomesInEnd = true;
    private static int homeCreationCooldownSeconds = 300;
    private static final List<Runnable> settingsUpdateListeners = new ArrayList<>();

    public static void setHomes(List<HomeListResponsePacket.HomeData> newHomes) {
        homes = new ArrayList<>(newHomes);
        notifyListeners();
    }

    public static List<HomeListResponsePacket.HomeData> getHomes() {
        return new ArrayList<>(homes);
    }

    public static void addUpdateListener(Runnable listener) {
        updateListeners.add(listener);
    }

    public static void removeUpdateListener(Runnable listener) {
        updateListeners.remove(listener);
    }

    private static void notifyListeners() {
        for (Runnable listener : updateListeners) {
            listener.run();
        }
    }

    // Player teleport cooldown methods
    public static void setPlayerTeleportCooldown(long ticks) {
        playerTeleportCooldownTicks = ticks;
        notifyCooldownListeners();
    }

    public static long getPlayerTeleportCooldown() {
        return playerTeleportCooldownTicks;
    }

    public static void addCooldownUpdateListener(Runnable listener) {
        cooldownUpdateListeners.add(listener);
    }

    public static void removeCooldownUpdateListener(Runnable listener) {
        cooldownUpdateListeners.remove(listener);
    }

    private static void notifyCooldownListeners() {
        for (Runnable listener : cooldownUpdateListeners) {
            listener.run();
        }
    }

    // Home cooldown cache methods
    public static void setHomeCooldown(String homeName, long ticks) {
        homeCooldownCache.put(homeName, ticks);
    }

    public static long getHomeCooldown(String homeName) {
        return homeCooldownCache.getOrDefault(homeName, 0L);
    }

    public static void clearHomeCooldown(String homeName) {
        homeCooldownCache.remove(homeName);
    }

    public static void setHomeCreationCooldown(String homeName, long ticks) {
        homeCreationCooldownCache.put(homeName, ticks);
    }

    public static long getHomeCreationCooldown(String homeName) {
        return homeCreationCooldownCache.getOrDefault(homeName, 0L);
    }

    public static void applyModSettings(
            boolean acceleration,
            boolean emergency,
            boolean deathTeleport,
            boolean tpaInEnd,
            boolean setHomeInEnd,
            boolean deathTpInEnd,
            boolean crossDimensionHome,
            boolean teleportToHomesInEnd,
            int creationCooldownSeconds
    ) {
        enableAcceleration = acceleration;
        enableEmergency = emergency;
        enableDeathTeleport = deathTeleport;
        allowTpaToPlayersInEnd = tpaInEnd;
        allowSetHomeInEnd = setHomeInEnd;
        allowDeathTeleportInEnd = deathTpInEnd;
        allowCrossDimensionHomeTeleport = crossDimensionHome;
        allowTeleportToHomesInEnd = teleportToHomesInEnd;
        homeCreationCooldownSeconds = creationCooldownSeconds;
        for (Runnable listener : settingsUpdateListeners) {
            listener.run();
        }
    }

    public static boolean isAccelerationEnabled() {
        return enableAcceleration;
    }

    public static boolean isEmergencyEnabled() {
        return enableEmergency;
    }

    public static boolean isDeathTeleportEnabled() {
        return enableDeathTeleport;
    }

    public static boolean isAllowTpaToPlayersInEnd() {
        return allowTpaToPlayersInEnd;
    }

    public static boolean isAllowSetHomeInEnd() {
        return allowSetHomeInEnd;
    }

    public static boolean isAllowDeathTeleportInEnd() {
        return allowDeathTeleportInEnd;
    }

    public static boolean isAllowCrossDimensionHomeTeleport() {
        return allowCrossDimensionHomeTeleport;
    }

    public static boolean isAllowTeleportToHomesInEnd() {
        return allowTeleportToHomesInEnd;
    }

    public static int getHomeCreationCooldownSeconds() {
        return homeCreationCooldownSeconds;
    }

    public static void addSettingsUpdateListener(Runnable listener) {
        settingsUpdateListeners.add(listener);
    }

    public static void removeSettingsUpdateListener(Runnable listener) {
        settingsUpdateListeners.remove(listener);
    }

    // Death location data
    private static boolean hasDeathLocation = false;
    private static String deathDimensionKey = "";
    private static int deathX = 0, deathY = 0, deathZ = 0;
    private static long deathCooldownTicks = 0;
    private static final List<Runnable> deathLocationUpdateListeners = new ArrayList<>();

    public static void setDeathLocationData(boolean hasLocation, String dimensionKey, int x, int y, int z, long cooldownTicks) {
        hasDeathLocation = hasLocation;
        deathDimensionKey = dimensionKey;
        deathX = x;
        deathY = y;
        deathZ = z;
        deathCooldownTicks = cooldownTicks;
        notifyDeathLocationListeners();
    }

    public static boolean hasDeathLocation() {
        return hasDeathLocation;
    }

    public static String getDeathDimensionKey() {
        return deathDimensionKey;
    }

    public static String getDeathCoords() {
        return deathX + ", " + deathY + ", " + deathZ;
    }

    public static long getDeathCooldownTicks() {
        return deathCooldownTicks;
    }

    public static void addDeathLocationUpdateListener(Runnable listener) {
        deathLocationUpdateListeners.add(listener);
    }

    public static void removeDeathLocationUpdateListener(Runnable listener) {
        deathLocationUpdateListeners.remove(listener);
    }

    private static void notifyDeathLocationListeners() {
        for (Runnable listener : deathLocationUpdateListeners) {
            listener.run();
        }
    }

    public static void clear() {
        homes.clear();
        updateListeners.clear();
        cooldownUpdateListeners.clear();
        homeCooldownCache.clear();
        homeCreationCooldownCache.clear();
        playerTeleportCooldownTicks = 0;
        hasDeathLocation = false;
        deathDimensionKey = "";
        deathX = 0;
        deathY = 0;
        deathZ = 0;
        deathCooldownTicks = 0;
        deathLocationUpdateListeners.clear();
        settingsUpdateListeners.clear();
        enableAcceleration = true;
        enableEmergency = true;
        enableDeathTeleport = true;
        allowTpaToPlayersInEnd = true;
        allowSetHomeInEnd = true;
        allowDeathTeleportInEnd = true;
        allowCrossDimensionHomeTeleport = true;
        allowTeleportToHomesInEnd = true;
        homeCreationCooldownSeconds = 300;
    }
}
