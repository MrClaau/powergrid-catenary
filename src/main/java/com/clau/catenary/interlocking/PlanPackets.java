package com.clau.catenary.interlocking;

import com.clau.catenary.PowerGridCatenary;
import com.clau.catenary.signal.LineSignalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.Consumer;

/** What the track diagram on a screen and the server tell each other. */
public final class PlanPackets {
    /** How near a player has to be to work a diagram, and to see it on the block, in blocks. */
    private static final double WORK = 10, SEE = 40;

    /** What is done with what it is told. Set on the client. */
    public static Consumer<Shown> receiver = shown -> {
    };

    private PlanPackets() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, path);
    }

    /** From an open screen, or a desk in sight, all the while: how is it now? */
    public record Look(BlockPos at, boolean whole) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(id("plan_look"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Look::at, ByteBufCodecs.BOOL, Look::whole, Look::new);

        @Override
        public Type<Look> type() {
            return TYPE;
        }
    }

    /** The answer: see {@link TrackPlan}. */
    public record Shown(BlockPos at, CompoundTag plan) implements CustomPacketPayload {
        public static final Type<Shown> TYPE = new Type<>(id("plan_shown"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Shown> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Shown::at, ByteBufCodecs.TRUSTED_COMPOUND_TAG, Shown::plan, Shown::new);

        @Override
        public Type<Shown> type() {
            return TYPE;
        }
    }

    public enum Order {
        /** Sets the route of that key, or gives it back. */
        ROUTE,
        /** Lets a signal work on its own, or takes it in hand. */
        AUTOMATIC, BY_HAND,
        /** The same for every signal. */
        ALL_AUTOMATIC, ALL_BY_HAND
    }

    /**
     * An order given on the screen.
     * @param at the block whose screen it is
     * @param cabinet the cabinet it is for
     * @param key the route, for {@link Order#ROUTE}
     * @param signal the signal, for the orders to one
     */
    public record Command(BlockPos at, BlockPos cabinet, Order order, String key, BlockPos signal) implements CustomPacketPayload {
        public static final Type<Command> TYPE = new Type<>(id("plan_command"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Command> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Command::at, BlockPos.STREAM_CODEC, Command::cabinet,
                ByteBufCodecs.VAR_INT.map(i -> Order.values()[Math.clamp(i, 0, Order.values().length - 1)], Order::ordinal), Command::order,
                ByteBufCodecs.STRING_UTF8, Command::key, BlockPos.STREAM_CODEC, Command::signal, Command::new);

        @Override
        public Type<Command> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Look.TYPE, Look.CODEC, (look, context) -> {
            if (context.player() instanceof ServerPlayer player && near(player, look.at, SEE))
                show(player, look.at, look.whole);
        });
        registrar.playToServer(Command.TYPE, Command.CODEC, (command, context) -> {
            if (context.player() instanceof ServerPlayer player && near(player, command.at, WORK)) {
                obey(player.serverLevel(), command);
                show(player, command.at, false);
            }
        });
        registrar.playToClient(Shown.TYPE, Shown.CODEC, (shown, context) -> receiver.accept(shown));
    }

    private static boolean near(Player player, BlockPos at, double reach) {
        return player.level().isLoaded(at) && player.distanceToSqr(at.getCenter()) <= reach * reach;
    }

    private static void show(ServerPlayer player, BlockPos at, boolean whole) {
        PacketDistributor.sendToPlayer(player, new Shown(at, TrackPlan.of(player.serverLevel(), at, whole)));
    }

    private static void obey(ServerLevel level, Command command) {
        // Only what can be worked from that screen.
        CabinetBlockEntity cabinet = TrackPlan.cabinets(level, command.at).stream()
                .filter(c -> c.getBlockPos().equals(command.cabinet)).findFirst().orElse(null);
        if (cabinet == null)
            return;
        switch (command.order) {
            case ROUTE -> cabinet.toggle(command.key);
            case AUTOMATIC -> cabinet.automatic(command.signal, true);
            case BY_HAND -> cabinet.automatic(command.signal, false);
            case ALL_AUTOMATIC -> cabinet.automatic(true);
            case ALL_BY_HAND -> cabinet.automatic(false);
        }
        cabinet.refresh();
    }
}
