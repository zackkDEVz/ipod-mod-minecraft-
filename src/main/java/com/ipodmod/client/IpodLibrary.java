package com.ipodmod.client;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Biblioteca de músicas: lê os MP3 da pasta "ipod_musicas" (dentro da pasta do jogo). */
final class IpodLibrary {
    private IpodLibrary() {}

    static Path dir;
    private static volatile List<Track> tracks = List.of();
    private static final Map<Path, Track> CACHE = new ConcurrentHashMap<>();
    private static final AtomicBoolean SCANNING = new AtomicBoolean(false);

    static void init() {
        try {
            dir = FMLPaths.GAMEDIR.get().resolve("ipod_musicas");
            Files.createDirectories(dir);
        } catch (IOException ignored) {
        }
        refresh();
    }

    static void refresh() {
        if (dir == null || !SCANNING.compareAndSet(false, true)) return;
        Thread t = new Thread(() -> {
            try { scan(); } catch (Exception ignored) { } finally { SCANNING.set(false); }
        }, "ipod-scan");
        t.setDaemon(true);
        t.start();
    }

    private static void scan() throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.walk(dir, 5)) {
            files = s.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3"))
                    .collect(Collectors.toList());
        }
        List<Track> out = new ArrayList<>();
        for (Path p : files) {
            long mod = Files.getLastModifiedTime(p).toMillis();
            Track old = CACHE.get(p);
            if (old != null && old.modified == mod) { out.add(old); continue; }
            Id3.Tag tag = Id3.read(p, false);
            String name = p.getFileName().toString();
            int dot = name.lastIndexOf('.');
            if (dot > 0) name = name.substring(0, dot);
            Track t = new Track(p, mod, tag.skip,
                    tag.title != null ? tag.title : name,
                    tag.artist != null ? tag.artist : "Unknown Artist",
                    tag.album != null ? tag.album : "Unknown Album",
                    tag.genre != null ? tag.genre : "Unknown",
                    tag.number, tag.hasCover);
            CACHE.put(p, t);
            out.add(t);
        }
        CACHE.keySet().retainAll(files);
        out.sort(Comparator.comparing((Track t) -> t.title, String.CASE_INSENSITIVE_ORDER));
        tracks = List.copyOf(out);
    }

    static List<Track> all() { return tracks; }

    static List<String> distinct(Function<Track, String> key) {
        return tracks.stream().map(key).distinct().sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.toList());
    }

    static List<Track> where(Function<Track, String> key, String value, Comparator<Track> order) {
        return tracks.stream().filter(t -> key.apply(t).equals(value)).sorted(order).collect(Collectors.toList());
    }
}
