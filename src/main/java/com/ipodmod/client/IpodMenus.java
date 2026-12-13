package com.ipodmod.client;

/** Estrutura de menus do iPod Classic (7ª geração). */
final class IpodMenus {
    private IpodMenus() {}

    static final Menu CLICKER = Menu.cycle("Clicker", 1, "Off", "On");

    static final Menu ROOT = Menu.list("iPod",
            Menu.list("Music",
                    Menu.empty("Cover Flow"), Menu.empty("Playlists"), Menu.empty("Artists"),
                    Menu.empty("Albums"), Menu.empty("Songs"), Menu.empty("Genres"),
                    Menu.empty("Composers"), Menu.empty("Audiobooks")),
            Menu.list("Videos",
                    Menu.empty("Movies"), Menu.empty("TV Shows"),
                    Menu.empty("Music Videos"), Menu.empty("Video Playlists")),
            Menu.list("Photos", Menu.empty("Photo Library")),
            Menu.empty("Podcasts"),
            Menu.list("Extras",
                    Menu.clock("Clock"),
                    Menu.empty("Contacts"),
                    Menu.empty("Calendar"),
                    Menu.empty("Notes"),
                    Menu.list("Games",
                            Menu.text("Brick", "", "Em breve"),
                            Menu.text("Music Quiz", "", "Em breve"),
                            Menu.text("Parachute", "", "Em breve"),
                            Menu.text("Solitaire", "", "Em breve")),
                    Menu.text("Screen Lock", "", "Em breve")),
            Menu.list("Settings",
                    Menu.text("About", "iPod Classic", "Capacity: 160 GB", "Available: 160 GB",
                            "Songs: 0", "Videos: 0", "Photos: 0", "Version: 2.0.5", "Model: MC297"),
                    Menu.cycle("Shuffle", 0, "Off", "Songs", "Albums"),
                    Menu.cycle("Repeat", 0, "Off", "One", "All"),
                    Menu.cycle("Backlight", 5, "2 Secs", "5 Secs", "10 Secs", "15 Secs", "20 Secs", "Always On"),
                    CLICKER,
                    Menu.cycle("Sound Check", 0, "Off", "On"),
                    Menu.text("Reset Settings", "", "Nada para redefinir")),
            Menu.text("Shuffle Songs", "", "No Songs"));
}
