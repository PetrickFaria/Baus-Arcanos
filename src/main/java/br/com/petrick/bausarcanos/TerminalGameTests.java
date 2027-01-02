package br.com.petrick.bausarcanos;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.GameType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ClickType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import io.netty.buffer.Unpooled;

public final class TerminalGameTests {
    private static final BlockPos START = new BlockPos(4, 2, 6);

    private TerminalGameTests() {}

    private static void verify(GameTestHelper helper, boolean condition, String message) {
        if (!condition) helper.fail(message);
    }

    private static ArcaneConnector connector(GameTestHelper h, BlockPos p, Direction front) {
        h.getLevel().setBlock(p, ArcaneMod.CONNECTOR_BLOCK.get().defaultBlockState()
            .setValue(ArcaneConnectorBlock.FACING, front), Block.UPDATE_ALL);
        return (ArcaneConnector) h.getLevel().getBlockEntity(p);
    }

    private static ArcaneChest chest(GameTestHelper h, BlockPos p, Tier tier) {
        h.getLevel().setBlock(p, ArcaneMod.BLOCKS.get(tier).get().defaultBlockState(), Block.UPDATE_ALL);
        return (ArcaneChest) h.getLevel().getBlockEntity(p);
    }

    private static void air(GameTestHelper h, BlockPos p) {
        h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static Player player(GameTestHelper h, BlockPos terminal) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(terminal.getX()+0.5, terminal.getY()+0.5, terminal.getZ()+0.5);
        return player;
    }

    private record Setup(ArcaneConnector connector, BlockPos terminal, Player player, ArcaneTerminalMenu menu) {}

