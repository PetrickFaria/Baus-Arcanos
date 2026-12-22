package br.com.petrick.bausarcanos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

final class TerminalPackets {
    static final int LOCALIZED_LIMIT = 4096;
    private static final int ICON_BYTES_LIMIT = 20 * 1024;
    private static final String PROTOCOL = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(ArcaneMod.ID, "terminal"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    record ViewRequest(int container, String search, int sort, long row, int[] localIds) {
        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(container);
            buf.writeUtf(search, ArcaneTerminalMenu.QUERY_LIMIT);
            buf.writeByte(sort);
            buf.writeVarLong(row);
            buf.writeVarIntArray(localIds);
        }

        static ViewRequest decode(FriendlyByteBuf buf) {
            return new ViewRequest(buf.readVarInt(), buf.readUtf(ArcaneTerminalMenu.QUERY_LIMIT),
                buf.readUnsignedByte(), buf.readVarLong(), buf.readVarIntArray(LOCALIZED_LIMIT));
        }
    }

    record Transfer(int container, long revision, int index, int button, boolean shift) {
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

    record ItemView(ItemStack icon, int count) {}

    record Page(int container, long revision, long row, long maxRow, int sources, List<ItemView> entries) {
        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(container);
            buf.writeVarLong(revision);
            buf.writeVarLong(row);
            buf.writeVarLong(maxRow);
            buf.writeVarInt(sources);
            buf.writeVarInt(entries.size());
            for (ItemView entry : entries) {
                int start = buf.writerIndex();
                buf.writeItem(entry.icon());
                if (buf.writerIndex() - start > ICON_BYTES_LIMIT) {
                    // Huge share tags can exceed the custom-payload limit when combined.
                    // The server still retains the complete match key for the actual transfer.
                    buf.writerIndex(start);
                    ItemStack preview = new ItemStack(entry.icon().getItem());
                    preview.setDamageValue(entry.icon().getDamageValue());
                    String label = entry.icon().getHoverName().getString();
                    preview.setHoverName(net.minecraft.network.chat.Component.literal(label.substring(0, Math.min(64, label.length()))));
                    buf.writeItem(preview);
                }
                buf.writeVarInt(entry.count());
            }
        }

        static Page decode(FriendlyByteBuf buf) {
            int container = buf.readVarInt();
            long revision = buf.readVarLong();
            long row = buf.readVarLong();
            long maxRow = buf.readVarLong();
            int sources = buf.readVarInt();
            int size = buf.readVarInt();
            if (size < 0 || size > ArcaneTerminalMenu.VISIBLE) throw new IllegalArgumentException("Terminal page size");
            var entries = new ArrayList<ItemView>(size);
            for (int i = 0; i < size; i++) {
                entries.add(new ItemView(buf.readItem(), buf.readVarInt()));
            }
            return new Page(container, revision, row, maxRow, sources, List.copyOf(entries));
        }
    }

    record BookWatch(int container, boolean open) {
        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(container);
            buf.writeBoolean(open);
        }

        static BookWatch decode(FriendlyByteBuf buf) {
            return new BookWatch(buf.readVarInt(), buf.readBoolean());
        }
    }

    record BookStock(int container, int[] counts) {
        void encode(FriendlyByteBuf buf) {
            buf.writeVarInt(container);
            buf.writeVarIntArray(counts);
        }

        static BookStock decode(FriendlyByteBuf buf) {
            int container = buf.readVarInt();
            int[] counts = buf.readVarIntArray(2 * TerminalRecipes.STOCK_LIMIT);
            if (counts.length % 2 != 0) throw new IllegalArgumentException("Terminal stock pairs");
            return new BookStock(container, counts);
        }
    }

    private TerminalPackets() {}

    static void register() {
        CHANNEL.messageBuilder(ViewRequest.class, 0, NetworkDirection.PLAY_TO_SERVER)
            .encoder(ViewRequest::encode).decoder(ViewRequest::decode)
            .consumerMainThread((request, context) -> {
                ServerPlayer player = context.get().getSender();
                if (player != null && player.containerMenu instanceof ArcaneTerminalMenu menu
                    && menu.containerId == request.container()) {
                    menu.setView(player, request.search(), request.sort(), request.row(), request.localIds());
                }
            }).add();
        CHANNEL.messageBuilder(Transfer.class, 1, NetworkDirection.PLAY_TO_SERVER)
            .encoder(Transfer::encode).decoder(Transfer::decode)
            .consumerMainThread((transfer, context) -> {
                ServerPlayer player = context.get().getSender();
                if (player != null && player.containerMenu instanceof ArcaneTerminalMenu menu
                    && menu.containerId == transfer.container()) {
                    menu.clickVirtual(player, transfer.revision(), transfer.index(), transfer.button(), transfer.shift());
                }
            }).add();
        CHANNEL.messageBuilder(Page.class, 2, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Page::encode).decoder(Page::decode)
            .consumerMainThread((page, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ArcaneTerminalScreen.receive(page))).add();
        CHANNEL.messageBuilder(BookWatch.class, 3, NetworkDirection.PLAY_TO_SERVER)
            .encoder(BookWatch::encode).decoder(BookWatch::decode)
            .consumerMainThread((watch, context) -> {
                ServerPlayer player = context.get().getSender();
                if (player != null && player.containerMenu instanceof ArcaneTerminalMenu menu
                    && menu.containerId == watch.container()) menu.setBookOpen(player, watch.open());
            }).add();
        CHANNEL.messageBuilder(BookStock.class, 4, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(BookStock::encode).decoder(BookStock::decode)
            .consumerMainThread((stock, context) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ArcaneTerminalScreen.receiveStock(stock))).add();
    }

    static void request(ViewRequest request) { CHANNEL.sendToServer(request); }
    static void transfer(Transfer transfer) { CHANNEL.sendToServer(transfer); }

    static void watchBook(int container, boolean open) {
        CHANNEL.sendToServer(new BookWatch(container, open));
    }

    static void sendStock(ServerPlayer player, int container, Map<Integer, Integer> counts) {
        int[] summary = counts.entrySet().stream().limit(TerminalRecipes.STOCK_LIMIT)
            .flatMapToInt(entry -> java.util.stream.IntStream.of(entry.getKey(), entry.getValue())).toArray();
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BookStock(container, summary));
    }

    static void sendPage(ServerPlayer player, ArcaneTerminalMenu menu) {
        List<ItemView> entries = menu.page().stream()
            .map(entry -> new ItemView(entry.group().icon(), entry.count())).toList();
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
            new Page(menu.containerId, menu.revision(), menu.row(), menu.maxRow(), menu.inventoryCount(), entries));
    }
}
