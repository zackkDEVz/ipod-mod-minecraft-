package com.ipodmod.client;

import java.nio.file.Path;

/** Uma música da biblioteca (lida da pasta ipod_musicas). */
final class Track {
    final Path path;
    final long modified;
    final int skip;        // bytes da tag ID3v2 no início do arquivo
    final String title, artist, album, genre;
    final int number;
    final boolean hasCover;

    Track(Path path, long modified, int skip, String title, String artist, String album,
          String genre, int number, boolean hasCover) {
        this.path = path;
        this.modified = modified;
        this.skip = skip;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.genre = genre;
        this.number = number;
        this.hasCover = hasCover;
    }
}
