package br.com.petrick.bausarcanos;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;

public class EnderStorage extends SavedData {
    private record StoredSlot(int slot, ItemStack stack, int count) {
        private static final Codec<StoredSlot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, 80).fieldOf("Slot").forGetter(StoredSlot::slot),
            ItemStack.MAP_CODEC.forGetter(StoredSlot::stack),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("ArcaneCount").forGetter(StoredSlot::count))
            .apply(instance, StoredSlot::new));
    }

    static final Codec<EnderStorage> CODEC = Codec.unboundedMap(
        Codec.STRING, StoredSlot.CODEC.listOf().fieldOf("Items").codec())
        .fieldOf("Channels").xmap(EnderStorage::load, EnderStorage::save).codec();
    private static final String DATA_ID = ArcaneMod.ID + "/ender";
    private static final SavedDataType<EnderStorage> TYPE = new SavedDataType<>(
        DATA_ID, EnderStorage::new, CODEC, null);

    private final Map<String, SimpleContainer> inventories = new HashMap<>();

    public static EnderStorage get(MinecraftServer server) {
        var level = server.overworld();
        var storage = level.getDataStorage();
        var loaded = storage.get(TYPE);
        if (loaded != null) return loaded;

        var root = server.getWorldPath(LevelResource.ROOT).resolve("data");
        var current = root.resolve(DATA_ID + ".dat");
        if (Files.exists(current)) {
            throw new IllegalStateException("Could not load current Arcane Ender inventories");
        }
        var legacy = root.resolve("bausarcanos_ender.dat");
        try {
            Files.createDirectories(current.getParent());
            if (!Files.exists(legacy)) return storage.computeIfAbsent(TYPE);
            var data = new EnderStorage();
            var legacyTag = NbtIo.readCompressed(legacy, NbtAccounter.unlimitedHeap());
            var channels = legacyTag.getCompoundOrEmpty("data").getCompoundOrEmpty("Channels");
            for (String key : channels.keySet()) {
                var inventory = data.create();
                var input = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), channels.getCompoundOrEmpty(key));
                ArcaneInventory.load(inventory, input);
                data.inventories.put(key, inventory);
            }
            storage.set(TYPE, data);
            return data;
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read the legacy Arcane Ender inventory", exception);
        }
    }

    public SimpleContainer inventory(UUID owner, int channel) {
        if (channel < 1 || channel > 5) throw new IllegalArgumentException("channel");
        return inventories.computeIfAbsent(owner + ":" + channel, key -> create());
    }

    private SimpleContainer create() {
        return new ArcaneInventory(81, this::setDirty);
    }

    private static EnderStorage load(Map<String, List<StoredSlot>> channels) {
        var data = new EnderStorage();
        channels.forEach((key, slots) -> {
            var inventory = data.create();
            for (var slot : slots) ArcaneInventory.restore(inventory, slot.slot(), slot.stack(), slot.count());
            data.inventories.put(key, inventory);
        });
        return data;
    }

    private Map<String, List<StoredSlot>> save() {
        Map<String, List<StoredSlot>> channels = new HashMap<>();
        inventories.forEach((key, inventory) -> {
            var items = new ArrayList<StoredSlot>();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (!stack.isEmpty()) items.add(new StoredSlot(slot, stack.copyWithCount(1), stack.getCount()));
            }
            channels.put(key, items);
        });
        return channels;
    }
}
