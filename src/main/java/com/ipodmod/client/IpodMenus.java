package com.ipodmod.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** Estrutura de menus do iPod Classic (7ª geração). */
final class IpodMenus {
    private IpodMenus() {}

    static final Menu CLICKER = Menu.cycle("Clicker", 1, "Off", "On");
    static final Menu SHUFFLE = Menu.cycle("Shuffle", 0, "Off", "Songs", "Albums");
    static final Menu REPEAT = Menu.cycle("Repeat", 0, "Off", "One", "All");

    private static final String NO_SONGS = "No Songs\nColoque MP3 na pasta\nipod_musicas (jogo)";

    private static final Comparator<Track> BY_TITLE = Comparator.comparing((Track t) -> t.title, String.CASE_INSENSITIVE_ORDER);
    private static final Comparator<Track> BY_NUMBER = Comparator.comparingInt((Track t) -> t.number).thenComparing(BY_TITLE);
    private static final Comparator<Track> BY_ALBUM = Comparator.comparing((Track t) -> t.album, String.CASE_INSENSITIVE_ORDER).thenComparing(BY_NUMBER);
    private static final Comparator<Track> BY_ARTIST = Comparator.comparing((Track t) -> t.artist, String.CASE_INSENSITIVE_ORDER).thenComparing(BY_ALBUM);

    private static List<Menu> trackItems(List<Track> q) {
        List<Menu> out = new ArrayList<>();
        for (int i = 0; i < q.size(); i++) {
            final int idx = i;
            out.add(Menu.action(q.get(i).title, () -> { IpodPlayer.play(q, idx); return true; }));
        }
        return out;
    }

    private static Menu tracks(String title, Supplier<List<Track>> src) {
        return Menu.dynamic(title, () -> trackItems(src.get()), "No Songs");
    }

    private static Menu group(String title, Function<Track, String> key, Comparator<Track> order, String empty) {
        return Menu.dynamic(title, () -> {
            List<Menu> out = new ArrayList<>();
            for (String k : IpodLibrary.distinct(key)) {
                out.add(tracks(k, () -> IpodLibrary.where(key, k, order)));
            }
            return out;
        }, empty);
    }

    private static final Menu MUSIC = Menu.list("Music",
            Menu.text("Cover Flow", "", "Em breve"),
            Menu.empty("Playlists"),
            group("Artists", t -> t.artist, BY_ALBUM, NO_SONGS),
            group("Albums", t -> t.album, BY_NUMBER, NO_SONGS),
            Menu.dynamic("Songs", () -> trackItems(IpodLibrary.all()), NO_SONGS),
            group("Genres", t -> t.genre, BY_ARTIST, NO_SONGS),
            Menu.empty("Composers"),
            Menu.empty("Audiobooks"));

    private static final Menu VIDEOS = Menu.list("Videos",
            Menu.empty("Movies"), Menu.empty("TV Shows"),
            Menu.empty("Music Videos"), Menu.empty("Video Playlists"));

    private static final Menu PHOTOS = Menu.list("Photos", Menu.empty("Photo Library"));

    private static final Menu EXTRAS = Menu.list("Extras",
            Menu.clock("Clock"),
            Menu.empty("Contacts"),
            Menu.empty("Calendar"),
            Menu.empty("Notes"),
            Menu.list("Games",
                    Menu.text("Brick", "", "Em breve"),
                    Menu.text("Music Quiz", "", "Em breve"),
                    Menu.text("Parachute", "", "Em breve"),
                    Menu.text("Solitaire", "", "Em breve")),
            Menu.text("Screen Lock", "", "Em breve"));

    private static final Menu SETTINGS = Menu.list("Settings",
            Menu.textLive("About", () -> new String[]{
                    "iPod Classic", "Capacity: 160 GB", "Available: 160 GB",
                    "Songs: " + IpodLibrary.all().size(), "Videos: 0", "Photos: 0",
                    "Version: 2.0.5", "Model: MC297"}),
            SHUFFLE,
            REPEAT,
            Menu.cycle("Backlight", 5, "2 Secs", "5 Secs", "10 Secs", "15 Secs", "20 Secs", "Always On"),
            CLICKER,
            Menu.cycle("Sound Check", 0, "Off", "On"),
            Menu.text("Reset Settings", "", "Nada para redefinir"));

    private static final Menu SHUFFLE_SONGS = Menu.action("Shuffle Songs", () -> {
        List<Track> q = new ArrayList<>(IpodLibrary.all());
        if (q.isEmpty()) return false;
        Collections.shuffle(q);
        IpodPlayer.play(q, 0);
        return true;
    });

    private static final List<Menu> MAIN = List.of(MUSIC, VIDEOS, PHOTOS, Menu.empty("Podcasts"), EXTRAS, SETTINGS, SHUFFLE_SONGS);

    static final Menu ROOT = Menu.live("iPod", () -> {
        if (!IpodPlayer.isActive()) return MAIN;
        List<Menu> l = new ArrayList<>(MAIN);
        l.add(Menu.NOW_PLAYING);
        return l;
    });
}
