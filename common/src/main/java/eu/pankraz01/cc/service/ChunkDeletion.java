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

        Path regionDir = RegionHelper.resolveRegionDir(level);
        if (regionDir == null) {
            logger.warn("Could not resolve region directory for {}", level.dimension().location());
            return false;
        }

        try {
            Files.createDirectories(regionDir);
        } catch (IOException e) {
            logger.error("Failed to ensure region directory exists at {}", regionDir, e);
            return false;
        }

        Path regionFilePath = regionDir.resolve(String.format("r.%d.%d.mca", pos.getRegionX(), pos.getRegionZ()));
        RegionStorageInfo storageInfo = new RegionStorageInfo(levelName(level), level.dimension(), "region");

        RegionFile regionFile = RegionHelper.openRegionFile(storageInfo, regionFilePath, regionDir, logger);
        if (regionFile == null) {
            return false;
        }
        try (regionFile) {
            if (!regionFile.hasChunk(pos)) {
                logger.debug("Chunk {} in {} has no persisted data", pos, level.dimension().location());
                return false;
            }
            regionFile.clear(pos);
            regionFile.flush();
            logger.info("Deleted chunk {} data in {}", pos, level.dimension().location());
            return true;
        } catch (IOException e) {
            logger.error("Failed to delete chunk {} in {}", pos, level.dimension().location(), e);
            return false;
        }
    }

    private String levelName(ServerLevel level) {
        return level.getServer().getWorldData().getLevelName();
    }
}
