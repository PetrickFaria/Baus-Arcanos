package br.com.petrick.bausarcanos;

import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.GameType;

public final class ChestSortGameTests {

    public static void chestMenuContract(GameTestHelper test) throws ReflectiveOperationException {
        boolean stackpack = ModList.get().isLoaded("stackpack");
        BlockPos pos = test.absolutePos(new BlockPos(1, 1, 1));
        Player player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);

        for (Tier tier : Tier.values()) {
            test.getLevel().setBlockAndUpdate(pos, ArcaneMod.BLOCKS.get(tier).get().defaultBlockState());
            ArcaneChest chest = (ArcaneChest) test.getLevel().getBlockEntity(pos);
            ArcaneMenu menu = (ArcaneMenu) chest.createMenu(1, player.getInventory(), player);
            player.containerMenu = menu;
            assertOpeningViewport(test, player, chest);
            assertLayout(test, menu);
            int compactRows = menu.fitRows(240);
            check(test, menu.clickMenuButton(player, 200 + compactRows), "Compact viewport must be accepted");
            check(test, menu.height() <= 240, "Chest exceeds its viewport");
            if (tier.ordinal() < Tier.OURO.ordinal()) {
                check(test, menu.visibleRows() == tier.rows && !menu.showsScrollbar(), "Small chest should fit at GUI scale 3");
            }
            assertLayout(test, menu);
            check(test, menu.clickMenuButton(player, 201), "One-row viewport must be accepted");
            check(test, menu.visibleRows() == 1, "Storage must remain scrollable");
            assertLayout(test, menu);

            if (stackpack) verifyStackpack(test, player, menu);
            else check(test, menu.getClass() == ArcaneMenu.class, "Regular client/server menu must remain available");

            player.containerMenu = player.inventoryMenu;
            menu.removed(player);
        }
        test.succeed();
    }

    private static void check(GameTestHelper test, boolean condition, String message) {
        if (!condition) test.fail(message);
    }

    private static void assertOpeningViewport(GameTestHelper test, Player player, ArcaneChest chest) {
        var opening = new FriendlyByteBuf(Unpooled.buffer());
        try {
            opening.writeBlockPos(chest.getBlockPos());
            opening.writeInt(chest.tier().ordinal());
            opening.writeInt(chest.channel);
            ArcaneMenu client = ArcaneMenu.client(1, player.getInventory(), opening);
            int compactRows = client.fitRows(240);
            client.setViewport(compactRows);
            int height = client.height();
            int inventoryY = client.getSlot(ArcaneMenu.PLAYER).y;
            // Opening sends the server's default nine rows before it can handle the client's request.
            client.setData(3, 9);
            check(test, client.tier() == chest.tier() && client.channel() == chest.channel,
                "The first layout must use the tier and channel in the opening packet");
            check(test, client.visibleRows() == compactRows && client.height() == height
                && client.getSlot(ArcaneMenu.PLAYER).y == inventoryY, "The opening snapshot moved the slots");

            int largerRows = client.fitRows(360);
            client.setViewport(largerRows);
            client.setData(3, compactRows);
            check(test, client.visibleRows() == Math.min(client.tier().rows, largerRows),
                "An older viewport echo must not undo a resize");
            assertLayout(test, client);
        } finally {
            opening.release();
        }
    }

    private static void assertLayout(GameTestHelper test, ArcaneMenu menu) {
        for (int i = 0; i < 9; i++) {
            Slot view = menu.getSlot(i);
            check(test, view.isActive() && view.x == 8 + i * 18 && view.y == 48,
                "Storage slot coordinate changed");
        }
        int active = menu.visibleRows() * 9;
        if (active < ArcaneMenu.GEM) {
            check(test, !menu.getSlot(active).isActive(), "Slots outside the viewport must stay inactive");
        }
        boolean scrollbar = menu.tier().ordinal() >= Tier.OURO.ordinal();
        int width = scrollbar ? 196 : 176;
        int inventoryX = scrollbar ? 18 : 8;
        check(test, menu.width() == width && menu.showsScrollbar() == scrollbar, "Wrong panel width or scrollbar");
        int trackBottom = ArcaneMenu.STORAGE_Y + menu.storageHeight();
        int lastSocketBottom = menu.getSlot(active - 1).y - 1 + ArcaneMenu.SLOT_PITCH;
        if (scrollbar) {
            int bevelTop = menu.panelStepY() - ArcaneMenu.FRAME_WIDTH;
            check(test, bevelTop - trackBottom == 3 && bevelTop - lastSocketBottom == 4,
                "Storage sockets or scrollbar overlap the stepped frame");
        } else {
            check(test, menu.inventoryY() - trackBottom == 14, "Rectangular menu spacing changed");
        }
        Slot gem = menu.getSlot(ArcaneMenu.GEM);
        check(test, 2 * gem.x + 16 == width && gem.y == 22 && !gem.mayPlace(new ItemStack(Items.DIRT)),
            "Gem socket coordinate or permissions changed");
        for (int i = 0; i < 36; i++) {
            Slot slot = menu.getSlot(ArcaneMenu.PLAYER + i);
            int y = menu.inventoryY() + (i < 27 ? i / 9 * 18 : 58);
            check(test, slot.x == inventoryX + i % 9 * 18 && slot.y == y, "Player slot coordinate changed");
        }
        check(test, 2 * menu.channelX() + ArcaneMenu.CHANNEL_SIZE == width, "Ender selector is off center");
    }

    private static void verifyStackpack(GameTestHelper test, Player player, ArcaneMenu menu)
        throws ReflectiveOperationException {
        // Exercise the functions used by Stackpack's own button against the real optional JAR.
        var topRight = Class.forName("br.com.petrickfaria.stackpack.sort.SortSlots")
            .getMethod("topRight", AbstractContainerMenu.class, Player.class);
        var sort = Class.forName("br.com.petrickfaria.stackpack.sort.InventoryOrdering")
            .getMethod("sort", Player.class, AbstractContainerMenu.class, boolean.class, long.class);

        check(test, topRight.invoke(null, menu, player) == menu.getSlot(8), "Stackpack did not recognize " + menu.tier());
        Container inventory = menu.storage();
        if (menu.tier() == Tier.ENDER) {
            var other = EnderStorage.get(((net.minecraft.server.level.ServerLevel) player.level()).getServer()).inventory(player.getUUID(), 2);
            other.setItem(0, new ItemStack(Items.GOLD_INGOT, 9));
            check(test, menu.clickMenuButton(player, 1), "Could not change Ender channel");
            check(test, menu.storage() == other, "Wrong private Ender channel");
            check(test, menu.clickMenuButton(player, 1) && menu.clickMenuButton(player, 1)
                && menu.clickMenuButton(player, 1) && menu.clickMenuButton(player, 1), "Could not restore Ender channel");
        }

        int last = menu.tier().capacity() - 1;
        inventory.setItem(0, new ItemStack(Items.DIRT, 30));
        inventory.setItem(last, new ItemStack(Items.DIRT, 35));
        ItemStack named = new ItemStack(Items.DIRT, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Marca"));
        inventory.setItem(4, named);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 2));

        check(test, Boolean.TRUE.equals(sort.invoke(null, player, menu, false, 0L)), "Sorting failed for " + menu.tier());
        int total = 0;
        int tagged = 0;
        int largest = 0;
        for (int i = 0; i <= last; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.is(Items.DIRT)) continue;
            if (stack.has(DataComponents.CUSTOM_NAME)) tagged += stack.getCount();
            else {
                total += stack.getCount();
                largest = Math.max(largest, stack.getCount());
            }
        }
        check(test, total == 65 && largest == 50 && tagged == 5 && inventory.getItem(last).isEmpty(),
            "Sort must consolidate all rows within the Stackpack limit and conserve exact stacks");
        check(test, player.getInventory().getItem(0).is(Items.DIAMOND)
            && player.getInventory().getItem(0).getCount() == 2, "Sort changed the player inventory");
        if (menu.tier() == Tier.ENDER) {
            var other = EnderStorage.get(((net.minecraft.server.level.ServerLevel) player.level()).getServer()).inventory(player.getUUID(), 2);
            check(test, other.getItem(0).is(Items.GOLD_INGOT) && other.getItem(0).getCount() == 9,
                "Sort changed a channel other than the selected channel");
        }
    }
}
