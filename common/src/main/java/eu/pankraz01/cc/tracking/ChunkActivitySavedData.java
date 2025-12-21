package eu.pankraz01.cc.tracking;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Persistent chunk activity flags per-dimension.
 */
final class ChunkActivitySavedData extends SavedData {
    private static final String DATA_NAME = "chunkcleaner_activity";

    private final Set<Long> dirtyChunks = new HashSet<>();
    private final Map<Long, Long> lastActivityTicks = new HashMap<>();

    ChunkActivitySavedData() {
    }

    static SavedData.Factory<ChunkActivitySavedData> factory() {
        return new SavedData.Factory<>(ChunkActivitySavedData::new, ChunkActivitySavedData::load, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);
    }

    static ChunkActivitySavedData getOrCreate(net.minecraft.server.level.ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(factory(), DATA_NAME);
    }

    boolean isDirty(ChunkPos pos) {
        return dirtyChunks.contains(pos.toLong());
    }

    void markDirty(ChunkPos pos) {
        dirtyChunks.add(pos.toLong());
        setDirty();
    }

    void markActivity(ChunkPos pos, long gameTime) {
        lastActivityTicks.put(pos.toLong(), gameTime);
        setDirty();
    }

    long lastActivity(ChunkPos pos) {
        return lastActivityTicks.getOrDefault(pos.toLong(), 0L);
    }

    Map<Long, Long> allActivity() {
        return lastActivityTicks;
    }

    void clear(ChunkPos pos) {
        long key = pos.toLong();
        dirtyChunks.remove(key);
        lastActivityTicks.remove(key);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        long[] dirtyArray = dirtyChunks.stream().mapToLong(Long::longValue).toArray();
        tag.putLongArray("dirty", dirtyArray);

        ListTag activity = new ListTag();
        for (Map.Entry<Long, Long> entry : lastActivityTicks.entrySet()) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putLong("pos", entry.getKey());
            entryTag.putLong("last", entry.getValue());
            activity.add(entryTag);
        }
        tag.put("activity", activity);

        return tag;
    }

    private static ChunkActivitySavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        ChunkActivitySavedData storage = new ChunkActivitySavedData();
        for (long pos : tag.getLongArray("dirty")) {
            storage.dirtyChunks.add(pos);
        }
        ListTag activity = tag.getList("activity", Tag.TAG_COMPOUND);
        for (Tag entry : activity) {
            if (!(entry instanceof CompoundTag compound)) {
                continue;
            }
            storage.lastActivityTicks.put(compound.getLong("pos"), compound.getLong("last"));
        }
        return storage;
    }
}
