package com.pockettablet;

import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Runs under the save lock, before either integrated or dedicated loadLevel(). */
@EventBusSubscriber(modid = PocketTabletMod.MODID)
public final class ArchivePurge {
    private ArchivePurge() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeLoad(ServerAboutToStartEvent event) {
        MinecraftServer server = event.getServer();
        try {
            Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            Path file = world.resolve("data/pockettablet_spaces.dat");
            if (Files.notExists(file, NOFOLLOW_LINKS)) return;
            verifyChain(file);
            CompoundTag root;
            try (var in = Files.newInputStream(file, NOFOLLOW_LINKS)) { root = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()); }
            CompoundTag data = root.getCompound("data");
            ListTag archives = list(data,"Archives");
            if (archives.stream().noneMatch(t -> marked((CompoundTag)t))) return;
            LevelStorageAccess access = storage(server);
            if (!world.equals(access.getLevelPath(LevelResource.ROOT).toAbsolutePath().normalize())) throw new IOException("Save mismatch");
            checkLock(server,access);
            List<Integer> pending = plan(data);
            for (int i : pending) {
                CompoundTag entry = archives.getCompound(i);
                Path target = world.resolve("dimensions/pockettablet").resolve(slot(entry));
                verifyChain(target);
                if (Files.exists(target, NOFOLLOW_LINKS)) {
                    if (!Files.isDirectory(target, NOFOLLOW_LINKS)) throw new IOException("Not a dimension: " + target);
                    tree(target,false);
                } else if (!Files.notExists(target, NOFOLLOW_LINKS)) throw new IOException("Unreadable: " + target);
                checkLock(server,access);
                // Commit an irrevocable tombstone before the first deletion. A failed sweep is retried next start.
                entry.putBoolean("PurgeStarted",true);
                commit(file,root);
                PocketTabletMod.LOGGER.info("[pockettablet] Purging archived dimension {}",target);
                checkLock(server,access);
                if (!Files.notExists(target, NOFOLLOW_LINKS)) tree(target,true);
                if (!Files.notExists(target, NOFOLLOW_LINKS)) throw new IOException("Incomplete purge: " + target);
                archives.remove(i);
                // Retired and all other tags remain intact: an old map/waystone must never identify a new world.
                commit(file,root);
            }
        } catch (Exception ex) {
            PocketTabletMod.LOGGER.error("[pockettablet] Archive purge stopped; remaining records retained",ex);
        }
    }

    private static LevelStorageAccess storage(MinecraftServer server) throws ReflectiveOperationException {
        for (var f : MinecraftServer.class.getDeclaredFields()) {
            if (f.getType() != LevelStorageAccess.class || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            return (LevelStorageAccess) f.get(server);
        }
        throw new NoSuchFieldException("LevelStorageAccess");
    }

    private static void checkLock(MinecraftServer server, LevelStorageAccess access) throws IOException {
        // 1.21.1: getIconFile returns a path iff DirectoryLock.isValid(), regardless of icon existence.
        if (access.getIconFile().isEmpty() || server.getAllLevels().iterator().hasNext())
            throw new IOException("World unlocked or levels already loaded");
    }

    private static ListTag list(CompoundTag data,String key) throws IOException {
        if (!(data.get(key) instanceof ListTag l) || (!l.isEmpty() && l.getElementType()!=Tag.TAG_COMPOUND))
            throw new IOException("Malformed or missing " + key);
        return l;
    }

    private static String slot(CompoundTag entry) throws IOException {
        if (!entry.hasUUID("Owner") || !entry.contains("Slot",Tag.TAG_INT)) throw new IOException("Missing owner/slot");
        int n = entry.getInt("Slot");
        if (n < 0 || n == Integer.MAX_VALUE) throw new IOException("Invalid slot " + n);
        String prefix = switch (entry.getString("Terrain")) {
            case "SKY_ISLAND" -> "sky_";
            case "FLAT" -> "flat_";
            case "VOID" -> "void_";
            case "RESOURCE" -> "resource_";
            default -> throw new IOException("Unknown terrain");
        };
        return prefix + n;
    }

    private static boolean marked(CompoundTag t) {
        return t.contains("Purge", Tag.TAG_BYTE) && t.getByte("Purge") == 1;
    }

    // Pure dry-run planner. Descending indices survive removing completed entries from the list.
    static List<Integer> plan(CompoundTag data) throws IOException {
        Set<String> seen = new HashSet<>();
        for (String key : List.of("Spaces","Others")) for (Tag t : list(data,key)) seen.add(slot((CompoundTag)t));
        ListTag archives = list(data,"Archives");
        List<Integer> pending = new ArrayList<>();
        for (int i=archives.size()-1; i>=0; i--) {
            CompoundTag entry = archives.getCompound(i);
            String id = slot(entry);
            if (!seen.add(id)) throw new IOException("Conflicting slot " + id);
            if (!marked(entry)) continue;
            Tag retired = data.getCompound("Retired").get(entry.getString("Terrain"));
            if (!(retired instanceof ListTag slots) || !slots.contains(IntTag.valueOf(entry.getInt("Slot"))))
                throw new IOException("Slot not retired: " + id);
            pending.add(i);
        }
        return pending;
    }

    private static void verifyChain(Path path) throws IOException {
        for (Path p = path; p != null; p = p.getParent()) {
            if (Files.notExists(p,NOFOLLOW_LINKS)) continue;
            BasicFileAttributes a = Files.readAttributes(p,BasicFileAttributes.class,NOFOLLOW_LINKS);
            if (a.isSymbolicLink() || a.isOther() || (!a.isDirectory() && !a.isRegularFile())
                    || (java.io.File.separatorChar == '\\' && ((Integer)Files.getAttribute(p,"dos:attributes",NOFOLLOW_LINKS) & 0x400)!=0))
                throw new IOException("Link/reparse/special path refused: " + p);
        }
    }

    private static void tree(Path target,boolean erase) throws IOException {
        verifyChain(target);
        Path canonical = target.toRealPath();
        if (!canonical.equals(target)) throw new IOException("Not canonical: " + target);
        FileStore store = Files.getFileStore(target.getParent());
        Files.walkFileTree(target,new SimpleFileVisitor<>() {
            private void verify(Path p) throws IOException {
                verifyChain(p);
                if (!p.normalize().startsWith(target) || !p.toRealPath().equals(p) || !Files.getFileStore(p).equals(store))
                    throw new IOException("Outside dimension: " + p);
            }
            @Override public FileVisitResult preVisitDirectory(Path p,BasicFileAttributes a) throws IOException {
                verify(p); return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path p,BasicFileAttributes a) throws IOException {
                verify(p);
                if (!a.isRegularFile()) throw new IOException("Unexpected entry: " + p);
                if (erase) Files.delete(p);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path p,IOException error) throws IOException {
                if (error!=null) throw error;
                if (erase) { verify(p); Files.delete(p); }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void commit(Path file,CompoundTag root) throws IOException {
        verifyChain(file);
        Path temp = Files.createTempFile(file.getParent(),"pockettablet-purge-",".tmp");
        try (var out = Files.newOutputStream(temp,NOFOLLOW_LINKS)) { NbtIo.writeCompressed(root,out); }
        try (FileChannel ch = FileChannel.open(temp,StandardOpenOption.WRITE,NOFOLLOW_LINKS)) { ch.force(true); }
        Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
}
