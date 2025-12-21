package eu.pankraz01.cc.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;

import dev.architectury.platform.Platform;

/**
 * Mutable configuration model backed by a JSON file in the config directory.
 */
public final class ChunkCleanerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "chunkcleaner.json";

    // Controls periodic auto-clean execution.
    public final AutoClean autoClean = new AutoClean();
    // Retention/safety for cleaning and protected areas.
    public final Cleaner cleaner = new Cleaner();
    // User-defined protected regions that are never cleaned.
    public final Protected protectedRegions = new Protected();
    // Optional one-time scan over existing region files to seed activity state.
    // markAsDirty=true means “never clean existing chunks unless newly placed”.
    public final InitialScan initialScan = new InitialScan();

    public static ChunkCleanerConfig load(Logger logger) {
        Path configPath = Platform.getConfigFolder().resolve(FILE_NAME);
        ChunkCleanerConfig config = new ChunkCleanerConfig();

        if (Files.exists(configPath)) {
            try (Reader reader = Files.newBufferedReader(configPath)) {
                JsonReader jsonReader = new JsonReader(reader);
                jsonReader.setLenient(true); // allow // comments in config
                ChunkCleanerConfig loaded = GSON.fromJson(jsonReader, ChunkCleanerConfig.class);
                if (loaded != null) {
                    return loaded;
                }
            } catch (IOException e) {
                logger.error("Failed to read {}. Using defaults.", configPath, e);
            }
        }

        config.save(configPath, logger);
        return config;
    }

    public void copyFrom(ChunkCleanerConfig other) {
        this.autoClean.enabled = other.autoClean.enabled;
        this.autoClean.intervalTicks = other.autoClean.intervalTicks;
        this.autoClean.maxDeletesPerRun = other.autoClean.maxDeletesPerRun;
        this.autoClean.previewOnly = other.autoClean.previewOnly;

        this.cleaner.retainLastActivityTicks = other.cleaner.retainLastActivityTicks;
        this.cleaner.spawnProtectionRadius = other.cleaner.spawnProtectionRadius;
        this.cleaner.respectProtectedRegions = other.cleaner.respectProtectedRegions;
        this.cleaner.deleteEmptyRegionFiles = other.cleaner.deleteEmptyRegionFiles;

        this.protectedRegions.list.clear();
        this.protectedRegions.list.addAll(other.protectedRegions.list);

        this.initialScan.enabled = other.initialScan.enabled;
        this.initialScan.markAsDirty = other.initialScan.markAsDirty;
    }

    public void save(Logger logger) {
        save(Platform.getConfigFolder().resolve(FILE_NAME), logger);
    }

    private void save(Path path, Logger logger) {
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                writeWithComments(writer);
            }
        } catch (IOException e) {
            logger.error("Failed to write config to {}", path, e);
        }
    }

    private void writeWithComments(Writer writer) throws IOException {
        // Manual write to allow real comments (Gson writer disallows // comments by default).
        writer.write("// ChunkCleaner config\n");
        writer.write("// autoClean: schedule and limits\n");
        writer.write("// cleaner: safety/retention settings\n");
        writer.write("// protectedRegions: never-clean areas\n");
        writer.write("// initialScan: one-time scan of existing region files on startup\n");

        JsonObject root = new JsonObject();
        root.add("autoClean", GSON.toJsonTree(autoClean));
        root.add("cleaner", GSON.toJsonTree(cleaner));
        root.add("protectedRegions", GSON.toJsonTree(protectedRegions));
        root.add("initialScan", GSON.toJsonTree(initialScan));

        GSON.toJson(root, writer);
    }

    public static final class AutoClean {
        public boolean enabled = false;
        public long intervalTicks = 20L * 60L * 10L; // every 10 minutes by default
        public int maxDeletesPerRun = 128;
        public boolean previewOnly = false;
    }

    public static final class Cleaner {
        public long retainLastActivityTicks = 20L * 60L * 60L * 24L; // one day
        public int spawnProtectionRadius = 16;
        public boolean respectProtectedRegions = true;
        public boolean deleteEmptyRegionFiles = true;
    }

    public static final class Protected {
        public final java.util.List<Region> list = new java.util.ArrayList<>();
    }

    public static final class Region {
        public int centerX;
        public int centerZ;
        public int radius;
    }

    public static final class InitialScan {
        public boolean enabled = false;
        public boolean markAsDirty = true;
    }
}
