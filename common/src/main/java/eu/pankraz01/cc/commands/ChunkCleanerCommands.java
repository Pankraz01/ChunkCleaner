package eu.pankraz01.cc.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import eu.pankraz01.cc.config.ChunkCleanerConfig;
import eu.pankraz01.cc.service.ChunkCleanerService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;

/**
 * Brigadier command wiring for /chunkcleaner and /cc.
 */
public final class ChunkCleanerCommands {
    private static final Logger LOGGER = LoggerFactory.getLogger("chunkcleaner");

    private ChunkCleanerCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, ChunkCleanerService service, ChunkCleanerConfig config) {
        dispatcher.register(rootLiteral("chunkcleaner", service, config));
        dispatcher.register(rootLiteral("cc", service, config));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> rootLiteral(String name, ChunkCleanerService service, ChunkCleanerConfig config) {
        return Commands.literal(name)
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("preview")
                .executes(ctx -> service.handlePreviewCommand(ctx, resolveLevel(ctx.getSource()))))
            .then(Commands.literal("run")
                .executes(ctx -> service.handleRunCommand(ctx, resolveLevel(ctx.getSource()), false))
                .then(Commands.argument("force", BoolArgumentType.bool())
                    .executes(ctx -> service.handleRunCommand(ctx, resolveLevel(ctx.getSource()), BoolArgumentType.getBool(ctx, "force")))))
            .then(Commands.literal("auto")
                .then(Commands.literal("on")
                    .executes(ctx -> toggleAuto(ctx.getSource(), config, true)))
                .then(Commands.literal("off")
                    .executes(ctx -> toggleAuto(ctx.getSource(), config, false))))
            .then(Commands.literal("settings")
                .then(Commands.literal("autoClean")
                    .then(Commands.literal("enabled")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> setAutoEnabled(ctx.getSource(), config, BoolArgumentType.getBool(ctx, "value")))))
                    .then(Commands.literal("intervalTicks")
                        .then(Commands.argument("ticks", LongArgumentType.longArg(20L, 7_200_000L))
                            .executes(ctx -> setIntervalTicks(ctx.getSource(), config, LongArgumentType.getLong(ctx, "ticks")))))
                    .then(Commands.literal("maxDeletesPerRun")
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 10_000))
                            .executes(ctx -> setMaxDeletes(ctx.getSource(), config, IntegerArgumentType.getInteger(ctx, "count")))))
                    .then(Commands.literal("previewOnly")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> setPreviewOnly(ctx.getSource(), config, BoolArgumentType.getBool(ctx, "value"))))))
                .then(Commands.literal("cleaner")
                    .then(Commands.literal("retainLastActivityTicks")
                        .then(Commands.argument("ticks", LongArgumentType.longArg(0L, 7_200_000L))
                            .executes(ctx -> setRetainTicks(ctx.getSource(), config, LongArgumentType.getLong(ctx, "ticks")))))
                    .then(Commands.literal("spawnProtectionRadius")
                        .then(Commands.argument("radius", IntegerArgumentType.integer(0, 1024))
                            .executes(ctx -> setSpawnRadius(ctx.getSource(), config, IntegerArgumentType.getInteger(ctx, "radius")))))
                    .then(Commands.literal("respectProtectedRegions")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> setRespectProtectedRegions(ctx.getSource(), config, BoolArgumentType.getBool(ctx, "value")))))
                    .then(Commands.literal("deleteEmptyRegionFiles")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> setDeleteEmptyRegionFiles(ctx.getSource(), config, BoolArgumentType.getBool(ctx, "value"))))))
                .then(Commands.literal("initialScan")
                    .then(Commands.literal("enabled")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> setInitialScanEnabled(ctx.getSource(), config, BoolArgumentType.getBool(ctx, "value")))))
                    .then(Commands.literal("markAsDirty")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> setInitialScanMarkDirty(ctx.getSource(), config, BoolArgumentType.getBool(ctx, "value")))))))
            .then(Commands.literal("reload")
                .executes(ctx -> {
                    ChunkCleanerConfig fresh = ChunkCleanerConfig.load(LOGGER);
                    config.copyFrom(fresh);
                    ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("ChunkCleaner config reloaded."), true);
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private static int setAutoEnabled(CommandSourceStack source, ChunkCleanerConfig config, boolean enabled) {
        config.autoClean.enabled = enabled;
        return persist(source, config, "autoClean.enabled set to " + enabled);
    }

    private static int setIntervalTicks(CommandSourceStack source, ChunkCleanerConfig config, long ticks) {
        config.autoClean.intervalTicks = ticks;
        return persist(source, config, "autoClean.intervalTicks set to " + ticks);
    }

    private static int setMaxDeletes(CommandSourceStack source, ChunkCleanerConfig config, int count) {
        config.autoClean.maxDeletesPerRun = count;
        return persist(source, config, "autoClean.maxDeletesPerRun set to " + count);
    }

    private static int setPreviewOnly(CommandSourceStack source, ChunkCleanerConfig config, boolean enabled) {
        config.autoClean.previewOnly = enabled;
        return persist(source, config, "autoClean.previewOnly set to " + enabled);
    }

    private static int setRetainTicks(CommandSourceStack source, ChunkCleanerConfig config, long ticks) {
        config.cleaner.retainLastActivityTicks = ticks;
        return persist(source, config, "cleaner.retainLastActivityTicks set to " + ticks);
    }

    private static int setSpawnRadius(CommandSourceStack source, ChunkCleanerConfig config, int radius) {
        config.cleaner.spawnProtectionRadius = radius;
        return persist(source, config, "cleaner.spawnProtectionRadius set to " + radius);
    }

    private static int setRespectProtectedRegions(CommandSourceStack source, ChunkCleanerConfig config, boolean respect) {
        config.cleaner.respectProtectedRegions = respect;
        return persist(source, config, "cleaner.respectProtectedRegions set to " + respect);
    }

    private static int setDeleteEmptyRegionFiles(CommandSourceStack source, ChunkCleanerConfig config, boolean delete) {
        config.cleaner.deleteEmptyRegionFiles = delete;
        return persist(source, config, "cleaner.deleteEmptyRegionFiles set to " + delete);
    }

    private static int setInitialScanEnabled(CommandSourceStack source, ChunkCleanerConfig config, boolean enabled) {
        config.initialScan.enabled = enabled;
        return persist(source, config, "initialScan.enabled set to " + enabled);
    }

    private static int setInitialScanMarkDirty(CommandSourceStack source, ChunkCleanerConfig config, boolean mark) {
        config.initialScan.markAsDirty = mark;
        return persist(source, config, "initialScan.markAsDirty set to " + mark);
    }

    private static int persist(CommandSourceStack source, ChunkCleanerConfig config, String message) {
        config.save(LOGGER);
        source.sendSuccess(() -> Component.literal(message), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int toggleAuto(CommandSourceStack source, ChunkCleanerConfig config, boolean enabled) {
        config.autoClean.enabled = enabled;
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal("Auto-clean " + (enabled ? "enabled" : "disabled")), true);
        return Command.SINGLE_SUCCESS;
    }

    private static ServerLevel resolveLevel(CommandSourceStack source) {
        return source.getLevel();
    }
}
