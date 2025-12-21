package eu.pankraz01.cc.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import eu.pankraz01.cc.config.ChunkCleanerConfig;
import eu.pankraz01.cc.service.ChunkCleanerService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;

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
            .then(Commands.literal("reload")
                .executes(ctx -> {
                    ChunkCleanerConfig fresh = ChunkCleanerConfig.load(LOGGER);
                    config.copyFrom(fresh);
                    ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("ChunkCleaner config reloaded."), true);
                    return Command.SINGLE_SUCCESS;
                }));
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
