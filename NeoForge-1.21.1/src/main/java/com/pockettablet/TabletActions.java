package com.pockettablet;

import com.pockettablet.data.*;
import com.pockettablet.net.*;
import com.pockettablet.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

public final class TabletActions {
    private TabletActions() {}
    public static TabletSavedData store(ServerPlayer p) { return TabletSavedData.get(p.server); }
    private static TabletData own(ServerPlayer p) { return store(p).get(p.getUUID()); }
    private static void say(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("message.pockettablet." + key), true);
    }
    public static void sendAppData(ServerPlayer p) {
        TabletNetwork.toClient(new S2CAppDataPacket(own(p)), p);
        TabletNetwork.toClient(new S2CWorldList(store(p),p.getUUID()),p);
    }
    private static ServerLevel level(ServerPlayer p, TabletData d) {
        return p.server.getLevel(TabletDimensions.of(d.terrain, d.slot));
    }
    public static void create(ServerPlayer p, TabletData.Terrain terrain, TabletData.TimeMode time,
                              TabletData.WeatherMode weather, TabletData.Access access, TabletData.SkySize size, TabletData.Template template) {
        if (!Arrays.asList(TabletData.Template.forTerrain(terrain)).contains(template)) return;
        TabletData d = new TabletData(p.getUUID());
        d.terrain = terrain; d.timeMode = time; d.weatherMode = weather; d.access = access;
        d.skySize = size; d.template = template;
        if (!reserve(p, d)) return;
        store(p).put(d);
        say(p,"created"); sendAppData(p);
    }
    private static boolean reserve(ServerPlayer p, TabletData d) {
        if (!allocate(p.server,d)) { say(p,"no_slot"); return false; }
        return true;
    }
    private static boolean allocate(MinecraftServer server, TabletData d) {
        TabletSavedData saved=TabletSavedData.get(server);
        d.slot=saved.nextSlot(d.terrain);
        if (d.slot<0) return false;
        // Reserve before construction: a cancelled transfer can leave a live level behind.
        saved.retireSlot(d.terrain,d.slot);
        // Vary resource centres: vanilla noise uses the same seed across dimensions.
        d.centerX = d.terrain == TabletData.Terrain.RESOURCE ? (d.slot%1024+1)*8192 : 0;
        d.centerZ = d.terrain == TabletData.Terrain.RESOURCE ? (d.slot/1024%1024)*8192 : 0;
        if (d.template==TabletData.Template.QUARRY) d.centerX=d.centerZ=0;
        d.scheduleMinutes(d.resetMinutes,System.currentTimeMillis());
        return DynamicSpaces.ensure(server,d)!=null;
    }
    public static void update(ServerPlayer p, TabletData.Terrain terrain, TabletData.TimeMode time,
                              TabletData.WeatherMode weather, TabletData.Access access, TabletData.SkySize size) {
        TabletData d = own(p);
        if (d == null || d.terrain != terrain) return;
        if (time != d.timeMode) d.cycleTime = -1;
        d.timeMode = time; d.weatherMode = weather; d.access = access;
        store(p).put(d);
        ServerLevel world = level(p,d);
        if (world != null) PinnedLevelData.applySettings(world,d);
        sendAppData(p);
    }
    public static void delete(ServerPlayer p) { archive(p,false); }
    private static void archive(ServerPlayer p, boolean rebuild) {
        TabletData d = own(p);
        if (d == null) return;
        ServerLevel world = level(p,d);
        if (world == null) { say(p,"missing"); return; }
        TabletData fresh = null;
        if (rebuild) {
            fresh = TabletData.load(d.save());
            fresh.built = false; fresh.spawn = null; fresh.hasReturn = false;
            if (!reserve(p,fresh)) return;
        }
        for (ServerPlayer guest : List.copyOf(world.players())) {
            if (!leave(guest)) { say(p,"unsafe"); return; }
        }
        if (!world.players().isEmpty() || own(p) != d) { say(p,"unsafe"); return; }
        if (d.timeMode == TabletData.TimeMode.CYCLE) d.cycleTime = world.getDayTime();
        store(p).archive(d);
        if (fresh != null) store(p).put(fresh);
        say(p,rebuild ? "rebuilt" : "deleted"); sendAppData(p);
    }
    public static void manage(ServerPlayer p, int action) {
        manage(p,action,0);
    }
    public static void manage(ServerPlayer p, int action, int number) {
        TabletData d = own(p);
        if (action == 0) {
            var history = store(p).history(p.getUUID());
            TabletData old = number == 0 ? store(p).latest(p.getUUID()) :
                    number > 0 && number <= history.size() ? history.get(number-1) : null;
            if (old == null || old.purge || DynamicSpaces.ensure(p.server,old)==null) { say(p,"empty"); return; }
            store(p).restore(old);
            if (own(p) != old) { say(p,"missing"); return; }
            PinnedLevelData.applySettings(level(p,old),old);
            say(p,"restored"); sendAppData(p);
        } else if (action == 1 && d != null) {
            if (level(p,d) != p.serverLevel() || !safe(p.serverLevel(),p.blockPosition())) { say(p,"unsafe"); return; }
            d.spawn = p.blockPosition().immutable(); store(p).put(d); say(p,"spawn_set");
        } else if (action == 2 && d != null) archive(p,true);
    }
    public static void worldAction(ServerPlayer p,int action,TabletData.Terrain terrain,int slot,int minutes) {
        var saved=store(p); UUID id=p.getUUID();
        if(action==1 || action==2 || action==6) {
            var list=saved.history(id);
            for(int i=0;i<list.size();i++) {
                var d=list.get(i);
                if(d.terrain!=terrain || d.slot!=slot || d.purgeStarted) continue;
                if(action==1) { manage(p,0,i+1); return; }
                if(saved.ownerOfSlot(terrain,slot)!=null) return;
                d.purge=action==2; saved.setDirty(); sendAppData(p); return;
            }
            return;
        }
        TabletData d=saved.ownerOfSlot(terrain,slot);
        if(d==null || !id.equals(d.owner)) return;
        if(action==0) saved.select(d);
        else if(action==3 && d.terrain==TabletData.Terrain.RESOURCE) {
            if (minutes<0 || minutes>TabletData.MAX_MINUTES) return;
            d.scheduleMinutes(minutes,System.currentTimeMillis()); saved.setDirty();
        } else if((action==4 || action==5) && own(p)==d) { archive(p,action==5); return; }
        sendAppData(p);
    }

    public static void rotate(MinecraftServer server,long now) {
        var saved=TabletSavedData.get(server);
        for(var d:saved.all()) {
            if(d.terrain!=TabletData.Terrain.RESOURCE || d.resetMinutes<=0 || d.resetAt<=0 || now<d.resetAt) continue;
            var world=server.getLevel(TabletDimensions.of(d.terrain,d.slot));
            if(world==null || !world.players().isEmpty()) continue;
            if(!d.built) { d.scheduleMinutes(d.resetMinutes,now);saved.setDirty();continue; }
            var fresh=TabletData.load(d.save());
            fresh.built=false; fresh.spawn=null; fresh.hasReturn=false;
            if(!allocate(server,fresh)) continue;
            var selected=saved.get(d.owner);
            saved.archive(d); saved.select(fresh);
            if(selected!=null && selected!=d) saved.select(selected);
            var p=server.getPlayerList().getPlayer(d.owner);
            if(p!=null) { say(p,"rebuilt"); sendAppData(p); }
            break;
        }
    }

    public static void memberAction(ServerPlayer p, UUID target, int action) {
        TabletData d = own(p);
        if (d == null || target.equals(d.owner)) return;
        if (action < 3 && d.banned.contains(target)) { say(p,"denied"); return; }
        switch (action) {
            case 0 -> d.members.putIfAbsent(target, TabletData.Role.VISITOR);
            case 1 -> d.members.put(target, TabletData.Role.MEMBER);
            case 2 -> d.members.put(target, TabletData.Role.ADMIN);
            case 3 -> d.members.remove(target);
            case 4 -> { d.members.remove(target); d.banned.add(target); }
            case 5 -> d.banned.remove(target);
            default -> { return; }
        }
        store(p).put(d); sendAppData(p);
        ServerPlayer guest = p.server.getPlayerList().getPlayer(target);
        if (guest != null && guest.serverLevel() == level(p,d)) evictUnauthorized(guest);
    }
    private static UUID resolve(ServerPlayer p, String name) {
        ServerPlayer online = p.server.getPlayerList().getPlayerByName(name);
        if (online != null) return online.getUUID();
        var cache = p.server.getProfileCache();
        return cache == null ? null : cache.get(name).map(com.mojang.authlib.GameProfile::getId).orElse(null);
    }
    public static void memberActionByName(ServerPlayer p, String name, int action) {
        UUID id = resolve(p,name);
        if (id == null) say(p,"unknown_player"); else memberAction(p,id,action);
    }
    public static void visit(ServerPlayer p, String name) {
        UUID id = resolve(p,name);
        if (id == null) { say(p,"unknown_player"); return; }
        TabletData d = store(p).get(id);
        if (d == null) say(p,"missing"); else enter(p,d);
    }
    public static void enterOwn(ServerPlayer p) {
        if (PinnedLevelData.isPocket(p.level())) { leave(p); return; }
        TabletData d = own(p);
        if (d == null) say(p,"no_dimension"); else enter(p,d);
    }
    public static TabletData ownerOf(Level world, MinecraftServer server) {
        if (!PinnedLevelData.isPocket(world)) return null;
        for (TabletData d : TabletSavedData.get(server).all()) {
            if (d.slot >= 0 && TabletDimensions.of(d.terrain,d.slot).equals(world.dimension())) return d;
        }
        return null;
    }
    public static void evictUnauthorized(ServerPlayer p) {
        if (!PinnedLevelData.isPocket(p.level())) return;
        TabletData d = ownerOf(p.level(),p.server);
        if (d == null || !d.canEnter(p.getUUID())) { say(p,"denied"); leave(p); }
    }
    private static boolean safe(ServerLevel world, BlockPos at) {
        if (at.getY() <= world.getMinBuildHeight() || at.getY()+1 >= world.getMaxBuildHeight()
                || !world.getWorldBorder().isWithinBounds(at)) return false;
        var floor = world.getBlockState(at.below());
        return floor.getFluidState().isEmpty() && floor.isFaceSturdy(world,at.below(),net.minecraft.core.Direction.UP)
                && !floor.is(Blocks.MAGMA_BLOCK) && !floor.is(Blocks.CAMPFIRE) && !floor.is(Blocks.SOUL_CAMPFIRE)
                && !floor.is(Blocks.CACTUS) && world.isEmptyBlock(at) && world.isEmptyBlock(at.above());
    }
    private static BlockPos nearby(ServerLevel w, BlockPos at) {
        for (BlockPos pos : BlockPos.withinManhattan(at,5,4,5)) if (safe(w,pos)) return pos.immutable();
        return null;
    }
    private static boolean move(ServerPlayer p, ServerLevel w, BlockPos pos, float yaw, float pitch) {
        if (pos == null) return false;
        p.teleportTo(w,pos.getX()+0.5,pos.getY(),pos.getZ()+0.5,yaw,pitch);
        if (p.serverLevel() != w || !p.blockPosition().equals(pos)) return false;
        p.fallDistance = 0;
        return true;
    }
    public static void enter(ServerPlayer p, TabletData d) {
        if (!d.canEnter(p.getUUID())) { say(p,"denied"); return; }
        ServerLevel w = level(p,d);
        if (w == null || ownerOf(w,p.server) != d) { say(p,"missing"); return; }
        if (!d.built) {
            try { PocketGenerator.build(w,d); }
            catch (IllegalStateException ex) {
                PocketTabletMod.LOGGER.warn("Unable to prepare {}", w.dimension().location(),ex);
                say(p,"unsafe"); return;
            }
            d.built = true; store(p).put(d);
        }
        PinnedLevelData.applySettings(w,d);
        BlockPos dest = d.spawn == null ? null : nearby(w,d.spawn);
        if (dest == null) dest = nearby(w,new BlockPos(d.centerX,PocketGenerator.feet(w,d),d.centerZ));
        CompoundTag origin = null;
        if (!PinnedLevelData.isPocket(p.level())) {
            origin = new CompoundTag();
            origin.putUUID("Player",p.getUUID()); origin.putString("Dim",p.level().dimension().location().toString());
            origin.putLong("Pos",p.blockPosition().asLong()); origin.putFloat("Yaw",p.getYRot()); origin.putFloat("Pitch",p.getXRot());
        }
        if (!move(p,w,dest,p.getYRot(),p.getXRot())) { say(p,"unsafe"); return; }
        if (origin != null) store(p).origin(p.getUUID(),origin);
    }
    public static boolean leave(ServerPlayer p) {
        if (!PinnedLevelData.isPocket(p.level())) return false;
        CompoundTag tag = store(p).origin(p.getUUID());
        TabletData legacy = own(p);
        boolean ok = false;
        if (tag != null || (legacy != null && legacy.hasReturn)) {
            ResourceLocation id = ResourceLocation.tryParse(tag == null ? legacy.returnDim : tag.getString("Dim"));
            ServerLevel w = id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
            if (w != null && !PinnedLevelData.isPocket(w)) {
                BlockPos at = tag == null ? BlockPos.containing(legacy.returnX,legacy.returnY,legacy.returnZ) : BlockPos.of(tag.getLong("Pos"));
                ok = move(p,w,nearby(w,at),tag == null ? legacy.returnYaw : tag.getFloat("Yaw"),tag == null ? legacy.returnPitch : tag.getFloat("Pitch"));
            }
        }
        if (!ok) {
            ServerLevel w = p.server.overworld();
            BlockPos at = w.getSharedSpawnPos();
            BlockPos pos = nearby(w,at);
            if (pos == null) pos = nearby(w,w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,at));
            ok = move(p,w,pos,p.getYRot(),p.getXRot());
        }
        if (ok) {
            if (legacy != null) legacy.hasReturn = false;
            store(p).origin(p.getUUID(),null);
        } else say(p,"unsafe");
        return ok;
    }
}
