package com.ipodmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class IpodScreen extends Screen {
    // Medidas do corpo (proporção 61,8 x 103,5 mm do iPod Classic)
    private static final int BW = 160, BH = 268;
    private static final int CX = 80, CY = 190, R = 54, RC = 20; // click wheel
    private static final int ROWS = 8, RH = 12;
    private static final double STEP = Math.toRadians(22);

    private static final class Frame {
        final Menu menu;
        int sel, scroll;
        Frame(Menu m) { menu = m; }
    }

    // A navegação é guardada: ao reabrir, o iPod continua onde parou.
    private static final List<Frame> STACK = new ArrayList<>();
    static { STACK.add(new Frame(IpodMenus.ROOT)); }

    private float scale, ox, oy;
    private boolean dragging, pressedCenter;
    private double lastAng, accum, moved;
    private int zone; // 0 topo, 1 direita, 2 baixo, 3 esquerda

    public IpodScreen() {
        super(Component.literal("iPod"));
    }

    @Override
    protected void init() {
        scale = Math.min(1.5f, (height - 16f) / BH);
        ox = (width - BW * scale) / 2f;
        oy = (height - BH * scale) / 2f;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private Frame top() { return STACK.get(STACK.size() - 1); }

    // ---------------------------------------------------------------- render

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        PoseStack p = g.pose();
        p.pushPose();
        p.translate(ox, oy, 0);
        p.scale(scale, scale, 1f);
        drawBody(g);
        drawScreen(g);
        drawWheel(g);
        p.popPose();
    }

    private void drawBody(GuiGraphics g) {
        rrect(g, 3, 4, BW, BH, 14, 0x55000000);          // sombra
        rrect(g, 0, 0, BW, BH, 14, 0xFFA9A9A9);          // contorno
        rrect(g, 1, 1, BW - 2, BH - 2, 13, 0xFFF3F3F1);  // frente branca
    }

    private void drawWheel(GuiGraphics g) {
        circle(g, CX, CY, R + 1, 0xFFB5B5B5);
        circle(g, CX, CY, R, 0xFFE8E8E8);
        circle(g, CX, CY, RC + 1, 0xFFB0B0B0);
        circle(g, CX, CY, RC, 0xFFF8F8F8);
        int c = 0xFF8C8C8C;
        centered(g, "MENU", CX, CY - R + 8, c);
        centered(g, ">>", CX + R - 14, CY - 4, c);
        centered(g, "<<", CX - R + 14, CY - 4, c);
        centered(g, ">||", CX, CY + R - 15, c);
    }

    private void drawScreen(GuiGraphics g) {
        rrect(g, 11, 11, 138, 106, 4, 0xFF0B0B0B); // moldura preta
        PoseStack p = g.pose();
        p.pushPose();
        p.translate(15, 15, 0);
        p.scale(0.8125f, 0.8125f, 1f); // área lógica de 160x120
        g.fill(0, 0, 160, 120, 0xFFFFFFFF);

        Frame f = top();
        Menu m = f.menu;
        switch (m.kind) {
            case LIST -> drawList(g, m, f, STACK.size() == 1);
            case TEXT -> drawText(g, m);
            case CLOCK -> drawClock(g);
            default -> { }
        }
        drawTitle(g, m.title);
        p.popPose();
    }

    private void drawTitle(GuiGraphics g, String title) {
        g.fillGradient(0, 0, 160, 11, 0xFFF6F6F6, 0xFFB7BAC0);
        g.fill(0, 11, 160, 12, 0xFF8A8D93);
        centered(g, title, 80, 2, 0xFF1A1A1A);
        // bateria
        g.fill(139, 3, 153, 9, 0xFF444444);
        g.fill(140, 4, 152, 8, 0xFF4CAF50);
        g.fill(153, 5, 154, 7, 0xFF444444);
    }

    private void drawList(GuiGraphics g, Menu m, Frame f, boolean split) {
        int w = split ? 94 : 160;
        if (split) {
            g.fillGradient(w, 12, 160, 120, 0xFFF0F0F0, 0xFFD2D4D8);
            circle(g, 127, 56, 22, 0xFF2A2A2E);
            circle(g, 127, 56, 14, 0xFF3A6FB5);
            circle(g, 127, 56, 3, 0xFFF0F0F0);
        }
        if (m.items.isEmpty()) {
            centered(g, "No Items", 80, 56, 0xFF777777);
            return;
        }
        for (int i = 0; i < ROWS; i++) {
            int idx = f.scroll + i;
            if (idx >= m.items.size()) break;
            Menu it = m.items.get(idx);
            int y = 12 + i * RH;
            boolean sel = idx == f.sel;
            if (sel) g.fillGradient(0, y, w, y + RH, 0xFF5AA5F0, 0xFF1F6BC4);
            int tc = sel ? 0xFFFFFFFF : 0xFF000000;
            g.drawString(font, it.title, 4, y + 2, tc, false);
            if (it.kind == Menu.Kind.CYCLE) {
                String v = it.valueText();
                g.drawString(font, v, w - 6 - font.width(v), y + 2, sel ? 0xFFFFFFFF : 0xFF6A6A6A, false);
            } else {
                g.drawString(font, ">", w - 11, y + 2, tc, false);
            }
        }
        if (m.items.size() > ROWS && !split) {
            int trackH = ROWS * RH;
            int barH = Math.max(8, trackH * ROWS / m.items.size());
            int barY = 12 + (trackH - barH) * f.scroll / (m.items.size() - ROWS);
            g.fill(157, 12, 160, 12 + trackH, 0xFFE0E0E0);
            g.fill(157, barY, 160, barY + barH, 0xFF7A8BA3);
        }
    }

    private void drawText(GuiGraphics g, Menu m) {
        int y = 18;
        for (String line : m.lines) {
            centered(g, line, 80, y, 0xFF222222);
            y += 11;
        }
    }

    private void drawClock(GuiGraphics g) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"));
        PoseStack p = g.pose();
        p.pushPose();
        p.translate(80, 26, 0);
        p.scale(2.2f, 2.2f, 1f);
        g.drawString(font, time, -font.width(time) / 2, 0, 0xFF111111, false);
        p.popPose();
        centered(g, date, 80, 50, 0xFF444444);

        if (Minecraft.getInstance().level != null) {
            long t = Minecraft.getInstance().level.getDayTime() % 24000L;
            int h = (int) ((t / 1000 + 6) % 24);
            int mi = (int) ((t % 1000) * 60 / 1000);
            centered(g, "Minecraft", 80, 72, 0xFF888888);
            centered(g, String.format("%02d:%02d", h, mi), 80, 84, 0xFF3A6FB5);
        }
    }

    // ----------------------------------------------------------------- input

    private void click() {
        if (IpodMenus.CLICKER.valueText().equals("On")) {
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 2.0F));
        }
    }

    private void move(int dir) {
        Frame f = top();
        if (f.menu.kind != Menu.Kind.LIST || f.menu.items.isEmpty()) return;
        int ns = Math.max(0, Math.min(f.menu.items.size() - 1, f.sel + dir));
        if (ns == f.sel) return;
        f.sel = ns;
        if (f.sel < f.scroll) f.scroll = f.sel;
        if (f.sel >= f.scroll + ROWS) f.scroll = f.sel - ROWS + 1;
        click();
    }

    private void select() {
        Frame f = top();
        if (f.menu.kind != Menu.Kind.LIST || f.menu.items.isEmpty()) return;
        Menu c = f.menu.items.get(f.sel);
        if (c.kind == Menu.Kind.CYCLE) c.next();
        else STACK.add(new Frame(c));
        click();
    }

    private void back() {
        if (STACK.size() > 1) {
            STACK.remove(STACK.size() - 1);
            click();
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        double dx = (mx - ox) / scale - CX, dy = (my - oy) / scale - CY;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (button == 0 && d <= R) {
            pressedCenter = d <= RC;
            dragging = !pressedCenter;
            lastAng = Math.atan2(dy, dx);
            accum = 0;
            moved = 0;
            zone = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 1 : 3) : (dy < 0 ? 0 : 2);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double ddx, double ddy) {
        if (!dragging) return super.mouseDragged(mx, my, button, ddx, ddy);
        double dx = (mx - ox) / scale - CX, dy = (my - oy) / scale - CY;
        if (Math.sqrt(dx * dx + dy * dy) < 12) return true;
        double ang = Math.atan2(dy, dx);
        double delta = ang - lastAng;
        while (delta > Math.PI) delta -= 2 * Math.PI;
        while (delta < -Math.PI) delta += 2 * Math.PI;
        lastAng = ang;
        accum += delta;
        moved += Math.abs(delta);
        while (accum >= STEP) { accum -= STEP; move(1); }   // sentido horário = desce
        while (accum <= -STEP) { accum += STEP; move(-1); } // anti-horário = sobe
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) {
            if (pressedCenter) {
                double dx = (mx - ox) / scale - CX, dy = (my - oy) / scale - CY;
                if (Math.sqrt(dx * dx + dy * dy) <= RC) select();
            } else if (dragging && moved < 0.2 && zone == 0) {
                back(); // botão MENU
            }
            pressedCenter = false;
            dragging = false;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        move(delta > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        switch (key) {
            case GLFW.GLFW_KEY_DOWN -> move(1);
            case GLFW.GLFW_KEY_UP -> move(-1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_RIGHT -> select();
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_BACKSPACE -> back();
            default -> { return super.keyPressed(key, scan, mods); } // ESC fecha
        }
        return true;
    }

    // --------------------------------------------------------------- helpers

    private void centered(GuiGraphics g, String s, int cx, int y, int color) {
        g.drawString(font, s, cx - font.width(s) / 2, y, color, false);
    }

    private static void rrect(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        g.fill(x, y + r, x + w, y + h - r, c);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, c);
            g.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, c);
        }
    }

    private static void circle(GuiGraphics g, int cx, int cy, int r, int c) {
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.round(Math.sqrt((double) r * r - (double) dy * dy));
            g.fill(cx - hw, cy + dy, cx + hw, cy + dy + 1, c);
        }
    }
}
