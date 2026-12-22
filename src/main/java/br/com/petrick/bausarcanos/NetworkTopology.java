package br.com.petrick.bausarcanos;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-thread index of loaded connectors, keyed by level and chunk. */
@Mod.EventBusSubscriber(modid = ArcaneMod.ID)
final class NetworkTopology {
    private static final Map<ServerLevel, Map<Long, Map<BlockPos, ArcaneConnector>>> LOADED = new HashMap<>();

    private NetworkTopology() {}

    static void register(ServerLevel level, ArcaneConnector connector) {
        BlockPos pos = connector.getBlockPos();
        LOADED.computeIfAbsent(level, ignored -> new HashMap<>())
            .computeIfAbsent(new ChunkPos(pos).toLong(), ignored -> new HashMap<>())
            .put(pos, connector);
    }

    static void unregister(ServerLevel level, ArcaneConnector connector) {
        BlockPos pos = connector.getBlockPos();
        var chunks = LOADED.get(level);
        if (chunks == null) return;
        long key = new ChunkPos(pos).toLong();
        var connectors = chunks.get(key);
        if (connectors != null) {
            connectors.remove(pos, connector);
            if (connectors.isEmpty()) chunks.remove(key);
        }
        if (chunks.isEmpty()) LOADED.remove(level);
    }

    static void chestChanged(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        int range = ArcaneConnector.RANGE;
        visit(serverLevel, pos.getX() - range, pos.getZ() - range,
            pos.getX() + range, pos.getZ() + range, connector -> {
                if (connector.inRange(pos)) connector.invalidateTopology();
            });
    }

    private static void visit(ServerLevel level, int x0, int z0, int x1, int z1,
                              Consumer<ArcaneConnector> visit) {
        var chunks = LOADED.get(level);
        if (chunks == null) return;
        for (int x = x0 >> 4; x <= (x1 >> 4); x++) {
            for (int z = z0 >> 4; z <= (z1 >> 4); z++) {
                var connectors = chunks.get(ChunkPos.asLong(x, z));
                if (connectors != null) connectors.values().forEach(visit);
            }
        }
    }

    @SubscribeEvent
    public static void chunkChanged(ChunkEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
            || !(event.getChunk() instanceof LevelChunk)) return;
        ChunkPos chunk = event.getChunk().getPos();
        int range = ArcaneConnector.RANGE;
        level.getServer().execute(() -> visit(level, chunk.getMinBlockX() - range,
            chunk.getMinBlockZ() - range, chunk.getMaxBlockX() + range,
            chunk.getMaxBlockZ() + range, ArcaneConnector::invalidateTopology));
    }

    @SubscribeEvent
    public static void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LOADED.remove(level);
    }
}
