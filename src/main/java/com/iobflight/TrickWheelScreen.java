package com.iobflight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;

/**
 * Hexagon wheel (centre hex + six around it): hold G, move the mouse onto a hex, release G (or click) to perform it.
 * Click the centre hex (or press Tab) to switch between the Tricks page and the Emotes page.
 */
public class TrickWheelScreen extends Screen {
    private static final double R = 34.0;                 // hex circumradius (drawn slightly smaller for the gaps)
    private static final double DIST = R * Math.sqrt(3.0);  // distance between neighbouring hex centres

    // label, unlock key, kind, dir   (null = empty hex). Slot order: upper-left, upper-right, right, lower-right, lower-left, left
    private static final Object[][][] PAGES = {
            {   // tricks
                    {"Loop", "loop", 2, 1}, {"Barrel Roll R", "roll", 1, 1}, {"Boost", "boost", 10, 1},
                    {"Tumble Turn", "tumble", 3, 1}, {"Backflip", "backflip", 4, 1}, {"Barrel Roll L", "roll", 1, -1}
            },
            {   // emotes
                    {"Cheer", "cheer", 20, 1}, {"Roar", "roar", 21, 1}, {"Wing Flare", "flare", 22, 1},
                    {"Species Ability", "ability", 23, 1}, null, null
            }
    };
    private static final String[] PAGE_NAMES = {"TRICKS", "EMOTES"};

    private int page = 0;
    private int hovered = -1;     // 0..5 = ring slot, 6 = centre, -1 = none

    public TrickWheelScreen() {
        super(new TextComponent("Tricks"));
    }

    @Override public boolean isPauseScreen() { return false; }

    private int slotAt(double mx, double my) {
        double dx = mx - this.width / 2.0, dy = my - this.height / 2.0;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < DIST * 0.5) return 6;
        if (d > DIST * 1.9) return -1;
        double ang = Math.toDegrees(Math.atan2(dy, dx));     // 0 = east, clockwise on screen
        if (ang < 0) ang += 360.0;
        // slot i sits at angle 240 + 60*i
        int i = (int) Math.round(((ang - 240.0 + 720.0) % 360.0) / 60.0) % 6;
        return i;
    }

    private static void hex(PoseStack ps, int cx, int cy, double r, int color) {
        int h = (int) Math.floor(r);
        for (int y = -h; y <= h; y++) {
            double ay = Math.abs(y);
            double w = ay <= r / 2.0 ? r * Math.sqrt(3.0) / 2.0 : (r - ay) * Math.sqrt(3.0);
            if (w < 0.5) continue;
            fill(ps, cx - (int) Math.round(w), cy + y, cx + (int) Math.round(w), cy + y + 1, color);
        }
    }

    @Override
    public void render(PoseStack ps, int mx, int my, float pt) {
        this.hovered = slotAt(mx, my);
        int cx = this.width / 2, cy = this.height / 2;
        double rd = R - 2.0;
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(240.0 + 60.0 * i);
            int x = cx + (int) Math.round(Math.cos(a) * DIST), y = cy + (int) Math.round(Math.sin(a) * DIST);
            Object[] t = PAGES[page][i];
            boolean ok = t != null && Tricks.unlocked((String) t[1]);
            boolean on = i == hovered && t != null;
            int col = on && ok ? 0xFF6FAF6F : on ? 0xFFB07070 : t == null ? 0x80909090 : 0xFFB4B4B4;
            hex(ps, x, y, rd, col);
            if (t == null) continue;
            String[] lines = ((String) t[0]).split(" ");
            if (lines.length > 2) lines = new String[]{lines[0] + " " + lines[1], lines[2]};
            int ty = y - (lines.length * 9) / 2 + (ok ? 0 : -4);
            for (String ln : lines) { drawCenteredString(ps, this.font, ln, x, ty, ok ? 0xFF101010 : 0xFF505050); ty += 9; }
            if (!ok) drawCenteredString(ps, this.font, "Lv " + FlightConfig.unlock((String) t[1]), x, ty, 0xFF802020);
        }
        hex(ps, cx, cy, rd, hovered == 6 ? 0xFF808080 : 0xFF606060);
        drawCenteredString(ps, this.font, PAGE_NAMES[page], cx, cy - 8, 0xFFFFFFFF);
        drawCenteredString(ps, this.font, "Lv " + ClientState.level, cx, cy + 2, 0xFFFFD060);
        drawCenteredString(ps, this.font, "Release G or click to perform  -  centre / Tab: switch page", cx, cy + (int) (DIST * 1.9) + 8, 0xFFCCCCCC);
    }

    private void perform(int slot) {
        if (slot < 0 || slot > 5) return;
        Object[] t = PAGES[page][slot];
        if (t != null) Tricks.perform((String) t[1], (Integer) t[2], (Integer) t[3]);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int s = slotAt(mx, my);
        if (s == 6) { page = (page + 1) % PAGES.length; return true; }
        perform(s);
        this.onClose();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 258) { page = (page + 1) % PAGES.length; return true; }   // Tab
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (ClientManeuvers.WHEEL.matches(key, scan)) {
            if (hovered >= 0 && hovered < 6) perform(hovered);
            this.onClose();
            return true;
        }
        return super.keyReleased(key, scan, mods);
    }
}
