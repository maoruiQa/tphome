package com.tphome.simplygohome.particles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

import java.util.Random;

/**
 * Manages particle effects for teleportation.
 */
public class TeleportParticleEffects {
    private static final Random RANDOM = new Random();

    /**
     * Creates pre-teleport particle effects (charging/energy gathering).
     */
    public static void createPreTeleportEffect(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            // Create spiral particle effect going upward
            for (int i = 0; i < 20; i++) {
                double angle = (i / 20.0) * Math.PI * 2;
                double radius = 1.5;
                double height = i * 0.2;

                double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
                double y = pos.getY() + height;
                double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;

                // Energy particles
                serverLevel.sendParticles(ParticleTypes.WITCH, x, y, z, 1, 0.1, 0.1, 0.1, 0.02);
                serverLevel.sendParticles(ParticleTypes.ENCHANT, x, y, z, 1, 0.05, 0.05, 0.05, 0.01);
            }

            // Create magical circle on ground
            for (int i = 0; i < 16; i++) {
                double angle = (i / 16.0) * Math.PI * 2;
                double radius = 2.0;

                double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
                double y = pos.getY() + 0.1;
                double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;

                serverLevel.sendParticles(ParticleTypes.ENCHANT, x, y, z, 2, 0, 0.1, 0, 0.01);
                serverLevel.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0, 0.2, 0, 0.02);
            }
        }
    }

    /**
     * Creates post-teleport particle effects (arrival/explosion).
     */
    public static void createPostTeleportEffect(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            // Create explosion effect
            for (int i = 0; i < 30; i++) {
                double angle = RANDOM.nextDouble() * Math.PI * 2;
                double height = RANDOM.nextDouble() * 2.0;
                double radius = RANDOM.nextDouble() * 1.5;

                double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
                double y = pos.getY() + height;
                double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;

                serverLevel.sendParticles(ParticleTypes.SMOKE, x, y, z, 1, 0.1, 0.1, 0.1, 0.03);
                serverLevel.sendParticles(ParticleTypes.PORTAL, x, y, z, 2, 0.2, 0.2, 0.2, 0.05);
            }

            // Create landing circle
            for (int i = 0; i < 20; i++) {
                double angle = (i / 20.0) * Math.PI * 2;
                double radius = 1.0;

                double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
                double y = pos.getY() + 0.1;
                double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;

                serverLevel.sendParticles(ParticleTypes.END_ROD, x, y, z, 3, 0, 0.3, 0, 0.02);
                serverLevel.sendParticles(ParticleTypes.FLAME, x, y, z, 1, 0, 0.1, 0, 0.01);
            }

            // Create sparkle effect
            for (int i = 0; i < 15; i++) {
                double x = pos.getX() + RANDOM.nextDouble() * 3 - 1.5;
                double y = pos.getY() + RANDOM.nextDouble() * 3;
                double z = pos.getZ() + RANDOM.nextDouble() * 3 - 1.5;

                serverLevel.sendParticles(ParticleTypes.FLAME, x, y, z, 1, 0, 0.1, 0, 0.01);
                serverLevel.sendParticles(ParticleTypes.CRIT, x, y, z, 1, 0.05, 0.05, 0.05, 0.01);
            }
        }
    }

    /**
     * Creates countdown particle effects around player during teleport delay.
     */
    public static void createCountdownEffect(ServerPlayer player, int remainingSeconds) {
        Level level = player.level();
        BlockPos pos = player.blockPosition();

        if (level instanceof ServerLevel serverLevel) {
            // Create rotating particles around player
            for (int i = 0; i < 8; i++) {
                double angle = (System.currentTimeMillis() / 1000.0 + i / 8.0 * Math.PI * 2) % (Math.PI * 2);
                double radius = 1.2;
                double height = player.getEyeHeight() - 0.5;

                double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
                double y = pos.getY() + height;
                double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;

                // Different particle colors based on remaining time
                SimpleParticleType particleType;
                if (remainingSeconds <= 3) {
                    particleType = ParticleTypes.FLAME; // Red for urgent
                } else if (remainingSeconds <= 7) {
                    particleType = ParticleTypes.ENCHANT; // Yellow for warning
                } else {
                    particleType = ParticleTypes.END_ROD; // Blue for normal
                }

                serverLevel.sendParticles(particleType, x, y, z, 1, 0.05, 0.05, 0.05, 0.01);
            }

            // Create occasional sparkles
            if (RANDOM.nextInt(3) == 0) {
                for (int i = 0; i < 3; i++) {
                    double offsetX = RANDOM.nextDouble() * 2 - 1;
                    double offsetY = RANDOM.nextDouble() * player.getEyeHeight();
                    double offsetZ = RANDOM.nextDouble() * 2 - 1;

                    serverLevel.sendParticles(ParticleTypes.CRIT,
                        pos.getX() + 0.5 + offsetX,
                        pos.getY() + offsetY,
                        pos.getZ() + 0.5 + offsetZ,
                        1, 0.1, 0.1, 0.1, 0.02);
                }
            }
        }
    }

    /**
     * Creates emergency teleport special effects (more dramatic).
     */
    public static void createEmergencyTeleportEffect(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            // Dark magic particles for emergency teleport
            for (int i = 0; i < 25; i++) {
                double angle = (i / 25.0) * Math.PI * 2;
                double radius = 2.5;

                double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
                double y = pos.getY() + RANDOM.nextDouble() * 3;
                double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;

                serverLevel.sendParticles(ParticleTypes.WITCH, x, y, z, 1, 0.2, 0.2, 0.2, 0.03);
                serverLevel.sendParticles(ParticleTypes.SMOKE, x, y, z, 2, 0.1, 0.1, 0.1, 0.02);
            }

            // Create dark energy vortex
            for (int i = 0; i < 15; i++) {
                double angle = (System.currentTimeMillis() / 200.0 + i * Math.PI / 7.5) % (Math.PI * 2);
                double radius = 1.0 + i * 0.15;
                double height = i * 0.15;

                double x = pos.getX() + 0.5 + Math.cos(angle) * radius;
                double y = pos.getY() + height;
                double z = pos.getZ() + 0.5 + Math.sin(angle) * radius;

                serverLevel.sendParticles(ParticleTypes.WITCH, x, y, z, 1, 0.1, 0, 0.1, 0.01);
                serverLevel.sendParticles(ParticleTypes.SMOKE, x, y, z, 1, 0.1, 0, 0.1, 0.01);
            }
        }
    }
}