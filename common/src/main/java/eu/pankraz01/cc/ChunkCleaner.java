package eu.pankraz01.cc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.TickEvent;
import eu.pankraz01.cc.commands.ChunkCleanerCommands;
import eu.pankraz01.cc.config.ChunkCleanerConfig;
import eu.pankraz01.cc.service.ChunkCleanerService;
import eu.pankraz01.cc.tracking.ChunkActivityTracker;
import net.minecraft.server.MinecraftServer;

/**
 * Entrypoint shared by Fabric and NeoForge. Sets up configuration, tracking, commands and auto-clean scheduling.
 */
public final class ChunkCleaner {
    public static final String MOD_ID = "chunkcleaner";

    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static ChunkCleanerConfig config;
    private static ChunkActivityTracker tracker;
    private static ChunkCleanerService cleaner;
    private static long lastAutoCleanTick = -1L;
    private static boolean initialScanDone = false;

    public static void init() {
        config = ChunkCleanerConfig.load(LOGGER);
        tracker = new ChunkActivityTracker(LOGGER);
        cleaner = new ChunkCleanerService(config, tracker, LOGGER);
        registerCommonEvents();
    }

    private static void registerCommonEvents() {
        CommandRegistrationEvent.EVENT.register((dispatcher, registryAccess, selection) ->
            ChunkCleanerCommands.register(dispatcher, cleaner, config));

        TickEvent.SERVER_POST.register(ChunkCleaner::handleServerTick);
    }

    private static void handleServerTick(MinecraftServer server) {
        if (!initialScanDone && config.initialScan.enabled) {
            long now = server.getTickCount();
            server.getAllLevels().forEach(level ->
                tracker.scanExisting(level, now, config.initialScan.markAsDirty));
            initialScanDone = true;
        }
        if (!config.autoClean.enabled) {
            return;
        }
        long now = server.getTickCount();
        if (lastAutoCleanTick >= 0 && (now - lastAutoCleanTick) < config.autoClean.intervalTicks) {
            return;
        }
        lastAutoCleanTick = now;
        server.getAllLevels().forEach(level -> cleaner.runAuto(level, now));
    }

    public static ChunkCleanerConfig getConfig() {
        return config;
    }

    public static ChunkActivityTracker getTracker() {
        return tracker;
    }

    public static ChunkCleanerService getCleaner() {
        return cleaner;
    }

    private ChunkCleaner() {
    }
}
