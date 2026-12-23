package com.pockettablet;

import com.pockettablet.data.TabletData;
import com.pockettablet.data.TabletSavedData;
import com.pockettablet.world.PinnedLevelData;
import com.pockettablet.world.PocketLevelData;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class TabletEvents {
    private final Map<UUID, Integer> checkAfter = new HashMap<>();

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        PinnedLevelData.attachAll(server);
        for (ServerLevel level : server.getAllLevels()) {
            if (!PinnedLevelData.isPocket(level)) continue;
            TabletData data = TabletActions.ownerOf(level, server);
            if (data != null) {
                PinnedLevelData.applySettings(level, data);
            }
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            TabletActions.sendAppData(player);
            schedule(player);
        }
    }

    @SubscribeEvent
    public void onChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) schedule(player);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) schedule(player);
    }

    private void schedule(ServerPlayer player) {
        if (!(player instanceof FakePlayer)) checkAfter.put(player.getUUID(), player.server.getTickCount() + 1);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        checkAfter.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onTravel(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!event.getDimension().location().getNamespace().equals(PocketTabletMod.MODID)) return;
        ServerLevel target = player.server.getLevel(event.getDimension());
        TabletData space = target == null ? null : TabletActions.ownerOf(target, player.server);
        if (space == null || !space.canEnter(player.getUUID())) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("message.pockettablet.denied"), true);
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        if (now % 200 == 0) saveClocks(server);
        if (now % 1200 == 0) TabletActions.rotate(server,System.currentTimeMillis());
        if (now % 40 != 0 && checkAfter.isEmpty()) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player instanceof FakePlayer) continue;
            Integer due = checkAfter.get(player.getUUID());
            if (due != null) {
                if (now - due < 0) continue;
                checkAfter.remove(player.getUUID());
            } else if (now % 40 != 0) continue;
            if (!PinnedLevelData.isPocket(player.level())) continue;
            if (TabletActions.ownerOf(player.level(), server) == null) TabletActions.leave(player);
            else TabletActions.evictUnauthorized(player);
        }
    }

    @SubscribeEvent
    public void onStopping(ServerStoppingEvent event) {
        saveClocks(event.getServer());
        checkAfter.clear();
    }

    private static void saveClocks(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            if (!(level.getLevelData() instanceof PocketLevelData clock)) continue;
            TabletData space = TabletActions.ownerOf(level, server);
            if (space != null && clock.snapshot(space)) TabletSavedData.get(server).setDirty();
        }
    }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("pocket")
                .then(Commands.literal("archives").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var list = TabletActions.store(p).history(p.getUUID());
                    if (list.isEmpty()) p.sendSystemMessage(Component.translatable("message.pockettablet.empty"));
                    int i = 0;
                    for (TabletData d : list) p.sendSystemMessage(Component.literal("/pocket restore " + (++i)
                            + "  ·  " + d.terrain + " / " + d.template + "  #" + d.slot));
                    return list.size();
                }))
                .then(Commands.literal("restore").then(Commands.argument("number", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            TabletData before = TabletActions.store(p).get(p.getUUID());
                            TabletActions.manage(p,0,ctx.getArgument("number",Integer.class));
                            return TabletActions.store(p).get(p.getUUID()) == before ? 0 : 1;
                        })))
                .then(Commands.literal("leave").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (!PinnedLevelData.isPocket(player.level())) return denied(player);
                    TabletActions.enterOwn(player);
                    return 1;
                }))
                .then(Commands.literal("kick").then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> {
                            ServerPlayer actor = ctx.getSource().getPlayerOrException();
                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                            TabletData space = TabletActions.ownerOf(actor.level(), actor.server);
                            if (space == null || actor.level() != target.level() || target instanceof FakePlayer
                                    || !space.canEnter(actor.getUUID()) || !space.canManage(actor.getUUID())
                                    || space.owner.equals(target.getUUID()) || space.roleOf(target.getUUID()) == TabletData.Role.ADMIN)
                                return denied(actor);
                            return TabletActions.leave(target) ? 1 : 0;
                        }))));
    }

    private static int denied(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.pockettablet.denied"), true);
        return 0;
    }

    private static boolean restricted(Entity actor, Level level) {
        if (!(actor instanceof ServerPlayer player) || actor instanceof FakePlayer || !PinnedLevelData.isPocket(level)) return false;
        TabletData space = TabletActions.ownerOf(level, player.server);
        UUID id = player.getUUID();
        return space == null || !space.canEnter(id) || !(space.owner.equals(id)
                || space.roleOf(id) == TabletData.Role.MEMBER || space.roleOf(id) == TabletData.Role.ADMIN);
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && restricted(event.getPlayer(), level)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && restricted(event.getEntity(), level)) event.setCanceled(true);
    }

    @SubscribeEvent public void onLeftBlock(PlayerInteractEvent.LeftClickBlock event) { onInteract(event); }
    @SubscribeEvent public void onRightBlock(PlayerInteractEvent.RightClickBlock event) { onInteract(event); }
    @SubscribeEvent public void onRightItem(PlayerInteractEvent.RightClickItem event) { onInteract(event); }
    @SubscribeEvent public void onEntity(PlayerInteractEvent.EntityInteract event) { onInteract(event); }
    @SubscribeEvent public void onSpecific(PlayerInteractEvent.EntityInteractSpecific event) { onInteract(event); }

    public void onInteract(PlayerInteractEvent event) {
        if (!(event instanceof ICancellableEvent cancellable) || !restricted(event.getEntity(), event.getLevel())) return;
        // Guests must still be able to open their phone and leave.
        if (event instanceof PlayerInteractEvent.RightClickItem
                && BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).getNamespace().equals("mcphone")) return;
        cancellable.setCanceled(true);
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (restricted(event.getEntity(), event.getTarget().level())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onDamage(LivingIncomingDamageEvent event) {
        if (restricted(event.getSource().getEntity(), event.getEntity().level())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPickup(ItemEntityPickupEvent.Pre event) {
        if (restricted(event.getPlayer(), event.getItemEntity().level())) event.setCanPickup(TriState.FALSE);
    }
}
