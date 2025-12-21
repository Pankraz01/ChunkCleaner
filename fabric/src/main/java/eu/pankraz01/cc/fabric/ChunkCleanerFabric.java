package eu.pankraz01.cc.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;

import eu.pankraz01.cc.ChunkCleaner;

public final class ChunkCleanerFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ChunkCleaner.init();
        registerFabricHooks();
    }

    private void registerFabricHooks() {
        var tracker = ChunkCleaner.getTracker();

        ServerChunkEvents.CHUNK_LOAD.register((ServerLevel level, LevelChunk chunk) ->
            tracker.markActivity(level, chunk.getPos(), level.getGameTime()));

        ServerChunkEvents.CHUNK_UNLOAD.register((ServerLevel level, LevelChunk chunk) ->
            tracker.markActivity(level, chunk.getPos(), level.getGameTime()));

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (level instanceof ServerLevel serverLevel) {
                tracker.markDirty(serverLevel, new ChunkPos(pos));
            }
        });

        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (level instanceof ServerLevel serverLevel) {
                tracker.markDirty(serverLevel, new ChunkPos(hitResult.getBlockPos()));
            }
            return InteractionResult.PASS;
        });

        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (world instanceof ServerLevel serverLevel && isPlayerPlacedEntity(entity)) {
                tracker.markDirty(serverLevel, new ChunkPos(entity.blockPosition()));
            }
        });
    }

    private boolean isPlayerPlacedEntity(Entity entity) {
        return entity instanceof HangingEntity
            || entity instanceof ArmorStand
            || entity instanceof Boat
            || entity instanceof AbstractMinecart;
    }
}
