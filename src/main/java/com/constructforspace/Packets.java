package com.constructforspace;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Packets {
    private Packets() {}
    public static final int STATUS=0, GIVE=1, DUPLICATE=2, REGEN_ON=3, REGEN_OFF=4;
    private static final String PROTOCOL = "3.0.0-forge";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(ConstructForSpace.ID, "main"), () -> PROTOCOL,
        PROTOCOL::equals, PROTOCOL::equals);
    // No Minecraft client class is referenced by common code.
    public static Consumer<Reply> clientReply = reply -> {};
    public record Request(int action, String itemId, int count, int slot) {
        static Request decode(FriendlyByteBuf b) {
            return new Request(b.readVarInt(), b.readUtf(256), b.readVarInt(), b.readVarInt());
        }
        static void encode(Request r, FriendlyByteBuf b) {
            b.writeVarInt(r.action); b.writeUtf(r.itemId, 256); b.writeVarInt(r.count); b.writeVarInt(r.slot);
        }
    }
    public record Reply(String status, int inserted, String itemId, boolean regeneration) {
        static Reply decode(FriendlyByteBuf b) {
            return new Reply(b.readUtf(32), b.readVarInt(), b.readUtf(256), b.readBoolean());
        }
        static void encode(Reply r, FriendlyByteBuf b) {
            b.writeUtf(r.status, 32); b.writeVarInt(r.inserted); b.writeUtf(r.itemId, 256); b.writeBoolean(r.regeneration);
        }
    }
    public static void register(BiConsumer<ServerPlayer, Request> handler) {
        CHANNEL.registerMessage(0, Request.class, Request::encode, Request::decode,
            (msg, supplier) -> {
                NetworkEvent.Context ctx = supplier.get();
                ServerPlayer player = ctx.getSender();
                if (player != null) ctx.enqueueWork(() -> handler.accept(player, msg));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Reply.class, Reply::encode, Reply::decode,
            Packets::receiveReply, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static void receiveReply(Reply msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> clientReply.accept(msg));
        ctx.setPacketHandled(true);
    }
    public static void sendToServer(Request req) { CHANNEL.sendToServer(req); }
    public static void sendToPlayer(ServerPlayer player, Reply reply) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), reply);
    }
}
