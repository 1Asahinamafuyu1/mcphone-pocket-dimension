package com.pockettablet.world;

import com.pockettablet.PocketTabletMod;
import com.pockettablet.data.TabletData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;

import java.lang.reflect.Field;

/**
 * Swaps a pocket dimension's level data for a {@link PocketLevelData}.
 *
 * <p>Vanilla builds every non-overworld level on top of {@code DerivedLevelData}, whose
 * clock setters are no-ops, so a datapack dimension has no clock of its own. The ring mod
 * solves this by handing its own level data to the {@code ServerLevel} constructor; we
 * cannot, because our dimensions come from a datapack, so we write the two fields that
 * hold it afterwards, exactly as the ring mod's {@code DynamicDimensions.rebind} does:
 *
 * <pre>
 *   Level.levelData             - read by getDayTime(), getGameRules(), tickTime()
 *   ServerLevel.serverLevelData - written by setDayTime() and saveLevelData()
 *   ServerLevel.tickTime        - the "advance the clock" switch
 * </pre>
 */
public final class PinnedLevelData {

    private static Field levelField;
    private static Field serverField;
    private static Field tickField;

    private PinnedLevelData() {}

    public static boolean isPocket(Level level) {
        return level.dimension().location().getNamespace().equals(PocketTabletMod.MODID);
    }

    /** Gives every pocket level its own clock. Safe to call more than once. */
    public static void attachAll(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            if (isPocket(level)) {
                attach(level);
            }
        }
    }

    /** Applies the owner's App settings, attaching the clock first if needed. */
    public static void applySettings(ServerLevel level, TabletData settings) {
        PocketLevelData clock = attach(level);
        if (clock != null) {
            clock.apply(settings);
        }
    }

    /** Returns the level's clock, creating and installing one on first use. */
    public static PocketLevelData attach(ServerLevel level) {
        if (level.getLevelData() instanceof PocketLevelData existing) {
            return existing;
        }
        try {
            resolve();
            WorldData worldData = level.getServer().getWorldData();
            PocketLevelData clock = new PocketLevelData(worldData, worldData.overworldData());
            if (level.getLevelData() instanceof ServerLevelData vanilla) {
                clock.copyClock(vanilla);
            }
            levelField.set(level, clock);
            serverField.set(level, clock);
            tickField.set(level, Boolean.TRUE);
            PocketTabletMod.LOGGER.info("[pockettablet] clock attached to {} (dayTime {}, now read as {})",
                    level.dimension().location(),
                    Math.floorMod(clock.getDayTime(), 24000L),
                    Math.floorMod(level.getDayTime(), 24000L));
            return clock;
        } catch (Throwable t) {
            PocketTabletMod.LOGGER.warn("[pockettablet] could not attach clock to {}",
                    level.dimension().location(), t);
            return null;
        }
    }

    private static synchronized void resolve() throws NoSuchFieldException {
        if (levelField != null) return;
        serverField = find(ServerLevel.class, "serverLevelData");
        tickField = find(ServerLevel.class, "tickTime");
        levelField = find(Level.class, "levelData");
    }

    private static Field find(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
