package com.ipodmod.client;

import com.mojang.logging.LogUtils;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.slf4j.Logger;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * Player de MP3. Vive fora da tela: a música continua tocando mesmo com o iPod
 * guardado ou a tela fechada.
 */
final class IpodPlayer {
    private IpodPlayer() {}

    private static final Logger LOG = LogUtils.getLogger();
    private static final Object LOCK = new Object();
    private static final Random RNG = new Random();
    private static final Deque<Integer> HISTORY = new ArrayDeque<>();

    private static List<Track> queue = List.of();
    private static int index = -1;
    private static volatile Track current;
    private static volatile boolean playing, paused;
    private static volatile int gen;
    private static volatile long elapsedMs, durationMs;
    private static volatile int failures;
    static volatile float volume = 0.7f;

    // ----------------------------------------------------------- estado

    static Track current() { return current; }
    static boolean isActive() { return current != null; }
    static boolean isPlaying() { return playing && !paused; }
    static long elapsed() { return elapsedMs; }
    static long duration() { return durationMs; }
    static int index() { return index; }
    static int queueSize() { return queue.size(); }

    // --------------------------------------------------------- controles

    static void play(List<Track> q, int i) {
        synchronized (LOCK) {
            queue = q;
            HISTORY.clear();
            index = -1;
            failures = 0;
            start(i, false);
        }
    }

    static void togglePause() {
        synchronized (LOCK) {
            if (current == null) return;
            if (!playing) { start(index, false); return; } // acabou: toca de novo
            paused = !paused;
        }
    }

    static void next(boolean auto) {
        synchronized (LOCK) {
            int n = queue.size();
            if (n == 0) return;
            int repeat = IpodMenus.REPEAT.value;   // 0 Off, 1 One, 2 All
            int shuffle = IpodMenus.SHUFFLE.value; // 0 Off, 1 Songs, 2 Albums
            int ni;
            if (auto && repeat == 1) {
                ni = index;
            } else if (shuffle > 0 && n > 1) {
                do { ni = RNG.nextInt(n); } while (ni == index);
            } else {
                ni = index + 1;
                if (ni >= n) {
                    if (repeat == 2 || !auto) ni = 0;
                    else { finish(); return; }
                }
            }
            start(ni, true);
        }
    }

    static void previous() {
        synchronized (LOCK) {
            if (queue.isEmpty()) return;
            if (elapsedMs > 3000 || HISTORY.isEmpty() && index <= 0) { start(index, false); return; }
            if (!HISTORY.isEmpty()) start(HISTORY.pop(), false);
            else start(index - 1, false);
        }
    }

    static void changeVolume(float d) {
        volume = Math.max(0f, Math.min(1f, volume + d));
    }

    /** Para tudo (ex.: ao sair do mundo). */
    static void halt() {
        synchronized (LOCK) {
            gen++;
            playing = false;
            paused = false;
            current = null;
            queue = List.of();
            index = -1;
            HISTORY.clear();
        }
    }

    private static void finish() {
        gen++;
        playing = false;
        paused = false;
    }

    // ------------------------------------------------------------ interno

    private static void start(int i, boolean pushHistory) {
        if (i < 0 || i >= queue.size()) { finish(); return; }
        if (pushHistory && index >= 0) HISTORY.push(index);
        index = i;
        Track t = queue.get(i);
        current = t;
        paused = false;
        playing = true;
        elapsedMs = 0;
        durationMs = 0;
        final int my = ++gen;
        Thread th = new Thread(() -> run(t, my), "ipod-player");
        th.setDaemon(true);
        th.start();
    }

    private static float gain() {
        Minecraft mc = Minecraft.getInstance();
        float mv = mc.options.getSoundSourceVolume(SoundSource.MASTER) * mc.options.getSoundSourceVolume(SoundSource.MUSIC);
        return mv * volume * volume;
    }

    private static void run(Track track, int my) {
        SourceDataLine line = null;
        boolean natural = false, failed = false;
        int frames = 0;
        try (InputStream in = new BufferedInputStream(Files.newInputStream(track.path), 1 << 16)) {
            in.skipNBytes(track.skip);
            long total = Math.max(1, Files.size(track.path) - track.skip);
            Bitstream bs = new Bitstream(in);
            Decoder dec = new Decoder();
            byte[] bytes = new byte[0];
            while (gen == my) {
                Header h = bs.readFrame();
                if (h == null) { natural = true; break; }
                if (frames == 0) durationMs = (long) h.total_ms((int) Math.min(total, Integer.MAX_VALUE));
                SampleBuffer sb = (SampleBuffer) dec.decodeFrame(h, bs);
                if (line == null) {
                    AudioFormat fmt = new AudioFormat(dec.getOutputFrequency(), 16, dec.getOutputChannels(), true, false);
                    line = AudioSystem.getSourceDataLine(fmt);
                    line.open(fmt, (int) (fmt.getFrameRate() * fmt.getFrameSize() * 0.25));
                    line.start();
                }
                short[] s = sb.getBuffer();
                int len = sb.getBufferLength();
                if (bytes.length != len * 2) bytes = new byte[len * 2];
                float g = gain();
                for (int i = 0; i < len; i++) {
                    int v = (int) (s[i] * g);
                    bytes[2 * i] = (byte) v;
                    bytes[2 * i + 1] = (byte) (v >> 8);
                }
                if (paused) {
                    line.stop();
                    while (paused && gen == my) Thread.sleep(40);
                    if (gen != my) break;
                    line.start();
                }
                line.write(bytes, 0, bytes.length);
                elapsedMs += (long) h.ms_per_frame();
                frames++;
                failures = 0;
                bs.closeFrame();
            }
        } catch (Exception e) {
            if (frames > 100) natural = true; // erro no final do arquivo (lixo depois do áudio)
            else { failed = true; LOG.warn("iPod: erro ao tocar {}", track.path, e); }
        } finally {
            if (line != null) {
                try {
                    if (natural && gen == my) line.drain(); else line.flush();
                    line.stop();
                } catch (Exception ignored) { }
                line.close();
            }
        }
        if (gen != my) return;
        if (failed) {
            if (++failures >= Math.max(1, queue.size())) { synchronized (LOCK) { if (gen == my) finish(); } return; }
        }
        next(true);
    }
}
