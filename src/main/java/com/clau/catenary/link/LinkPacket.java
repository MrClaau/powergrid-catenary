package com.clau.catenary.link;

import com.clau.catenary.PowerGridCatenary;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Links the switch in hand to a lamp. */
public record LinkPacket(BlockPos pos, boolean offHand, LightControl control) implements CustomPacketPayload {
    public static final Type<LinkPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "link"));
    private static final StreamCodec<RegistryFriendlyByteBuf, LinkPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, LinkPacket::pos, ByteBufCodecs.BOOL, LinkPacket::offHand, LightControl.STREAM_CODEC, LinkPacket::control, LinkPacket::new);

    @Override
    public Type<LinkPacket> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (packet, context) -> {
            if (ModList.get().isLoaded("loconautics"))
                PanelLinks.link(context.player(), packet.pos, packet.offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, packet.control);
        });
    }
}
