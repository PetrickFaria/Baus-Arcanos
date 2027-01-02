package br.com.petrick.bausarcanos;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class TerminalPackets {
    static final int LOCALIZED_LIMIT = 4096;
    private static final int ICON_BYTES_LIMIT = 20 * 1024;

    record ViewRequest(int container, String search, int sort, long row, int[] localIds, TerminalLayout layout) implements CustomPacketPayload {
        static final Type<ViewRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ArcaneMod.ID, "terminal_view"));
        static final StreamCodec<FriendlyByteBuf, ViewRequest> CODEC = StreamCodec.ofMember(ViewRequest::encode, ViewRequest::decode);

        @Override
        public Type<ViewRequest> type() { return TYPE; }

        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(container);
            buf.writeUtf(search, ArcaneTerminalMenu.QUERY_LIMIT);
            buf.writeByte(sort);
            buf.writeVarLong(row);
            buf.writeVarIntArray(localIds);
            writeLayout(buf, layout);
        }

        static ViewRequest decode(FriendlyByteBuf buf) {
            return new ViewRequest(buf.readVarInt(), buf.readUtf(ArcaneTerminalMenu.QUERY_LIMIT),
                buf.readUnsignedByte(), buf.readVarLong(), buf.readVarIntArray(LOCALIZED_LIMIT), readLayout(buf));
        }
    }

    record Transfer(int container, long revision, int index, int button, boolean shift) implements CustomPacketPayload {
        static final Type<Transfer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ArcaneMod.ID, "terminal_transfer"));
        static final StreamCodec<FriendlyByteBuf, Transfer> CODEC = StreamCodec.ofMember(Transfer::encode, Transfer::decode);

        @Override
        public Type<Transfer> type() { return TYPE; }

        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(container);
            buf.writeVarLong(revision);
            buf.writeByte(index);
            buf.writeByte(button);
            buf.writeBoolean(shift);
        }

        static Transfer decode(FriendlyByteBuf buf) {
            return new Transfer(buf.readVarInt(), buf.readVarLong(), buf.readUnsignedByte(),
                buf.readUnsignedByte(), buf.readBoolean());
        }
    }

    record ItemView(ItemStack icon, int count, long totalCount) {}

    record Page(int container, long revision, long row, long maxRow, TerminalLayout layout, List<ItemView> entries) implements CustomPacketPayload {
        static final Type<Page> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ArcaneMod.ID, "terminal_page"));
        static final StreamCodec<RegistryFriendlyByteBuf, Page> CODEC = StreamCodec.ofMember(Page::encode, Page::decode);

        @Override
        public Type<Page> type() { return TYPE; }

        void encode(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(container);
            buf.writeVarLong(revision);
            buf.writeVarLong(row);
            buf.writeVarLong(maxRow);
            writeLayout(buf, layout);
            buf.writeVarInt(entries.size());
            for (ItemView entry : entries) {
                int start = buf.writerIndex();
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, entry.icon());
                if (buf.writerIndex() - start > ICON_BYTES_LIMIT) {
                    // Huge share tags can exceed the custom-payload limit when combined.
                    // The server still retains the complete match key for the actual transfer.
                    buf.writerIndex(start);
                    ItemStack preview = new ItemStack(entry.icon().getItem());
                    preview.setDamageValue(entry.icon().getDamageValue());
                    String label = entry.icon().getHoverName().getString();
                    preview.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(label.substring(0, Math.min(64, label.length()))));
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, preview);
                }
                buf.writeVarInt(entry.count());
                buf.writeVarLong(entry.totalCount());
            }
        }

        static Page decode(RegistryFriendlyByteBuf buf) {
            int container = buf.readVarInt();
            long revision = buf.readVarLong();
            long row = buf.readVarLong();
            long maxRow = buf.readVarLong();
            TerminalLayout layout = readLayout(buf);
            int size = buf.readVarInt();
            if (size < 0 || size > layout.capacity()) throw new IllegalArgumentException("Terminal page size");
            var entries = new ArrayList<ItemView>(size);
            for (int i = 0; i < size; i++) {
                entries.add(new ItemView(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarLong()));
            }
            return new Page(container, revision, row, maxRow, layout, List.copyOf(entries));
        }
    }

    private static void writeLayout(FriendlyByteBuf buf, TerminalLayout layout) {
        buf.writeByte(layout.columns());
        buf.writeByte(layout.rows());
    }

    private static TerminalLayout readLayout(FriendlyByteBuf buf) {
        return new TerminalLayout(buf.readUnsignedByte(), buf.readUnsignedByte());
    }

    private TerminalPackets() {}

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("7");
        registrar.playToServer(ViewRequest.TYPE, ViewRequest.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof ArcaneTerminalMenu menu
                && menu.containerId == request.container()) {
                menu.setView(player, request.search(), request.sort(), request.row(), request.localIds(), request.layout());
            }
        });
        registrar.playToServer(Transfer.TYPE, Transfer.CODEC, (transfer, context) -> {
            if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof ArcaneTerminalMenu menu
                && menu.containerId == transfer.container()) {
                menu.clickVirtual(player, transfer.revision(), transfer.index(), transfer.button(), transfer.shift());
            }
        });
        registrar.playToClient(Page.TYPE, Page.CODEC);
    }

    static void sendPage(ServerPlayer player, ArcaneTerminalMenu menu) {
        List<ItemView> entries = menu.page().stream()
            .map(entry -> new ItemView(entry.group().icon(), entry.count(), entry.group().count())).toList();
        PacketDistributor.sendToPlayer(player,
            new Page(menu.containerId, menu.revision(), menu.row(), menu.maxRow(), menu.viewport(), entries));
    }
}
