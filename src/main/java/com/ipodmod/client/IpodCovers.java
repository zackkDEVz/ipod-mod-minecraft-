package com.ipodmod.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Carrega a capa (APIC) dos MP3 em segundo plano e vira textura no thread de render. */
final class IpodCovers {
    private IpodCovers() {}

    static final int SIZE = 96;

    private static final Map<Path, ResourceLocation> TEXTURES = new HashMap<>();
    private static final Map<Path, NativeImage> READY = new ConcurrentHashMap<>();
    private static final Set<Path> STARTED = ConcurrentHashMap.newKeySet();
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ipod-cover");
        t.setDaemon(true);
        return t;
    });

    /** Devolve a textura da capa, ou null se não tem / ainda está carregando. Chamar só no render. */
    static ResourceLocation get(Track t) {
        if (t == null || !t.hasCover) return null;
        ResourceLocation rl = TEXTURES.get(t.path);
        if (rl != null) return rl;
        NativeImage img = READY.remove(t.path);
        if (img != null) {
            DynamicTexture dt = new DynamicTexture(img);
            rl = Minecraft.getInstance().getTextureManager().register("ipod_cover", dt);
            dt.setFilter(true, false);
            TEXTURES.put(t.path, rl);
            return rl;
        }
        if (STARTED.add(t.path)) EXEC.submit(() -> load(t.path));
        return null;
    }

    private static void load(Path path) {
        try {
            byte[] data = Id3.read(path, true).cover;
            if (data == null) return;
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(data));
            if (src == null) return;
            int side = Math.min(src.getWidth(), src.getHeight());
            int ox = (src.getWidth() - side) / 2, oy = (src.getHeight() - side) / 2;
            NativeImage out = new NativeImage(NativeImage.Format.RGBA, SIZE, SIZE, false);
            double step = side / (double) SIZE;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int x0 = ox + (int) (x * step), x1 = Math.max(x0 + 1, ox + (int) ((x + 1) * step));
                    int y0 = oy + (int) (y * step), y1 = Math.max(y0 + 1, oy + (int) ((y + 1) * step));
                    long r = 0, g = 0, b = 0;
                    int n = 0;
                    int sx = Math.max(1, (x1 - x0) / 4), sy = Math.max(1, (y1 - y0) / 4);
                    for (int yy = y0; yy < y1; yy += sy) {
                        for (int xx = x0; xx < x1; xx += sx) {
                            int p = src.getRGB(Math.min(xx, src.getWidth() - 1), Math.min(yy, src.getHeight() - 1));
                            r += (p >> 16) & 0xff; g += (p >> 8) & 0xff; b += p & 0xff; n++;
                        }
                    }
                    int rr = (int) (r / n), gg = (int) (g / n), bb = (int) (b / n);
                    out.setPixelRGBA(x, y, (0xFF << 24) | (bb << 16) | (gg << 8) | rr);
                }
            }
            READY.put(path, out);
        } catch (Throwable ignored) {
        }
    }
}
