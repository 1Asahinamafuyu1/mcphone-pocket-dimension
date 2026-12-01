package com.pockettablet;

import com.pockettablet.data.TabletData;
import com.pockettablet.data.TabletSavedData;
import com.pockettablet.net.TabletNetwork;
import com.pockettablet.world.PinnedLevelData;
import com.pockettablet.world.TabletDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class TabletActions {
    private TabletActions() {}

    /** How many chunks around the plot centre a delete is allowed to erase. */
    private static final int WIPE_RADIUS_CHUNKS = 16;

    public static TabletSavedData store(ServerPlayer player) {
        return TabletSavedData.get(player.server);
    }

    /** Steps the owner in or out of their own space. */
    public static void enterOwn(ServerPlayer player) {
        TabletData data = store(player).get(player.getUUID());
        if (data == null) {
            player.displayClientMessage(Component.translatable("message.pockettablet.no_dimension"), true);
            return;
        }
        enterOrLeave(player, data);
    }

    /** Pushes the current snapshot to the phone App. */
    public static void sendAppData(ServerPlayer player) {
        TabletData data = store(player).get(player.getUUID());
        TabletNetwork.toClient(new com.pockettablet.net.S2CAppDataPacket(data), player);
    }

    public static void create(ServerPlayer player, TabletData.Terrain terrain, TabletData.TimeMode time,
                              TabletData.WeatherMode weather, TabletData.Access access, TabletData.SkySize skySize) {
        TabletSavedData saved = store(player);
        if (saved.get(player.getUUID()) != null) {
            player.displayClientMessage(Component.translatable("message.pockettablet.already_exists"), true);
            return;
        }
        int slot = saved.freeSlot(terrain, TabletDimensions.SLOTS);
        if (slot < 0) {
            player.displayClientMessage(Component.translatable("message.pockettablet.no_slot"), true);
            return;
        }
        TabletData data = new TabletData(player.getUUID());
        data.terrain = terrain;
        data.timeMode = time;
        data.weatherMode = weather;
        data.access = access;
        data.skySize = skySize;
        data.slot = slot;
        saved.assignCenter(data);
        saved.put(data);
        player.displayClientMessage(Component.translatable("message.pockettablet.created"), false);
        TabletNetwork.toClient(new com.pockettablet.net.S2CAppDataPacket(data), player);
    }

    public static void update(ServerPlayer player, TabletData.Terrain terrain, TabletData.TimeMode time,
                              TabletData.WeatherMode weather, TabletData.Access access, TabletData.SkySize skySize) {
        TabletData data = store(player).get(player.getUUID());
        if (data == null) return;
        if (!data.canManage(player.getUUID())) return;
        boolean terrainChanged = data.terrain != terrain;
        int newSlot = data.slot;
        if (terrainChanged) {
            newSlot = store(player).freeSlot(terrain, TabletDimensions.SLOTS);
            if (newSlot < 0) {
                player.displayClientMessage(Component.translatable("message.pockettablet.no_slot"), true);
                return;
            }
        }
        data.terrain = terrain;
        data.timeMode = time;
        data.weatherMode = weather;
        data.access = access;
        data.skySize = skySize;
        if (terrainChanged) {
            data.built = false;
            data.slot = newSlot;
            data.centerX = 0;
            data.centerZ = 0;
        }
        store(player).put(data);
        ServerLevel level = player.server.getLevel(TabletDimensions.of(data.terrain, data.slot));
        if (level != null) {
            PinnedLevelData.applySettings(level, data);
        }
        TabletNetwork.toClient(new com.pockettablet.net.S2CAppDataPacket(data), player);
    }

    public static void delete(ServerPlayer player) {
        TabletSavedData saved = store(player);
        TabletData data = saved.get(player.getUUID());
        if (data == null) return;

        // Deleting while standing inside would strand the player: the slot is no
        // longer owned by anyone, so nothing would ever let them out again.
        if (player.level().dimension().equals(TabletDimensions.of(data.terrain, data.slot))) {
            teleportBack(player);
        }

        saved.remove(player.getUUID());
        saved.retireSlot(data.terrain, data.slot);
        ServerLevel level = player.server.getLevel(TabletDimensions.of(data.terrain, data.slot));
        if (level != null) {
            wipeLevel(level, data);
        }
        player.displayClientMessage(Component.translatable("message.pockettablet.deleted"), false);
        TabletNetwork.toClient(new com.pockettablet.net.S2CAppDataPacket((TabletData) null), player);
    }

    /** Enters another player's space by owner name, honouring their access rules. */
    public static void visit(ServerPlayer player, String ownerName) {
        MinecraftServer server = player.server;
        UUID owner = resolvePlayer(server, ownerName);
        if (owner == null) {
            player.displayClientMessage(Component.translatable("message.pockettablet.unknown_player"), true);
            return;
        }
        if (owner.equals(player.getUUID())) {
            TabletData own = store(player).get(owner);
            if (own != null) enterOrLeave(player, own);
            return;
        }
        TabletData target = store(player).get(owner);
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.pockettablet.missing"), true);
            return;
        }
        if (!target.canEnter(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.pockettablet.denied"), true);
            return;
        }
        rememberReturn(player);
        enter(player, target);
    }

    /**
     * Erases every generated chunk of a level so a rebuild starts from nothing.
     *
     * <p>Sections are swapped for fresh empty ones and the heightmaps are zeroed —
     * walking block by block would take seconds on a flat world. Only chunks that
     * actually exist are touched; untouched ones still regenerate normally.
     */
    private static void wipeLevel(ServerLevel level, TabletData data) {
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int ccx = data.centerX >> 4;
        int ccz = data.centerZ >> 4;
        for (int dx = -WIPE_RADIUS_CHUNKS; dx <= WIPE_RADIUS_CHUNKS; dx++) {
            for (int dz = -WIPE_RADIUS_CHUNKS; dz <= WIPE_RADIUS_CHUNKS; dz++) {
                int cx = ccx + dx;
                int cz = ccz + dz;
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    sections[i] = new LevelChunkSection(biomes);
                }
                for (Map.Entry<Heightmap.Types, Heightmap> entry : chunk.getHeightmaps()) {
                    Heightmap map = entry.getValue();
                    long[] raw = map.getRawData();
                    map.setRawData(chunk, entry.getKey(), new long[raw.length]);
                }
                chunk.setUnsaved(true);
            }
        }
    }

    /** Re-floors a wiped flat slot: the chunk generator will not run on existing chunks again. */
    private static void refillFlat(ServerLevel level, int cx, int cz) {
        int r = 32;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                level.setBlockAndUpdate(new BlockPos(cx + x, -64, cz + z), Blocks.BEDROCK.defaultBlockState());
                for (int y = -63; y <= -61; y++) {
                    level.setBlockAndUpdate(new BlockPos(cx + x, y, cz + z), Blocks.DIRT.defaultBlockState());
                }
                level.setBlockAndUpdate(new BlockPos(cx + x, -60, cz + z), Blocks.GRASS_BLOCK.defaultBlockState());
            }
        }
    }

    public static void memberAction(ServerPlayer player, UUID target, int action) {
        TabletSavedData saved = store(player);
        TabletData data = saved.get(player.getUUID());
        if (data == null || !data.canManage(player.getUUID())) return;
        switch (action) {
            case 0 -> data.members.putIfAbsent(target, TabletData.Role.VISITOR);
            case 1 -> data.members.put(target, TabletData.Role.MEMBER);
            case 2 -> data.members.put(target, TabletData.Role.ADMIN);
            case 3 -> data.members.remove(target);
            case 4 -> data.banned.add(target);
            case 5 -> data.banned.remove(target);
            default -> {
            }
        }
        saved.put(data);
        TabletNetwork.toClient(new com.pockettablet.net.S2CAppDataPacket(data), player);
    }

    public static void memberActionByName(ServerPlayer player, String name, int action) {
        UUID target = resolvePlayer(player.server, name);
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.pockettablet.unknown_player"), true);
            return;
        }
        memberAction(player, target, action);
    }

    private static UUID resolvePlayer(MinecraftServer server, String name) {
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return online.getUUID();
        }
        if (server.getProfileCache() != null) {
            Optional<com.mojang.authlib.GameProfile> profile = server.getProfileCache().get(name);
            if (profile.isPresent()) {
                return profile.get().getId();
            }
        }
        return null;
    }

    /** Remembers where the player stood before crossing over. */
    private static void rememberReturn(ServerPlayer player) {
        TabletData data = store(player).get(player.getUUID());
        if (data == null) return;
        ResourceLocation dim = player.level().dimension().location();
        if (dim.getNamespace().equals(PocketTabletMod.MODID)) {
            return;
        }
        data.setReturn(dim.toString(), player.getX(), player.getY(), player.getZ(),
                player.getYRot(), player.getXRot());
        store(player).put(data);
    }

    private static void teleportBack(ServerPlayer player) {
        TabletData data = store(player).get(player.getUUID());
        MinecraftServer server = player.server;
        if (data != null && data.hasReturn) {
            ResourceLocation rl = ResourceLocation.tryParse(data.returnDim);
            if (rl != null) {
                ServerLevel target = server.getLevel(ResourceKey.create(Registries.DIMENSION, rl));
                if (target != null) {
                    player.teleportTo(target, data.returnX, data.returnY, data.returnZ,
                            data.returnYaw, data.returnPitch);
                    return;
                }
            }
        }
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5,
                player.getYRot(), player.getXRot());
    }

    private static void enterOrLeave(ServerPlayer player, TabletData data) {
        if (PinnedLevelData.isPocket(player.level())) {
            leaveToOverworld(player);
            return;
        }
        rememberReturn(player);
        enter(player, data);
    }

    /**
     * Steps out of a pocket dimension. Always lands in the overworld: the remembered
     * return point when it was the overworld, the shared spawn otherwise.
     */
    private static void leaveToOverworld(ServerPlayer player) {
        TabletData data = store(player).get(player.getUUID());
        ServerLevel overworld = player.server.overworld();
        if (data != null && data.hasReturn
                && overworld.dimension().location().toString().equals(data.returnDim)) {
            player.teleportTo(overworld, data.returnX, data.returnY, data.returnZ,
                    data.returnYaw, data.returnPitch);
            return;
        }
        BlockPos spawn = overworld.getSharedSpawnPos();
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5,
                player.getYRot(), player.getXRot());
    }

    public static void enter(ServerPlayer player, TabletData data) {
        if (!data.canEnter(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.pockettablet.denied"), true);
            return;
        }
        MinecraftServer server = player.server;
        ServerLevel target = server.getLevel(TabletDimensions.of(data.terrain, data.slot));
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.pockettablet.no_dimension"), true);
            return;
        }
        build(target, data);
        applyTimeWeather(target, data);
        player.teleportTo(target, data.centerX + 0.5, spawnHeight(data), data.centerZ + 0.5,
                player.getYRot(), player.getXRot());
    }

    /** Ejects anyone standing in a plot they have no rights to. */
    public static void evictUnauthorized(ServerPlayer player) {
        ResourceKey<Level> here = player.level().dimension();
        if (!here.location().getNamespace().equals(PocketTabletMod.MODID)) return;
        TabletData owner = plotAt(player);
        if (owner == null) return;
        if (owner.canEnter(player.getUUID())) return;
        player.displayClientMessage(Component.translatable("message.pockettablet.denied"), true);
        BlockPos spawn = player.server.overworld().getSharedSpawnPos();
        player.teleportTo(player.server.overworld(), spawn.getX() + 0.5, spawn.getY() + 1.0,
                spawn.getZ() + 0.5, player.getYRot(), player.getXRot());
    }

    private static TabletData plotAt(ServerPlayer player) {
        return ownerOf(player.level(), player.server);
    }

    /**
     * Resolves which player owns a pocket level, from its dimension key.
     *
     * <p>Returns null for anything that is not one of our slots, so callers can run
     * this on every level tick without a guard.
     */
    public static TabletData ownerOf(Level level, MinecraftServer server) {
        ResourceLocation loc = level.dimension().location();
        if (!loc.getNamespace().equals(PocketTabletMod.MODID)) return null;
        String path = loc.getPath();
        TabletData.Terrain terrain;
        if (path.startsWith("void_")) {
            terrain = TabletData.Terrain.VOID;
        } else if (path.startsWith("sky_")) {
            terrain = TabletData.Terrain.SKY_ISLAND;
        } else if (path.startsWith("flat_")) {
            terrain = TabletData.Terrain.FLAT;
        } else {
            return null;
        }
        int slot;
        try {
            slot = Integer.parseInt(path.substring(path.indexOf('_') + 1));
        } catch (NumberFormatException e) {
            return null;
        }
        return TabletSavedData.get(server).ownerOfSlot(terrain, slot);
    }

    private static double spawnHeight(TabletData data) {
        return switch (data.terrain) {
            case VOID -> 65.0;
            case SKY_ISLAND -> 62.0;
            case FLAT -> -59.0;
        };
    }

    private static void applyTimeWeather(ServerLevel level, TabletData data) {
        PinnedLevelData.applySettings(level, data);
    }

    private static void build(ServerLevel level, TabletData data) {
        if (data.built) return;
        int cx = data.centerX;
        int cz = data.centerZ;
        level.getChunk(cx >> 4, cz >> 4);
        switch (data.terrain) {
            case VOID -> {
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        level.setBlockAndUpdate(new BlockPos(cx + x, 64, cz + z), Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                }
                clearAbove(level, cx, 65, cz, 4, 4);
            }
            case SKY_ISLAND -> {
                int side = data.skySize.side;
                int half = side / 2;
                for (int x = -half; x < side - half; x++) {
                    for (int z = -half; z < side - half; z++) {
                        level.setBlockAndUpdate(new BlockPos(cx + x, 59, cz + z), Blocks.DIRT.defaultBlockState());
                        level.setBlockAndUpdate(new BlockPos(cx + x, 60, cz + z), Blocks.GRASS_BLOCK.defaultBlockState());
                    }
                }
                placeTree(level, cx, 61, cz);
            }
            case FLAT -> refillFlat(level, cx, cz);
        }
        data.built = true;
        TabletSavedData.get(level.getServer()).put(data);
    }

    private static void clearAbove(ServerLevel level, int cx, int y, int cz, int rx, int rz) {
        for (int x = -rx; x <= rx; x++) {
            for (int z = -rz; z <= rz; z++) {
                for (int dy = 0; dy < 6; dy++) {
                    level.setBlockAndUpdate(new BlockPos(cx + x, y + dy, cz + z), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private static void placeTree(ServerLevel level, int cx, int y, int cz) {
        for (int dy = 0; dy < 4; dy++) {
            level.setBlockAndUpdate(new BlockPos(cx, y + dy, cz), Blocks.OAK_LOG.defaultBlockState());
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int dy = 3; dy <= 5; dy++) {
                    if (Math.abs(x) + Math.abs(z) > 3) continue;
                    BlockPos pos = new BlockPos(cx + x, y + dy, cz + z);
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlockAndUpdate(pos, Blocks.OAK_LEAVES.defaultBlockState());
                    }
                }
            }
        }
    }
}
