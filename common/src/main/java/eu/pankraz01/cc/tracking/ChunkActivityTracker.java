package eu.pankraz01.cc.tracking;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;

import eu.pankraz01.cc.util.RegionHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

/**
 * Tracks chunk mutation flags and last activity timestamps per dimension.
 * Persists via SavedData.
 */
public final class ChunkActivityTracker {
    private final Logger logger;

    public ChunkActivityTracker(Logger logger) {
        this.logger = logger;
    }

    public void markDirty(ServerLevel level, ChunkPos pos) {
        ChunkActivitySavedData.getOrCreate(level).markDirty(pos);
        logger.debug("Marked chunk {} in {} as dirty", pos, level.dimension().location());
    }

    public void markActivity(ServerLevel level, ChunkPos pos, long gameTime) {
        ChunkActivitySavedData.getOrCreate(level).markActivity(pos, gameTime);
    }

    public boolean isDirty(ServerLevel level, ChunkPos pos) {
        return ChunkActivitySavedData.getOrCreate(level).isDirty(pos);
    }

    public long lastActivity(ServerLevel level, ChunkPos pos) {
        return ChunkActivitySavedData.getOrCreate(level).lastActivity(pos);
    }

    public Set<ChunkPos> findCleanCandidates(ServerLevel level, long olderThanTick, long gameTime) {
        ChunkActivitySavedData storage = ChunkActivitySavedData.getOrCreate(level);
        Set<ChunkPos> candidates = new HashSet<>();
        for (Map.Entry<Long, Long> entry : storage.allActivity().entrySet()) {
            ChunkPos pos = new ChunkPos(entry.getKey());
            if (storage.isDirty(pos)) {
                continue;
            }
            long last = entry.getValue();
            if (gameTime - last >= olderThanTick) {
                candidates.add(pos);
            }
        }
        return candidates;
    }

    public void clear(ServerLevel level, ChunkPos pos) {
        ChunkActivitySavedData.getOrCreate(level).clear(pos);
    }

    /**
    * Optional initial scan to seed activity data for existing region files.
    */
    public void scanExisting(ServerLevel level, long gameTime, boolean markAsDirty) {
        Path regionDir = RegionHelper.resolveRegionDir(level);
        if (regionDir == null || !Files.exists(regionDir)) {
            return;
        }
        try {
            Files.list(regionDir)
                .filter(p -> p.getFileName().toString().endsWith(".mca"))
                .forEach(path -> scanRegionFile(level, path, gameTime, markAsDirty));
        } catch (IOException e) {
            logger.error("Failed to scan region directory {} for {}", regionDir, level.dimension().location(), e);
        }
    }

    private void scanRegionFile(ServerLevel level, Path regionPath, long gameTime, boolean markAsDirty) {
        String name = regionPath.getFileName().toString();
        String[] parts = name.split("\\.");
        if (parts.length < 4) {
            return;
        }
        int regionX = Integer.parseInt(parts[1]);
        int regionZ = Integer.parseInt(parts[2]);

        RegionStorageInfo info = new RegionStorageInfo(level.getServer().getWorldData().getLevelName(), level.dimension(), "region");
        try (RegionFile regionFile = RegionHelper.openRegionFile(info, regionPath, regionPath.getParent(), logger)) {
            if (regionFile == null) {
                return;
            }
            for (int x = 0; x < 32; x++) {
                for (int z = 0; z < 32; z++) {
                    ChunkPos pos = new ChunkPos((regionX << 5) + x, (regionZ << 5) + z);
                    if (regionFile.hasChunk(pos)) {
                        if (markAsDirty) {
                            markDirty(level, pos);
                        } else {
                            markActivity(level, pos, gameTime);
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.error("Failed to scan region file {} in {}", regionPath, level.dimension().location(), e);
        }
    }
}
