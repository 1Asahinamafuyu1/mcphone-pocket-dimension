package com.pockettablet.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Per-player pocket space settings. */
public class TabletData {
    public enum Terrain { VOID, SKY_ISLAND, FLAT, RESOURCE }
    public enum Template {
        DEFAULT, INDUSTRIAL, QUARTZ, GLASS, REDSTONE, NATURAL, CHERRY, TAIGA, DESERT,
        MUSHROOM, SNOW, TROPICAL, ARCHIPELAGO, DEEP, MEADOW, WORKSHOP, MINING, FOREST, OCEAN, QUARRY;
        public static Template[] forTerrain(Terrain terrain) {
            return switch (terrain) {
                case VOID -> new Template[]{DEFAULT, INDUSTRIAL, QUARTZ, GLASS, REDSTONE};
                case SKY_ISLAND -> new Template[]{DEFAULT,NATURAL,CHERRY,TAIGA,DESERT,MUSHROOM,SNOW,TROPICAL,ARCHIPELAGO};
                case FLAT -> new Template[]{DEFAULT, DEEP, MEADOW, WORKSHOP};
                case RESOURCE -> new Template[]{DEFAULT, QUARRY, MINING, FOREST, OCEAN};
            };
        }
    }

    /** Starter island footprint, edge length in blocks. */
    public enum SkySize {
        DEFAULT(3), SMALL(5), MEDIUM(10), LARGE(20);

        public final int side;

        SkySize(int side) {
            this.side = side;
        }
    }

    public enum TimeMode { FOLLOW, DAY, NIGHT, CYCLE }

    public enum WeatherMode { FOLLOW, CLEAR, RAIN, THUNDER }

    public enum Access { PRIVATE, FRIENDS, PUBLIC }

    public enum Role { VISITOR, MEMBER, ADMIN }

    public UUID owner;
    public Terrain terrain = Terrain.FLAT;
    public TimeMode timeMode = TimeMode.FOLLOW;
    public WeatherMode weatherMode = WeatherMode.FOLLOW;
    public Access access = Access.PRIVATE;
    public final Map<UUID, Role> members = new LinkedHashMap<>();
    public final Set<UUID> banned = new LinkedHashSet<>();
    public int centerX;
    public int centerZ;
    public int slot = -1;
    /** Footprint of the starter sky island. */
    public SkySize skySize = SkySize.DEFAULT;
    public boolean built;
    public Template template = Template.DEFAULT;
    public net.minecraft.core.BlockPos spawn;
    public long cycleTime = -1;
    public boolean purge, purgeStarted;
    public static final int MAX_MINUTES = 525600;
    public int resetMinutes;
    public long resetAt;
    public void schedule(int days, long now) {
        scheduleMinutes(days >= 0 && days <= 365 ? days * 1440 : 0, now);
    }
    public void scheduleMinutes(int minutes, long now) {
        if (minutes < 0 || minutes > MAX_MINUTES) return;
        resetMinutes = terrain == Terrain.RESOURCE ? minutes : 0;
        resetAt = resetMinutes == 0 ? 0 : now + resetMinutes * 60000L;
    }

    /** Where to send the owner back when they step out of their own space. */
    public boolean hasReturn;
    public String returnDim = "minecraft:overworld";
    public double returnX;
    public double returnY;
    public double returnZ;
    public float returnYaw;
    public float returnPitch;

    public TabletData(UUID owner) {
        this.owner = owner;
    }

    public void setReturn(String dimension, double x, double y, double z, float yaw, float pitch) {
        this.returnDim = dimension;
        this.returnX = x;
        this.returnY = y;
        this.returnZ = z;
        this.returnYaw = yaw;
        this.returnPitch = pitch;
        this.hasReturn = true;
    }

    public boolean isMember(UUID player) {
        return members.containsKey(player);
    }

    public Role roleOf(UUID player) {
        return members.get(player);
    }

    public boolean canEnter(UUID player) {
        if (owner.equals(player)) return true;
        if (banned.contains(player)) return false;
        return switch (access) {
            case PRIVATE -> false;
            case FRIENDS -> members.containsKey(player);
            case PUBLIC -> true;
        };
    }

    public boolean canManage(UUID player) {
        if (owner.equals(player)) return true;
        return canEnter(player) && members.get(player) == Role.ADMIN;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Owner", owner);
        tag.putString("Terrain", terrain.name());
        tag.putString("Time", timeMode.name());
        tag.putString("Weather", weatherMode.name());
        tag.putString("Access", access.name());
        tag.putInt("CenterX", centerX);
        tag.putInt("CenterZ", centerZ);
        tag.putInt("Slot", slot);
        tag.putString("SkySize", skySize.name());
        tag.putBoolean("Built", built);
        tag.putString("Template", template.name());
        if (spawn != null) tag.putLong("Spawn", spawn.asLong());
        tag.putLong("CycleTime", cycleTime);
        tag.putBoolean("Purge",purge);
        tag.putBoolean("PurgeStarted",purgeStarted);
        tag.putInt("ResetMinutes",resetMinutes);
        tag.putLong("ResetAt",resetAt);
        tag.putBoolean("HasReturn", hasReturn);
        tag.putString("ReturnDim", returnDim);
        tag.putDouble("ReturnX", returnX);
        tag.putDouble("ReturnY", returnY);
        tag.putDouble("ReturnZ", returnZ);
        tag.putFloat("ReturnYaw", returnYaw);
        tag.putFloat("ReturnPitch", returnPitch);

        ListTag memberList = new ListTag();
        members.forEach((id, role) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", id);
            entry.putString("Role", role.name());
            memberList.add(entry);
        });
        tag.put("Members", memberList);

