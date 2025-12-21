package eu.pankraz01.cc.util;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;

import org.slf4j.Logger;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Shared helpers for accessing region files and resolving paths.
 */
public final class RegionHelper {
    private RegionHelper() {
    }

    public static Path resolveRegionDir(ServerLevel level) {
        MinecraftServer server = level.getServer();
        Path worldRoot = server.getWorldPath(LevelResource.ROOT);
        ResourceKey<Level> dimension = level.dimension();
        ResourceLocation id = dimension.location();

        if (dimension.equals(Level.OVERWORLD)) {
            return worldRoot.resolve("region");
        }
        if (dimension.equals(Level.NETHER)) {
            return worldRoot.resolve("DIM-1").resolve("region");
        }
        if (dimension.equals(Level.END)) {
            return worldRoot.resolve("DIM1").resolve("region");
        }
        // Fallback for custom dimensions (modern layout).
        return worldRoot.resolve("dimensions").resolve(id.getNamespace()).resolve(id.getPath()).resolve("region");
    }

    public static Path resolveStorageDir(ServerLevel level, String storage) {
        Path regionDir = resolveRegionDir(level);
        if (regionDir == null) {
            return null;
        }
        Path dimensionRoot = regionDir.getParent();
        if (dimensionRoot == null) {
            return null;
        }
        return dimensionRoot.resolve(storage);
    }

    public static RegionFile openRegionFile(RegionStorageInfo info, Path filePath, Path externalDir, Logger logger) {
        RegionFileVersion version = RegionFileVersion.DEFAULT;
        try {
            for (Constructor<?> ctor : RegionFile.class.getDeclaredConstructors()) {
                Class<?>[] params = ctor.getParameterTypes();
                if (params.length == 5
                    && params[0] == RegionStorageInfo.class
                    && params[1] == Path.class
                    && params[2] == Path.class
                    && params[3] == RegionFileVersion.class) {
                    ctor.setAccessible(true);
                    Object last = params[4] == boolean.class ? Boolean.FALSE : Integer.valueOf(0);
                    return (RegionFile) ctor.newInstance(info, filePath, externalDir, version, last);
                }
            }
            logger.error("Could not find suitable RegionFile constructor; chunk region access disabled.");
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            logger.error("Failed to open RegionFile for {}", filePath, e);
        }
        return null;
    }
}
