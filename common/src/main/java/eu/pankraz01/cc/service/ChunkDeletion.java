package eu.pankraz01.cc.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;

import eu.pankraz01.cc.config.ChunkCleanerConfig;
import eu.pankraz01.cc.util.RegionHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Handles low-level deletion of chunk data from region files.
 */
public final class ChunkDeletion {
    private final Logger logger;
    private final ChunkCleanerConfig config;

    public ChunkDeletion(Logger logger, ChunkCleanerConfig config) {
        this.logger = logger;
        this.config = config;
    }

    public boolean deleteChunkData(ServerLevel level, ChunkPos pos) {
        // Safety: never touch loaded chunks.
        if (level.getChunkSource().hasChunk(pos.x, pos.z)) {
            logger.debug("Skip deletion of loaded chunk {} in {}", pos, level.dimension().location());
            return false;
        }

        boolean regionCleared = clearStorage(level, pos, "region", true);
        clearStorage(level, pos, "poi", false);
        clearStorage(level, pos, "entities", false);
        return regionCleared;
    }

    private String levelName(ServerLevel level) {
        return level.getServer().getWorldData().getLevelName();
    }

    private boolean clearStorage(ServerLevel level, ChunkPos pos, String storageName, boolean createDirIfMissing) {
        Path storageDir = "region".equals(storageName)
            ? RegionHelper.resolveRegionDir(level)
            : RegionHelper.resolveStorageDir(level, storageName);
        if (storageDir == null) {
            logger.warn("Could not resolve {} directory for {}", storageName, level.dimension().location());
            return false;
        }

        if (!Files.exists(storageDir)) {
            if (!createDirIfMissing) {
                return false;
            }
            try {
                Files.createDirectories(storageDir);
            } catch (IOException e) {
                logger.error("Failed to ensure {} directory exists at {}", storageName, storageDir, e);
                return false;
            }
        }

        Path regionFilePath = storageDir.resolve(String.format("r.%d.%d.mca", pos.getRegionX(), pos.getRegionZ()));
        if (!Files.exists(regionFilePath) && !"region".equals(storageName)) {
            return false;
        }

        RegionStorageInfo storageInfo = new RegionStorageInfo(levelName(level), level.dimension(), storageName);
        RegionFile regionFile = RegionHelper.openRegionFile(storageInfo, regionFilePath, storageDir, logger);
        if (regionFile == null) {
            return false;
        }
        boolean cleared;
        boolean emptyAfterClear = false;
        try (regionFile) {
            if (!regionFile.hasChunk(pos)) {
                if ("region".equals(storageName)) {
                    logger.debug("Chunk {} in {} has no persisted data", pos, level.dimension().location());
                }
                return false;
            }
            regionFile.clear(pos);
            regionFile.flush();
            cleared = true;
            emptyAfterClear = config.cleaner.deleteEmptyRegionFiles && isRegionFileEmpty(regionFile, pos.getRegionX(), pos.getRegionZ());
            if ("region".equals(storageName)) {
                logger.info("Deleted chunk {} data in {}", pos, level.dimension().location());
            } else {
                logger.debug("Deleted chunk {} {} data in {}", pos, storageName, level.dimension().location());
            }
        } catch (IOException e) {
            if ("region".equals(storageName)) {
                logger.error("Failed to delete chunk {} in {}", pos, level.dimension().location(), e);
            } else {
                logger.warn("Failed to delete chunk {} {} data in {}", pos, storageName, level.dimension().location(), e);
            }
            return false;
        }

        if (cleared && emptyAfterClear) {
            try {
                Files.deleteIfExists(regionFilePath);
                logger.info("Deleted empty {} file {}", storageName, regionFilePath.getFileName());
            } catch (IOException e) {
                logger.warn("Could not delete empty {} file {}", storageName, regionFilePath, e);
            }
        }
        return cleared;
    }

    private boolean isRegionFileEmpty(RegionFile regionFile, int regionX, int regionZ) {
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                ChunkPos check = new ChunkPos((regionX << 5) + x, (regionZ << 5) + z);
                if (regionFile.hasChunk(check)) {
                    return false;
                }
            }
        }
        return true;
    }
}