        ListTag banList = new ListTag();
        for (UUID id : banned) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", id);
            banList.add(entry);
        }
        tag.put("Banned", banList);
        return tag;
    }

    public static TabletData load(CompoundTag tag) {
        TabletData data = new TabletData(tag.getUUID("Owner"));
        data.terrain = readEnum(Terrain.values(), tag.getString("Terrain"), Terrain.FLAT);
        data.timeMode = readEnum(TimeMode.values(), tag.getString("Time"), TimeMode.FOLLOW);
        data.weatherMode = readEnum(WeatherMode.values(), tag.getString("Weather"), WeatherMode.FOLLOW);
        data.access = readEnum(Access.values(), tag.getString("Access"), Access.PRIVATE);
        data.centerX = tag.getInt("CenterX");
        data.centerZ = tag.getInt("CenterZ");
        data.slot = tag.getInt("Slot");
        data.skySize = readEnum(SkySize.values(), tag.getString("SkySize"), SkySize.DEFAULT);
        data.built = tag.getBoolean("Built");
        data.template = readEnum(Template.forTerrain(data.terrain), tag.getString("Template"), Template.DEFAULT);
        if (tag.contains("Spawn")) data.spawn = net.minecraft.core.BlockPos.of(tag.getLong("Spawn"));
        if (tag.contains("CycleTime")) data.cycleTime = tag.getLong("CycleTime");
        data.purgeStarted = tag.getBoolean("PurgeStarted");
        data.purge = data.purgeStarted || tag.getBoolean("Purge");
        if (tag.contains("ResetMinutes", Tag.TAG_INT)) data.scheduleMinutes(tag.getInt("ResetMinutes"),0);
        else data.schedule(tag.getInt("ResetDays"),0);
        data.resetAt = data.resetMinutes == 0 ? 0 : tag.getLong("ResetAt");
        data.hasReturn = tag.getBoolean("HasReturn");
        data.returnDim = tag.getString("ReturnDim");
        data.returnX = tag.getDouble("ReturnX");
        data.returnY = tag.getDouble("ReturnY");
        data.returnZ = tag.getDouble("ReturnZ");
        data.returnYaw = tag.getFloat("ReturnYaw");
        data.returnPitch = tag.getFloat("ReturnPitch");

        ListTag memberList = tag.getList("Members", Tag.TAG_COMPOUND);
        for (int i = 0; i < memberList.size(); i++) {
            CompoundTag entry = memberList.getCompound(i);
            data.members.put(entry.getUUID("Id"), readEnum(Role.values(), entry.getString("Role"), Role.VISITOR));
        }

        ListTag banList = tag.getList("Banned", Tag.TAG_COMPOUND);
        for (int i = 0; i < banList.size(); i++) {
            data.banned.add(banList.getCompound(i).getUUID("Id"));
        }
        return data;
    }

    private static <E extends Enum<E>> E readEnum(E[] values, String name, E fallback) {
        for (E value : values) {
            if (value.name().equals(name)) return value;
        }
        return fallback;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(owner);
        buf.writeEnum(terrain);
        buf.writeEnum(timeMode);
        buf.writeEnum(weatherMode);
        buf.writeEnum(access);
        buf.writeInt(centerX);
        buf.writeInt(centerZ);
        buf.writeVarInt(Math.max(slot, 0));
        buf.writeEnum(skySize);
        buf.writeBoolean(built);
        buf.writeEnum(template);
        buf.writeBoolean(hasReturn);
        buf.writeUtf(returnDim == null ? "minecraft:overworld" : returnDim, 128);
        buf.writeDouble(returnX);
        buf.writeDouble(returnY);
        buf.writeDouble(returnZ);
        buf.writeVarInt(members.size());
        members.forEach((id, role) -> {
            buf.writeUUID(id);
            buf.writeEnum(role);
        });
        buf.writeVarInt(banned.size());
        for (UUID id : banned) {
            buf.writeUUID(id);
        }
    }

    public static TabletData read(FriendlyByteBuf buf) {
        TabletData data = new TabletData(buf.readUUID());
        data.terrain = buf.readEnum(Terrain.class);
        data.timeMode = buf.readEnum(TimeMode.class);
        data.weatherMode = buf.readEnum(WeatherMode.class);
        data.access = buf.readEnum(Access.class);
        data.centerX = buf.readInt();
        data.centerZ = buf.readInt();
        data.slot = buf.readVarInt();
        data.skySize = buf.readEnum(SkySize.class);
        data.built = buf.readBoolean();
        data.template = buf.readEnum(Template.class);
        data.hasReturn = buf.readBoolean();
        data.returnDim = buf.readUtf(128);
        data.returnX = buf.readDouble();
        data.returnY = buf.readDouble();
        data.returnZ = buf.readDouble();
        int memberCount = buf.readVarInt();
        for (int i = 0; i < memberCount; i++) {
            data.members.put(buf.readUUID(), buf.readEnum(Role.class));
        }
        int banCount = buf.readVarInt();
        for (int i = 0; i < banCount; i++) {
            data.banned.add(buf.readUUID());
        }
        return data;
    }
}