    private static Setup setup(GameTestHelper h) {
        BlockPos origin = h.absolutePos(START);
        ArcaneConnector connector = connector(h, origin, Direction.NORTH);
        BlockPos terminal = origin.north();
        h.getLevel().setBlock(terminal, ArcaneMod.TERMINAL_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        Player player = player(h, terminal);
        return new Setup(connector, terminal, player, open(1, player, terminal, connector));
    }

    private static ArcaneTerminalMenu open(int id, Player player, BlockPos pos, ArcaneConnector connector) {
        return new ArcaneTerminalMenu(id, player.getInventory(),
            (ArcaneTerminal) player.level().getBlockEntity(pos), connector);
    }

    public static void topologyUsesFacesAndRadius(GameTestHelper h) {
        BlockPos p = h.absolutePos(START);
        ArcaneConnector c = connector(h, p, Direction.NORTH);
        verify(h, c.chests().isEmpty(), "Empty connector found a chest");
        ArcaneChest first = chest(h, p.east(), Tier.BASE);
        verify(h, c.chests().equals(List.of(first)), "Single adjacent chest did not invalidate empty topology");
        for (int i = 2; i <= 8; i++) chest(h, p.east(i), Tier.values()[i % Tier.values().length]);
        ArcaneChest above = chest(h, p.above(), Tier.FERRO);
        chest(h, p.above(2), Tier.OURO);
        chest(h, p.below(), Tier.ESMERALDA);
        chest(h, p.west(2), Tier.DIAMANTE);
        chest(h, p.south().west(), Tier.NETHERITA);
        List<ArcaneChest> graph = c.chests();
        verify(h, graph.size() == 10 && graph.contains(above), "Mixed horizontal/vertical topology has wrong size");
        verify(h, graph.stream().anyMatch(n -> n.getBlockPos().equals(p.east(7))), "Distance seven omitted");
        verify(h, graph.stream().noneMatch(n -> n.getBlockPos().equals(p.east(8))), "Distance eight admitted");
        air(h, p.east(3));
        verify(h, c.chests().size() == 5, "Gap did not disconnect the rest of the chain");
        chest(h, p.east(3), Tier.VAZIO);
        verify(h, c.chests().size() == 10, "Restoring the bridge did not reconnect the chain");
        h.succeed();
    }

    public static void connectorPreservesNeighborFaces(GameTestHelper h) {
        BlockPos pos = h.absolutePos(START);
        connector(h, pos, Direction.NORTH);
        BlockState panel = ArcaneMod.TERMINAL_BLOCK.get().defaultBlockState();
        for (Block material : List.of(Blocks.DIRT, Blocks.STONE, Blocks.OAK_PLANKS)) {
            for (Direction face : Direction.values()) h.getLevel().setBlockAndUpdate(pos.relative(face), material.defaultBlockState());
            verifyConnectorFaces(h, pos);
            for (Direction mount : Direction.values()) {
                BlockPos panelPos = pos.relative(mount);
                h.getLevel().setBlockAndUpdate(panelPos, panel.setValue(ArcaneTerminalBlock.FACING, mount));
                verify(h, ArcaneConnectorBlock.mounted(h.getLevel().getBlockState(pos), mount), "Missing terminal infill at " + mount);
                verifyConnectorFaces(h, pos);
                h.getLevel().setBlockAndUpdate(panelPos, material.defaultBlockState());
                verify(h, !ArcaneConnectorBlock.mounted(h.getLevel().getBlockState(pos), mount), "Stale terminal infill at " + mount);
            }
        }
        verifyConnectorFaces(h, pos);
        h.succeed();
    }

    private static void verifyConnectorFaces(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        BlockState connector = level.getBlockState(pos);
        verify(h, Block.isShapeFullBlock(connector.getShape(level, pos))
            && Block.isShapeFullBlock(connector.getCollisionShape(level, pos)) && connector.getLightBlock() == 15,
            "Changing face occlusion changed the connector's outline, collision or light attenuation");
        for (Direction face : Direction.values()) {
            boolean mounted = ArcaneConnectorBlock.mounted(connector, face);
            var occlusion = connector.getFaceOcclusionShape(face).toAabbs();
            double area = occlusion.stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
            double expectedArea = 4 * Math.pow(2.125 / 16, 2) + (mounted ? Math.pow(11.0 / 16, 2) : 0);
            verify(h, Math.abs(area - expectedArea) < 1e-8
                && occlusion.stream().anyMatch(box -> box.contains(.5, .5, .5)) == mounted,
                "Incorrect boundary mask on " + face + " (mounted: " + mounted + ")");
            BlockPos neighborPos = pos.relative(face);
            BlockState neighbor = level.getBlockState(neighborPos);
            verify(h, Block.shouldRenderFace(level, neighborPos, neighbor, connector, face.getOpposite()),
                "Connector culled the adjacent " + neighbor + " on " + face);
            if (!mounted) {
                verify(h, !Block.shouldRenderFace(level, pos, connector, neighbor, face),
                    "A solid neighbor must still hide connector faces marked for culling on " + face);
            }
        }
    }

    public static void terminalRequiresFrontAndDrops(GameTestHelper h) {
        BlockPos p = h.absolutePos(START);
        Direction front = Direction.EAST;
        var connector = connector(h, p, front);
        var panel = ArcaneMod.TERMINAL_BLOCK.get();
        Player actor = player(h, p.east());
        for (Direction face : Direction.values()) {
            BlockPos panelPos = p.relative(face);
            var hit = new BlockHitResult(Vec3.atCenterOf(p), face, p, false);
            var context = new BlockPlaceContext(actor, InteractionHand.MAIN_HAND,
                new ItemStack(ArcaneMod.TERMINAL_ITEM.get()), hit);
            var state = panel.getStateForPlacement(context);
            verify(h, state != null && state.getValue(ArcaneTerminalBlock.FACING) == face,
                "Panel did not orient toward " + face);
            var bounds = state.getShape(h.getLevel(), panelPos).bounds();
            var collision = state.getCollisionShape(h.getLevel(), panelPos).bounds();
            double[] min = {bounds.minX, bounds.minY, bounds.minZ};
            double[] max = {bounds.maxX, bounds.maxY, bounds.maxZ};
            for (Direction.Axis axis : Direction.Axis.values()) {
                int i = axis.ordinal();
                double expectedMin = axis != face.getAxis() ? 2.5 / 16
                    : face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 0 : .9;
                double expectedMax = axis != face.getAxis() ? 13.5 / 16
                    : face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? .1 : 1;
                verify(h, bounds.equals(collision) && Math.abs(min[i] - expectedMin) < 1e-6
                    && Math.abs(max[i] - expectedMax) < 1e-6, "Panel bounds differ from its mesh at " + face);
            }

            h.getLevel().setBlockAndUpdate(panelPos, state);
            BlockState linked = h.getLevel().getBlockState(p);
            for (Direction other : Direction.values()) {
                verify(h, ArcaneConnectorBlock.mounted(linked, other) == (face == other),
                    "Connector filled the wrong face when mounting " + face);
            }
            verify(h, connector == h.getLevel().getBlockEntity(p) && open(2, actor, panelPos, connector).stillValid(actor),
                "Panel on " + face + " lost the existing connector or storage menu");
            var otherHit = new BlockHitResult(Vec3.atCenterOf(p), face.getOpposite(), p, false);
            var otherContext = new BlockPlaceContext(actor, InteractionHand.MAIN_HAND,
                new ItemStack(ArcaneMod.TERMINAL_ITEM.get()), otherHit);
            verify(h, panel.getStateForPlacement(otherContext) == null, "Second terminal admitted on one connector");
            air(h, panelPos);
            verify(h, !ArcaneConnectorBlock.mounted(h.getLevel().getBlockState(p), face),
                "Removing the terminal did not restore the recess on " + face);
        }
        var north = panel.defaultBlockState().setValue(ArcaneTerminalBlock.FACING, Direction.NORTH);
        verify(h, !north.canSurvive(h.getLevel(),p.west(2)), "Panel survived in air");
        h.getLevel().setBlock(p.west(2).south(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        verify(h, !north.canSurvive(h.getLevel(),p.west(2)), "Panel survived on stone");
        chest(h, p.west(2).south(), Tier.BASE);
        verify(h, !north.canSurvive(h.getLevel(),p.west(2)), "Panel survived on a normal chest");
        var state = panel.defaultBlockState().setValue(ArcaneTerminalBlock.FACING, front);
        h.getLevel().setBlock(p.east(), state, Block.UPDATE_ALL);
        h.getLevel().destroyBlock(p, true);
        verify(h, h.getLevel().getBlockState(p.east()).isAir(), "Panel stayed after connector removal");
        h.succeedWhen(() -> {
            int returned = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p.east()).inflate(2)).stream()
                .filter(entity -> entity.getItem().is(ArcaneMod.TERMINAL_ITEM.get()))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
            verify(h, returned == 1, "Panel must drop once when support is destroyed, got " + returned);
        });
    }

    public static void groupsExactStacksAndSorts(GameTestHelper h) {
        Setup s = setup(h);
        ArcaneChest left = chest(h, s.connector.getBlockPos().west(), Tier.FERRO);
        ArcaneChest right = chest(h, s.connector.getBlockPos().east(), Tier.BASE);
        for (int i = 0; i < 24; i++) left.local.setItem(i, new ItemStack(Items.DIRT, 50));
        right.local.setItem(0, new ItemStack(Items.DIRT, 50));
        ItemStack named = new ItemStack(Items.DIRT, 9);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Terreno Arcano"));
        right.local.setItem(1, named);
        ItemStack damaged = new ItemStack(Items.IRON_PICKAXE);
        damaged.setDamageValue(10);
        right.local.setItem(2, damaged);
        right.local.setItem(3, new ItemStack(Items.IRON_PICKAXE));
        s.menu.setView(s.player, "", ArcaneTerminalMenu.COUNT_DESC, 0, new int[0], TerminalLayout.STANDARD);
        var page = s.menu.page();
        verify(h, page.size() == 5 && page.get(0).count() == 999 && page.get(1).count() == 251,
            "1250 items did not split into 999 and 251");
        verify(h, page.get(2).group().icon().has(DataComponents.CUSTOM_NAME), "Named item merged into plain dirt");
        verify(h, !page.get(3).group().key().equals(page.get(4).group().key()), "Damage data merged");
        s.menu.setView(s.player, "terreno", ArcaneTerminalMenu.ID_ASC, 0, new int[0], TerminalLayout.STANDARD);
        verify(h, s.menu.page().size() == 1 && s.menu.page().get(0).count() == 9, "Search did not match the custom name");
        s.menu.setView(s.player, "", ArcaneTerminalMenu.COUNT_ASC, 0, new int[0], TerminalLayout.STANDARD);
        verify(h, s.menu.page().get(0).count() == 1, "Ascending quantity failed");
        verify(h, left.local.getItem(0).getCount() == 50 && right.local.getItem(1).getCount() == 9,
            "Sorting changed physical slots");
        h.succeed();
    }

    public static void paginationAndPacketRoundTrip(GameTestHelper h) {
        Setup s = setup(h);
        ArcaneChest c = chest(h, s.connector.getBlockPos().east(), Tier.NETHERITA);
        var choices = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR)
            .sorted(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString())).limit(58).toList();
        for (int i = 0; i < choices.size(); i++) c.local.setItem(i, new ItemStack(choices.get(i)));
        s.menu.broadcastChanges();
        verify(h, s.menu.page().size() == 45 && s.menu.maxRow() == 1, "Virtual list has wrong dimensions");
        verify(h, s.menu.page().get(0).group().icon().is(choices.get(0)), "Ascending ID sort failed");
        s.menu.setView(s.player, "", ArcaneTerminalMenu.ID_ASC, 2, new int[0], TerminalLayout.STANDARD);
        verify(h, s.menu.page().size() == 43 && s.menu.page().get(0).group().icon().is(choices.get(15)),
            "Scroll did not select the correct rows");
        s.menu.setView(s.player, "", ArcaneTerminalMenu.ID_DESC, 0, new int[0], TerminalLayout.STANDARD);
        verify(h, s.menu.page().get(0).group().icon().is(choices.get(57)), "Descending ID sort failed");
        TerminalLayout narrow = TerminalLayout.fit(240, 223);
        verify(h, narrow.columns() == 11 && narrow.rows() == 2 && narrow.width() <= 240 && narrow.height() <= 223,
            "Compact layout must keep native slot size and fit the window");
        long oldRevision = s.menu.revision();
        s.menu.setView(s.player, "", ArcaneTerminalMenu.ID_ASC, 4, new int[0], narrow);
        verify(h, s.menu.row() == 4 && s.menu.maxRow() == 4 && s.menu.page().size() == 14
                && s.menu.page().get(0).group().icon().is(choices.get(44)) && s.menu.revision() > oldRevision,
            "Compact pagination skipped the wrong number of items");

