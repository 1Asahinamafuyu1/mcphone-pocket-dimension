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
    private final java.util.List<TabletData> others = new java.util.ArrayList<>();
    public java.util.List<TabletData> active(UUID id) {
        return all().stream().filter(d -> id.equals(d.owner)).toList();
    }
    public void select(TabletData d) {
        if (byOwner.get(d.owner)==d) return;
        others.remove(d);
        TabletData previous = byOwner.put(d.owner,d);
        if (previous!=null) others.add(previous);
        setDirty();
    }
    public int nextSlot(TabletData.Terrain terrain) {
        int max=7;
        for(int n:retired.getOrDefault(terrain.name(),Set.of())) max=Math.max(max,n);
        for(TabletData d:all()) if(d.terrain==terrain) max=Math.max(max,d.slot);
        return max>=Integer.MAX_VALUE-1 ? -1 : max+1;
    }
    private final java.util.List<TabletData> archives = new java.util.ArrayList<>();
    private final Map<UUID, CompoundTag> returns = new HashMap<>();

    public CompoundTag origin(UUID player) { return returns.get(player); }
    public void origin(UUID player, CompoundTag value) {
        if (value == null) returns.remove(player); else returns.put(player, value);
        setDirty();
    }

    public void archive(TabletData data) {
        if (byOwner.get(data.owner)==data) {
            remove(data.owner);
            others.stream().filter(d->d.owner.equals(data.owner)).findFirst().ifPresent(this::select);
        } else if(!others.remove(data)) return;
        data.schedule(0,0);
        archives.add(data);
        retireSlot(data.terrain, data.slot);
    }

    public java.util.List<TabletData> history(UUID owner) {
        return archives.stream().filter(d -> owner.equals(d.owner)).toList();
    }

    public TabletData latest(UUID owner) {
        for (int i = archives.size() - 1; i >= 0; i--) {
            TabletData data = archives.get(i);
            if (owner.equals(data.owner) && !data.purge) return data;
        }
        return null;
    }

    public void restore(TabletData data) {
        if (data.purge || ownerOfSlot(data.terrain, data.slot) != null) return;
        if (archives.remove(data)) select(data);
    }

    /**
     * Slots that belonged to a deleted dimension, per terrain.
     *
     * <p>Deleting only drops the settings; the blocks stay in that level. Reusing the
     * slot could expose the old build. Only its owner may restore an archive.
     */
    private final Map<String, Set<Integer>> retired = new LinkedHashMap<>();

    public static TabletSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(TabletSavedData::new, (tag, registries) -> load(tag)), FILE_NAME);
    }

    public TabletData get(UUID owner) {
        return byOwner.get(owner);
    }

    public Collection<TabletData> all() {
        var worlds = new java.util.ArrayList<>(byOwner.values());
        worlds.addAll(others);
        return worlds;
    }

    public void put(TabletData data) {
        if (!others.contains(data)) select(data);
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
        for (TabletData data : all()) {
            if (data.terrain == terrain && data.slot >= 0 && data.slot < slotCount) {
                used[data.slot] = true;
            }
        }
        Set<Integer> dead = retired.getOrDefault(terrain.name(), Set.of());
        for (int i = 0; i < slotCount; i++) {
            if (!used[i] && !dead.contains(i)) return i;
        }
        return -1;
    }

    public TabletData ownerOfSlot(TabletData.Terrain terrain, int slot) {
        for (TabletData data : all()) {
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
        ListTag extra = tag.getList("Others", Tag.TAG_COMPOUND);
        for(int i=0;i<extra.size();i++) data.others.add(TabletData.load(extra.getCompound(i)));
        CompoundTag retiredTag = tag.getCompound("Retired");
        for (String key : retiredTag.getAllKeys()) {
            ListTag slots = retiredTag.getList(key, Tag.TAG_INT);
            Set<Integer> set = new LinkedHashSet<>();
            for (int i = 0; i < slots.size(); i++) {
                set.add(slots.getInt(i));
            }
            data.retired.put(key, set);
        }
        ListTag archives = tag.getList("Archives", Tag.TAG_COMPOUND);
        for (int i = 0; i < archives.size(); i++) {
            TabletData old = TabletData.load(archives.getCompound(i));
            data.archives.add(old);
            data.retired.computeIfAbsent(old.terrain.name(), k -> new LinkedHashSet<>()).add(old.slot);
        }
        ListTag origins = tag.getList("Origins", Tag.TAG_COMPOUND);
        for (int i = 0; i < origins.size(); i++) {
            CompoundTag origin = origins.getCompound(i);
            data.returns.put(origin.getUUID("Player"), origin);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        return save(tag);
    }

    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (TabletData data : byOwner.values()) {
            list.add(data.save());
        }
        tag.put("Spaces", list);
        ListTag extra = new ListTag();
        others.forEach(d -> extra.add(d.save()));
        tag.put("Others",extra);
        ListTag old = new ListTag();
        archives.forEach(entry -> old.add(entry.save()));
        tag.put("Archives", old);
        ListTag origins = new ListTag();
        returns.values().forEach(entry -> origins.add(entry.copy()));
        tag.put("Origins", origins);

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
