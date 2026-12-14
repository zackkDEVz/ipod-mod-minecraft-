package com.ipodmod.client;

import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;

/** Leitor mínimo de tags ID3 (v1, v2.2, v2.3 e v2.4): título, artista, álbum, gênero e capa. */
final class Id3 {
    private Id3() {}

    static final class Tag {
        String title, artist, album, artist2, genre;
        int number;
        int skip;            // tamanho total da tag ID3v2 no começo do arquivo
        boolean hasCover;
        byte[] cover;        // só preenchido quando pedido
        private int coverType = -1;
    }

    static Tag read(Path path, boolean wantCover) {
        Tag t = new Tag();
        try (RandomAccessFile f = new RandomAccessFile(path.toFile(), "r")) {
            byte[] h = new byte[10];
            f.readFully(h);
            if (h[0] == 'I' && h[1] == 'D' && h[2] == '3') {
                int ver = h[3] & 0xff;
                int flags = h[5] & 0xff;
                int size = synch(h, 6);
                t.skip = size + 10 + (ver == 4 && (flags & 0x10) != 0 ? 10 : 0);
                if (size > 0 && size < 64 * 1024 * 1024) {
                    byte[] body = new byte[size];
                    f.readFully(body);
                    if (ver < 4 && (flags & 0x80) != 0) body = unsync(body);
                    parseV2(t, body, ver, flags, wantCover);
                }
            }
            if (t.title == null && t.artist == null) readV1(f, t);
        } catch (Exception ignored) {
        }
        if (t.artist == null) t.artist = t.artist2;
        return t;
    }

    private static void readV1(RandomAccessFile f, Tag t) throws Exception {
        long len = f.length();
        if (len < 128) return;
        f.seek(len - 128);
        byte[] b = new byte[128];
        f.readFully(b);
        if (b[0] != 'T' || b[1] != 'A' || b[2] != 'G') return;
        t.title = v1(b, 3, 30);
        t.artist = v1(b, 33, 30);
        t.album = v1(b, 63, 30);
    }

    private static String v1(byte[] b, int off, int len) {
        String s = new String(b, off, len, StandardCharsets.ISO_8859_1);
        int z = s.indexOf('\0');
        if (z >= 0) s = s.substring(0, z);
        s = s.trim();
        return s.isEmpty() ? null : s;
    }

    private static void parseV2(Tag t, byte[] body, int ver, int flags, boolean wantCover) {
        int pos = 0;
        if ((flags & 0x40) != 0 && body.length >= 4) {
            pos = ver == 4 ? synch(body, 0) : 4 + be32(body, 0);
        }
        int idLen = ver == 2 ? 3 : 4;
        int hdrLen = ver == 2 ? 6 : 10;
        while (pos + hdrLen <= body.length) {
            if (body[pos] == 0) break;
            String id = new String(body, pos, idLen, StandardCharsets.ISO_8859_1);
            int fsize;
            int ff = 0;
            if (ver == 2) {
                fsize = ((body[pos + 3] & 0xff) << 16) | ((body[pos + 4] & 0xff) << 8) | (body[pos + 5] & 0xff);
            } else {
                fsize = ver == 4 ? synch(body, pos + 4) : be32(body, pos + 4);
                ff = ((body[pos + 8] & 0xff) << 8) | (body[pos + 9] & 0xff);
            }
            int start = pos + hdrLen, end = start + fsize;
            if (fsize < 0 || end > body.length) break;
            pos = end;

            if (ver == 3 && (ff & 0x00C0) != 0) continue; // comprimido/criptografado
            if (ver == 4 && (ff & 0x000C) != 0) continue;

            boolean isPic = id.equals("APIC") || id.equals("PIC");
            if (isPic && !wantCover) { t.hasCover = true; continue; }
            if (!isPic && !isText(id)) continue;

            byte[] d = Arrays.copyOfRange(body, start, end);
            if (ver == 4) {
                if ((ff & 0x0001) != 0 && d.length > 4) d = Arrays.copyOfRange(d, 4, d.length);
                if ((ff & 0x0002) != 0) d = unsync(d);
            }
            if (d.length < 2) continue;

            switch (id) {
                case "TIT2", "TT2" -> t.title = text(d);
                case "TPE1", "TP1" -> t.artist = text(d);
                case "TPE2", "TP2" -> t.artist2 = text(d);
                case "TALB", "TAL" -> t.album = text(d);
                case "TCON", "TCO" -> t.genre = genre(text(d));
                case "TRCK", "TRK" -> t.number = number(text(d));
                case "APIC", "PIC" -> {
                    t.hasCover = true;
                    int[] type = new int[1];
                    byte[] pic = picture(d, ver == 2, type);
                    if (pic != null && pic.length > 0 && (t.cover == null || (type[0] == 3 && t.coverType != 3))) {
                        t.cover = pic;
                        t.coverType = type[0];
                    }
                }
                default -> { }
            }
        }
    }

