package eu.pankraz01.cc.neoforge;

import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;

import eu.pankraz01.cc.ChunkCleaner;

@Mod(ChunkCleaner.MOD_ID)
public final class ChunkCleanerNeoForge {
    public ChunkCleanerNeoForge() {
        ChunkCleaner.init();
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ChunkCleaner.getTracker().markActivity(level, event.getChunk().getPos(), level.getGameTime());
        }
    }

    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ChunkCleaner.getTracker().markActivity(level, event.getChunk().getPos(), level.getGameTime());
        }
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ChunkCleaner.getTracker().markDirty(level, new ChunkPos(event.getPos()));
        }
    }

    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ChunkCleaner.getTracker().markDirty(level, new ChunkPos(event.getPos()));
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Entity entity = event.getEntity();
            if (isPlayerPlacedEntity(entity)) {
                ChunkCleaner.getTracker().markDirty(level, new ChunkPos(entity.blockPosition()));
            }
        }
    }

    private boolean isPlayerPlacedEntity(Entity entity) {
        return entity instanceof HangingEntity
            || entity instanceof ArmorStand
            || entity instanceof Boat
            || entity instanceof AbstractMinecart;
    }
}
