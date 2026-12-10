package com.tphome.simplygohome.network;

import com.tphome.simplygohome.Config;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server → client sync of admin feature flags and dimension rules for GUI inactive states.
 */
public record ModSettingsSyncPacket(
        boolean enableAcceleration,
        boolean enableEmergency,
        boolean enableDeathTeleport,
        boolean allowTpaToPlayersInEnd,
        boolean allowSetHomeInEnd,
        boolean allowDeathTeleportInEnd,
        boolean allowCrossDimensionHomeTeleport,
        boolean allowTeleportToHomesInEnd,
        int homeCreationCooldownSeconds
) implements CustomPacketPayload {

    public static final Type<ModSettingsSyncPacket> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("tphome", "mod_settings_sync"));

    public static final StreamCodec<FriendlyByteBuf, ModSettingsSyncPacket> STREAM_CODEC =
            StreamCodec.of(ModSettingsSyncPacket::write, ModSettingsSyncPacket::read);

    public static ModSettingsSyncPacket fromConfig() {
        return new ModSettingsSyncPacket(
                Config.enableAcceleration.get(),
                Config.enableEmergency.get(),
                Config.enableDeathTeleport.get(),
                Config.allowTpaToPlayersInEnd.get(),
                Config.allowSetHomeInEnd.get(),
                Config.allowDeathTeleportInEnd.get(),
                Config.allowCrossDimensionHomeTeleport.get(),
                Config.allowTeleportToHomesInEnd.get(),
                Config.homeCreationCooldownSeconds.get()
        );
    }

    private static void write(FriendlyByteBuf buf, ModSettingsSyncPacket packet) {
        buf.writeBoolean(packet.enableAcceleration);
        buf.writeBoolean(packet.enableEmergency);
        buf.writeBoolean(packet.enableDeathTeleport);
        buf.writeBoolean(packet.allowTpaToPlayersInEnd);
        buf.writeBoolean(packet.allowSetHomeInEnd);
        buf.writeBoolean(packet.allowDeathTeleportInEnd);
        buf.writeBoolean(packet.allowCrossDimensionHomeTeleport);
        buf.writeBoolean(packet.allowTeleportToHomesInEnd);
        buf.writeVarInt(packet.homeCreationCooldownSeconds);
    }

    private static ModSettingsSyncPacket read(FriendlyByteBuf buf) {
        return new ModSettingsSyncPacket(
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