        ArcaneInventory.restore(c.local, 0, new ItemStack(choices.get(0)), 50000);
        s.menu.setView(s.player, "", ArcaneTerminalMenu.ID_ASC, 0, new int[0], narrow);
        oldRevision = s.menu.revision();
        long oldMaxRow = s.menu.maxRow();
        c.local.getItem(0).grow(1);
        c.local.setChanged();
        s.menu.broadcastChanges();
        verify(h, s.menu.revision() > oldRevision && s.menu.maxRow() == oldMaxRow
                && s.menu.page().stream().allMatch(entry -> entry.count() == 999 && entry.group().count() == 50001),
            "An off-page change must refresh the full quantity without changing the visible counts");

        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            long total = (long) Integer.MAX_VALUE + 123;
            var entries = List.of(new TerminalPackets.ItemView(new ItemStack(Items.DIRT), 999, total));
            new TerminalPackets.Page(1, 12, 2, 5, narrow, entries).encode(buf);
            var decoded = TerminalPackets.Page.decode(buf);
            verify(h, decoded.revision() == 12 && decoded.layout().equals(narrow) && decoded.entries().get(0).count() == 999
                && decoded.entries().get(0).icon().getCount() == 1 && decoded.entries().get(0).totalCount() == total,
                "Packet did not preserve the visible and full quantities");
        } finally {
            buf.release();
        }
        h.succeed();
    }

    public static void twoViewersAndPartialTransfers(GameTestHelper h) {
        Setup s = setup(h);
        ArcaneChest c = chest(h, s.connector.getBlockPos().east(), Tier.VAZIO);
        c.local.setItem(0, new ItemStack(Items.DIRT, 50));
        Player other = player(h, s.terminal);
        var second = open(2, other, s.terminal, s.connector);
        s.menu.broadcastChanges();
        second.broadcastChanges();

        long original = s.menu.revision();
        s.menu.clickVirtual(s.player, original, 0, 1, false);
        second.clickVirtual(other, second.revision(), 0, 0, false);
        verify(h, s.menu.getCarried().getCount() == 25 && second.getCarried().getCount() == 25
            && c.local.getItem(0).isEmpty(), "Two viewers duplicated or lost items");
        s.menu.clickVirtual(s.player, original, 0, 0, false);
        verify(h, s.menu.getCarried().getCount() == 25, "Stale request was accepted");
        s.menu.clickVirtual(s.player, s.menu.revision(), 0, 1, false);
        verify(h, s.menu.getCarried().getCount() == 24 && c.local.getItem(0).getCount() == 1,
            "Right click deposit was not one");
        // Leave exactly four units of space, in the last matching chest slot.
        for (int i = 0; i < 8; i++) c.local.setItem(i, new ItemStack(Items.STONE, 64));
        c.local.setItem(8, new ItemStack(Items.DIRT, 60));
        s.menu.broadcastChanges();
        s.menu.clickVirtual(s.player, s.menu.revision(), 0, 0, false);
        verify(h, s.menu.getCarried().getCount() == 20 && c.local.getItem(8).getCount() == 64,
            "Partial deposit did not retain overflow on the cursor");
        air(h, s.connector.getBlockPos());
        verify(h, !s.menu.stillValid(s.player), "Broken connector left a writable menu");
        verify(h, c.local.getItem(8).getCount() == 64, "Connector removal touched chest contents");
        h.succeed();
    }

    public static void shiftClickPrefersExistingStacks(GameTestHelper h) {
        Setup s = setup(h);
        BlockPos p = s.connector.getBlockPos();
        ArcaneChest a = chest(h, p.east(), Tier.VAZIO);
        ArcaneChest b = chest(h, p.east(2), Tier.FERRO);
        b.local.setItem(0, new ItemStack(Items.IRON_INGOT, 52));
        s.player.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 20));
        s.menu.quickMoveStack(s.player, ArcaneTerminalMenu.PLAYER_START);
        verify(h, s.player.getInventory().getItem(9).isEmpty() && b.local.getItem(0).getCount() == 64
            && a.local.getItem(0).getCount() == 8, "Transfer used empty slots before existing equivalents");
        s.menu.clickVirtual(s.player, s.menu.revision(), 0, 0, true);
        int received = s.player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(Items.IRON_INGOT))
            .mapToInt(ItemStack::getCount).sum();
        verify(h, received == 72 && a.local.isEmpty() && b.local.isEmpty(), "Shift withdraw did not conserve inventory");
        h.succeed();
    }

    public static void shiftWithdrawWithStackpack(GameTestHelper h) {
        Setup s = setup(h);
        ArcaneChest chest = chest(h, s.connector.getBlockPos().east(), Tier.VAZIO);
        var inventory = s.player.getInventory();
        ItemStack dirt = new ItemStack(Items.DIRT);
        if (!ModList.get().isLoaded("stackpack")) {
            seedWithdrawal(s, chest, dirt, 500);
            shiftWithdraw(s.menu, s.player, 0);
            verify(h, inventory.getItem(0).getCount() == 64 && inventoryCount(s.player, dirt) == 500
                && chest.local.isEmpty(), "Without StackPack, one click still withdraws the entire entry in vanilla stacks");
            h.succeed();
            return;
        }

        Container equipment = stackpackEquipment(s.player);
        for (String tier : List.of("", "leather", "copper", "iron", "gold", "emerald", "diamond", "netherite")) {
            inventory.clearContent();
            equipBackpack(equipment, tier);
            int limit = inventory.getMaxStackSize(dirt);
            seedWithdrawal(s, chest, dirt, 500);
            shiftWithdraw(s.menu, s.player, 0);
            verify(h, inventory.getItem(0).is(Items.DIRT) && inventory.getItem(0).getCount() == limit
                && inventoryCount(s.player, dirt) == limit && chest.local.getItem(0).getCount() == 500 - limit,
                "Wrong one-click quantity for " + (tier.isEmpty() ? "no backpack" : tier) + " (" + limit + ")");
            ArcaneMod.LOGGER.info("Terminal Shift withdrawal with {}: received {}, retained {}",
                tier.isEmpty() ? "no backpack" : tier, limit, chest.local.getItem(0).getCount());
        }
        int limit = inventory.getMaxStackSize(dirt);
        shiftWithdraw(s.menu, s.player, 0);
        verify(h, inventory.getItem(1).getCount() == limit && inventoryCount(s.player, dirt) == 500
            && chest.local.isEmpty(), "Two netherite clicks must transfer 500 dirt with one stack per click");

        inventory.clearContent();
        seedWithdrawal(s, chest, dirt, 1000);
        verify(h, s.menu.page().size() == 2 && s.menu.page().get(1).count() == 1, "Expected a virtual remainder of one");
        shiftWithdraw(s.menu, s.player, 1);
        verify(h, inventoryCount(s.player, dirt) == limit && chest.local.getItem(0).getCount() == 1000 - limit,
            "The amount on a virtual slot must not limit a StackPack withdrawal");

        inventory.clearContent();
        equipBackpack(equipment, "leather");
        shiftWithdraw(s.menu, s.player, 0);
        int leatherLimit = inventory.getMaxStackSize(dirt);
        verify(h, inventoryCount(s.player, dirt) == leatherLimit
            && chest.local.getItem(0).getCount() == 1000 - limit - leatherLimit, "Backpack replacement was not applied");
        inventory.clearContent();
        equipBackpack(equipment, "");
        shiftWithdraw(s.menu, s.player, 0);
        verify(h, inventoryCount(s.player, dirt) == inventory.getMaxStackSize(dirt), "Backpack removal was not applied");

        inventory.clearContent();
        equipBackpack(equipment, "netherite");
        verifyStackpackWithdrawalSpace(h, s, chest, limit);
        verifySharedStackpackWithdrawal(h, s, chest, limit);
        h.succeed();
    }

    private static void verifyStackpackWithdrawalSpace(GameTestHelper h, Setup s, ArcaneChest chest, int limit) {
        var inventory = s.player.getInventory();
        ItemStack named = new ItemStack(Items.DIRT);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Arcane Dirt"));
        seedWithdrawal(s, chest, named, 500);
        inventory.setItem(1, new ItemStack(Items.DIRT, 20));
        inventory.setItem(12, named.copyWithCount(limit - 4));
        shiftWithdraw(s.menu, s.player, 0);
        verify(h, inventory.getItem(12).getCount() == limit && inventory.getItem(0).getCount() == limit - 4
            && ItemStack.isSameItemSameComponents(inventory.getItem(0), named) && inventory.getItem(1).getCount() == 20
            && chest.local.getItem(0).getCount() == 500 - limit,
            "Matching partial stacks must be filled before using empty slots, without mixing components");

        for (int i = 0; i < inventory.getNonEquipmentItems().size(); i++) inventory.setItem(i, new ItemStack(Items.STONE, limit));
        inventory.setItem(12, named.copyWithCount(limit - 3));
        shiftWithdraw(s.menu, s.player, 0);
        int remaining = 500 - limit - 3;
        verify(h, inventoryCount(s.player, named) == limit && chest.local.getItem(0).getCount() == remaining,
            "A nearly full inventory should accept only the three items that fit");
        shiftWithdraw(s.menu, s.player, 0);
        verify(h, inventoryCount(s.player, named) == limit && chest.local.getItem(0).getCount() == remaining,
            "An entirely full inventory must leave the source untouched");

        inventory.clearContent();
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 2);
        seedWithdrawal(s, chest, sword, 1);
        chest.local.setItem(1, sword.copy());
        s.menu.broadcastChanges();
        shiftWithdraw(s.menu, s.player, 0);
        verify(h, inventoryCount(s.player, sword) == 1 && ItemStack.isSameItemSameComponents(inventory.getItem(0), sword)
            && ItemStack.isSameItemSameComponents(chest.local.getItem(1), sword),
            "An enchanted non-stackable item must move alone and retain its enchantment");
    }

    private static void verifySharedStackpackWithdrawal(GameTestHelper h, Setup s, ArcaneChest chest, int limit) {
        s.player.getInventory().clearContent();
        Player other = player(h, s.terminal);
        equipBackpack(stackpackEquipment(other), "copper");
        var otherMenu = open(2, other, s.terminal, s.connector);
        ItemStack dirt = new ItemStack(Items.DIRT);
        int otherLimit = other.getInventory().getMaxStackSize(dirt);
        seedWithdrawal(s, chest, dirt, limit + otherLimit);
        otherMenu.broadcastChanges();
        shiftWithdraw(s.menu, s.player, 0);
        shiftWithdraw(otherMenu, other, 0);
        verify(h, inventoryCount(s.player, dirt) == limit && inventoryCount(other, dirt) == otherLimit && chest.local.isEmpty(),
            "Two viewers with different backpacks must withdraw from the shared stock without loss or duplication");

        ItemStack pearls = new ItemStack(Items.ENDER_PEARL);
        int storageLimit = chest.local.getMaxStackSize(pearls);
        seedWithdrawal(s, chest, pearls, storageLimit - 3);
        s.menu.setCarried(pearls.copyWithCount(5));
        s.menu.clickVirtual(s.player, s.menu.revision(), 0, 0, false);
        verify(h, chest.local.getItem(0).getCount() == storageLimit && chest.local.getItem(1).getCount() == 2
            && s.menu.getCarried().isEmpty(), "Deposits must follow the external storage limit instead of the backpack limit");
    }

    private static void seedWithdrawal(Setup s, ArcaneChest chest, ItemStack stack, int amount) {
        chest.local.clearContent();
        ArcaneInventory.restore(chest.local, 0, stack, amount);
        s.menu.broadcastChanges();
    }

    private static void shiftWithdraw(ArcaneTerminalMenu menu, Player player, int index) {
        menu.clickVirtual(player, menu.revision(), index, 0, true);
    }

    private static int inventoryCount(Player player, ItemStack stack) {
        return player.getInventory().getNonEquipmentItems().stream()
            .filter(candidate -> ItemStack.isSameItemSameComponents(candidate, stack)).mapToInt(ItemStack::getCount).sum();
    }

    private static Container stackpackEquipment(Player player) {
        try {
            Class<?> wearer = Class.forName("br.com.petrickfaria.stackpack.backpack.BackpackWearer");
            return (Container) wearer.getMethod("equipment", Player.class).invoke(null, player);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not access the loaded StackPack backpack equipment", error);
        }
    }

    private static void equipBackpack(Container equipment, String tier) {
        if (tier.isEmpty()) {
            equipment.setItem(0, ItemStack.EMPTY);
            return;
        }
        var id = Identifier.fromNamespaceAndPath("stackpack", tier + "_backpack");
        ItemStack backpack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        if (backpack.isEmpty()) throw new IllegalStateException("Missing StackPack backpack " + id);
        equipment.setItem(0, backpack);
    }

    public static void enderChannelsStayPrivateAndDeduplicate(GameTestHelper h) {
        Setup s = setup(h);
        BlockPos p = s.connector.getBlockPos();
        chest(h, p.east(), Tier.ENDER);
        ArcaneChest second = chest(h, p.east(2), Tier.ENDER);
        ArcaneChest third = chest(h, p.above(), Tier.ENDER);
        third.channel = 2;
        var ender = EnderStorage.get(h.getLevel().getServer());
        ender.inventory(s.player.getUUID(), 1).setItem(0, new ItemStack(Items.EMERALD, 40));
        ender.inventory(s.player.getUUID(), 2).setItem(0, new ItemStack(Items.EMERALD, 35));
        s.menu.broadcastChanges();
        verify(h, s.menu.inventoryCount() == 2 && s.menu.page().get(0).count() == 75,
            "Same-channel Ender chests counted twice");
        Player other = player(h, s.terminal);
        var privateMenu = open(2, other, s.terminal, s.connector);
        privateMenu.broadcastChanges();
        verify(h, privateMenu.page().isEmpty(), "Other player's Ender contents leaked");
        second.channel = 3;
        s.menu.broadcastChanges();
        verify(h, s.menu.inventoryCount() == 3 && s.menu.page().get(0).count() == 75,
            "Changing a connected Ender channel gave wrong contents");
        h.succeed();
    }

    public static void reinstallAndPersistLargeStacks(GameTestHelper h) {
        Setup s = setup(h);
        BlockPos p = s.connector.getBlockPos();
        ArcaneChest chest = chest(h, p.east(), Tier.BASE);
        chest.local.setItem(0, new ItemStack(Items.EMERALD));
        chest.local.getItem(0).setCount(300);
        chest.local.setChanged();
        CompoundTag saved = chest.saveWithFullMetadata(h.getLevel().registryAccess());
        air(h, s.terminal);
        verify(h, !s.menu.stillValid(s.player) && chest.local.getItem(0).getCount() == 300,
            "Breaking the terminal changed storage");
        air(h, p);
        ArcaneConnector replacement = connector(h, p, Direction.NORTH);
        h.getLevel().setBlock(s.terminal, ArcaneMod.TERMINAL_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        var menu = open(3, s.player, s.terminal, replacement);
        chest.local.clearContent();
        chest.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), saved));
        menu.broadcastChanges();
        verify(h, !s.menu.stillValid(s.player) && menu.stillValid(s.player) && menu.page().get(0).count() == 300,
            "Reloaded large stack or replaced connector was not restored safely");
        h.succeed();
    }

    public static void copperChestIntegratesWithStorage(GameTestHelper h) {
        Setup s = setup(h);
        ArcaneChest chest = chest(h, s.connector.getBlockPos().east(), Tier.BASE);
        ArcaneInventory.restore(chest.local, 0, new ItemStack(Items.EMERALD), 300);
        ArcaneMenu menu = (ArcaneMenu) chest.createMenu(2, s.player.getInventory(), s.player);
        menu.setCarried(Tier.COBRE.gem());
        menu.clicked(ArcaneMenu.GEM, 0, ClickType.PICKUP, s.player);
        verify(h, chest.tier() == Tier.COBRE && menu.getCarried().is(Tier.BASE.gem().getItem())
            && chest.local.getItem(0).getCount() == 300, "Amethyst to copper upgrade lost the gem or the legacy stack");
        verify(h, menu.visibleRows() == 4 && !menu.showsScrollbar() && !menu.getSlot(36).isActive(),
            "Copper must open with four rows and no scrollbar");

        var inventory = h.getLevel().getCapability(Capabilities.Item.BLOCK, chest.getBlockPos(), Direction.UP);
        verify(h, inventory != null && inventory.size() == 36, "Automation must see exactly 36 copper slots");
        var ingot = ItemResource.of(Items.COPPER_INGOT);
        try (var txn = Transaction.openRoot()) {
            verify(h, inventory.insert(35, ingot, 12, txn) == 12 && inventory.insert(36, ingot, 1, txn) == 0
                && inventory.extract(35, ingot, 2, txn) == 2, "Copper automation did not honor the last slot");
            txn.commit();
        }

        var registries = h.getLevel().registryAccess();
        CompoundTag saved = chest.saveWithFullMetadata(registries);
        chest.local.clearContent();
        chest.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        verify(h, chest.local.getItem(0).getCount() == 300 && chest.local.getItem(35).getCount() == 10,
            "Copper did not preserve the legacy stack and last slot on reload");

        s.menu.broadcastChanges();
        verify(h, s.connector.chests().equals(List.of(chest)) && s.menu.page().getFirst().count() == 10,
            "The terminal did not see the ingots in the last copper slot");
        s.menu.clickVirtual(s.player, s.menu.revision(), 0, 0, false);
        verify(h, s.menu.getCarried().is(Items.COPPER_INGOT) && s.menu.getCarried().getCount() == 10
            && chest.local.getItem(35).isEmpty(), "Terminal extraction failed for copper storage");
        s.menu.clickVirtual(s.player, s.menu.revision(), 0, 0, false);
        verify(h, s.menu.getCarried().isEmpty() && s.menu.page().getFirst().count() == 10,
            "Terminal insertion failed for copper storage");

        menu.setCarried(Tier.FERRO.gem());
        menu.clicked(ArcaneMenu.GEM, 0, ClickType.PICKUP, s.player);
        verify(h, chest.tier() == Tier.FERRO && menu.getCarried().is(Tier.COBRE.gem().getItem())
            && chest.local.getItem(0).getCount() == 300 && chest.local.getItem(1).getCount() == 10,
            "Copper to iron upgrade lost the gem or stored items");
        menu.removed(s.player);
        h.succeed();
    }

    private static ItemStack craftItem(Setup setup, int cell) {
        return setup.menu.getSlot(ArcaneTerminalMenu.CRAFT_START + cell).getItem();
    }

    private static void setCraft(Setup setup, int cell, ItemStack stack) {
        setup.menu.getSlot(ArcaneTerminalMenu.CRAFT_START + cell).set(stack);
    }

    public static void terminalCraftsAndReturnsOutputToNetwork(GameTestHelper h) {
        Setup s = setup(h);
        ArcaneChest store = chest(h, s.connector.getBlockPos().east(), Tier.FERRO);
        setCraft(s, 0, new ItemStack(Items.OAK_PLANKS, 3));
        setCraft(s, 3, new ItemStack(Items.OAK_PLANKS, 3));
        int result = ArcaneTerminalMenu.RESULT_SLOT;
        verify(h, s.menu.getSlot(result).getItem().is(Items.STICK)
            && s.menu.getSlot(result).getItem().getCount() == 4, "Vanilla stick output was not computed");
        s.menu.clicked(result, 0, net.minecraft.world.inventory.ClickType.PICKUP, s.player);
        verify(h, s.menu.getCarried().is(Items.STICK) && s.menu.getCarried().getCount() == 4
            && craftItem(s, 0).getCount() == 2 && craftItem(s, 3).getCount() == 2, "Pickup did not consume one recipe");
        s.menu.clickVirtual(s.player, s.menu.revision(), 0, 0, false);
        verify(h, s.menu.getCarried().isEmpty() && store.local.getItem(0).getCount() == 4, "Result deposit failed");
        s.menu.clicked(result, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, s.player);
        int sticks = s.player.getInventory().getNonEquipmentItems().stream().filter(item -> item.is(Items.STICK))
            .mapToInt(ItemStack::getCount).sum();
        verify(h, sticks == 8 && craftItem(s, 0).isEmpty() && craftItem(s, 3).isEmpty()
            && s.menu.getSlot(result).getItem().isEmpty(), "Shift did not repeat crafting correctly");
        h.succeed();
    }

    public static void craftingReturnsVanillaRemainders(GameTestHelper h) {
        Setup s = setup(h);
        for (int c = 0; c < 3; c++) {
            setCraft(s, c, new ItemStack(Items.MILK_BUCKET));
            setCraft(s, 6+c, new ItemStack(Items.WHEAT));
        }
        setCraft(s, 3, new ItemStack(Items.SUGAR));
        setCraft(s, 4, new ItemStack(Items.EGG));
        setCraft(s, 5, new ItemStack(Items.SUGAR));
        s.menu.clicked(ArcaneTerminalMenu.RESULT_SLOT, 0, net.minecraft.world.inventory.ClickType.PICKUP, s.player);
        verify(h, s.menu.getCarried().is(Items.CAKE), "Cake recipe did not craft");
        for (int c = 0; c < 3; c++) {
            verify(h, craftItem(s, c).is(Items.BUCKET) && craftItem(s, c).getCount() == 1,
                "Milk bucket remainder was lost");
            verify(h, craftItem(s, 3+c).isEmpty() && craftItem(s, 6+c).isEmpty(), "Cake ingredients were not consumed");
        }
        h.succeed();
    }

    public static void craftingGridsPersistAndStayPrivate(GameTestHelper h) {
        Setup s = setup(h);
        var chestPos = s.connector.getBlockPos().east();
        ArcaneChest chest = chest(h, chestPos, Tier.VAZIO);
        Player neighbor = player(h, s.terminal);
        ArcaneTerminalMenu other = open(2, neighbor, s.terminal, s.connector);

        setCraft(s, 0, new ItemStack(Items.OAK_PLANKS, 4));
        setCraft(s, 3, new ItemStack(Items.OAK_PLANKS, 2));
        ItemStack customized = new ItemStack(Items.BIRCH_PLANKS, 5);
        customized.set(DataComponents.CUSTOM_NAME, Component.literal("Private stack"));
        other.getSlot(ArcaneTerminalMenu.CRAFT_START + 8).set(customized.copy());
        verify(h, other.getSlot(ArcaneTerminalMenu.CRAFT_START).getItem().isEmpty(), "Players share a crafting grid");
        verify(h, !s.menu.clickMenuButton(s.player, 1), "The removed clear action is still reachable");
        s.menu.removed(s.player);
        other.removed(neighbor);
        verify(h, chest.local.isEmpty() && s.player.getInventory().isEmpty() && neighbor.getInventory().isEmpty(),
            "Closing a grid moved ingredients out of storage");

        air(h, chestPos);
        var before = (ArcaneTerminal) h.getLevel().getBlockEntity(s.terminal);
        var reloaded = new ArcaneTerminal(s.terminal, before.getBlockState());
        reloaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), before.saveWithFullMetadata(h.getLevel().registryAccess())));
        h.getLevel().setBlockEntity(reloaded);

        ArcaneTerminalMenu ownerReopened = open(3, s.player, s.terminal, s.connector);
        ArcaneTerminalMenu neighborReopened = open(4, neighbor, s.terminal, s.connector);
        verify(h, ownerReopened.getSlot(1).getItem().is(Items.OAK_PLANKS)
                && ownerReopened.getSlot(1).getItem().getCount() == 4
                && ownerReopened.getSlot(4).getItem().getCount() == 2
                && ownerReopened.getSlot(0).getItem().is(Items.STICK)
                && ownerReopened.getSlot(9).getItem().isEmpty(),
            "Reload did not restore the owner's recipe and slot counts");
        verify(h, ItemStack.matches(customized, neighborReopened.getSlot(9).getItem()),
            "Reload did not restore the second player's exact stack");
        ownerReopened.broadcastChanges();
        verify(h, ownerReopened.page().isEmpty(), "Private ingredients leaked into the network");

        BlockPos secondPos = s.terminal.above(3);
        var secondConnector = connector(h, secondPos.south(), Direction.NORTH);
        h.getLevel().setBlockAndUpdate(secondPos, ArcaneMod.TERMINAL_BLOCK.get().defaultBlockState());
        verify(h, open(5, s.player, secondPos, secondConnector).getSlot(1).getItem().isEmpty(),
            "The same player's ingredients leaked to another terminal");
        h.succeed();
    }

    public static void breakingPanelDropsPrivateGridsOnce(GameTestHelper h) {
        checkPrivateGridDrops(h, false);
    }

    public static void breakingConnectorDropsPrivateGridsOnce(GameTestHelper h) {
        checkPrivateGridDrops(h, true);
    }

    private static void checkPrivateGridDrops(GameTestHelper h, boolean breakConnector) {
        Setup s = setup(h);
        Player neighbor = player(h, s.terminal);
        var other = open(2, neighbor, s.terminal, s.connector);
        other.getSlot(ArcaneTerminalMenu.CRAFT_START + 8).set(new ItemStack(Items.IRON_INGOT, 13));
        other.removed(neighbor);
        setCraft(s, 0, new ItemStack(Items.OAK_PLANKS, 5));
        setCraft(s, 3, new ItemStack(Items.OAK_PLANKS, 3));
        verify(h, s.menu.getSlot(0).getItem().is(Items.STICK), "Missing recipe before breaking the block");

        h.getLevel().destroyBlock(breakConnector ? s.connector.getBlockPos() : s.terminal, true);
        verify(h, !s.menu.stillValid(s.player), "Removed panel accepted changes from an open menu");
        s.menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, s.player);
        s.menu.removed(s.player);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(s.terminal).inflate(2));
        int planks = drops.stream().filter(e -> e.getItem().is(Items.OAK_PLANKS)).mapToInt(e -> e.getItem().getCount()).sum();
        int iron = drops.stream().filter(e -> e.getItem().is(Items.IRON_INGOT)).mapToInt(e -> e.getItem().getCount()).sum();
        verify(h, planks == 8 && iron == 13 && s.player.getInventory().isEmpty(),
            "Expected exactly one drop of every online and offline ingredient stack");
        h.succeed();
    }

    public static void breakingPanelRespectsBlockDropsRule(GameTestHelper h) {
        Setup s = setup(h);
        setCraft(s, 1, new ItemStack(Items.IRON_INGOT, 9));
        var rules = h.getLevel().getGameRules();
        boolean old = rules.get(GameRules.BLOCK_DROPS);
        try {
            rules.set(GameRules.BLOCK_DROPS, false, h.getLevel().getServer());
            h.getLevel().destroyBlock(s.terminal, true);
        } finally {
            rules.set(GameRules.BLOCK_DROPS, old, h.getLevel().getServer());
        }
        verify(h, h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(s.terminal).inflate(2)).isEmpty()
            && craftItem(s, 1).isEmpty(), "Ingredient drops ignored the world's block drops rule");
        h.succeed();
    }

    public static void manualCraftUsesNetworkAndPlayerItems(GameTestHelper h) {
        Setup s = setup(h);
        ArcaneChest store = chest(h, s.connector.getBlockPos().east(), Tier.VAZIO);
        store.local.setItem(0, new ItemStack(Items.OAK_PLANKS, 3));
        s.player.getInventory().setItem(0, new ItemStack(Items.BIRCH_PLANKS, 3));
        s.menu.broadcastChanges();
        s.menu.clickVirtual(s.player, s.menu.revision(), 0, 1, true);
        int hotbar = ArcaneTerminalMenu.PLAYER_START + 27;
        s.menu.clicked(hotbar, 0, net.minecraft.world.inventory.ClickType.PICKUP, s.player);
        s.menu.clicked(ArcaneTerminalMenu.CRAFT_START + 3, 0, net.minecraft.world.inventory.ClickType.PICKUP, s.player);
        verify(h, craftItem(s, 0).is(Items.OAK_PLANKS) && craftItem(s, 3).is(Items.BIRCH_PLANKS)
            && store.local.isEmpty() && s.player.getInventory().getItem(0).isEmpty(),
            "Ingredients did not move from both inventories");
        s.menu.clicked(ArcaneTerminalMenu.RESULT_SLOT, 0, net.minecraft.world.inventory.ClickType.PICKUP, s.player);
        verify(h, s.menu.getCarried().is(Items.STICK) && s.menu.getCarried().getCount() == 4
            && craftItem(s, 0).getCount() == 2 && craftItem(s, 3).getCount() == 2,
            "The native crafting grid did not consume one ingredient from each stack");
        h.succeed();
    }

    public static void shiftRightPopulatesCraftingAndFullResultStays(GameTestHelper h) {
        Setup s = setup(h);
        ArcaneChest store = chest(h,s.connector.getBlockPos().east(),Tier.VAZIO);
        store.local.setItem(0,new ItemStack(Items.OAK_PLANKS,8));
        s.menu.broadcastChanges();
        s.menu.clickVirtual(s.player,s.menu.revision(),0,1,true);
        verify(h,craftItem(s,0).getCount()==8 && store.local.isEmpty(),"Shift-right did not target crafting");
        setCraft(s,3,craftItem(s,0).split(4));
        for (int slot=0;slot<36;slot++) s.player.getInventory().setItem(slot,new ItemStack(Items.COBBLESTONE,64));
        verify(h,s.menu.quickMoveStack(s.player,ArcaneTerminalMenu.RESULT_SLOT).isEmpty()
            && craftItem(s,0).getCount()==4 && craftItem(s,3).getCount()==4
            && s.menu.getSlot(ArcaneTerminalMenu.RESULT_SLOT).getItem().is(Items.STICK),
            "Crafting with full destination consumed ingredients");
        h.succeed();
    }

    public static void newRecipesMatchSpecifiedPatterns(GameTestHelper h) {
        Setup s = setup(h);
        var gem = Tier.BASE.gem();
        ItemStack stone=new ItemStack(Items.SMOOTH_STONE);
        ItemStack wood=new ItemStack(Items.BIRCH_PLANKS);
        ItemStack chest=new ItemStack(Items.CHEST);
        ItemStack table=new ItemStack(Items.CRAFTING_TABLE);
        ItemStack[] connector={stone,gem,stone,wood,chest,wood,stone,wood,stone};
        ItemStack[] panel={wood,gem,wood,wood,table,wood,wood,chest,wood};
        for (int slot=0;slot<9;slot++) setCraft(s,slot,connector[slot].copy());
        verify(h,s.menu.getSlot(ArcaneTerminalMenu.RESULT_SLOT).getItem().is(ArcaneMod.CONNECTOR_ITEM.get()),
            "Connector recipe does not match the approved arrangement");
        for (int slot=0;slot<9;slot++) setCraft(s,slot,panel[slot].copy());
        verify(h,s.menu.getSlot(ArcaneTerminalMenu.RESULT_SLOT).getItem().is(ArcaneMod.TERMINAL_ITEM.get()),
            "Terminal recipe does not match the approved arrangement");
        h.succeed();
    }
}
