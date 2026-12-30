package com.blackberry.emoji;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(EmojiMod.ID)
public final class EmojiMod {
    public static final String ID = "berry_emoji";
    private static final Gate GATE = new Gate();
    // Assigned on physical clients during key registration. Dedicated servers only load common code.
    public static volatile Consumer<Display> receiver = message -> {};

    public EmojiMod(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent event) -> {
            var registrar = event.registrar("3");
            registrar.playToServer(Send.TYPE, Send.CODEC, (packet, ctx) -> {
                if (ctx.player() instanceof ServerPlayer sender &&
                        GATE.accept(sender.getUUID(), System.nanoTime() / 1_000_000L)) {
                    PacketDistributor.sendToAllPlayers(new Display(sender.getUUID(), packet));
                }
            });
            registrar.playToClient(Display.TYPE, Display.CODEC, (packet, ctx) -> receiver.accept(packet));
        });
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    // The protocol accepts only a fixed-size content identifier and style.
    public record Send(Style style, UUID key) implements CustomPacketPayload {
        public static final int BYTES = 24;
        public static final Type<Send> TYPE = new Type<>(id("send_key"));
        public static final StreamCodec<ByteBuf, Send> CODEC = new StreamCodec<>() {
            public Send decode(ByteBuf b) {
                if (b.readableBytes()!=BYTES) throw new IllegalArgumentException("Expected 24-byte emoji request");
                Style style = new Style(b.readUnsignedByte(), b.readUnsignedMedium(), b.readUnsignedMedium(), b.readUnsignedByte());
                return new Send(style, new UUID(b.readLong(), b.readLong()));
            }
            public void encode(ByteBuf b, Send packet) {
                Style s = packet.style;
                b.writeByte(s.mode()).writeMedium(s.start()).writeMedium(s.end()).writeByte(s.effects());
                b.writeLong(packet.key.getMostSignificantBits()).writeLong(packet.key.getLeastSignificantBits());
            }
        };
        public Type<Send> type() { return TYPE; }
    }

    public record Display(UUID sender, Send body) implements CustomPacketPayload {
        public static final int BYTES = 16 + Send.BYTES;
        public static final Type<Display> TYPE = new Type<>(id("display_key"));
        public static final StreamCodec<ByteBuf, Display> CODEC = new StreamCodec<>() {
            public Display decode(ByteBuf b) {
                if (b.readableBytes()!=BYTES) throw new IllegalArgumentException("Expected 40-byte emoji display");
                return new Display(new UUID(b.readLong(), b.readLong()), Send.CODEC.decode(b));
            }
            public void encode(ByteBuf b, Display packet) {
                b.writeLong(packet.sender.getMostSignificantBits()).writeLong(packet.sender.getLeastSignificantBits());
                Send.CODEC.encode(b, packet.body);
            }
        };
        public Type<Display> type() { return TYPE; }
    }
}
