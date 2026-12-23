package com.pockettablet.world;

import com.pockettablet.PocketTabletMod;
import com.pockettablet.data.TabletData;
import com.pockettablet.data.TabletSavedData;
import com.pockettablet.net.S2CAddSpace;
import com.pockettablet.net.TabletNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.util.List;
import java.util.concurrent.Executor;

/** Dynamic levels live only in the runtime world map. Persisting their stems would
 * resurrect archived worlds during vanilla bootstrap, before our owner data loads. */
@Mod.EventBusSubscriber(modid = PocketTabletMod.MODID)
public final class DynamicSpaces {
    private DynamicSpaces() {}

    private static final ChunkProgressListener QUIET = new ChunkProgressListener() {
        public void updateSpawnPos(ChunkPos position) {}
        public void onStatusChange(ChunkPos position, ChunkStatus status) {}
        public void start() {}
        public void stop() {}
    };

    @SubscribeEvent
    public static void restore(ServerStartingEvent event) {
        MinecraftServer server = event.getServer();
        for (TabletData d : List.copyOf(TabletSavedData.get(server).all())) {
            if (d.slot >= TabletDimensions.SLOTS && ensure(server,d) == null)
                PocketTabletMod.LOGGER.error("Failed to restore pocket {}/{}; keeping ownership", d.terrain,d.slot);
        }
    }

    private static <T> T field(MinecraftServer server, String name, String srg, Class<T> type)
            throws ReflectiveOperationException {
        java.lang.reflect.Field field;
        try { field = MinecraftServer.class.getDeclaredField(name); }
        catch (NoSuchFieldException e) { field = ObfuscationReflectionHelper.findField(MinecraftServer.class,srg); }
        field.setAccessible(true);
        return type.cast(field.get(server));
    }

    public static ServerLevel ensure(MinecraftServer server, TabletData d) {
        if (d == null || d.slot < 0 || !server.isSameThread() || server.isStopped()) return null;
        var key = TabletDimensions.of(d.terrain,d.slot);
        ServerLevel existing = server.getLevel(key);
        if (existing != null || d.slot < TabletDimensions.SLOTS) return existing;
        ServerLevel prototype = server.getLevel(TabletDimensions.of(d.terrain,0));
        if (prototype == null) return null;
        ServerLevel world = null;
        try {
            var storage = field(server,"storageSource","f_129744_",LevelStorageAccess.class);
            var executor = field(server,"executor","f_129738_",Executor.class);
            var main = server.overworld();
            var metadata = server.getWorldData();
            var clock = new PocketLevelData(metadata,metadata.overworldData());
            clock.copyClock(metadata.overworldData());
            clock.apply(d);
            boolean quarry = d.terrain==TabletData.Terrain.RESOURCE && d.template==TabletData.Template.QUARRY;
            var generator=prototype.getChunkSource().getGenerator();
            if (quarry) {
                var flat=server.getLevel(TabletDimensions.of(TabletData.Terrain.FLAT,0));
                if(flat==null || !(flat.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource source)) return null;
                generator=new QuarryGenerator(source,QuarryOres.scan(server),main.getSeed() ^ (0x9e3779b97f4a7c15L*d.slot));
            }
            var stem = new LevelStem(prototype.dimensionTypeRegistration(),generator);
            world = new ServerLevel(server,executor,storage,clock,key,stem,QUIET,metadata.isDebugWorld(),
                    BiomeManager.obfuscateSeed(metadata.worldGenOptions().seed()),List.of(),true,main.getRandomSequences());
            if (quarry) {
                world.getWorldBorder().setCenter(0,0);
                world.getWorldBorder().setSize(320);
            } else world.getWorldBorder().applySettings(main.getWorldBorder().createSettings());
            server.forgeGetWorldMap().put(key,world);
            server.markWorldsDirty();
            MinecraftForge.EVENT_BUS.post(new LevelEvent.Load(world));
            if(!quarry) main.getWorldBorder().addListener(new BorderChangeListener.DelegateBorderChangeListener(world.getWorldBorder()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            PocketTabletMod.LOGGER.error("Unable to create pocket {}", key.location(),error);
            if (world != null) {
                if (server.forgeGetWorldMap().remove(key,world)) {
                    server.markWorldsDirty();
                    try { MinecraftForge.EVENT_BUS.post(new LevelEvent.Unload(world)); }
                    catch (RuntimeException | LinkageError e) { PocketTabletMod.LOGGER.warn("Pocket unload failed",e); }
                }
                try { world.close(); } catch (Exception e) { PocketTabletMod.LOGGER.warn("Pocket close failed",e); }
            }
            return null;
        }
        // Vanilla login already includes server.levelKeys(). Only existing players need a delta.
        for (var player : server.getPlayerList().getPlayers()) {
            try { TabletNetwork.toClient(new S2CAddSpace(d.terrain,d.slot),player); }
            catch (RuntimeException e) { PocketTabletMod.LOGGER.warn("Pocket dimension sync failed for {}",key.location(),e); }
        }
        return world;
    }
}
