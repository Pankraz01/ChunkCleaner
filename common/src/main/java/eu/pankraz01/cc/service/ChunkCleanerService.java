package eu.pankraz01.cc.service;

import java.util.Set;

import org.slf4j.Logger;

import com.mojang.brigadier.context.CommandContext;

import eu.pankraz01.cc.config.ChunkCleanerConfig;
import eu.pankraz01.cc.tracking.ChunkActivityTracker;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Performs preview and cleaning operations based on tracked chunk activity.
 */
public final class ChunkCleanerService {
    private final ChunkCleanerConfig config;
    private final ChunkActivityTracker tracker;
    private final Logger logger;
    private final ChunkDeletion deletion;

    public ChunkCleanerService(ChunkCleanerConfig config, ChunkActivityTracker tracker, Logger logger) {
        this.config = config;
        this.tracker = tracker;
        this.logger = logger;
        this.deletion = new ChunkDeletion(logger, config);
    }

    public PreviewResult preview(ServerLevel level, long gameTime) {
        Set<ChunkPos> clean = tracker.findCleanCandidates(level, config.cleaner.retainLastActivityTicks, gameTime);
        int allowed = (int) clean.stream().filter(pos -> isChunkAllowed(level, pos)).count();
        return new PreviewResult(allowed);
    }

    public CleanResult clean(ServerLevel level, long gameTime, boolean force) {
        Set<ChunkPos> candidates = tracker.findCleanCandidates(level, config.cleaner.retainLastActivityTicks, gameTime);
        int allowedCandidates = (int) candidates.stream().filter(pos -> isChunkAllowed(level, pos)).count();
        int limit = Math.min(config.autoClean.maxDeletesPerRun, allowedCandidates);
        int deleted = 0;

        for (ChunkPos pos : candidates) {
            if (deleted >= limit && !force) {
                break;
            }
            if (!isChunkAllowed(level, pos)) {
                continue;
            }
            if (deletion.deleteChunkData(level, pos)) {
                deleted++;
                tracker.clear(level, pos);
            }
        }

        return new CleanResult(deleted, allowedCandidates);
    }

    public void runAuto(ServerLevel level, long gameTime) {
        if (!config.autoClean.enabled) {
            return;
        }
        if (config.autoClean.previewOnly) {
            PreviewResult preview = preview(level, gameTime);
            if (preview.cleanableChunks > 0) {
                logger.info("[Auto-Clean] {} clean chunks available in {}", preview.cleanableChunks, level.dimension().location());
            }
            return;
        }
        CleanResult result = clean(level, gameTime, false);
        if (result.deleted > 0) {
            logger.info("[Auto-Clean] Removed {} chunks ({} candidates) in {}", result.deleted, result.candidates, level.dimension().location());
        }
    }

    public int handlePreviewCommand(CommandContext<CommandSourceStack> ctx, ServerLevel level) {
        long gameTime = level.getServer().getTickCount();
        PreviewResult preview = preview(level, gameTime);
        ctx.getSource().sendSuccess(() -> Component.literal("Cleanable chunks: " + preview.cleanableChunks), false);
        return preview.cleanableChunks;
    }

    public int handleRunCommand(CommandContext<CommandSourceStack> ctx, ServerLevel level, boolean force) {
        long gameTime = level.getServer().getTickCount();
        CleanResult result = clean(level, gameTime, force);
        ctx.getSource().sendSuccess(() -> Component.literal("Deleted " + result.deleted + " / " + result.candidates + " clean chunks"), true);
        return result.deleted;
    }

    private boolean isChunkAllowed(ServerLevel level, ChunkPos pos) {
        if (!config.cleaner.respectProtectedRegions) {
            return true;
        }
        if (isWithinSpawn(level, pos, config.cleaner.spawnProtectionRadius)) {
            return false;
        }
        return !isInProtectedRegion(pos);
    }

    private boolean isWithinSpawn(ServerLevel level, ChunkPos pos, int radius) {
        // Use center of chunk to keep calculation stable.
        int chunkCenterX = pos.getMiddleBlockX();
        int chunkCenterZ = pos.getMiddleBlockZ();
        int dx = chunkCenterX - level.getSharedSpawnPos().getX();
        int dz = chunkCenterZ - level.getSharedSpawnPos().getZ();
        int dist = Math.max(Math.abs(dx), Math.abs(dz));
        return dist <= radius;
    }

    private boolean isInProtectedRegion(ChunkPos pos) {
        for (ChunkCleanerConfig.Region region : config.protectedRegions.list) {
            int chunkCenterX = pos.getMiddleBlockX();
            int chunkCenterZ = pos.getMiddleBlockZ();
            int dx = chunkCenterX - region.centerX;
            int dz = chunkCenterZ - region.centerZ;
            if (Math.max(Math.abs(dx), Math.abs(dz)) <= region.radius) {
                return true;
            }
        }
        return false;
    }

    public record PreviewResult(int cleanableChunks) {
    }

    public record CleanResult(int deleted, int candidates) {
    }
}