    private static boolean isText(String id) {
        return switch (id) {
            case "TIT2", "TT2", "TPE1", "TP1", "TPE2", "TP2", "TALB", "TAL", "TCON", "TCO", "TRCK", "TRK" -> true;
            default -> false;
        };
    }

    private static String text(byte[] d) {
        int enc = d[0] & 0xff;
        String s = new String(d, 1, d.length - 1, charset(enc));
        int z = s.indexOf('\0');
        if (z >= 0) s = s.substring(0, z);
        s = s.replace("\uFEFF", "").trim();
        return s.isEmpty() ? null : s;
    }

    private static Charset charset(int enc) {
        switch (enc) {
            case 1: return StandardCharsets.UTF_16;
            case 2: return StandardCharsets.UTF_16BE;
            case 3: return StandardCharsets.UTF_8;
            default:
                try { return Charset.forName("windows-1252"); } catch (Exception e) { return StandardCharsets.ISO_8859_1; }
        }
    }

    private static String genre(String g) {
        if (g == null) return null;
        String s = g.replaceAll("^\\(\\d+\\)", "").trim();
        if (s.isEmpty() || s.matches("\\d+")) return null;
        return s;
    }

    private static int number(String s) {
        if (s == null) return 0;
        try {
            int slash = s.indexOf('/');
            return Integer.parseInt((slash >= 0 ? s.substring(0, slash) : s).trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static byte[] picture(byte[] d, boolean v22, int[] type) {
        int enc = d[0] & 0xff;
        int p = 1;
        if (v22) p += 3;
        else { while (p < d.length && d[p] != 0) p++; p++; }
        if (p >= d.length) return null;
        type[0] = d[p] & 0xff;
        p++;
        if (enc == 0 || enc == 3) { while (p < d.length && d[p] != 0) p++; p++; }
        else { while (p + 1 < d.length && !(d[p] == 0 && d[p + 1] == 0)) p += 2; p += 2; }
        if (p >= d.length) return null;
        return Arrays.copyOfRange(d, p, d.length);
    }

    private static int synch(byte[] b, int o) {
        return ((b[o] & 0x7f) << 21) | ((b[o + 1] & 0x7f) << 14) | ((b[o + 2] & 0x7f) << 7) | (b[o + 3] & 0x7f);
    }

    private static int be32(byte[] b, int o) {
        return ((b[o] & 0xff) << 24) | ((b[o + 1] & 0xff) << 16) | ((b[o + 2] & 0xff) << 8) | (b[o + 3] & 0xff);
    }

    private static byte[] unsync(byte[] in) {
        byte[] out = new byte[in.length];
        int n = 0;
        for (int i = 0; i < in.length; i++) {
            out[n++] = in[i];
            if ((in[i] & 0xff) == 0xFF && i + 1 < in.length && in[i + 1] == 0) i++;
        }
        return Arrays.copyOf(out, n);
    }
}
