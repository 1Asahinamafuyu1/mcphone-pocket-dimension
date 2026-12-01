package com.pockettablet.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class TabletSavedData extends SavedData {
    private static final String FILE_NAME = "pockettablet_spaces";

    private final Map<UUID, TabletData> byOwner = new HashMap<>();

    /**
     * Slots that belonged to a deleted dimension, per terrain.
     *
     * <p>Deleting only drops the settings; the blocks stay in that level. Reusing the
     * slot right away would drop the next player on top of the old build, so retired
     * slots are handed out last, after every untouched slot has been used once.
     */
    private final Map<String, Set<Integer>> retired = new LinkedHashMap<>();

    public static TabletSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(TabletSavedData::load, TabletSavedData::new, FILE_NAME);
    }

    public TabletData get(UUID owner) {
        return byOwner.get(owner);
    }

    public Collection<TabletData> all() {
        return byOwner.values();
    }

    public void put(TabletData data) {
        byOwner.put(data.owner, data);
        setDirty();
    }

    public void remove(UUID owner) {
        byOwner.remove(owner);
        setDirty();
    }

    public void retireSlot(TabletData.Terrain terrain, int slot) {
        if (slot < 0) return;
        retired.computeIfAbsent(terrain.name(), key -> new LinkedHashSet<>()).add(slot);
        setDirty();
    }

    /** Assigns a plot centre spaced far enough apart that plots never touch. */
    public void assignCenter(TabletData data) {
        int index = byOwner.size();
        data.centerX = (index % 32) * 1024 - 16384;
        data.centerZ = (index / 32) * 1024 - 16384;
    }

    /**
     * Picks an unused slot, preferring ones no deleted dimension has left blocks in.
     *
     * <p>Returns -1 when every slot is taken. Handing out a taken slot would put two
     * players in one dimension: same blocks, same access rules, same clock, and deleting
     * one wipes the other.
     */
    public int freeSlot(TabletData.Terrain terrain, int slotCount) {
        boolean[] used = new boolean[slotCount];
        for (TabletData data : byOwner.values()) {
            if (data.terrain == terrain && data.slot >= 0 && data.slot < slotCount) {
                used[data.slot] = true;
            }
        }
        Set<Integer> dead = retired.getOrDefault(terrain.name(), Set.of());
        for (int i = 0; i < slotCount; i++) {
            if (!used[i] && !dead.contains(i)) return i;
        }
        for (int i = 0; i < slotCount; i++) {
            if (!used[i]) return i;
        }
        return -1;
    }

    public TabletData ownerOfSlot(TabletData.Terrain terrain, int slot) {
        for (TabletData data : byOwner.values()) {
            if (data.terrain == terrain && data.slot == slot) return data;
        }
        return null;
    }

    public static TabletSavedData load(CompoundTag tag) {
        TabletSavedData data = new TabletSavedData();
        ListTag list = tag.getList("Spaces", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            TabletData entry = TabletData.load(list.getCompound(i));
            data.byOwner.put(entry.owner, entry);
        }
        CompoundTag retiredTag = tag.getCompound("Retired");
        for (String key : retiredTag.getAllKeys()) {
            ListTag slots = retiredTag.getList(key, Tag.TAG_INT);
            Set<Integer> set = new LinkedHashSet<>();
            for (int i = 0; i < slots.size(); i++) {
                set.add(slots.getInt(i));
            }
            data.retired.put(key, set);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (TabletData data : byOwner.values()) {
            list.add(data.save());
        }
        tag.put("Spaces", list);

        CompoundTag retiredTag = new CompoundTag();
        retired.forEach((terrain, slots) -> {
            ListTag slotList = new ListTag();
            for (int slot : slots) {
                slotList.add(IntTag.valueOf(slot));
            }
            retiredTag.put(terrain, slotList);
        });
        tag.put("Retired", retiredTag);
        return tag;
    }
}
