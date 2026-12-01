package com.pockettablet.world;

import com.pockettablet.data.TabletData;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;

/**
 * Clock and weather store for one pocket dimension.
 *
 * <p>Modelled on the ring mod (Re-Avaritia's {@code PersonalLevelData}): the fields
 * live here and writes are dropped while the mode is frozen.
 *
 * <p>Dropping the write is what stops the clock. {@code ServerLevel.tickTime()} calls
 * {@code setDayTime(getDayTime() + 1)} every tick, so a level data that stores the
 * write just keeps ticking; a frozen one discards it and {@link #getDayTime()} keeps
 * answering the value picked in the App.
 */
public final class PocketLevelData extends DerivedLevelData {

    private long dayTime;
    private int rainTime;
    private boolean raining;
    private int thunderTime;
    private boolean thundering;
    private int clearWeatherTime;

    private boolean followTime;
    private boolean daylightCycle;
    private boolean followWeather;
    private boolean weatherCycle;

    public PocketLevelData(WorldData worldData, ServerLevelData wrapped) {
        super(worldData, wrapped);
    }

    /** Copies the vanilla clock over so attaching does not make the sky jump. */
    public void copyClock(ServerLevelData source) {
        dayTime = source.getDayTime();
        rainTime = source.getRainTime();
        raining = source.isRaining();
        thunderTime = source.getThunderTime();
        thundering = source.isThundering();
        clearWeatherTime = source.getClearWeatherTime();
    }

    /** Applies the owner's App settings. Safe to call on every change. */
    public void apply(TabletData settings) {
        followTime = settings.timeMode == TabletData.TimeMode.FOLLOW;
        daylightCycle = settings.timeMode == TabletData.TimeMode.CYCLE;
        switch (settings.timeMode) {
            case DAY -> dayTime = 6000L;
            case NIGHT -> dayTime = 18000L;
            // Start the free-running clock from the overworld so the sky does not jump.
            case CYCLE -> dayTime = super.getDayTime();
            case FOLLOW -> {
            }
        }

        followWeather = settings.weatherMode == TabletData.WeatherMode.FOLLOW;
        weatherCycle = followWeather;
        switch (settings.weatherMode) {
            case CLEAR -> {
                raining = false;
                thundering = false;
                rainTime = 0;
                thunderTime = 0;
                clearWeatherTime = 6000;
            }
            case RAIN -> {
                raining = true;
                thundering = false;
                rainTime = 6000;
                thunderTime = 0;
                clearWeatherTime = 0;
            }
            case THUNDER -> {
                raining = true;
                thundering = true;
                rainTime = 0;
                thunderTime = 6000;
                clearWeatherTime = 0;
            }
            case FOLLOW -> {
            }
        }
    }

    @Override
    public long getDayTime() {
        return followTime ? super.getDayTime() : dayTime;
    }

    @Override
    public void setDayTime(long time) {
        if (followTime || !daylightCycle) return;
        dayTime = time;
    }

    @Override
    public boolean isRaining() {
        return followWeather ? super.isRaining() : raining;
    }

    @Override
    public void setRaining(boolean value) {
        if (followWeather || !weatherCycle) return;
        raining = value;
    }

    @Override
    public int getRainTime() {
        return followWeather ? super.getRainTime() : rainTime;
    }

    @Override
    public void setRainTime(int value) {
        if (followWeather || !weatherCycle) return;
        rainTime = value;
    }

    @Override
    public boolean isThundering() {
        return followWeather ? super.isThundering() : thundering;
    }

    @Override
    public void setThundering(boolean value) {
        if (followWeather || !weatherCycle) return;
        thundering = value;
    }

    @Override
    public int getThunderTime() {
        return followWeather ? super.getThunderTime() : thunderTime;
    }

    @Override
    public void setThunderTime(int value) {
        if (followWeather || !weatherCycle) return;
        thunderTime = value;
    }

    @Override
    public int getClearWeatherTime() {
        return followWeather ? super.getClearWeatherTime() : clearWeatherTime;
    }

    @Override
    public void setClearWeatherTime(int value) {
        if (followWeather || !weatherCycle) return;
        clearWeatherTime = value;
    }
}
