package com.tphome.simplygohome.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Packet sent from server to client containing the player's home list.
 */
public record HomeListResponsePacket(List<HomeData> homes) implements CustomPacketPayload {

    public static final Type<HomeListResponsePacket> TYPE =
        new Type<>(Identifier.fromNamespaceAndPath("tphome", "home_list_response"));

    public static final StreamCodec<FriendlyByteBuf, HomeListResponsePacket> STREAM_CODEC =
        StreamCodec.of(
            HomeListResponsePacket::write,
            HomeListResponsePacket::read
        );

    private static void write(FriendlyByteBuf buf, HomeListResponsePacket packet) {
        buf.writeInt(packet.homes.size());
        for (HomeData home : packet.homes) {
            buf.writeUtf(home.name);
            buf.writeUtf(home.dimensionKey);
            buf.writeInt(home.x);
            buf.writeInt(home.y);
            buf.writeInt(home.z);
            buf.writeLong(home.remainingCooldownTicks);
            buf.writeLong(home.remainingCreationCooldownTicks);
        }
    }

    private static HomeListResponsePacket read(FriendlyByteBuf buf) {
        int size = buf.readInt();
        List<HomeData> homes = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            String name = buf.readUtf();
            String dimensionKey = buf.readUtf();
            int x = buf.readInt();
            int y = buf.readInt();
            int z = buf.readInt();
            long remainingCooldownTicks = buf.readLong();
            long remainingCreationCooldownTicks = buf.readLong();
            homes.add(new HomeData(name, dimensionKey, x, y, z, remainingCooldownTicks, remainingCreationCooldownTicks));
        }
        return new HomeListResponsePacket(homes);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Data class for home information.
     */
    public record HomeData(
        String name,
        String dimensionKey,
        int x,
        int y,
        int z,
        long remainingCooldownTicks,
        long remainingCreationCooldownTicks
    ) {
        public HomeData(String name, String dimensionKey, int x, int y, int z, long remainingCooldownTicks) {
            this(name, dimensionKey, x, y, z, remainingCooldownTicks, 0L);
        }
    }
}
